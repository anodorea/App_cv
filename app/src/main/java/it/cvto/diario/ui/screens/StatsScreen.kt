package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.ServiceBucket
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.export.ReportExportBuilder
import it.cvto.diario.data.export.ReportExportData
import it.cvto.diario.data.export.ReportScope
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.CvSegmentedTabs
import it.cvto.diario.ui.components.ExportReportDialog
import it.cvto.diario.ui.components.ShiftColorBox
import it.cvto.diario.ui.components.cvSpring
import it.cvto.diario.ui.theme.ColorAvanzataRed
import it.cvto.diario.ui.theme.ColorBaseBlue
import it.cvto.diario.ui.theme.ColorGrayShift
import it.cvto.diario.ui.theme.ColorSecondariGreen
import it.cvto.diario.ui.theme.CvGreenSelected
import it.cvto.diario.ui.theme.returnCodeBgColor
import it.cvto.diario.ui.theme.serviceBucketColor
import it.cvto.diario.ui.theme.severityBgColor
import it.cvto.diario.ui.viewmodel.AppSettings
import it.cvto.diario.ui.viewmodel.DetailedStatsUi
import it.cvto.diario.ui.viewmodel.DiarioViewModel
import it.cvto.diario.ui.viewmodel.ShiftInterventionsBar
import it.cvto.diario.ui.viewmodel.StatsPeriod
import it.cvto.diario.ui.viewmodel.TppProgressUi
import it.cvto.diario.ui.viewmodel.UsageStatItem
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ChartSegment(
    val key: String,
    val label: String,
    val count: Int,
    val color: Color
)

@Composable
fun StatsScreen(
    allShifts: List<ShiftWithDetails>,
    customEquipment: List<CustomEquipmentEntity>,
    settings: AppSettings = AppSettings(),
    tppProgress: TppProgressUi = TppProgressUi(),
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    var selectedPeriod by remember { mutableStateOf(StatsPeriod.TOTAL) }
    var selectedYear by remember { mutableIntStateOf(Year.now().value) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var exportData by remember { mutableStateOf<ReportExportData?>(null) }

    val italianLocale = remember { Locale("it", "IT") }
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", italianLocale) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Statistiche",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CvGreenSelected,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val scope = when (selectedPeriod) {
                                StatsPeriod.TOTAL -> ReportScope.Total
                                StatsPeriod.YEAR -> ReportScope.YearScope(selectedYear)
                                StatsPeriod.MONTH -> ReportScope.MonthScope(selectedMonth)
                            }
                            exportData = ReportExportBuilder.build(
                                scope = scope,
                                allShifts = allShifts,
                                customEquipment = customEquipment,
                                settings = settings,
                                tppProgress = tppProgress
                            )
                        }
                ) {
                    Text(
                        text = "Esporta",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            val periodOptions = remember { StatsPeriod.entries.map { it to it.label } }
            CvSegmentedTabs(
                options = periodOptions,
                selected = selectedPeriod,
                onSelect = { selectedPeriod = it }
            )

            AnimatedVisibility(
                visible = selectedPeriod != StatsPeriod.TOTAL,
                enter = expandVertically(cvSpring()) + fadeIn(tween(220, easing = CvMotionEasing)),
                exit = shrinkVertically(cvSpring()) + fadeOut(tween(140))
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (selectedPeriod == StatsPeriod.YEAR) selectedYear -= 1
                                else selectedMonth = selectedMonth.minusMonths(1)
                            }
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Periodo precedente")
                        }
                        Text(
                            text = if (selectedPeriod == StatsPeriod.YEAR) {
                                "Anno $selectedYear"
                            } else {
                                selectedMonth.format(monthFmt).replaceFirstChar { it.uppercase() }
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = {
                                if (selectedPeriod == StatsPeriod.YEAR) selectedYear += 1
                                else selectedMonth = selectedMonth.plusMonths(1)
                            }
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Periodo successivo")
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = Triple(selectedPeriod, selectedYear, selectedMonth),
            transitionSpec = {
                (fadeIn(tween(240, easing = CvMotionEasing)) +
                    scaleIn(initialScale = 0.985f, animationSpec = tween(240, easing = CvMotionEasing))) togetherWith
                    fadeOut(tween(140))
            },
            label = "statsPeriodAnim",
            modifier = Modifier.weight(1f)
        ) { (period, year, month) ->
            val stats = remember(allShifts, customEquipment, period, year, month) {
                DiarioViewModel.computeStatsForPeriod(
                    shifts = allShifts,
                    customEquipment = customEquipment,
                    period = period,
                    year = year,
                    yearMonth = month
                )
            }
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 94.dp + navBarBottom),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Guardie",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${stats.totalActiveShifts}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Interventi",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${stats.totalInterventions}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

        // Avanzate vs Basi
        item {
            InteractiveSegmentedBarCard(
                title = "Avanzate vs Basi",
                subtitle = "Tocca una sezione della barra per vedere il numero esatto",
                emptyMessage = "Assegna almeno una postazione a una guardia nel periodo selezionato.",
                segments = listOf(
                    ChartSegment("base", "Base (MSB)", stats.baseCount, ColorBaseBlue),
                    ChartSegment("avanzata", "Avanzata (MSA)", stats.avanzataCount, ColorAvanzataRed),
                    ChartSegment("secondari", "Secondari", stats.secondariCount, ColorSecondariGreen)
                ),
                footerNote = "Assenti / Senza postazione: ${stats.unassignedOrAbsentCount}"
            )
        }

        // Codici di chiamata (%)
        item {
            InteractiveSegmentedBarCard(
                title = "Codici di chiamata (%)",
                subtitle = "Tocca un colore nella barra per vedere il numero di interventi",
                emptyMessage = "Nessun intervento registrato nel periodo selezionato.",
                segments = listOf(
                    ChartSegment("rosso", "Rosso", stats.callRosso, severityBgColor(SeverityCode.ROSSO)),
                    ChartSegment("giallo", "Giallo", stats.callGiallo, severityBgColor(SeverityCode.GIALLO)),
                    ChartSegment("verde", "Verde", stats.callVerde, severityBgColor(SeverityCode.VERDE)),
                    ChartSegment("bianco", "Bianco", stats.callBianco, Color(0xFFB0BEC5))
                )
            )
        }

        // Codici di rientro
        item {
            InteractiveSegmentedBarCard(
                title = "Codici di rientro",
                subtitle = "Tocca un colore nella barra per vedere il numero esatto",
                emptyMessage = "Nessun codice di rientro registrato nel periodo selezionato.",
                segments = listOf(
                    ChartSegment("nero", "Nero", stats.returnNero, returnCodeBgColor(ReturnOutcomeCode.NERO)),
                    ChartSegment("rosso", "Rosso", stats.returnRosso, returnCodeBgColor(ReturnOutcomeCode.ROSSO)),
                    ChartSegment("giallo", "Giallo", stats.returnGiallo, returnCodeBgColor(ReturnOutcomeCode.GIALLO)),
                    ChartSegment("verde", "Verde", stats.returnVerde, returnCodeBgColor(ReturnOutcomeCode.VERDE)),
                    ChartSegment("bianco", "Bianco", stats.returnBianco, Color(0xFFB0BEC5))
                )
            )
        }

        // Utilizzo Presidi — Base vs Avanzata (numeri puliti, senza 'x')
        item {
            UsageRankingCard(
                title = "Utilizzo presidi — Base (MSB)",
                accentColor = ColorBaseBlue,
                emptyMessage = "Nessun presidio Base registrato nel periodo selezionato.",
                items = stats.baseEquipmentUsage
            )
        }

        item {
            UsageRankingCard(
                title = "Utilizzo presidi — Avanzata (MSA)",
                accentColor = ColorAvanzataRed,
                emptyMessage = "Nessun presidio Avanzata registrato nel periodo selezionato.",
                items = stats.advancedEquipmentUsage
            )
        }

        item {
            UsageRankingCard(
                title = "Prestazioni 118 più frequenti",
                accentColor = MaterialTheme.colorScheme.primary,
                emptyMessage = "Nessuna prestazione registrata nel periodo selezionato.",
                items = stats.procedureUsage.take(10)
            )
        }

        item {
            UsageRankingCard(
                title = "Classi di patologia (Tab. A)",
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                emptyMessage = "Nessuna classe patologia registrata nel periodo selezionato.",
                items = stats.pathologyClassUsage.take(10)
            )
        }

        item {
            InterventionsPerShiftCard(
                period = period,
                stats = stats,
                isDarkTheme = isDarkTheme
            )
        }
            }
        }
    }

    exportData?.let { data ->
        ExportReportDialog(
            data = data,
            initialDarkTheme = isDarkTheme,
            onDismiss = { exportData = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterventionsPerShiftCard(
    period: StatsPeriod,
    stats: DetailedStatsUi,
    isDarkTheme: Boolean
) {
    val baseColor = serviceBucketColor(ServiceBucket.BASE, isDarkTheme)
    val advColor = serviceBucketColor(ServiceBucket.AVANZATA, isDarkTheme)
    val avgFmt = { value: Float -> String.format(Locale.ITALIAN, "%.1f", value) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Interventi per guardia",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (period == StatsPeriod.MONTH) {
                        "Ogni barra corrisponde a una guardia del mese (colore postazione)"
                    } else {
                        "Media interventi per guardia nel periodo (seleziona Mese per il dettaglio)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (period != StatsPeriod.MONTH) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Media generale",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${stats.totalInterventions} interventi su ${stats.baseCount + stats.avanzataCount} guardie 118",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${avgFmt(stats.avgInterventionsPerShift)} / guardia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = baseColor.copy(alpha = 0.14f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Media Base",
                                style = MaterialTheme.typography.labelMedium,
                                color = baseColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${avgFmt(stats.avgBaseInterventions)} int./guardia",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = advColor.copy(alpha = 0.14f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Media Avanzata",
                                style = MaterialTheme.typography.labelMedium,
                                color = advColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${avgFmt(stats.avgAvanzataInterventions)} int./guardia",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                val bars: List<ShiftInterventionsBar> = stats.shiftBars
                if (bars.isEmpty()) {
                    Text(
                        text = "Nessuna guardia 118 con postazione assegnata nel mese selezionato.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val maxCount = remember(bars) {
                        (bars.maxOfOrNull { it.interventionCount } ?: 1).coerceAtLeast(1)
                    }
                    val dateFmt = remember { DateTimeFormatter.ofPattern("dd/MM") }
                    val formattedDates = remember(bars) {
                        bars.map { bar ->
                            runCatching { LocalDate.parse(bar.dateIso).format(dateFmt) }
                                .getOrElse { bar.dateIso.takeLast(5) }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        bars.forEachIndexed { idx, bar ->
                            val primaryColor = bar.primaryBucket?.let { serviceBucketColor(it, isDarkTheme) }
                                ?: ColorGrayShift
                            val secondaryColor = bar.secondaryBucket?.let { serviceBucketColor(it, isDarkTheme) }
                            val fraction = if (bar.interventionCount == 0) {
                                0.08f
                            } else {
                                (bar.interventionCount.toFloat() / maxCount.toFloat()).coerceAtLeast(0.14f)
                            }
                            val dateLabel = formattedDates[idx]

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(50.dp)
                            ) {
                                Text(
                                    text = "${bar.interventionCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier.height(120.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    ShiftColorBox(
                                        primaryColor = primaryColor,
                                        secondaryColor = secondaryColor,
                                        cornerRadius = 6.dp,
                                        modifier = Modifier
                                            .width(28.dp)
                                            .height(120.dp * fraction)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = bar.stationLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BarLegendChip("Base", baseColor)
                        BarLegendChip("Avanzata", advColor)
                    }

                    Text(
                        text = "Media del mese: ${avgFmt(stats.avgInterventionsPerShift)} interventi/guardia",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BarLegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveSegmentedBarCard(
    title: String,
    subtitle: String,
    emptyMessage: String,
    segments: List<ChartSegment>,
    footerNote: String? = null
) {
    val nonZero = segments.filter { it.count > 0 }
    val total = nonZero.sumOf { it.count }
    var selectedKey by remember(segments) { mutableStateOf<String?>(null) }
    val selectedSegment = nonZero.firstOrNull { it.key == selectedKey }

    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(cvSpring())
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (total == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(RoundedCornerShape(11.dp)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    nonZero.forEach { seg ->
                        val isSel = selectedKey == seg.key
                        Box(
                            modifier = Modifier
                                .weight(seg.count.toFloat())
                                .fillMaxHeight()
                                .background(seg.color)
                                .then(
                                    if (isSel) {
                                        Modifier.border(
                                            width = 2.dp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable {
                                    selectedKey = if (isSel) null else seg.key
                                }
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    segments.forEach { seg ->
                        val pct = (seg.count * 100) / total
                        val isSel = selectedKey == seg.key
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSel) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable(enabled = seg.count > 0) {
                                    selectedKey = if (isSel) null else seg.key
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(seg.color)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${seg.label} $pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = selectedSegment != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    selectedSegment?.let { seg ->
                        val pct = (seg.count * 100) / total
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${seg.label}: ${seg.count} su $total ($pct%)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (!footerNote.isNullOrBlank()) {
                Text(
                    text = footerNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UsageRankingCard(
    title: String,
    accentColor: Color,
    emptyMessage: String,
    items: List<UsageStatItem>
) {
    val maxCount = remember(items) { items.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1 }

    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (items.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${item.count}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { item.count.toFloat() / maxCount.toFloat() },
                            color = accentColor,
                            trackColor = accentColor.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}
