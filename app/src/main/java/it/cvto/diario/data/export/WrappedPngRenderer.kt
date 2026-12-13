package it.cvto.diario.data.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import java.io.ByteArrayOutputStream
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class WrappedPalette(
    val bgTop: Int,
    val bgBottom: Int,
    val glowPrimary: Int,
    val glowSecondary: Int,
    val cardBg: Int,
    val cardStroke: Int,
    val subCardBg: Int,
    val heroStart: Int,
    val heroEnd: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accentGreen: Int,
    val pillBg: Int,
    val pillText: Int,
    val divider: Int,
    val trackBg: Int
)

private data class BarSegment(
    val label: String,
    val count: Int,
    val color: Int
)

object WrappedPngRenderer {

    const val BASE_WIDTH = 1080
    private const val MARGIN_X = 64f
    private const val CONTENT_W = BASE_WIDTH - MARGIN_X * 2f
    private const val CARD_GAP = 22f
    private const val BOTTOM_PADDING = 52f
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ITALY)

    private val darkPalette = WrappedPalette(
        bgTop = Color.rgb(10, 22, 16),
        bgBottom = Color.rgb(16, 20, 18),
        glowPrimary = Color.argb(72, 4, 120, 87),
        glowSecondary = Color.argb(46, 27, 110, 58),
        cardBg = Color.rgb(25, 34, 29),
        cardStroke = Color.argb(48, 122, 216, 150),
        subCardBg = Color.rgb(33, 44, 38),
        heroStart = Color.rgb(4, 120, 87),
        heroEnd = Color.rgb(22, 92, 54),
        textPrimary = Color.rgb(241, 245, 242),
        textSecondary = Color.rgb(163, 178, 168),
        accentGreen = Color.rgb(122, 216, 150),
        pillBg = Color.rgb(30, 54, 41),
        pillText = Color.rgb(174, 236, 194),
        divider = Color.argb(48, 255, 255, 255),
        trackBg = Color.rgb(42, 54, 47)
    )

    private val lightPalette = WrappedPalette(
        bgTop = Color.rgb(241, 248, 244),
        bgBottom = Color.rgb(248, 250, 249),
        glowPrimary = Color.argb(42, 4, 120, 87),
        glowSecondary = Color.argb(30, 91, 155, 213),
        cardBg = Color.WHITE,
        cardStroke = Color.argb(40, 27, 110, 58),
        subCardBg = Color.rgb(240, 246, 242),
        heroStart = Color.rgb(4, 120, 87),
        heroEnd = Color.rgb(27, 110, 58),
        textPrimary = Color.rgb(22, 29, 25),
        textSecondary = Color.rgb(86, 102, 92),
        accentGreen = Color.rgb(27, 110, 58),
        pillBg = Color.rgb(215, 243, 223),
        pillText = Color.rgb(7, 41, 20),
        divider = Color.argb(34, 25, 28, 26),
        trackBg = Color.rgb(224, 233, 227)
    )

    private val colorBaseBlue = Color.rgb(91, 155, 213)
    private val colorAvanzataRed = Color.rgb(220, 90, 86)
    private val colorSecondariGreen = Color.rgb(82, 168, 105)
    private val colorAssistenzaViolet = Color.rgb(142, 107, 200)

    private val sevRed = Color.rgb(198, 40, 40)
    private val sevYellow = Color.rgb(249, 168, 37)
    private val sevGreen = Color.rgb(46, 125, 50)
    private val sevWhite = Color.rgb(224, 230, 234)

    fun renderPngBytes(data: ReportExportData, isDarkTheme: Boolean): ByteArray {
        val bitmap = renderBitmap(data = data, isDarkTheme = isDarkTheme, scale = 1f)
        return try {
            ByteArrayOutputStream(256 * 1024).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun renderBitmap(
        data: ReportExportData,
        isDarkTheme: Boolean,
        scale: Float = 1f
    ): Bitmap {
        val safeScale = scale.coerceIn(0.25f, 1f)
        val totalHeight = computeTotalHeight(data)
        val width = (BASE_WIDTH * safeScale).toInt().coerceAtLeast(1)
        val height = (totalHeight * safeScale).toInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            if (safeScale != 1f) {
                canvas.scale(safeScale, safeScale)
            }

            val palette = if (isDarkTheme) darkPalette else lightPalette
            drawBackground(canvas, totalHeight, palette)
            drawHeader(canvas, data, palette)
            drawHeroTitle(canvas, data, palette)

            var cursorY = 278f
            cursorY = drawPrimaryKpiRow(canvas, data, cursorY, palette) + CARD_GAP

            val single = data.singleShift
            if (single != null) {
                val stripH = singleShiftExtrasHeight(single)
                if (stripH > 0f) {
                    drawSingleShiftExtrasCard(canvas, single, cursorY, stripH, palette)
                    cursorY += stripH + CARD_GAP
                }
                val ivH = interventionsCardHeight(data)
                drawUnifiedInterventionsCard(canvas, data, cursorY, ivH, palette)
            } else {
                val breakdownH = serviceBreakdownCardHeight(data)
                drawServiceBreakdownCard(canvas, data, cursorY, breakdownH, palette)
                cursorY += breakdownH + CARD_GAP

                val ivH = interventionsCardHeight(data)
                drawUnifiedInterventionsCard(canvas, data, cursorY, ivH, palette)
                cursorY += ivH + CARD_GAP

                if (shouldShowTrainingCard(data)) {
                    val trH = trainingCardHeight(data)
                    drawTrainingCard(canvas, data, cursorY, trH, palette)
                }
            }

            return bitmap
        } catch (t: Throwable) {
            bitmap.recycle()
            throw t
        }
    }

    private fun computeTotalHeight(data: ReportExportData): Int {
        var h = 278f
        h += 152f + CARD_GAP // primary 2-card KPI row
        val single = data.singleShift
        if (single != null) {
            val stripH = singleShiftExtrasHeight(single)
            if (stripH > 0f) {
                h += stripH + CARD_GAP
            }
            h += interventionsCardHeight(data)
        } else {
            h += serviceBreakdownCardHeight(data) + CARD_GAP
            h += interventionsCardHeight(data)
            if (shouldShowTrainingCard(data)) {
                h += CARD_GAP + trainingCardHeight(data)
            }
        }
        return (h + BOTTOM_PADDING).toInt()
    }

    private fun shouldShowTrainingCard(data: ReportExportData): Boolean =
        data.scope is ReportScope.Training ||
            data.role == VolontarioRole.TPP ||
            data.tppProgress.extraHours > 0 ||
            data.certs.isNotEmpty()

    private fun singleShiftExtrasHeight(single: SingleShiftReportDetails): Float {
        val hasMultiStations = single.stations.size > 1
        val hasNotes = single.notes.isNotBlank()
        return when {
            hasMultiStations && hasNotes -> 122f
            hasMultiStations || hasNotes -> 84f
            else -> 0f
        }
    }

    private fun serviceBreakdownCardHeight(data: ReportExportData): Float {
        val stats = data.stats
        val hasSegments = stats.baseCount > 0 ||
            stats.avanzataCount > 0 ||
            stats.secondariCount > 0 ||
            data.assistenzaCount > 0
        return if (hasSegments) 224f else 156f
    }

    private fun interventionsCardHeight(data: ReportExportData): Float {
        val stats = data.stats
        val hasInterventions = stats.totalInterventions > 0
        val hasReturn = (stats.returnNero + stats.returnRosso + stats.returnGiallo +
            stats.returnVerde + stats.returnBianco) > 0
        val hasSecondary = data.singleShift != null && data.singleShift.secondaryTripsCount > 0

        var h = 76f // header + top/bottom padding
        h += if (hasInterventions) {
            // "Chiamata" label + severity chips (54) + proportional bar (16) + spacing
            122f + if (hasReturn) 40f else 0f
        } else {
            42f
        }
        if (hasSecondary) {
            h += 50f
        }
        return h
    }

    private fun trainingCardHeight(data: ReportExportData): Float {
        val showTpp = data.role == VolontarioRole.TPP || data.tppProgress.extraHours > 0
        var h = 76f
        if (showTpp) h += 68f
        val maxCertRows = if (showTpp) 3 else 4
        h += if (data.certs.isEmpty()) {
            92f
        } else {
            val visible = data.certs.size.coerceAtMost(maxCertRows)
            visible * 56f + (visible - 1).coerceAtLeast(0) * 10f +
                if (data.certs.size > maxCertRows) 34f else 12f
        }
        return h + 16f
    }

    private fun drawBackground(canvas: Canvas, totalHeight: Int, palette: WrappedPalette) {
        val h = totalHeight.toFloat()
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                h,
                palette.bgTop,
                palette.bgBottom,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, BASE_WIDTH.toFloat(), h, bgPaint)

        val topGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                940f,
                190f,
                540f,
                palette.glowPrimary,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(940f, 190f, 540f, topGlowPaint)

        val bottomGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                140f,
                (h - 220f).coerceAtLeast(320f),
                500f,
                palette.glowSecondary,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(140f, (h - 220f).coerceAtLeast(320f), 500f, bottomGlowPaint)
    }

    private fun drawHeader(canvas: Canvas, data: ReportExportData, palette: WrappedPalette) {
        val centerY = 86f
        val badgeText = buildString {
            if (data.volunteerName.isNotBlank()) {
                append(data.volunteerName)
                append(" • ")
            }
            append(ShiftScheduleEngine.squadShortLabel(data.squadNumber))
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.pillText
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val ellipsizedBadge = ellipsizeText(badgeText, badgePaint, 340f)
        val badgeTextW = badgePaint.measureText(ellipsizedBadge)
        val badgeW = badgeTextW + 44f
        val badgeH = 50f
        val badgeRect = RectF(
            BASE_WIDTH - MARGIN_X - badgeW,
            centerY - badgeH / 2f,
            BASE_WIDTH - MARGIN_X,
            centerY + badgeH / 2f
        )
        drawRoundedCard(canvas, badgeRect, 25f, palette.pillBg, Color.TRANSPARENT, 0f)
        drawCenteredText(canvas, ellipsizedBadge, badgeRect, badgePaint)

        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentGreen
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val maxTagW = (badgeRect.left - 18f - MARGIN_X).coerceAtLeast(180f)
        val fm = tagPaint.fontMetrics
        val tagBaseline = centerY - (fm.ascent + fm.descent) / 2f
        canvas.drawText(ellipsizeText(data.headerTitle, tagPaint, maxTagW), MARGIN_X, tagBaseline, tagPaint)
    }

    private fun drawHeroTitle(canvas: Canvas, data: ReportExportData, palette: WrappedPalette) {
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(ellipsizeText(data.heroTitle, heroPaint, CONTENT_W), MARGIN_X, 194f, heroPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val single = data.singleShift
        val subtitle = if (single != null) {
            "${single.kindLabel}  •  ${single.statusLabel}"
        } else if (data.scope is ReportScope.Total) {
            "${data.role.label}  •  al ${data.generatedDate.format(dateFmt)}"
        } else {
            data.role.label
        }
        canvas.drawText(ellipsizeText(subtitle, subPaint, CONTENT_W), MARGIN_X, 240f, subPaint)
    }

    private fun drawPrimaryKpiRow(
        canvas: Canvas,
        data: ReportExportData,
        topY: Float,
        palette: WrappedPalette
    ): Float {
        val cardH = 152f
        val gap = 20f
        val cardW = (CONTENT_W - gap) / 2f

        val single = data.singleShift
        if (single != null) {
            drawHeroGradientKpiCard(
                canvas = canvas,
                rect = RectF(MARGIN_X, topY, MARGIN_X + cardW, topY + cardH),
                label = "DURATA",
                value = single.durationFormatted,
                sub = "${single.startTime} – ${single.endTime}",
                palette = palette
            )
            val firstStation = (data.scope as? ReportScope.SingleShift)?.shift?.orderedStations?.firstOrNull()
            val stationValue = when {
                firstStation != null && firstStation.stationCode.isNotBlank() ->
                    if (firstStation.stationCode.equals(firstStation.vehicleType, ignoreCase = true)) {
                        firstStation.stationCode
                    } else {
                        "${firstStation.stationCode} ${firstStation.vehicleType}".trim()
                    }
                single.isAssistenza -> "Evento"
                else -> "—"
            }
            val stationSub = when {
                single.isAssistenza && single.eventName.isNotBlank() -> single.eventName
                single.stations.size > 1 -> "${single.stations.size} postazioni • ${single.checklistSummary}"
                else -> single.checklistSummary
            }
            drawStandardKpiCard(
                canvas = canvas,
                rect = RectF(MARGIN_X + cardW + gap, topY, MARGIN_X + CONTENT_W, topY + cardH),
                label = if (single.isAssistenza) "EVENTO / POST." else "POSTAZIONE",
                value = stationValue,
                sub = stationSub,
                palette = palette
            )
            return topY + cardH
        }

        val stats = data.stats
        val shiftsSub = when {
            data.assistenzaCount > 0 && stats.unassignedOrAbsentCount > 0 ->
                "${data.assistenzaCount} assistenze • ${stats.unassignedOrAbsentCount} assenti"
            data.assistenzaCount > 0 -> "+ ${data.assistenzaCount} assistenze eventi"
            stats.unassignedOrAbsentCount > 0 -> "${stats.unassignedOrAbsentCount} assenti / N.D."
            else -> "Turni attivi registrati"
        }
        drawHeroGradientKpiCard(
            canvas = canvas,
            rect = RectF(MARGIN_X, topY, MARGIN_X + cardW, topY + cardH),
            label = "GUARDIE",
            value = "${stats.totalActiveShifts}",
            sub = shiftsSub,
            palette = palette
        )

        val hoursSub = when {
            data.assistenzaMinutes > 0L -> "+ ${data.totalAssistenzaHoursFormatted} in assistenze"
            data.secondaryTripsCount > 0 -> "${data.secondaryTripsCount} trasporti secondari"
            else -> "Totale ore in servizio"
        }
        drawStandardKpiCard(
            canvas = canvas,
            rect = RectF(MARGIN_X + cardW + gap, topY, MARGIN_X + CONTENT_W, topY + cardH),
            label = "ORE DI SERVIZIO",
            value = data.totalShiftHoursFormatted,
            sub = hoursSub,
            palette = palette
        )
        return topY + cardH
    }

    private fun drawSingleShiftExtrasCard(
        canvas: Canvas,
        single: SingleShiftReportDetails,
        topY: Float,
        height: Float,
        palette: WrappedPalette
    ) {
        val rect = RectF(MARGIN_X, topY, MARGIN_X + CONTENT_W, topY + height)
        drawRoundedCard(canvas, rect, 24f, palette.cardBg, palette.cardStroke, 2f)

        val pad = 26f
        val innerW = rect.width() - pad * 2f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentGreen
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            textSize = 22f
        }

        var lineY = rect.top + 48f
        if (single.stations.size > 1) {
            val tag = "Postazioni: "
            val tagW = labelPaint.measureText(tag)
            canvas.drawText(tag, rect.left + pad, lineY, labelPaint)
            canvas.drawText(
                ellipsizeText(single.stations.joinToString(" • "), textPaint, innerW - tagW),
                rect.left + pad + tagW,
                lineY,
                textPaint
            )
            lineY += 38f
        }
        if (single.notes.isNotBlank()) {
            val tag = "Note: "
            val tagW = labelPaint.measureText(tag)
            canvas.drawText(tag, rect.left + pad, lineY, labelPaint)
            canvas.drawText(
                ellipsizeText(single.notes, textPaint, innerW - tagW),
                rect.left + pad + tagW,
                lineY,
                textPaint
            )
        }
    }

    private fun drawServiceBreakdownCard(
        canvas: Canvas,
        data: ReportExportData,
        topY: Float,
        height: Float,
        palette: WrappedPalette
    ) {
        val cardRect = RectF(MARGIN_X, topY, MARGIN_X + CONTENT_W, topY + height)
        drawRoundedCard(canvas, cardRect, 26f, palette.cardBg, palette.cardStroke, 2f)

        val pad = 28f
        val innerW = cardRect.width() - pad * 2f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            textSize = 25f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = 21f
        }

        val stats = data.stats
        canvas.drawText("BASI VS AVANZATE", cardRect.left + pad, cardRect.top + 44f, titlePaint)

        val segments = buildList {
            if (stats.baseCount > 0) add(BarSegment("Base MSB", stats.baseCount, colorBaseBlue))
            if (stats.avanzataCount > 0) add(BarSegment("Avanzata MSA", stats.avanzataCount, colorAvanzataRed))
            if (stats.secondariCount > 0) add(BarSegment("Secondari", stats.secondariCount, colorSecondariGreen))
            if (data.assistenzaCount > 0) add(BarSegment("Assistenze", data.assistenzaCount, colorAssistenzaViolet))
        }

        val barRect = RectF(cardRect.left + pad, cardRect.top + 72f, cardRect.right - pad, cardRect.top + 104f)
        val total = segments.sumOf { it.count }
        if (total == 0) {
            drawRoundedCard(canvas, barRect, 16f, palette.trackBg, Color.TRANSPARENT, 0f)
            canvas.drawText(
                "Nessuna postazione assegnata nel periodo",
                cardRect.left + pad,
                cardRect.top + 136f,
                metaPaint
            )
        } else {
            drawStackedBar(canvas, barRect, segments, palette.trackBg)

            val legendY = cardRect.top + 154f
            val dotSize = 18f
            val colW = innerW / segments.size.coerceAtLeast(1)
            segments.forEachIndexed { idx, seg ->
                val x = cardRect.left + pad + idx * colW
                val dotRect = RectF(x, legendY - 15f, x + dotSize, legendY + 3f)
                drawRoundedCard(canvas, dotRect, 5f, seg.color, Color.TRANSPARENT, 0f)
                val pct = (seg.count * 100) / total
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textPrimary
                    textSize = 22f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val subLegendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                    textSize = 20f
                }
                val textX = x + dotSize + 10f
                val maxLabelW = (colW - dotSize - 18f).coerceAtLeast(60f)
                canvas.drawText(ellipsizeText(seg.label, labelPaint, maxLabelW), textX, legendY, labelPaint)
                canvas.drawText(
                    ellipsizeText("${seg.count} ($pct%)", subLegendPaint, maxLabelW),
                    textX,
                    legendY + 28f,
                    subLegendPaint
                )
            }
        }
    }

    private fun drawUnifiedInterventionsCard(
        canvas: Canvas,
        data: ReportExportData,
        topY: Float,
        height: Float,
        palette: WrappedPalette
    ) {
        val cardRect = RectF(MARGIN_X, topY, MARGIN_X + CONTENT_W, topY + height)
        drawRoundedCard(canvas, cardRect, 26f, palette.cardBg, palette.cardStroke, 2f)

        val pad = 28f
        val innerW = cardRect.width() - pad * 2f
        val stats = data.stats

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            textSize = 25f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("INTERVENTI 118", cardRect.left + pad, cardRect.top + 44f, titlePaint)

        val rightCountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentGreen
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightStr = if (data.singleShift == null && stats.totalInterventions > 0) {
            val avgFmt = String.format(Locale.ITALIAN, "%.1f", stats.avgInterventionsPerShift)
            "${stats.totalInterventions}  •  media $avgFmt/g"
        } else {
            "${stats.totalInterventions}"
        }
        canvas.drawText(
            rightStr,
            cardRect.right - pad - rightCountPaint.measureText(rightStr),
            cardRect.top + 44f,
            rightCountPaint
        )

        var y = cardRect.top + 74f
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = 20f
        }

        if (stats.totalInterventions == 0) {
            canvas.drawText("Nessuna emergenza 118 registrata", cardRect.left + pad, y + 18f, subPaint)
            y += 42f
        } else {
            val sectionLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                textSize = 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Codici chiamata", cardRect.left + pad, y + 12f, sectionLabelPaint)
            y += 24f

            val chipH = 52f
            val chipGap = 12f
            val chipW = (innerW - chipGap * 3f) / 4f
            val severities = listOf(
                Triple("Rosso", stats.callRosso, sevRed to Color.WHITE),
                Triple("Giallo", stats.callGiallo, sevYellow to Color.rgb(26, 20, 0)),
                Triple("Verde", stats.callVerde, sevGreen to Color.WHITE),
                Triple("Bianco", stats.callBianco, sevWhite to Color.rgb(38, 50, 56))
            )
            severities.forEachIndexed { idx, (name, count, colors) ->
                val left = cardRect.left + pad + idx * (chipW + chipGap)
                val rect = RectF(left, y, left + chipW, y + chipH)
                drawRoundedCard(canvas, rect, 14f, colors.first, Color.TRANSPARENT, 0f)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colors.second
                    textSize = 22f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                drawCenteredText(canvas, "$name $count", rect, p)
            }
            y += chipH + 14f

            val barSegments = buildList {
                if (stats.callRosso > 0) add(BarSegment("R", stats.callRosso, sevRed))
                if (stats.callGiallo > 0) add(BarSegment("G", stats.callGiallo, sevYellow))
                if (stats.callVerde > 0) add(BarSegment("V", stats.callVerde, sevGreen))
                if (stats.callBianco > 0) add(BarSegment("B", stats.callBianco, sevWhite))
            }
            if (barSegments.isNotEmpty()) {
                drawStackedBar(
                    canvas,
                    RectF(cardRect.left + pad, y, cardRect.right - pad, y + 14f),
                    barSegments,
                    palette.trackBg
                )
            }
            y += 32f

            val hasReturn = (stats.returnNero + stats.returnRosso + stats.returnGiallo +
                stats.returnVerde + stats.returnBianco) > 0
            if (hasReturn) {
                val returnParts = buildList {
                    if (stats.returnNero > 0) add("Nero ${stats.returnNero}")
                    if (stats.returnRosso > 0) add("Rosso ${stats.returnRosso}")
                    if (stats.returnGiallo > 0) add("Giallo ${stats.returnGiallo}")
                    if (stats.returnVerde > 0) add("Verde ${stats.returnVerde}")
                    if (stats.returnBianco > 0) add("Bianco ${stats.returnBianco}")
                }
                val returnText = "Rientro:  " + returnParts.joinToString("  •  ")
                canvas.drawText(
                    ellipsizeText(returnText, subPaint, innerW),
                    cardRect.left + pad,
                    y + 14f,
                    subPaint
                )
                y += 40f
            }
        }

        val secondaryCount = data.singleShift?.secondaryTripsCount ?: 0
        if (secondaryCount > 0) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.divider
                strokeWidth = 1.5f
            }
            canvas.drawLine(cardRect.left + pad, y, cardRect.right - pad, y, linePaint)
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorSecondariGreen
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(
                "Trasporti secondari: $secondaryCount",
                cardRect.left + pad,
                y + 32f,
                secPaint
            )
        }
    }

    private fun drawTrainingCard(
        canvas: Canvas,
        data: ReportExportData,
        topY: Float,
        height: Float,
        palette: WrappedPalette
    ) {
        val cardRect = RectF(MARGIN_X, topY, MARGIN_X + CONTENT_W, topY + height)
        drawRoundedCard(canvas, cardRect, 26f, palette.cardBg, palette.cardStroke, 2f)

        val pad = 28f
        val innerW = cardRect.width() - pad * 2f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            textSize = 25f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("FORMAZIONE & RETRAINING", cardRect.left + pad, cardRect.top + 44f, titlePaint)

        val rolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentGreen
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val roleText = data.role.shortLabel
        canvas.drawText(roleText, cardRect.right - pad - rolePaint.measureText(roleText), cardRect.top + 44f, rolePaint)

        var cursorY = cardRect.top + 74f
        val showTpp = data.role == VolontarioRole.TPP || data.tppProgress.extraHours > 0
        if (showTpp) {
            val tpp = data.tppProgress
            val tppLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                textSize = 21f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tppRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentGreen
                textSize = 21f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Tirocinio Pratico Protetto (100h)", cardRect.left + pad, cursorY + 18f, tppLabelPaint)
            val rightStr = "${tpp.totalHoursFormatted} / ${tpp.targetHours}h"
            canvas.drawText(rightStr, cardRect.right - pad - tppRightPaint.measureText(rightStr), cursorY + 18f, tppRightPaint)

            val trackRect = RectF(cardRect.left + pad, cursorY + 30f, cardRect.right - pad, cursorY + 46f)
            drawRoundedCard(canvas, trackRect, 8f, palette.trackBg, Color.TRANSPARENT, 0f)
            val fillW = (trackRect.width() * tpp.progressFraction).coerceAtLeast(if (tpp.totalMinutes > 0L) 16f else 0f)
            if (fillW > 0f) {
                val fillRect = RectF(trackRect.left, trackRect.top, trackRect.left + fillW, trackRect.bottom)
                drawRoundedCard(canvas, fillRect, 8f, palette.heroStart, Color.TRANSPARENT, 0f)
            }
            cursorY += 68f
        }

        val maxCertRows = if (showTpp) 3 else 4
        if (data.certs.isEmpty()) {
            val emptyBox = RectF(cardRect.left + pad, cursorY, cardRect.right - pad, cursorY + 86f)
            drawRoundedCard(canvas, emptyBox, 16f, palette.subCardBg, Color.TRANSPARENT, 0f)
            val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                textSize = 21f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                textSize = 19f
            }
            canvas.drawText(
                ellipsizeText("Nessun brevetto o tessera salvata nella sezione Tessere", p1, innerW - 36f),
                emptyBox.left + 18f,
                emptyBox.top + 34f,
                p1
            )
            canvas.drawText(
                ellipsizeText("Qualifica: ${data.role.label} • ${ShiftScheduleEngine.squadLabel(data.squadNumber)}", p2, innerW - 36f),
                emptyBox.left + 18f,
                emptyBox.top + 66f,
                p2
            )
        } else {
            val visibleCerts = data.certs.take(maxCertRows)
            val rowH = 56f
            val rowGap = 10f
            visibleCerts.forEachIndexed { idx, cert ->
                val top = cursorY + idx * (rowH + rowGap)
                val rowRect = RectF(cardRect.left + pad, top, cardRect.right - pad, top + rowH)
                drawRoundedCard(canvas, rowRect, 14f, palette.subCardBg, Color.TRANSPARENT, 0f)

                val (pillBg, pillFg) = when (cert.status) {
                    TrainingCertStatus.EXPIRED -> sevRed to Color.WHITE
                    TrainingCertStatus.EXPIRING_SOON -> sevYellow to Color.rgb(26, 20, 0)
                    TrainingCertStatus.VALID -> sevGreen to Color.WHITE
                    TrainingCertStatus.NO_EXPIRY -> palette.pillBg to palette.pillText
                }
                val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pillFg
                    textSize = 19f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val statusW = (statusPaint.measureText(cert.statusLabel) + 24f).coerceIn(96f, 210f)
                val statusRect = RectF(
                    rowRect.right - 14f - statusW,
                    rowRect.top + 10f,
                    rowRect.right - 14f,
                    rowRect.bottom - 10f
                )
                drawRoundedCard(canvas, statusRect, 10f, pillBg, Color.TRANSPARENT, 0f)
                drawCenteredText(
                    canvas,
                    ellipsizeText(cert.statusLabel, statusPaint, statusW - 12f),
                    statusRect,
                    statusPaint
                )

                val expiryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                    textSize = 19f
                }
                val expiryText = ellipsizeText("Scad. ${cert.expiryDateFormatted}", expiryPaint, 220f)
                val expiryW = expiryPaint.measureText(expiryText)
                val expiryX = statusRect.left - 14f - expiryW
                canvas.drawText(expiryText, expiryX, rowRect.centerY() + 7f, expiryPaint)

                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textPrimary
                    textSize = 22f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val titleMaxW = (expiryX - 14f - (rowRect.left + 16f)).coerceAtLeast(120f)
                canvas.drawText(
                    ellipsizeText(cert.title, titlePaint, titleMaxW),
                    rowRect.left + 16f,
                    rowRect.centerY() + 7f,
                    titlePaint
                )
            }
            if (data.certs.size > maxCertRows) {
                val extraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                    textSize = 20f
                }
                val extraY = cursorY + maxCertRows * (rowH + rowGap) + 18f
                canvas.drawText(
                    "+ altre ${data.certs.size - maxCertRows} certificazioni nel report PDF",
                    cardRect.left + pad,
                    extraY,
                    extraPaint
                )
            }
        }
    }

    private fun drawHeroGradientKpiCard(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        sub: String,
        palette: WrappedPalette
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                palette.heroStart,
                palette.heroEnd,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 26f, 26f, fillPaint)

        val pad = 24f
        val maxW = rect.width() - pad * 2f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 235, 250, 240)
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(ellipsizeText(label, labelPaint, maxW), rect.left + pad, rect.top + 36f, labelPaint)
        canvas.drawText(ellipsizeText(value, valuePaint, maxW), rect.left + pad, rect.top + 96f, valuePaint)
        canvas.drawText(ellipsizeText(sub, subPaint, maxW), rect.left + pad, rect.top + 132f, subPaint)
    }

    private fun drawStandardKpiCard(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        sub: String,
        palette: WrappedPalette
    ) {
        drawRoundedCard(canvas, rect, 26f, palette.cardBg, palette.cardStroke, 2f)

        val pad = 24f
        val maxW = rect.width() - pad * 2f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(ellipsizeText(label, labelPaint, maxW), rect.left + pad, rect.top + 36f, labelPaint)
        canvas.drawText(ellipsizeText(value, valuePaint, maxW), rect.left + pad, rect.top + 94f, valuePaint)
        canvas.drawText(ellipsizeText(sub, subPaint, maxW), rect.left + pad, rect.top + 132f, subPaint)
    }

    private fun drawStackedBar(
        canvas: Canvas,
        barRect: RectF,
        segments: List<BarSegment>,
        trackBg: Int
    ) {
        val total = segments.sumOf { it.count }.coerceAtLeast(1)
        val clipPath = Path().apply {
            addRoundRect(barRect, barRect.height() / 2f, barRect.height() / 2f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackBg }
        canvas.drawRect(barRect, bgPaint)

        var x = barRect.left
        val totalW = barRect.width()
        val gap = if (segments.size > 1) 4f else 0f
        val usableW = totalW - gap * (segments.size - 1)
        segments.forEachIndexed { idx, seg ->
            val w = if (idx == segments.lastIndex) {
                barRect.right - x
            } else {
                usableW * (seg.count.toFloat() / total.toFloat())
            }
            val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = seg.color }
            canvas.drawRect(x, barRect.top, x + w, barRect.bottom, segPaint)
            x += w + gap
        }
        canvas.restore()
    }

    private fun drawRoundedCard(
        canvas: Canvas,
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
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        if (strokeWidth > 0f && strokeColor != Color.TRANSPARENT) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = strokeColor
                this.strokeWidth = strokeWidth
            }
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
    }

    private fun drawCenteredText(canvas: Canvas, text: String, rect: RectF, paint: Paint) {
        val textW = paint.measureText(text)
        val fm = paint.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, rect.centerX() - textW / 2f, baseline, paint)
    }

    internal fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || text.isEmpty()) return ""
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellipsisW = paint.measureText(ellipsis)
        if (ellipsisW >= maxWidth) return ""
        var low = 0
        var high = text.length
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (paint.measureText(text, 0, mid) + ellipsisW <= maxWidth) {
                low = mid
            } else {
                high = mid - 1
            }
        }
        return if (low <= 0) ellipsis else text.substring(0, low).trimEnd() + ellipsis
    }
}
