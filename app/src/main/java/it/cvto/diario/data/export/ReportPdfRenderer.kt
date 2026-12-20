package it.cvto.diario.data.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.data.tpp.TppArea
import it.cvto.diario.data.tpp.TppGrade
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object ReportPdfRenderer {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_W = PAGE_WIDTH - MARGIN_X * 2f
    private const val TOP_Y = 36f
    private const val BOTTOM_LIMIT = 796f

    private val colorPrimary = Color.rgb(27, 110, 58)
    private val colorEmerald = Color.rgb(4, 120, 87)
    private val colorDark = Color.rgb(25, 28, 26)
    private val colorMuted = Color.rgb(92, 105, 96)
    private val colorLightBg = Color.rgb(243, 247, 244)
    private val colorStripeBg = Color.rgb(248, 250, 249)
    private val colorBorder = Color.rgb(214, 224, 217)
    private val colorTableHeadBg = Color.rgb(225, 240, 230)

    private val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale("it", "IT"))

    fun renderPdfBytes(data: ReportExportData): ByteArray {
        val doc = PdfDocument()
        var paginator: PdfPaginator? = null
        return try {
            paginator = PdfPaginator(doc, data).also { p ->
                p.startFirstPage()

                drawHeaderBanner(p, data)

                val single = data.singleShift
                if (single != null) {
                    drawSingleShiftSummary(p, data, single)
                    drawSingleShiftInterventions(p, single)
                } else if (data.scope == ReportScope.Training) {
                    drawTrainingSummary(p, data)
                    drawTrainingShiftsTable(p, data)
                    drawTrainingEvaluationsSection(p, data)
                } else {
                    drawOperationalSummary(p, data)
                    val showTpp = data.role == VolontarioRole.TPP
                    if (showTpp) {
                        drawTppSection(p, data)
                        drawShiftsTable(p, data, sectionNumber = 3)
                    } else {
                        drawShiftsTable(p, data, sectionNumber = 2)
                    }
                }

                p.finishCurrentPage()
            }

            ByteArrayOutputStream(64 * 1024).use { out ->
                doc.writeTo(out)
                out.toByteArray()
            }
        } finally {
            runCatching { paginator?.finishCurrentPage() }
            runCatching { doc.close() }
        }
    }

    private class PdfPaginator(
        private val doc: PdfDocument,
        private val data: ReportExportData
    ) {
        private var currentPage: PdfDocument.Page? = null
        var canvas: Canvas = Canvas()
            private set
        var pageNumber: Int = 0
            private set
        var y: Float = TOP_Y

        fun startFirstPage() {
            openPage(drawContinuationHeader = false)
        }

        fun ensureSpace(neededHeight: Float, onNewPage: (() -> Unit)? = null) {
            if (y + neededHeight > BOTTOM_LIMIT) {
                finishCurrentPage()
                openPage(drawContinuationHeader = true)
                onNewPage?.invoke()
            }
        }

        fun finishCurrentPage() {
            val page = currentPage ?: return
            drawPageFooter(canvas, pageNumber, data)
            doc.finishPage(page)
            currentPage = null
        }

        private fun openPage(drawContinuationHeader: Boolean) {
            pageNumber += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = doc.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (drawContinuationHeader) {
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary }
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 4f, barPaint)

                val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorPrimary
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorMuted
                    textSize = 9f
                }
                val contLeft = if (data.scope == ReportScope.Training) {
                    "Registro TPP"
                } else {
                    "DIARIO 118 • ${data.periodLabel}"
                }
                canvas.drawText(contLeft, MARGIN_X, 24f, leftPaint)
                val volText = buildVolunteerLine(data)
                val ellipsizedVol = WrappedPngRenderer.ellipsizeText(volText, rightPaint, 230f)
                canvas.drawText(
                    ellipsizedVol,
                    PAGE_WIDTH - MARGIN_X - rightPaint.measureText(ellipsizedVol),
                    24f,
                    rightPaint
                )
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorBorder
                    strokeWidth = 0.8f
                }
                canvas.drawLine(MARGIN_X, 31f, PAGE_WIDTH - MARGIN_X, 31f, linePaint)
                y = 46f
            } else {
                y = TOP_Y
            }
        }

        private fun drawPageFooter(c: Canvas, pageNum: Int, data: ReportExportData) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorBorder
                strokeWidth = 0.8f
            }
            c.drawLine(MARGIN_X, 808f, PAGE_WIDTH - MARGIN_X, 808f, linePaint)
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = 8.5f
            }
            c.drawText(
                "Report personale offline — dati anonimi (GDPR) • Generato il ${data.generatedDate.format(dateFmt)}",
                MARGIN_X,
                823f,
                footerPaint
            )
            val pageStr = "Pagina $pageNum"
            c.drawText(pageStr, PAGE_WIDTH - MARGIN_X - footerPaint.measureText(pageStr), 823f, footerPaint)
        }
    }

    private fun drawHeaderBanner(p: PdfPaginator, data: ReportExportData) {
        val c = p.canvas
        val topBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPrimary }
        c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, topBarPaint)

        if (data.scope == ReportScope.Training) {
            val bannerRect = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + 54f)
            drawBox(c, bannerRect, 8f, colorLightBg, colorBorder, 1f)

            val textX = bannerRect.left + 14f
            val maxTextW = bannerRect.right - 14f - textX
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorDark
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = 9.5f
            }

            c.drawText("Registro TPP", textX, bannerRect.top + 24f, titlePaint)

            val startIso = data.tppStartDateIso.ifBlank { data.shiftRows.firstOrNull()?.dateIso.orEmpty() }
            val startFormatted = startIso.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { LocalDate.parse(raw).format(dateFmt) }.getOrNull()
            }
            val infoLine = buildList {
                if (data.volunteerName.isNotBlank()) add(data.volunteerName)
                add(ShiftScheduleEngine.squadLabel(data.squadNumber))
                if (!startFormatted.isNullOrBlank()) add("Inizio: $startFormatted")
            }.joinToString("  •  ")

            c.drawText(
                WrappedPngRenderer.ellipsizeText(infoLine, subPaint, maxTextW),
                textX,
                bannerRect.top + 42f,
                subPaint
            )

            p.y = bannerRect.bottom + 14f
            return
        }

        val bannerRect = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + 70f)
        drawBox(c, bannerRect, 8f, colorLightBg, colorBorder, 1f)

        val textX = bannerRect.left + 14f
        val maxTextW = bannerRect.right - 14f - textX

        val orgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 9.5f
        }

        c.drawText("DIARIO VOLONTARIO 118 • REPORT PERSONALE", textX, bannerRect.top + 20f, orgPaint)
        c.drawText(
            WrappedPngRenderer.ellipsizeText(data.periodLabel, titlePaint, maxTextW),
            textX,
            bannerRect.top + 41f,
            titlePaint
        )
        val infoLine = "${buildVolunteerLine(data)}  •  ${data.role.label}  •  ${data.generatedDate.format(dateFmt)}"
        c.drawText(
            WrappedPngRenderer.ellipsizeText(infoLine, subPaint, maxTextW),
            textX,
            bannerRect.top + 59f,
            subPaint
        )

        p.y = bannerRect.bottom + 14f
    }

    private fun drawOperationalSummary(p: PdfPaginator, data: ReportExportData) {
        p.ensureSpace(195f)
        drawSectionTitle(p, "1. Riepilogo Operativo")

        val c = p.canvas
        val kpiGap = 8f
        val kpiW = (CONTENT_W - kpiGap * 3f) / 4f
        val kpiH = 48f
        val avgFmt = String.format(Locale.ITALIAN, "%.1f", data.stats.avgInterventionsPerShift)
        val kpis = listOf(
            Triple("GUARDIE ATTIVE", "${data.stats.totalActiveShifts}", "${data.stats.baseCount} MSB • ${data.stats.avanzataCount} MSA"),
            Triple("ORE DI SERVIZIO", data.totalShiftHoursFormatted, if (data.assistenzaCount > 0) "+${data.totalAssistenzaHoursFormatted} ass." else "Turni registrati"),
            Triple("INTERVENTI 118", "${data.stats.totalInterventions}", "${data.secondaryTripsCount} secondari"),
            Triple("MEDIA / GUARDIA", avgFmt, "Assenti/N.D.: ${data.stats.unassignedOrAbsentCount}")
        )

        kpis.forEachIndexed { idx, (label, value, sub) ->
            val left = MARGIN_X + idx * (kpiW + kpiGap)
            val rect = RectF(left, p.y, left + kpiW, p.y + kpiH)
            val bg = if (idx == 0) colorEmerald else colorLightBg
            val border = if (idx == 0) colorEmerald else colorBorder
            drawBox(c, rect, 6f, bg, border, 0.8f)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.argb(220, 255, 255, 255) else colorMuted
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.WHITE else colorDark
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.argb(230, 240, 255, 245) else colorMuted
                textSize = 7.8f
            }
            val maxW = kpiW - 14f
            c.drawText(WrappedPngRenderer.ellipsizeText(label, labelPaint, maxW), left + 7f, rect.top + 12f, labelPaint)
            c.drawText(WrappedPngRenderer.ellipsizeText(value, valPaint, maxW), left + 7f, rect.top + 30f, valPaint)
            c.drawText(WrappedPngRenderer.ellipsizeText(sub, subPaint, maxW), left + 7f, rect.top + 42f, subPaint)
        }
        p.y += kpiH + 10f

        val stats = data.stats
        val boxTop = p.y
        val colGap = 10f
        val colW = (CONTENT_W - colGap) / 2f
        val leftRect = RectF(MARGIN_X, boxTop, MARGIN_X + colW, boxTop + 108f)
        val rightRect = RectF(MARGIN_X + colW + colGap, boxTop, PAGE_WIDTH - MARGIN_X, boxTop + 108f)
        drawBox(c, leftRect, 6f, Color.WHITE, colorBorder, 0.8f)
        drawBox(c, rightRect, 6f, Color.WHITE, colorBorder, 0.8f)

        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 8.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 8.2f
        }

        var ly = leftRect.top + 15f
        c.drawText("Ripartizione Servizi & Codici", leftRect.left + 9f, ly, headPaint)
        ly += 14f
        val splitLine = "Base: ${stats.baseCount}  •  Avanzata: ${stats.avanzataCount}  •  Secondari: ${stats.secondariCount}"
        c.drawText(WrappedPngRenderer.ellipsizeText(splitLine, bodyPaint, colW - 18f), leftRect.left + 9f, ly, bodyPaint)
        ly += 13f
        val assistLine = "Assistenze eventi: ${data.assistenzaCount} (${data.totalAssistenzaHoursFormatted})  •  Assenti: ${stats.unassignedOrAbsentCount}"
        c.drawText(WrappedPngRenderer.ellipsizeText(assistLine, mutedPaint, colW - 18f), leftRect.left + 9f, ly, mutedPaint)
        ly += 16f
        c.drawText("Codici Chiamata (118)", leftRect.left + 9f, ly, headPaint)
        ly += 13f
        val callLine = "Rosso: ${stats.callRosso}   Giallo: ${stats.callGiallo}   Verde: ${stats.callVerde}   Bianco: ${stats.callBianco}"
        c.drawText(WrappedPngRenderer.ellipsizeText(callLine, bodyPaint, colW - 18f), leftRect.left + 9f, ly, bodyPaint)
        ly += 15f
        c.drawText("Codici Rientro", leftRect.left + 9f, ly, headPaint)
        ly += 13f
        val retLine = "Nero: ${stats.returnNero}  Rosso: ${stats.returnRosso}  Giallo: ${stats.returnGiallo}  Verde: ${stats.returnVerde}  Bianco: ${stats.returnBianco}"
        c.drawText(WrappedPngRenderer.ellipsizeText(retLine, bodyPaint, colW - 18f), leftRect.left + 9f, ly, bodyPaint)

        var ry = rightRect.top + 15f
        c.drawText("Presidi & Prestazioni principali", rightRect.left + 9f, ry, headPaint)
        ry += 14f
        val topEq = (stats.baseEquipmentUsage + stats.advancedEquipmentUsage)
            .sortedByDescending { it.count }
            .take(3)
        val topProc = stats.procedureUsage.take(2)
        val topPath = stats.pathologyClassUsage.take(1)
        val rightLines = buildList {
            if (topEq.isEmpty() && topProc.isEmpty() && topPath.isEmpty()) {
                add("Nessun presidio o prestazione registrata")
            } else {
                topEq.forEach { add("Presidio: ${it.label} (${it.count}×)") }
                topProc.forEach { add("Prestazione: ${it.label} (${it.count}×)") }
                topPath.forEach { add("Patologia: ${it.label} (${it.count}×)") }
            }
        }
        rightLines.take(6).forEach { line ->
            c.drawText(
                WrappedPngRenderer.ellipsizeText(line, bodyPaint, colW - 18f),
                rightRect.left + 9f,
                ry,
                bodyPaint
            )
            ry += 13.5f
        }

        p.y = leftRect.bottom + 14f
    }

    private fun drawTppSection(p: PdfPaginator, data: ReportExportData) {
        p.ensureSpace(72f)
        drawSectionTitle(p, "2. Tirocinio Pratico Protetto (TPP — 100h)")

        val c = p.canvas
        val tpp = data.tppProgress
        val box = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + 42f)
        drawBox(c, box, 6f, colorLightBg, colorBorder, 0.8f)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorEmerald
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val extraNote = if (tpp.extraHours > 0) " (incl. ${tpp.extraHours}h pregresse)" else ""
        c.drawText(
            "${tpp.countedShifts} guardie conteggiate$extraNote",
            box.left + 10f,
            box.top + 15f,
            labelPaint
        )
        val rightStr = if (tpp.overTargetMinutes > 0L) {
            "${tpp.totalHoursFormatted} / ${tpp.targetHours}h (+${ReportExportBuilder.formatDurationMinutes(tpp.overTargetMinutes)})"
        } else {
            "${tpp.totalHoursFormatted} / ${tpp.targetHours}h (${(tpp.progressFraction * 100).toInt()}%)"
        }
        c.drawText(rightStr, box.right - 10f - valPaint.measureText(rightStr), box.top + 15f, valPaint)

        val track = RectF(box.left + 10f, box.top + 24f, box.right - 10f, box.top + 32f)
        drawBox(c, track, 4f, colorBorder, Color.TRANSPARENT, 0f)
        val fillW = (track.width() * tpp.progressFraction).coerceAtLeast(if (tpp.totalMinutes > 0L) 6f else 0f)
        if (fillW > 0f) {
            drawBox(c, RectF(track.left, track.top, track.left + fillW, track.bottom), 4f, colorEmerald, Color.TRANSPARENT, 0f)
        }
        p.y = box.bottom + 14f
    }

    private fun drawShiftsTable(p: PdfPaginator, data: ReportExportData, sectionNumber: Int) {
        p.ensureSpace(56f)
        drawSectionTitle(p, "$sectionNumber. Elenco Turni e Ore (${data.shiftRows.size})")

        if (data.shiftRows.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = 9f
            }
            p.canvas.drawText("Nessun turno registrato nel periodo selezionato.", MARGIN_X, p.y + 12f, emptyPaint)
            p.y += 22f
            return
        }

        val colWidths = floatArrayOf(70f, 118f, 66f, 40f, 92f, 57f, 80f) // sum 523
        val headers = listOf("Data", "Tipologia", "Orario", "Ore", "Postazione", "Stato", "Servizi")
        val drawHeader: () -> Unit = {
            drawTableHeaderRow(p, headers, colWidths, rowH = 20f)
        }
        p.ensureSpace(40f)
        drawHeader()

        data.shiftRows.forEachIndexed { idx, row ->
            p.ensureSpace(19f, onNewPage = drawHeader)
            val c = p.canvas
            val rowRect = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + 18f)
            if (idx % 2 == 1) {
                drawBox(c, rowRect, 0f, colorStripeBg, Color.TRANSPARENT, 0f)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (row.isSkipped) colorMuted else colorDark
                textSize = 8f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (row.isSkipped) colorMuted else colorDark
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cells = listOf(
                row.dateFormatted,
                row.kindLabel,
                "${row.startTime}–${row.endTime}",
                row.durationFormatted,
                row.stationsLabel,
                row.statusLabel,
                row.summaryLabel
            )
            var x = MARGIN_X
            cells.forEachIndexed { cIdx, text ->
                val cw = colWidths[cIdx]
                val pt = if (cIdx == 0 || cIdx == 3) boldPaint else textPaint
                c.drawText(
                    WrappedPngRenderer.ellipsizeText(text, pt, cw - 6f),
                    x + 3f,
                    rowRect.top + 12.5f,
                    pt
                )
                x += cw
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorBorder
                strokeWidth = 0.5f
            }
            c.drawLine(MARGIN_X, rowRect.bottom, PAGE_WIDTH - MARGIN_X, rowRect.bottom, linePaint)
            p.y = rowRect.bottom
        }

        p.ensureSpace(24f)
        val c = p.canvas
        val totalRect = RectF(MARGIN_X, p.y + 2f, PAGE_WIDTH - MARGIN_X, p.y + 22f)
        drawBox(c, totalRect, 4f, colorTableHeadBg, colorBorder, 0.8f)
        val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalLeft = "Totale: ${data.stats.totalActiveShifts} guardie • ${data.totalShiftHoursFormatted} in guardia" +
            if (data.assistenzaCount > 0) " + ${data.assistenzaCount} assistenze (${data.totalAssistenzaHoursFormatted})" else ""
        val totalRight = "${data.stats.totalInterventions} int. 118 • ${data.secondaryTripsCount} sec."
        val rw = totalPaint.measureText(totalRight)
        c.drawText(
            WrappedPngRenderer.ellipsizeText(totalLeft, totalPaint, totalRect.width() - rw - 24f),
            totalRect.left + 8f,
            totalRect.top + 13.5f,
            totalPaint
        )
        c.drawText(totalRight, totalRect.right - 8f - rw, totalRect.top + 13.5f, totalPaint)
        p.y = totalRect.bottom + 10f
    }

    private fun drawTrainingSummary(p: PdfPaginator, data: ReportExportData) {
        p.ensureSpace(90f)
        drawSectionTitle(p, "1. Riepilogo")

        val c = p.canvas
        val tpp = data.tppProgress
        val kpiGap = 10f
        val kpiW = (CONTENT_W - kpiGap) / 2f
        val kpiH = 48f
        val cards = listOf(
            Triple(
                "ORE",
                "${tpp.totalHoursFormatted} / ${tpp.targetHours}h",
                if (tpp.extraHours > 0) "incl. ${tpp.extraHours}h pregresse" else ""
            ),
            Triple(
                "GUARDIE",
                "${tpp.countedShifts}",
                ""
            )
        )

        cards.forEachIndexed { idx, (label, value, sub) ->
            val left = MARGIN_X + idx * (kpiW + kpiGap)
            val rect = RectF(left, p.y, left + kpiW, p.y + kpiH)
            val bg = if (idx == 0) colorEmerald else colorLightBg
            val border = if (idx == 0) colorEmerald else colorBorder
            drawBox(c, rect, 6f, bg, border, 0.8f)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.argb(220, 255, 255, 255) else colorMuted
                textSize = 7.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.WHITE else colorDark
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 240, 255, 245)
                textSize = 8f
            }
            val maxW = kpiW - 18f
            val hasSub = sub.isNotBlank()
            val labelY = if (hasSub) rect.top + 13f else rect.top + 15f
            val valY = if (hasSub) rect.top + 31f else rect.top + 36f
            c.drawText(WrappedPngRenderer.ellipsizeText(label, labelPaint, maxW), left + 9f, labelY, labelPaint)
            c.drawText(WrappedPngRenderer.ellipsizeText(value, valPaint, maxW), left + 9f, valY, valPaint)
            if (hasSub) {
                c.drawText(WrappedPngRenderer.ellipsizeText(sub, subPaint, maxW), left + 9f, rect.top + 42f, subPaint)
            }
        }
        p.y += kpiH + 14f
    }

    private fun drawTrainingShiftsTable(p: PdfPaginator, data: ReportExportData) {
        p.ensureSpace(64f)
        drawSectionTitle(p, "2. Tabella Guardie e Servizi Conteggiati (${data.shiftRows.size})")

        if (data.shiftRows.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = 9f
            }
            p.canvas.drawText("Nessuna guardia conteggiata per il tirocinio TPP.", MARGIN_X, p.y + 12f, emptyPaint)
            p.y += 22f
            return
        }

        val colWidths = floatArrayOf(102f, 66f, 42f, 113f, 100f, 100f) // sum 523
        val headers = listOf("Data & Turno", "Orario", "Ore", "Postazione", "Andata", "Rientro")
        val drawHeader: () -> Unit = {
            drawTableHeaderRow(p, headers, colWidths, rowH = 20f)
        }
        p.ensureSpace(46f)
        drawHeader()

        val col0X = MARGIN_X
        val col1X = col0X + colWidths[0]
        val col2X = col1X + colWidths[1]
        val col3X = col2X + colWidths[2]
        val col4X = col3X + colWidths[3]
        val col5X = col4X + colWidths[4]

        val boldDatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val kindPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 7.2f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 8f
        }
        val hoursPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 7.8f
        }
        val subDivPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 214, 224, 217)
            strokeWidth = 0.4f
        }
        val shiftDivPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            strokeWidth = 0.8f
        }

        data.shiftRows.forEachIndexed { shiftIdx, row ->
            val serviceCount = row.services.size.coerceAtLeast(1)
            val firstRowH = 26f
            val subRowH = 20f
            val totalBlockH = firstRowH + (serviceCount - 1) * subRowH

            if (serviceCount <= 8) {
                p.ensureSpace(totalBlockH, onNewPage = drawHeader)
            }

            for (subIdx in 0 until serviceCount) {
                val rowH = if (subIdx == 0) firstRowH else subRowH
                var continuedOnNewPage = false
                if (serviceCount > 8) {
                    p.ensureSpace(rowH) {
                        drawHeader()
                        continuedOnNewPage = true
                    }
                }

                val c = p.canvas
                val rowRect = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + rowH)
                if (shiftIdx % 2 == 1) {
                    drawBox(c, rowRect, 0f, colorStripeBg, Color.TRANSPARENT, 0f)
                }

                if (subIdx == 0) {
                    c.drawText(
                        WrappedPngRenderer.ellipsizeText(row.dateFormatted, boldDatePaint, colWidths[0] - 6f),
                        col0X + 3f,
                        rowRect.top + 11.5f,
                        boldDatePaint
                    )
                    val kindWithEval = if (row.tppEvaluationSummary.isNotBlank()) {
                        "${row.kindLabel} • Valut. ${row.tppEvaluationSummary}"
                    } else {
                        row.kindLabel
                    }
                    c.drawText(
                        WrappedPngRenderer.ellipsizeText(kindWithEval, kindPaint, colWidths[0] - 6f),
                        col0X + 3f,
                        rowRect.top + 21.5f,
                        kindPaint
                    )
                    c.drawText(
                        WrappedPngRenderer.ellipsizeText("${row.startTime}–${row.endTime}", bodyPaint, colWidths[1] - 6f),
                        col1X + 3f,
                        rowRect.top + 15.5f,
                        bodyPaint
                    )
                    c.drawText(
                        WrappedPngRenderer.ellipsizeText(row.durationFormatted, hoursPaint, colWidths[2] - 6f),
                        col2X + 3f,
                        rowRect.top + 15.5f,
                        hoursPaint
                    )
                } else if (continuedOnNewPage) {
                    c.drawText(
                        WrappedPngRenderer.ellipsizeText("${row.dateFormatted} (cont.)", kindPaint, colWidths[0] - 6f),
                        col0X + 3f,
                        rowRect.top + 13f,
                        kindPaint
                    )
                }

                val textBaselineY = if (subIdx == 0) rowRect.top + 15.5f else rowRect.top + 13f
                val badgeTop = rowRect.top + (rowH - 14f) / 2f

                if (row.services.isEmpty()) {
                    c.drawText(
                        WrappedPngRenderer.ellipsizeText(row.stationsLabel, bodyPaint, colWidths[3] - 6f),
                        col3X + 3f,
                        textBaselineY,
                        bodyPaint
                    )
                    c.drawText("Nessun servizio", col4X + 3f, textBaselineY, mutedPaint)
                    c.drawText("—", col5X + 3f, textBaselineY, mutedPaint)
                } else {
                    val svc = row.services[subIdx]
                    val stationText = if (row.services.size > 1) "${svc.index}. ${svc.stationLabel}" else svc.stationLabel
                    c.drawText(
                        WrappedPngRenderer.ellipsizeText(stationText, bodyPaint, colWidths[3] - 6f),
                        col3X + 3f,
                        textBaselineY,
                        bodyPaint
                    )
                    drawBadge(
                        c = c,
                        left = col4X + 3f,
                        top = badgeTop,
                        text = svc.callCode,
                        bgColor = svc.callBgColor,
                        textColor = svc.callTextColor,
                        borderColor = if (svc.callNeedsBorder) colorBorder else Color.TRANSPARENT
                    )
                    if (svc.hasReturn) {
                        drawBadge(
                            c = c,
                            left = col5X + 3f,
                            top = badgeTop,
                            text = svc.returnCode,
                            bgColor = svc.returnBgColor,
                            textColor = svc.returnTextColor,
                            borderColor = if (svc.returnNeedsBorder) colorBorder else Color.TRANSPARENT
                        )
                    } else {
                        c.drawText("—", col5X + 6f, textBaselineY, mutedPaint)
                    }
                }

                if (subIdx < serviceCount - 1) {
                    c.drawLine(col3X, rowRect.bottom, PAGE_WIDTH - MARGIN_X, rowRect.bottom, subDivPaint)
                } else {
                    c.drawLine(MARGIN_X, rowRect.bottom, PAGE_WIDTH - MARGIN_X, rowRect.bottom, shiftDivPaint)
                }
                p.y = rowRect.bottom
            }
        }

        p.ensureSpace(44f)
        val c = p.canvas
        val tpp = data.tppProgress
        val totalRect = RectF(MARGIN_X, p.y + 3f, PAGE_WIDTH - MARGIN_X, p.y + 23f)
        drawBox(c, totalRect, 4f, colorTableHeadBg, colorBorder, 0.8f)
        val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val extraSummary = if (tpp.extraHours > 0) {
            " + ${tpp.extraHours}h pregresse = ${tpp.totalHoursFormatted} / ${tpp.targetHours}h"
        } else {
            " / ${tpp.targetHours}h"
        }
        val totalLeft = "Totale: ${tpp.countedShifts} guardie • ${data.totalShiftHoursFormatted}$extraSummary"
        val totalRight = if (data.secondaryTripsCount > 0) {
            "${data.stats.totalInterventions} int. 118 • ${data.secondaryTripsCount} sec."
        } else {
            "${data.stats.totalInterventions} int. 118"
        }
        val rw = totalPaint.measureText(totalRight)
        c.drawText(
            WrappedPngRenderer.ellipsizeText(totalLeft, totalPaint, totalRect.width() - rw - 24f),
            totalRect.left + 8f,
            totalRect.top + 13.5f,
            totalPaint
        )
        c.drawText(totalRight, totalRect.right - 8f - rw, totalRect.top + 13.5f, totalPaint)
        p.y = totalRect.bottom + 11f

        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 7.5f
        }
        c.drawText(
            "Legenda codici: B = Bianco • V = Verde • G = Giallo • R = Rosso • N = Nero (esito)",
            MARGIN_X,
            p.y,
            legendPaint
        )
        p.y += 10f
    }

    private fun drawTrainingEvaluationsSection(p: PdfPaginator, data: ReportExportData) {
        val overview = data.tppEvaluationOverview ?: return
        val evaluatedRows = data.shiftRows.filter { (it.tppEvaluation?.filledCount ?: 0) > 0 }
        if (evaluatedRows.isEmpty()) return

        if (p.y > TOP_Y) p.y += 6f
        p.ensureSpace(120f)
        drawSectionTitle(p, "Riepilogo Valutazioni TPP")

        val c0 = p.canvas
        val summaryRect = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + 22f)
        drawBox(c0, summaryRect, 5f, colorLightBg, colorBorder, 0.8f)
        val sumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val avgText = overview.overallAverage?.let {
            String.format(Locale.ITALIAN, "%.1f", it)
        } ?: "—"
        val distText = buildList {
            if (overview.countO > 0) add("${overview.countO} O")
            if (overview.countB > 0) add("${overview.countB} B")
            if (overview.countA > 0) add("${overview.countA} A")
            if (overview.countI > 0) add("${overview.countI} I")
        }.joinToString(" · ")
        val leftSummary = "${overview.evaluatedShifts} / ${overview.totalShifts} guardie valutate  •  Media: $avgText"
        c0.drawText(leftSummary, summaryRect.left + 8f, summaryRect.top + 14f, sumPaint)
        if (distText.isNotBlank()) {
            val dw = sumPaint.measureText(distText)
            c0.drawText(distText, summaryRect.right - 8f - dw, summaryRect.top + 14f, sumPaint)
        }
        p.y = summaryRect.bottom + 8f

        val gap = 7f
        val boxW = (CONTENT_W - gap * 3f) / 4f
        val boxH = 38f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        TppArea.entries.forEachIndexed { idx, area ->
            val left = MARGIN_X + idx * (boxW + gap)
            val rect = RectF(left, p.y, left + boxW, p.y + boxH)
            drawBox(c0, rect, 5f, Color.WHITE, colorBorder, 0.8f)
            val areaAvg = overview.areaAverages[area]
            val valStr = if (areaAvg != null) {
                "${TppGrade.fromScore(areaAvg).code} (${String.format(Locale.ITALIAN, "%.1f", areaAvg)})"
            } else {
                "—"
            }
            c0.drawText(
                WrappedPngRenderer.ellipsizeText(area.shortLabel, labelPaint, boxW - 10f),
                left + 6f,
                rect.top + 13f,
                labelPaint
            )
            c0.drawText(
                WrappedPngRenderer.ellipsizeText(valStr, valPaint, boxW - 10f),
                left + 6f,
                rect.top + 29f,
                valPaint
            )
        }
        p.y += boxH + 10f

        val colW = floatArrayOf(82f, 95f, 95f, 95f, 95f, 61f)
        val headers = arrayOf("Data", "Valut. sogg.", "Manovre", "Gestione", "Coord.", "Media")
        val drawEvalHeader: () -> Unit = {
            val c = p.canvas
            val hr = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + 18f)
            drawBox(c, hr, 3f, colorTableHeadBg, colorBorder, 0.6f)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorDark
                textSize = 7.6f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            var x = MARGIN_X
            headers.forEachIndexed { i, h ->
                c.drawText(h, x + 3f, hr.top + 12f, hp)
                x += colW[i]
            }
            p.y = hr.bottom
        }

        p.ensureSpace(40f)
        drawEvalHeader()

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 7.8f
        }
        val boldRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            strokeWidth = 0.5f
        }

        evaluatedRows.forEachIndexed { idx, row ->
            val eval = row.tppEvaluation ?: return@forEachIndexed
            val rowH = 18f
            p.ensureSpace(rowH, onNewPage = drawEvalHeader)
            val c = p.canvas
            val rr = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + rowH)
            if (idx % 2 == 1) {
                drawBox(c, rr, 0f, colorStripeBg, Color.TRANSPARENT, 0f)
            }
            var x = MARGIN_X
            c.drawText(
                WrappedPngRenderer.ellipsizeText(row.dateFormatted, boldRowPaint, colW[0] - 4f),
                x + 3f,
                rr.top + 12f,
                boldRowPaint
            )
            x += colW[0]
            TppArea.entries.forEachIndexed { aIdx, area ->
                c.drawText(
                    WrappedPngRenderer.ellipsizeText(eval.areaTupleLabel(area), rowPaint, colW[aIdx + 1] - 4f),
                    x + 3f,
                    rr.top + 12f,
                    rowPaint
                )
                x += colW[aIdx + 1]
            }
            c.drawText(
                WrappedPngRenderer.ellipsizeText(row.tppEvaluationSummary, boldRowPaint, colW[5] - 4f),
                x + 3f,
                rr.top + 12f,
                boldRowPaint
            )
            c.drawLine(MARGIN_X, rr.bottom, PAGE_WIDTH - MARGIN_X, rr.bottom, divPaint)
            p.y = rr.bottom
        }

        p.ensureSpace(18f)
        p.y += 7f
        val legPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMuted
            textSize = 7.4f
        }
        p.canvas.drawText(
            "Legenda voti: I = Insufficiente • A = Accettabile • B = Buono • O = Ottimo (ordine: Comp. / Auton. / Punt. / Relaz.)",
            MARGIN_X,
            p.y,
            legPaint
        )
        p.y += 8f
    }

    private fun drawSingleShiftSummary(
        p: PdfPaginator,
        data: ReportExportData,
        single: SingleShiftReportDetails
    ) {
        p.ensureSpace(120f)
        drawSectionTitle(p, "1. Riepilogo Guardia")

        val c = p.canvas
        val kpiGap = 8f
        val kpiW = (CONTENT_W - kpiGap * 3f) / 4f
        val kpiH = 48f
        val stats = data.stats
        val firstStation = (data.scope as? ReportScope.SingleShift)?.shift?.orderedStations?.firstOrNull()
        val stationVal = when {
            firstStation != null && firstStation.stationCode.isNotBlank() ->
                if (firstStation.stationCode.equals(firstStation.vehicleType, ignoreCase = true)) {
                    firstStation.stationCode
                } else {
                    "${firstStation.stationCode} ${firstStation.vehicleType}".trim()
                }
            single.isAssistenza -> "Evento"
            else -> "—"
        }
        val kpis = listOf(
            Triple("DURATA", single.durationFormatted, "${single.startTime} – ${single.endTime}"),
            Triple("POSTAZIONE", stationVal, single.checklistSummary),
            Triple(
                "INTERVENTI 118",
                "${stats.totalInterventions}",
                "R ${stats.callRosso} • G ${stats.callGiallo} • V ${stats.callVerde} • B ${stats.callBianco}"
            ),
            Triple(
                "STATO",
                single.statusLabel,
                if (single.secondaryTripsCount > 0) "${single.secondaryTripsCount} secondari" else single.kindLabel
            )
        )

        kpis.forEachIndexed { idx, (label, value, sub) ->
            val left = MARGIN_X + idx * (kpiW + kpiGap)
            val rect = RectF(left, p.y, left + kpiW, p.y + kpiH)
            val bg = if (idx == 0) colorEmerald else colorLightBg
            val border = if (idx == 0) colorEmerald else colorBorder
            drawBox(c, rect, 6f, bg, border, 0.8f)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.argb(220, 255, 255, 255) else colorMuted
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.WHITE else colorDark
                textSize = 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (idx == 0) Color.argb(230, 240, 255, 245) else colorMuted
                textSize = 7.8f
            }
            val maxW = kpiW - 14f
            c.drawText(WrappedPngRenderer.ellipsizeText(label, labelPaint, maxW), left + 7f, rect.top + 12f, labelPaint)
            c.drawText(WrappedPngRenderer.ellipsizeText(value, valPaint, maxW), left + 7f, rect.top + 30f, valPaint)
            c.drawText(WrappedPngRenderer.ellipsizeText(sub, subPaint, maxW), left + 7f, rect.top + 42f, subPaint)
        }
        p.y += kpiH + 10f

        val returnParts = buildList {
            if (stats.returnNero > 0) add("Nero ${stats.returnNero}")
            if (stats.returnRosso > 0) add("Rosso ${stats.returnRosso}")
            if (stats.returnGiallo > 0) add("Giallo ${stats.returnGiallo}")
            if (stats.returnVerde > 0) add("Verde ${stats.returnVerde}")
            if (stats.returnBianco > 0) add("Bianco ${stats.returnBianco}")
        }
        val metaLines = buildList {
            if (single.isAssistenza && single.eventName.isNotBlank()) {
                add("Evento: ${single.eventName}")
            }
            add(
                if (single.stations.isNotEmpty()) {
                    "Postazioni: ${single.stations.joinToString(" / ")}"
                } else {
                    "Postazioni: Nessuna postazione segnata"
                }
            )
            if (returnParts.isNotEmpty()) {
                add("Codici rientro: ${returnParts.joinToString(" • ")}")
            }
            if (single.notes.isNotBlank()) {
                add("Note turno: ${single.notes}")
            }
        }
        val boxH = 12f + metaLines.size * 13f
        val infoBox = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + boxH)
        drawBox(c, infoBox, 6f, colorLightBg, colorBorder, 0.8f)
        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorDark
            textSize = 8.5f
        }
        metaLines.forEachIndexed { idx, line ->
            c.drawText(
                WrappedPngRenderer.ellipsizeText(line, infoPaint, CONTENT_W - 16f),
                infoBox.left + 8f,
                infoBox.top + 14f + idx * 13f,
                infoPaint
            )
        }
        p.y = infoBox.bottom + 14f
    }

    private fun drawSingleShiftInterventions(p: PdfPaginator, single: SingleShiftReportDetails) {
        p.ensureSpace(46f)
        drawSectionTitle(p, "2. Dettaglio Interventi 118")

        if (single.interventions.isEmpty() && single.secondaryTripsCount == 0) {
            p.ensureSpace(24f)
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorMuted
                textSize = 9f
            }
            p.canvas.drawText("Nessun intervento 118 o trasporto secondario registrato in questa guardia.", MARGIN_X, p.y + 12f, emptyPaint)
            p.y += 22f
            return
        }

        single.interventions.forEach { iv ->
            val detailLines = buildList {
                if (iv.presumedClass.isNotBlank()) add("Patologia presunta: ${iv.presumedClass}")
                if (iv.foundPathology.isNotBlank()) add("Riscontrata: ${iv.foundPathology}")
                if (iv.dynamics.isNotBlank()) add("Dinamica: ${iv.dynamics}")
                if (iv.procedures.isNotBlank()) add("Prestazioni: ${iv.procedures}")
                if (iv.equipment.isNotBlank()) add("Presidi: ${iv.equipment}")
                if (iv.notes.isNotBlank()) add("Note: ${iv.notes}")
            }
            val cardH = 30f + detailLines.size.coerceAtLeast(1) * 12f
            p.ensureSpace(cardH + 8f)

            val canvas = p.canvas
            val cardRect = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + cardH)
            drawBox(canvas, cardRect, 6f, Color.WHITE, colorBorder, 0.8f)

            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorDark
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Intervento #${iv.index}", cardRect.left + 8f, cardRect.top + 15f, numPaint)

            var badgeX = cardRect.left + 82f
            badgeX = drawBadge(canvas, badgeX, cardRect.top + 5f, iv.callCode, iv.callBgColor, iv.callTextColor)
            if (iv.hasReturn) {
                val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorMuted
                    textSize = 9f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("→", badgeX + 4f, cardRect.top + 15f, arrowPaint)
                drawBadge(canvas, badgeX + 16f, cardRect.top + 5f, iv.returnCode, iv.returnBgColor, iv.returnTextColor)
            }

            val detPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorDark
                textSize = 8.2f
            }
            val linesToDraw = detailLines.ifEmpty { listOf("Nessun dettaglio aggiuntivo registrato") }
            linesToDraw.forEachIndexed { idx, line ->
                canvas.drawText(
                    WrappedPngRenderer.ellipsizeText(line, detPaint, CONTENT_W - 16f),
                    cardRect.left + 8f,
                    cardRect.top + 30f + idx * 12f,
                    detPaint
                )
            }
            p.y = cardRect.bottom + 8f
        }

        if (single.secondaryTripsCount > 0) {
            p.ensureSpace(26f)
            val box = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + 22f)
            drawBox(p.canvas, box, 5f, colorTableHeadBg, colorBorder, 0.8f)
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorPrimary
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            p.canvas.drawText(
                "Trasporti secondari interospedalieri registrati: ${single.secondaryTripsCount}",
                box.left + 8f,
                box.top + 14f,
                secPaint
            )
            p.y = box.bottom + 8f
        }
    }

    private fun drawSectionTitle(p: PdfPaginator, title: String) {
        val c = p.canvas
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(title, MARGIN_X, p.y + 11f, titlePaint)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            strokeWidth = 1.2f
        }
        c.drawLine(MARGIN_X, p.y + 15f, PAGE_WIDTH - MARGIN_X, p.y + 15f, linePaint)
        p.y += 22f
    }

    private fun drawTableHeaderRow(
        p: PdfPaginator,
        headers: List<String>,
        colWidths: FloatArray,
        rowH: Float
    ) {
        val c = p.canvas
        val rect = RectF(MARGIN_X, p.y, PAGE_WIDTH - MARGIN_X, p.y + rowH)
        drawBox(c, rect, 4f, colorTableHeadBg, colorBorder, 0.8f)
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        var x = MARGIN_X
        headers.forEachIndexed { idx, h ->
            val cw = colWidths[idx]
            c.drawText(
                WrappedPngRenderer.ellipsizeText(h, headPaint, cw - 6f),
                x + 3f,
                rect.top + 13.5f,
                headPaint
            )
            x += cw
        }
        p.y = rect.bottom
    }

    private fun drawBadge(
        c: Canvas,
        left: Float,
        top: Float,
        text: String,
        bgColor: Int,
        textColor: Int,
        borderColor: Int = Color.TRANSPARENT
    ): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val w = (p.measureText(text) + 12f).coerceAtLeast(28f)
        val rect = RectF(left, top, left + w, top + 14f)
        drawBox(c, rect, 3.5f, bgColor, borderColor, if (borderColor != Color.TRANSPARENT) 0.6f else 0f)
        val tw = p.measureText(text)
        c.drawText(text, rect.centerX() - tw / 2f, rect.top + 10f, p)
        return rect.right
    }

    private fun drawBox(
        c: Canvas,
        rect: RectF,
        radius: Float,
        fillColor: Int,
        strokeColor: Int,
        strokeWidth: Float
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor
        }
        if (radius > 0f) {
            c.drawRoundRect(rect, radius, radius, fillPaint)
        } else {
            c.drawRect(rect, fillPaint)
        }
        if (strokeWidth > 0f && strokeColor != Color.TRANSPARENT) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = strokeColor
                this.strokeWidth = strokeWidth
            }
            if (radius > 0f) {
                c.drawRoundRect(rect, radius, radius, strokePaint)
            } else {
                c.drawRect(rect, strokePaint)
            }
        }
    }

    private fun buildVolunteerLine(data: ReportExportData): String = buildString {
        if (data.volunteerName.isNotBlank()) {
            append(data.volunteerName)
            append(" • ")
        }
        append(ShiftScheduleEngine.squadLabel(data.squadNumber))
    }
}
