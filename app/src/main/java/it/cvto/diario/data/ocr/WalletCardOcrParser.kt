package it.cvto.diario.data.ocr

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.coroutines.resume

data class ExtractedCardData(
    val holderName: String = "",
    val cardNumber: String = "",
    val issuer: String = "",
    val issueDateIso: String = "",
    val expiryDateIso: String = ""
)

/**
 * Motore OCR 100% offline (ML Kit bundled TextRecognition, senza Google Play Services).
 */
object WalletCardOcrParser {

    private val LABEL_NUMBER_REGEX = Regex(
        """(?i)(?:matricola|tessera|n\.?\s*tessera|diver\s*no\.?|cod\.?|numero)\s*[:.\-#]?\s*([A-Z0-9][A-Z0-9/\-]{2,20})"""
    )
    private val CV_CODE_REGEX = Regex("""\b[Vv]\d{3,6}\b""")
    private val SLASH_CODE_REGEX = Regex("""\b\d{4,10}/[A-Za-z0-9/]{2,20}\b""")
    private val AFTER_NOME_REGEX = Regex("""(?i)^nome\s*[:\-]?\s*(.+)$""")
    private val AFTER_COGNOME_REGEX = Regex("""(?i)^cognome\s*[:\-]?\s*(.+)$""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val DMY_REGEX = Regex("""\b(\d{2})[/\-.](\d{2})[/\-.](\d{4})\b""")
    private val YMD_REGEX = Regex("""\b(\d{4})[/\-.](\d{2})[/\-.](\d{2})\b""")

    private val ISSUER_KEYWORDS = listOf(
        "CROCE", "ANPAS", "118", "REGIONE", "SALVAMENTO", "AGENZIA", "ACADEMY", "ISTITUTO"
    )
    private val NUMBER_LABEL_KEYWORDS = listOf(
        "matricola", "diver no", "numero tessera", "n. tessera"
    )
    private val NAME_STOP_WORDS = setOf(
        "CROCE", "VERDE", "TORINO", "SOCIO", "VOLONTARIO", "ANPAS", "NADD", "DIVE", "PASSION",
        "BLSD", "BASIC", "LIFE", "SUPPORT", "DEFIBRILLATION", "EXPIRES", "BIRTHDATE", "INSTRUCTOR",
        "DATA", "NASCITA", "INGRESSO", "CARTA", "TESSERA", "SOCCORRITORE", "REGIONE", "PIEMONTE",
        "CERTIFIED", "DIVING", "COURSE", "ITALY", "MILAN", "FIRST", "AID"
    )
    private val EXPIRY_DATE_KEYWORDS = listOf("scad", "expir", "valid", "rinnov")
    private val ISSUE_DATE_KEYWORDS = listOf(
        "ingresso", "ottenut", "rilasc", "cert", "emission", "conseguit"
    )

    fun decodeSampledBitmap(photoPath: String, maxDimension: Int): Bitmap? = runCatching {
        val safeMax = maxDimension.coerceAtLeast(64)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photoPath, bounds)
        val longestSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (longestSide <= 0) return@runCatching null

        var sampleSize = 1
        while (longestSide / sampleSize > safeMax) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(photoPath, opts)
    }.getOrNull()

    private fun readExifRotationDegrees(photoPath: String): Int = runCatching {
        val orientation = ExifInterface(photoPath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    suspend fun extractCardDataFromFile(photoPath: String): ExtractedCardData =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeSampledBitmap(photoPath, maxDimension = 1600)
                    ?: return@withContext ExtractedCardData()
                val rotationDegrees = readExifRotationDegrees(photoPath)
                val rawText = recognizeText(bitmap, rotationDegrees)
                parseOcrText(rawText)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                ExtractedCardData()
            }
        }

    private suspend fun recognizeText(bitmap: Bitmap, rotationDegrees: Int): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            cont.invokeOnCancellation {
                runCatching { recognizer.close() }
            }
            try {
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result.text)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume("")
                    }
                    .addOnCompleteListener {
                        runCatching { recognizer.close() }
                        runCatching { bitmap.recycle() }
                    }
            } catch (_: Throwable) {
                runCatching { recognizer.close() }
                runCatching { bitmap.recycle() }
                if (cont.isActive) cont.resume("")
            }
        }

    fun parseOcrText(rawText: String): ExtractedCardData {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return ExtractedCardData()

        val issuer = extractIssuer(lines)
        val cardNumber = extractCardNumber(lines)
        val holderName = extractHolderName(lines)
        val (issueDateIso, expiryDateIso) = extractDates(lines)

        return ExtractedCardData(
            holderName = holderName,
            cardNumber = cardNumber,
            issuer = issuer,
            issueDateIso = issueDateIso,
            expiryDateIso = expiryDateIso
        )
    }

    private fun extractIssuer(lines: List<String>): String {
        val joined = lines.joinToString(" ").uppercase()
        val hasCvTo = "CROCE VERDE" in joined && "TORINO" in joined
        val hasAnpas = "ANPAS" in joined
        if (hasCvTo && hasAnpas) return "Croce Verde Torino • ANPAS"
        if (hasCvTo) return "Croce Verde Torino"
        if ("NADD" in joined) return "NADD"
        if ("IRC" in joined && ("BLSD" in joined || "BLS" in joined || "RESUSCITATION" in joined)) {
            return "IRC (Italian Resuscitation Council)"
        }
        if ("AHA" in joined || "AMERICAN HEART" in joined) return "American Heart Association"
        if ("REGIONE PIEMONTE" in joined) return "Regione Piemonte • 118"
        if ("CROCE ROSSA" in joined) return "Croce Rossa Italiana"
        if (hasAnpas) return "ANPAS"

        val orgLine = lines.firstOrNull { line ->
            val up = line.uppercase()
            ISSUER_KEYWORDS.any { kw -> kw in up }
        }
        return orgLine.orEmpty().take(50)
    }

    private fun extractCardNumber(lines: List<String>): String {
        for (idx in lines.indices) {
            val m = LABEL_NUMBER_REGEX.find(lines[idx])
            if (m != null) {
                val cand = m.groupValues[1].trim()
                if (cand.any { it.isDigit() }) return cand
            }
            val lower = lines[idx].lowercase()
            if (NUMBER_LABEL_KEYWORDS.any { it in lower } &&
                idx + 1 < lines.size
            ) {
                val nextVal = lines[idx + 1].trim()
                if (nextVal.any { it.isDigit() } &&
                    !DMY_REGEX.containsMatchIn(nextVal) &&
                    !YMD_REGEX.containsMatchIn(nextVal) &&
                    nextVal.length <= 24
                ) {
                    return nextVal
                }
            }
        }

        val joined = lines.joinToString(" ")
        val cvCode = CV_CODE_REGEX.find(joined)
        if (cvCode != null) return cvCode.value.uppercase()

        val slashCode = SLASH_CODE_REGEX.find(joined)
        if (slashCode != null) return slashCode.value

        return ""
    }

    private fun extractHolderName(lines: List<String>): String {
        var firstName = ""
        var lastName = ""
        for (idx in lines.indices) {
            val l = lines[idx].trim()
            val lower = l.lowercase()
            val afterNome = AFTER_NOME_REGEX.find(l)?.groupValues?.getOrNull(1)?.trim()
            if (!afterNome.isNullOrBlank() && !afterNome.equals("cognome", ignoreCase = true)) {
                firstName = afterNome
            } else if (lower == "nome" && idx + 1 < lines.size) {
                firstName = lines[idx + 1].trim()
            }

            val afterCognome = AFTER_COGNOME_REGEX.find(l)?.groupValues?.getOrNull(1)?.trim()
            if (!afterCognome.isNullOrBlank()) {
                lastName = afterCognome
            } else if (lower == "cognome" && idx + 1 < lines.size) {
                lastName = lines[idx + 1].trim()
            }
        }
        if (firstName.isNotBlank() && lastName.isNotBlank()) {
            return formatTitleCase("$firstName $lastName")
        }

        for (line in lines) {
            val words = line.split(WHITESPACE_REGEX).filter { it.isNotBlank() }
            if (words.size in 2..3 &&
                words.all { w -> w.length >= 2 && w.all { c -> c.isLetter() || c == '\'' || c == '-' } } &&
                words.none { it.uppercase() in NAME_STOP_WORDS }
            ) {
                return formatTitleCase(words.joinToString(" "))
            }
        }
        return ""
    }

    private fun extractDates(lines: List<String>): Pair<String, String> {
        data class FoundDate(val iso: String, val lineLower: String, val prevLower: String)

        val found = mutableListOf<FoundDate>()
        for (idx in lines.indices) {
            val line = lines[idx]
            val lower = line.lowercase()
            val prevLower = if (idx > 0) lines[idx - 1].lowercase() else ""
            DMY_REGEX.findAll(line).forEach { m ->
                val dd = m.groupValues[1].toIntOrNull() ?: return@forEach
                val mm = m.groupValues[2].toIntOrNull() ?: return@forEach
                val yyyy = m.groupValues[3].toIntOrNull() ?: return@forEach
                if (yyyy in 1990..2099) {
                    val validIso = runCatching { LocalDate.of(yyyy, mm, dd).toString() }.getOrNull()
                    if (validIso != null) found.add(FoundDate(validIso, lower, prevLower))
                }
            }
            YMD_REGEX.findAll(line).forEach { m ->
                val yyyy = m.groupValues[1].toIntOrNull() ?: return@forEach
                val mm = m.groupValues[2].toIntOrNull() ?: return@forEach
                val dd = m.groupValues[3].toIntOrNull() ?: return@forEach
                if (yyyy in 1990..2099) {
                    val validIso = runCatching { LocalDate.of(yyyy, mm, dd).toString() }.getOrNull()
                    if (validIso != null) found.add(FoundDate(validIso, lower, prevLower))
                }
            }
        }

        val relevant = found.filterNot {
            "nascit" in it.lineLower || "birth" in it.lineLower ||
                "nascit" in it.prevLower || "birth" in it.prevLower
        }
        if (relevant.isEmpty()) return "" to ""

        var issueDate = ""
        var expiryDate = ""

        relevant.forEach { d ->
            val ctx = "${d.prevLower} ${d.lineLower}"
            when {
                EXPIRY_DATE_KEYWORDS.any { it in ctx } -> {
                    if (expiryDate.isBlank()) expiryDate = d.iso
                }
                ISSUE_DATE_KEYWORDS.any { it in ctx } -> {
                    if (issueDate.isBlank()) issueDate = d.iso
                }
            }
        }

        val sortedUnique = relevant.map { it.iso }.distinct().sorted()
        if (issueDate.isBlank() && sortedUnique.isNotEmpty()) {
            issueDate = sortedUnique.first()
        }
        if (expiryDate.isBlank() && sortedUnique.size >= 2) {
            val candidate = sortedUnique.last()
            if (candidate != issueDate) expiryDate = candidate
        }
        return issueDate to expiryDate
    }

    private fun formatTitleCase(text: String): String =
        text.trim()
            .split(WHITESPACE_REGEX)
            .joinToString(" ") { w ->
                w.lowercase().replaceFirstChar { it.uppercase() }
            }
}
