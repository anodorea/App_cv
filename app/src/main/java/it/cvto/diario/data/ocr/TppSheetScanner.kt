package it.cvto.diario.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.tpp.TppArea
import it.cvto.diario.data.tpp.TppCriterion
import it.cvto.diario.data.tpp.TppEvaluation
import it.cvto.diario.data.tpp.TppGrade
import it.cvto.diario.data.tpp.tppGradeKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

data class TppGridRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun normalized(): TppGridRect {
        val l = left.coerceIn(0.02f, 0.90f)
        val t = top.coerceIn(0.02f, 0.90f)
        val r = right.coerceIn(l + 0.08f, 0.98f)
        val b = bottom.coerceIn(t + 0.06f, 0.98f)
        return TppGridRect(l, t, r, b)
    }

    companion object {
        val DEFAULT_ALLEGATO_A = TppGridRect(
            left = 0.24f,
            top = 0.57f,
            right = 0.92f,
            bottom = 0.71f
        )
    }
}

data class TppSheetScanResult(
    val detectedDateIso: String = "",
    val gridRect: TppGridRect = TppGridRect.DEFAULT_ALLEGATO_A,
    val autoDetectedGrid: Boolean = false,
    val evaluation: TppEvaluation = TppEvaluation(),
    val lowConfidenceKeys: Set<String> = emptySet()
)

object TppSheetScanner {

    private const val MAX_SCAN_DIMENSION = 1600
    private val DATE_DMY_REGEX = Regex("""\b(\d{1,2})\s*[/\-.\s]\s*(\d{1,2})\s*[/\-.\s]\s*(\d{2,4})\b""")
    private val GLYPH_BASELINES = floatArrayOf(0.030f, 0.055f, 0.065f, 0.055f) // I, A, B, O
    private val GRADES_ORDER = arrayOf(TppGrade.I, TppGrade.A, TppGrade.B, TppGrade.O)

    private val ROW_KEYWORDS = listOf(
        "VALUTAZIONE",
        "MANOVRE",
        "GESTIONE",
        "COORDINAMENTO"
    )
    private val COL_KEYWORDS = listOf(
        "COMPETENZA",
        "AFFIDABILIT",
        "AUTONOMIA",
        "PUNTUALIT",
        "RELAZIONALIT"
    )

    fun createSheetPhotoFile(context: Context): File {
        val dir = File(context.filesDir, "tpp_sheets").apply { mkdirs() }
        return File(dir, "tpp_sheet_${UUID.randomUUID()}.jpg")
    }

    fun deleteSheetPhoto(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    suspend fun copyUriToLocalSheetPhoto(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dest = createSheetPhotoFile(context)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching null

                val compressed = decodeRotatedBitmap(dest.absolutePath, MAX_SCAN_DIMENSION)
                if (compressed != null) {
                    FileOutputStream(dest).use { out ->
                        compressed.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    compressed.recycle()
                }
                dest.absolutePath
            }.getOrNull()
        }

    suspend fun compressSheetPhotoInPlace(path: String) = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = decodeRotatedBitmap(path, MAX_SCAN_DIMENSION) ?: return@runCatching
            FileOutputStream(File(path)).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            bmp.recycle()
        }
    }

    fun decodePreviewBitmap(photoPath: String, maxDimension: Int = 1400): Bitmap? =
        decodeRotatedBitmap(photoPath, maxDimension)

    suspend fun scanSheetFile(photoPath: String): TppSheetScanResult =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeRotatedBitmap(photoPath, MAX_SCAN_DIMENSION)
                    ?: return@withContext TppSheetScanResult()
                try {
                    val w = bitmap.width
                    val h = bitmap.height
                    val pixels = IntArray(w * h)
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

                    val mlText = recognizeTextStructured(bitmap)
                    val detectedDate = if (mlText != null) extractDateFromText(mlText.text) else ""
                    val anchorGrid = if (mlText != null) {
                        detectGridFromAnchors(mlText, w, h)
                    } else {
                        null
                    }

                    val (gridRect, autoDetected) = when {
                        anchorGrid != null -> {
                            snapGridEdges(pixels, w, h, anchorGrid) to true
                        }
                        else -> {
                            val projGrid = detectGridByProjection(pixels, w, h)
                            if (projGrid != null) projGrid to true
                            else TppGridRect.DEFAULT_ALLEGATO_A to false
                        }
                    }

                    val (eval, lowConf) = analyzeGridOmr(pixels, w, h, gridRect)
                    TppSheetScanResult(
                        detectedDateIso = detectedDate,
                        gridRect = gridRect,
                        autoDetectedGrid = autoDetected,
                        evaluation = eval,
                        lowConfidenceKeys = lowConf
                    )
                } finally {
                    runCatching { bitmap.recycle() }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                TppSheetScanResult()
            }
        }

    suspend fun reanalyzeBitmapWithGrid(
        bitmap: Bitmap,
        customGridRect: TppGridRect,
        detectedDateIso: String = ""
    ): TppSheetScanResult = withContext(Dispatchers.Default) {
        val norm = customGridRect.normalized()
        if (bitmap.isRecycled) {
            return@withContext TppSheetScanResult(
                detectedDateIso = detectedDateIso,
                gridRect = norm
            )
        }
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val (eval, lowConf) = analyzeGridOmr(pixels, w, h, norm)
        TppSheetScanResult(
            detectedDateIso = detectedDateIso,
            gridRect = norm,
            autoDetectedGrid = false,
            evaluation = eval,
            lowConfidenceKeys = lowConf
        )
    }

    suspend fun reanalyzeWithGrid(
        photoPath: String,
        customGridRect: TppGridRect,
        detectedDateIso: String = ""
    ): TppSheetScanResult = withContext(Dispatchers.IO) {
        val norm = customGridRect.normalized()
        val bitmap = decodeRotatedBitmap(photoPath, MAX_SCAN_DIMENSION)
            ?: return@withContext TppSheetScanResult(
                detectedDateIso = detectedDateIso,
                gridRect = norm
            )
        try {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val (eval, lowConf) = analyzeGridOmr(pixels, w, h, norm)
            TppSheetScanResult(
                detectedDateIso = detectedDateIso,
                gridRect = norm,
                autoDetectedGrid = false,
                evaluation = eval,
                lowConfidenceKeys = lowConf
            )
        } finally {
            runCatching { bitmap.recycle() }
        }
    }

    fun matchShiftForScannedDate(
        dateIso: String,
        tppShifts: List<ShiftWithDetails>
    ): ShiftWithDetails? {
        if (tppShifts.isEmpty()) return null
        val target = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()
            ?: return tppShifts.firstOrNull { it.tppEvaluation == null } ?: tppShifts.firstOrNull()

        val exactMatches = tppShifts.filter { it.shift.dateIso == target.toString() }
        if (exactMatches.isNotEmpty()) {
            return exactMatches.firstOrNull { it.tppEvaluation == null } ?: exactMatches.first()
        }

        // night shifts may carry the morning sign-off date
        val prevIso = target.minusDays(1).toString()
        val nextIso = target.plusDays(1).toString()
        val adjacent = tppShifts.filter { it.shift.dateIso == prevIso || it.shift.dateIso == nextIso }
        if (adjacent.isNotEmpty()) {
            return adjacent.firstOrNull { it.tppEvaluation == null } ?: adjacent.first()
        }
        return null
    }

    private fun decodeRotatedBitmap(photoPath: String, maxDimension: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photoPath, bounds)
        val longestSide = max(bounds.outWidth, bounds.outHeight)
        if (longestSide <= 0) return@runCatching null

        var sampleSize = 1
        while (longestSide / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(photoPath, opts) ?: return@runCatching null
        val deg = readExifRotationDegrees(photoPath)
        if (deg == 0) return@runCatching raw

        val matrix = Matrix().apply { postRotate(deg.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        rotated
    }.getOrNull()

    private fun readExifRotationDegrees(photoPath: String): Int = runCatching {
        when (
            ExifInterface(photoPath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    private suspend fun recognizeTextStructured(bitmap: Bitmap): Text? =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, 0)
            cont.invokeOnCancellation { runCatching { recognizer.close() } }
            try {
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
                    .addOnCompleteListener {
                        runCatching { recognizer.close() }
                    }
            } catch (_: Throwable) {
                runCatching { recognizer.close() }
                if (cont.isActive) cont.resume(null)
            }
        }

    internal fun extractDateFromText(rawText: String): String {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return ""

        var turnoDate = ""
        var dataDate = ""
        var fallbackDate = ""

        for (i in lines.indices) {
            val line = lines[i]
            val upper = line.uppercase()
            val prevUpper = if (i > 0) lines[i - 1].uppercase() else ""
            val ctx = "$prevUpper $upper"
            val parsed = findValidDate(line) ?: continue

            when {
                "TURNO" in ctx -> if (turnoDate.isBlank()) turnoDate = parsed
                "DATA" in ctx -> if (dataDate.isBlank()) dataDate = parsed
                else -> if (fallbackDate.isBlank()) fallbackDate = parsed
            }
        }

        return turnoDate.ifBlank { dataDate }.ifBlank { fallbackDate }
    }

    private fun findValidDate(line: String): String? {
        for (match in DATE_DMY_REGEX.findAll(line)) {
            val dd = match.groupValues[1].toIntOrNull() ?: continue
            val mm = match.groupValues[2].toIntOrNull() ?: continue
            val rawYear = match.groupValues[3].toIntOrNull() ?: continue
            val yyyy = when {
                rawYear in 1995..2099 -> rawYear
                rawYear in 0..99 -> 2000 + rawYear
                else -> continue
            }
            val iso = runCatching { LocalDate.of(yyyy, mm, dd).toString() }.getOrNull()
            if (iso != null) return iso
        }
        return null
    }

    private fun detectGridFromAnchors(text: Text, width: Int, height: Int): TppGridRect? {
        if (width <= 0 || height <= 0) return null
        val rowBoxes = mutableListOf<Pair<Int, Rect>>()
        val colBoxes = mutableListOf<Rect>()
        var legendaTop: Int? = null

        for (block in text.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                val up = line.text.uppercase()
                ROW_KEYWORDS.forEachIndexed { idx, kw ->
                    if (kw in up && box.centerY() > height * 0.25f) {
                        rowBoxes.add(idx to box)
                    }
                }
                if (COL_KEYWORDS.any { it in up } && box.centerY() > height * 0.20f) {
                    colBoxes.add(box)
                }
                if ("LEGENDA" in up && box.centerY() > height * 0.45f) {
                    legendaTop = if (legendaTop == null) box.top else min(legendaTop, box.top)
                }
            }
        }

        val uniqueRows = rowBoxes.groupBy { it.first }
            .mapValues { (_, list) -> list.minByOrNull { it.second.left }?.second }
        if (uniqueRows.size < 2 && (uniqueRows.isEmpty() || colBoxes.size < 2)) return null

        val rowCenters = uniqueRows.mapNotNull { (idx, r) -> r?.let { idx to it.centerY().toFloat() } }
        var rowHeightEst = height * 0.036f
        if (rowCenters.size >= 2) {
            val diffs = mutableListOf<Float>()
            val sorted = rowCenters.sortedBy { it.first }
            for (i in 0 until sorted.size - 1) {
                val step = sorted[i + 1].first - sorted[i].first
                if (step > 0) diffs.add((sorted[i + 1].second - sorted[i].second) / step)
            }
            if (diffs.isNotEmpty()) {
                rowHeightEst = diffs.average().toFloat().coerceIn(height * 0.018f, height * 0.10f)
            }
        }

        val topPx = if (rowCenters.isNotEmpty()) {
            val projectedTops = rowCenters.map { (idx, cy) -> cy - (idx + 0.5f) * rowHeightEst }
            projectedTops.average().toFloat()
        } else {
            val maxColBottom = colBoxes.maxOf { it.bottom }.toFloat()
            maxColBottom + rowHeightEst * 0.45f
        }

        val bottomPx = when {
            legendaTop != null && legendaTop > topPx + rowHeightEst * 2.5f -> legendaTop.toFloat() - 2f
            else -> topPx + rowHeightEst * 4f
        }

        val leftPx = when {
            colBoxes.size >= 2 -> colBoxes.minOf { it.left }.toFloat() - width * 0.01f
            uniqueRows.values.any { it != null } -> uniqueRows.values.filterNotNull().maxOf { it.right }.toFloat() + width * 0.01f
            else -> width * 0.24f
        }

        val rightPx = when {
            colBoxes.size >= 2 -> colBoxes.maxOf { it.right }.toFloat() + width * 0.015f
            else -> width * 0.92f
        }

        return TppGridRect(
            left = leftPx / width.toFloat(),
            top = topPx / height.toFloat(),
            right = rightPx / width.toFloat(),
            bottom = bottomPx / height.toFloat()
        ).normalized()
    }

    private fun detectGridByProjection(pixels: IntArray, w: Int, h: Int): TppGridRect? {
        if (w < 120 || h < 120) return null

        val yStart = (h * 0.35f).toInt()
        val yEnd = (h * 0.88f).toInt()
        val xStart = (w * 0.04f).toInt()
        val xEnd = (w * 0.96f).toInt()
        val scanW = xEnd - xStart
        if (scanW <= 40 || yEnd <= yStart + 40) return null

        val rowDensity = FloatArray(yEnd - yStart)
        val colStep = max(2, scanW / 240)
        for (y in yStart until yEnd) {
            val rowOffset = y * w
            var darkCount = 0
            var total = 0
            var x = xStart
            while (x < xEnd) {
                if (pixelLuma(pixels[rowOffset + x]) < 130) darkCount++
                total++
                x += colStep
            }
            rowDensity[y - yStart] = darkCount.toFloat() / max(1, total).toFloat()
        }

        val strongRows = mutableListOf<Int>()
        for (i in rowDensity.indices) {
            if (rowDensity[i] >= 0.48f) strongRows.add(yStart + i)
        }
        if (strongRows.size < 4) return null

        val mergedRows = mutableListOf<Int>()
        var clusterStart = strongRows[0]
        var clusterEnd = strongRows[0]
        for (i in 1 until strongRows.size) {
            if (strongRows[i] - clusterEnd <= max(3, h / 180)) {
                clusterEnd = strongRows[i]
            } else {
                mergedRows.add((clusterStart + clusterEnd) / 2)
                clusterStart = strongRows[i]
                clusterEnd = strongRows[i]
            }
        }
        mergedRows.add((clusterStart + clusterEnd) / 2)
        if (mergedRows.size < 5) return null

        // bottom 5 horizontal lines correspond to the 4 data rows of allegato a
        val gridLines = mergedRows.takeLast(5)
        val topY = gridLines.first()
        val bottomY = gridLines.last()
        val spanH = bottomY - topY
        if (spanH < h * 0.05f || spanH > h * 0.42f) return null

        val colDensity = FloatArray(scanW)
        val rowStep = max(2, spanH / 80)
        for (x in xStart until xEnd) {
            var darkCount = 0
            var total = 0
            var y = topY
            while (y <= bottomY) {
                if (pixelLuma(pixels[y * w + x]) < 130) darkCount++
                total++
                y += rowStep
            }
            colDensity[x - xStart] = darkCount.toFloat() / max(1, total).toFloat()
        }

        var tableLeft = -1
        var tableRight = -1
        for (i in colDensity.indices) {
            if (colDensity[i] >= 0.45f) {
                if (tableLeft == -1) tableLeft = xStart + i
                tableRight = xStart + i
            }
        }
        if (tableLeft == -1 || tableRight - tableLeft < w * 0.45f) return null

        val dataLeft = tableLeft + (tableRight - tableLeft) * 0.225f
        return TppGridRect(
            left = dataLeft / w.toFloat(),
            top = topY / h.toFloat(),
            right = tableRight / w.toFloat(),
            bottom = bottomY / h.toFloat()
        ).normalized()
    }

    private fun snapGridEdges(pixels: IntArray, w: Int, h: Int, approx: TppGridRect): TppGridRect {
        val searchY = max(8, (h * 0.025f).toInt())
        val searchX = max(8, (w * 0.025f).toInt())

        val lPx = (approx.left * w).toInt().coerceIn(0, w - 1)
        val rPx = (approx.right * w).toInt().coerceIn(lPx + 1, w - 1)
        val tPx = (approx.top * h).toInt().coerceIn(0, h - 1)
        val bPx = (approx.bottom * h).toInt().coerceIn(tPx + 1, h - 1)

        val snappedTop = findStrongestHLine(pixels, w, h, lPx, rPx, tPx - searchY, tPx + searchY, tPx)
        val snappedBottom = findStrongestHLine(pixels, w, h, lPx, rPx, bPx - searchY, bPx + searchY, bPx)
        val snappedLeft = findStrongestVLine(pixels, w, h, snappedTop, snappedBottom, lPx - searchX, lPx + searchX, lPx)
        val snappedRight = findStrongestVLine(pixels, w, h, snappedTop, snappedBottom, rPx - searchX, rPx + searchX, rPx)

        return TppGridRect(
            left = snappedLeft / w.toFloat(),
            top = snappedTop / h.toFloat(),
            right = snappedRight / w.toFloat(),
            bottom = snappedBottom / h.toFloat()
        ).normalized()
    }

    private fun findStrongestHLine(
        pixels: IntArray,
        w: Int,
        h: Int,
        x0: Int,
        x1: Int,
        yFrom: Int,
        yTo: Int,
        fallback: Int
    ): Int {
        val safeFrom = yFrom.coerceIn(0, h - 1)
        val safeTo = yTo.coerceIn(safeFrom, h - 1)
        val step = max(2, (x1 - x0) / 100)
        var bestY = fallback
        var bestRatio = 0.42f
        for (y in safeFrom..safeTo) {
            val rowOffset = y * w
            var dark = 0
            var total = 0
            var x = x0
            while (x <= x1) {
                if (pixelLuma(pixels[rowOffset + x]) < 130) dark++
                total++
                x += step
            }
            val ratio = dark.toFloat() / max(1, total).toFloat()
            if (ratio > bestRatio) {
                bestRatio = ratio
                bestY = y
            }
        }
        return bestY
    }

    private fun findStrongestVLine(
        pixels: IntArray,
        w: Int,
        h: Int,
        y0: Int,
        y1: Int,
        xFrom: Int,
        xTo: Int,
        fallback: Int
    ): Int {
        val safeFrom = xFrom.coerceIn(0, w - 1)
        val safeTo = xTo.coerceIn(safeFrom, w - 1)
        val step = max(1, (y1 - y0) / 60)
        var bestX = fallback
        var bestRatio = 0.42f
        for (x in safeFrom..safeTo) {
            var dark = 0
            var total = 0
            var y = y0
            while (y <= y1) {
                if (pixelLuma(pixels[y * w + x]) < 130) dark++
                total++
                y += step
            }
            val ratio = dark.toFloat() / max(1, total).toFloat()
            if (ratio > bestRatio) {
                bestRatio = ratio
                bestX = x
            }
        }
        return bestX
    }

    private fun analyzeGridOmr(
        pixels: IntArray,
        w: Int,
        h: Int,
        gridRect: TppGridRect
    ): Pair<TppEvaluation, Set<String>> {
        val gLeft = gridRect.left * w
        val gTop = gridRect.top * h
        val gWidth = (gridRect.right - gridRect.left) * w
        val gHeight = (gridRect.bottom - gridRect.top) * h
        val rowH = gHeight / 4f
        val subColW = gWidth / 16f

        val grades = linkedMapOf<String, String>()
        val lowConf = linkedSetOf<String>()

        val areas = TppArea.entries
        val criteria = TppCriterion.entries

        for (r in 0 until 4) {
            val y0Full = gTop + r * rowH
            for (c in 0 until 4) {
                // local paper white reference across the 4 sub-cells
                val lumas = ArrayList<Int>(256)
                for (g in 0 until 4) {
                    val subIdx = c * 4 + g
                    val sx0 = gLeft + subIdx * subColW
                    val ix0 = (sx0 + subColW * 0.13f).toInt().coerceIn(0, w - 1)
                    val ix1 = (sx0 + subColW * 0.87f).toInt().coerceIn(ix0 + 1, w)
                    val iy0 = (y0Full + rowH * 0.13f).toInt().coerceIn(0, h - 1)
                    val iy1 = (y0Full + rowH * 0.87f).toInt().coerceIn(iy0 + 1, h)
                    val stepX = max(1, (ix1 - ix0) / 8)
                    val stepY = max(1, (iy1 - iy0) / 8)
                    var y = iy0
                    while (y < iy1) {
                        val rowOffset = y * w
                        var x = ix0
                        while (x < ix1) {
                            lumas.add(pixelLuma(pixels[rowOffset + x]))
                            x += stepX
                        }
                        y += stepY
                    }
                }
                val bgLuma = if (lumas.isEmpty()) {
                    220f
                } else {
                    lumas.sort()
                    lumas[(lumas.size * 0.80f).toInt().coerceIn(0, lumas.lastIndex)]
                        .toFloat()
                        .coerceIn(110f, 245f)
                }
                val darkThresh = bgLuma - max(28f, bgLuma * 0.22f)

                val scores = FloatArray(4)
                for (g in 0 until 4) {
                    val subIdx = c * 4 + g
                    val sx0 = gLeft + subIdx * subColW
                    val ix0 = (sx0 + subColW * 0.13f).toInt().coerceIn(0, w - 1)
                    val ix1 = (sx0 + subColW * 0.87f).toInt().coerceIn(ix0 + 1, w)
                    val iy0 = (y0Full + rowH * 0.13f).toInt().coerceIn(0, h - 1)
                    val iy1 = (y0Full + rowH * 0.87f).toInt().coerceIn(iy0 + 1, h)

                    val innerX0 = ix0 + (ix1 - ix0) * 0.32f
                    val innerX1 = ix0 + (ix1 - ix0) * 0.68f
                    val innerY0 = iy0 + (iy1 - iy0) * 0.26f
                    val innerY1 = iy0 + (iy1 - iy0) * 0.74f

                    var total = 0
                    var dark = 0
                    var ringTotal = 0
                    var ringDark = 0
                    var chroma = 0

                    for (y in iy0 until iy1) {
                        val rowOffset = y * w
                        val inInnerY = y >= innerY0 && y <= innerY1
                        for (x in ix0 until ix1) {
                            val px = pixels[rowOffset + x]
                            val cr = Color.red(px)
                            val cg = Color.green(px)
                            val cb = Color.blue(px)
                            val luma = 0.299f * cr + 0.587f * cg + 0.114f * cb
                            val maxC = max(cr, max(cg, cb))
                            val minC = min(cr, min(cg, cb))
                            val isDark = luma < darkThresh
                            val isChroma = (maxC - minC) > 26 && luma < bgLuma - 18f

                            total++
                            if (isDark) dark++
                            if (isChroma) chroma++

                            val inInner = inInnerY && x >= innerX0 && x <= innerX1
                            if (!inInner) {
                                ringTotal++
                                if (isDark) ringDark++
                            }
                        }
                    }

                    val chromaScore = chroma.toFloat() / max(1, total).toFloat()
                    val ringDarkScore = ringDark.toFloat() / max(1, ringTotal).toFloat()
                    val totalDarkScore = (dark.toFloat() / max(1, total).toFloat()) - GLYPH_BASELINES[g]
                    scores[g] = chromaScore * 4.0f + ringDarkScore * 1.9f + max(0f, totalDarkScore) * 1.0f
                }

                var bestIdx = 0
                var bestScore = scores[0]
                var secondScore = 0f
                for (g in 1 until 4) {
                    val s = scores[g]
                    if (s > bestScore) {
                        secondScore = bestScore
                        bestScore = s
                        bestIdx = g
                    } else if (s > secondScore) {
                        secondScore = s
                    }
                }

                val key = tppGradeKey(areas[r], criteria[c])
                val margin = bestScore - secondScore
                val ratio = bestScore / max(secondScore, 0.015f)

                when {
                    bestScore >= 0.045f && (margin >= 0.024f || ratio >= 1.65f) -> {
                        grades[key] = GRADES_ORDER[bestIdx].code
                    }
                    bestScore >= 0.025f && margin >= 0.012f -> {
                        grades[key] = GRADES_ORDER[bestIdx].code
                        lowConf.add(key)
                    }
                    else -> {
                        lowConf.add(key)
                    }
                }
            }
        }

        return TppEvaluation(grades = grades) to lowConf
    }

    private fun pixelLuma(px: Int): Int {
        val r = Color.red(px)
        val g = Color.green(px)
        val b = Color.blue(px)
        return ((r * 299 + g * 587 + b * 114) / 1000)
    }
}
