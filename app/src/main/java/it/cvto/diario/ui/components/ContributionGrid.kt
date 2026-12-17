package it.cvto.diario.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.db.ServiceBucket
import it.cvto.diario.data.db.ShiftGridCategory
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.schedule.ScheduledShiftCandidate
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.ui.theme.ColorGrayShift
import it.cvto.diario.ui.theme.ColorGrayShiftDark
import it.cvto.diario.ui.theme.pastelGridBgColor
import it.cvto.diario.ui.theme.serviceBucketColor
import it.cvto.diario.ui.viewmodel.HomeSummaryPeriod
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ShiftSquareItem(
    val key: String,
    val date: LocalDate,
    val isAssistenzaSquare: Boolean,
    val savedShifts: List<ShiftWithDetails>,
    val autoScheduled: ScheduledShiftCandidate?,
    val buckets: List<ServiceBucket>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContributionGridCard(
    shiftsByDate: Map<LocalDate, List<ShiftWithDetails>>,
    squadNumber: Int,
    period: HomeSummaryPeriod,
    isDarkTheme: Boolean,
    today: LocalDate = LocalDate.now(),
    onOpenSavedShift: (Long) -> Unit,
    onOpenOrCreateScheduled: (LocalDate, ShiftKind, LocalTime, LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    val shiftSquares = remember(shiftsByDate, squadNumber, period, today) {
        val firstRecordedDate = shiftsByDate.entries
            .asSequence()
            .filter { (d, list) -> !d.isAfter(today) && list.isNotEmpty() }
            .minOfOrNull { it.key }
            ?: return@remember emptyList()

        val periodStart = period.startDate(today)
        val effectiveStart = if (periodStart != null && periodStart.isAfter(firstRecordedDate)) {
            periodStart
        } else {
            firstRecordedDate
        }
        if (effectiveStart.isAfter(today)) {
            return@remember emptyList()
        }

        val items = mutableListOf<ShiftSquareItem>()
        var cursor = today
        while (!cursor.isBefore(effectiveStart) && items.size < 60) {
            val dayAll = shiftsByDate[cursor].orEmpty()
            val assistenze = dayAll.filter { it.isAssistenza }
            val nonAssShifts = dayAll.filterNot { it.isAssistenza }
            val autoShift = ShiftScheduleEngine.scheduledShiftForDate(cursor, squadNumber)
            val guardiaBuckets = resolveDayServiceBuckets(nonAssShifts)
            val hasGuardiaService = guardiaBuckets.isNotEmpty() ||
                nonAssShifts.any { it.shift.status != ShiftStatus.SALTATA.code && it.interventions.isNotEmpty() }

            if (assistenze.isNotEmpty()) {
                if (hasGuardiaService) {
                    items.add(
                        ShiftSquareItem(
                            key = "${cursor}_SHF",
                            date = cursor,
                            isAssistenzaSquare = false,
                            savedShifts = nonAssShifts,
                            autoScheduled = autoShift,
                            buckets = guardiaBuckets
                        )
                    )
                }
                items.add(
                    ShiftSquareItem(
                        key = "${cursor}_ASS",
                        date = cursor,
                        isAssistenzaSquare = true,
                        savedShifts = assistenze,
                        autoScheduled = null,
                        buckets = listOf(ServiceBucket.ASSISTENZA)
                    )
                )
            } else if (nonAssShifts.isNotEmpty() || autoShift != null) {
                items.add(
                    ShiftSquareItem(
                        key = "${cursor}_SHF",
                        date = cursor,
                        isAssistenzaSquare = false,
                        savedShifts = nonAssShifts,
                        autoScheduled = autoShift,
                        buckets = guardiaBuckets
                    )
                )
            }
            cursor = cursor.minusDays(1)
        }
        val chronological = items.reversed()
        if (chronological.size > 60) chronological.takeLast(60) else chronological
    }

    var selectedKey by remember(period, squadNumber) { mutableStateOf<String?>(null) }
    val selectedItem = remember(selectedKey, shiftSquares) {
        shiftSquares.firstOrNull { it.key == selectedKey }
    }

    val emptyCellColor = MaterialTheme.colorScheme.surfaceVariant
    val italianLocale = remember { Locale("it", "IT") }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE dd MMM yyyy", italianLocale) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(cvSpring()),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ultime guardie",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = period.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (shiftSquares.isEmpty()) {
                Text(
                    text = if (period == HomeSummaryPeriod.TOTAL) {
                        "Nessuna guardia registrata."
                    } else {
                        "Nessuna guardia nel periodo selezionato."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Griglia fino a 4 righe x 15 quadrati (ultime 60 voci) con eventuale taglio diagonale bicolore
                val grayColor = if (isDarkTheme) ColorGrayShiftDark else ColorGrayShift
                val rows = remember(shiftSquares) { shiftSquares.chunked(15) }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rowItems.forEach { item ->
                                val isSelected = selectedItem?.key == item.key
                                val primaryColor = if (item.buckets.isEmpty()) {
                                    grayColor
                                } else {
                                    serviceBucketColor(item.buckets[0], isDarkTheme)
                                }
                                val secondaryColor = item.buckets.getOrNull(1)?.let {
                                    serviceBucketColor(it, isDarkTheme)
                                }
                                ShiftColorBox(
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    cornerRadius = 4.dp,
                                    onClick = {
                                        selectedKey = if (isSelected) null else item.key
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    width = 1.8.dp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                            repeat(15 - rowItems.size) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LegendItem(
                    color = pastelGridBgColor(ShiftGridCategory.BASE_BLUE, isDarkTheme, emptyCellColor),
                    label = "MSB"
                )
                LegendItem(
                    color = pastelGridBgColor(ShiftGridCategory.AVANZATA_RED, isDarkTheme, emptyCellColor),
                    label = "MSA"
                )
                LegendItem(
                    color = pastelGridBgColor(ShiftGridCategory.SECONDARI_GREEN, isDarkTheme, emptyCellColor),
                    label = "Secondari"
                )
                LegendItem(
                    color = pastelGridBgColor(ShiftGridCategory.ASSISTENZA_VIOLET, isDarkTheme, emptyCellColor),
                    label = "Assistenza"
                )
                LegendItem(
                    color = pastelGridBgColor(ShiftGridCategory.GRAY_UNASSIGNED_OR_ABSENT, isDarkTheme, emptyCellColor),
                    label = "Assente"
                )
            }

            AnimatedVisibility(
                visible = selectedItem != null,
                enter = fadeIn(tween(220, easing = CvMotionEasing)) + expandVertically(cvSpring()),
                exit = fadeOut(tween(150)) + shrinkVertically(cvSpring())
            ) {
                selectedItem?.let { item ->
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.date.format(dayFmt).replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    TextButton(onClick = { selectedKey = null }) {
                                        Text("Chiudi")
                                    }
                                }

                                if (item.savedShifts.isNotEmpty()) {
                                    item.savedShifts.forEachIndexed { idx, bundle ->
                                        if (idx > 0) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                        }
                                        if (bundle.isAssistenza) {
                                            val stCode = bundle.orderedStations.firstOrNull()?.stationCode.orEmpty()
                                            Text(
                                                text = "Assistenza • ${bundle.eventName.ifBlank { "Evento" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            val locPart = if (bundle.eventLocation.isNotBlank()) " • ${bundle.eventLocation}" else ""
                                            Text(
                                                text = "${bundle.shift.startTime} – ${bundle.shift.endTime}" +
                                                    (if (stCode.isNotBlank()) " • Postazione $stCode" else "") +
                                                    locPart,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Button(onClick = { onOpenSavedShift(bundle.shift.id) }) {
                                                Text("Apri dettaglio")
                                            }
                                        } else {
                                            val status = ShiftStatus.fromCode(bundle.shift.status)
                                            val stationsText = if (bundle.orderedStations.isEmpty()) {
                                                "Nessuna postazione assegnata"
                                            } else {
                                                bundle.orderedStations.joinToString(" → ") {
                                                    val chk = if (it.checklistDone) " ✓" else ""
                                                    "${it.stationCode} (${it.vehicleType}$chk)"
                                                }
                                            }
                                            Text(
                                                text = "${ShiftKind.fromCode(bundle.shift.kind).label} • ${status.label}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            val countLabel = if (bundle.isOnlySecondari) {
                                                "${bundle.secondaryTrips.size} uscite"
                                            } else {
                                                "${bundle.emergencyInterventions.size} interventi"
                                            }
                                            Text(
                                                text = "$stationsText • $countLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Button(onClick = { onOpenSavedShift(bundle.shift.id) }) {
                                                Text("Apri dettaglio guardia")
                                            }
                                        }
                                    }
                                } else if (item.autoScheduled != null) {
                                    val auto = item.autoScheduled
                                    Text(
                                        text = "${auto.kind.label} — non ancora segnata",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Button(onClick = {
                                        onOpenOrCreateScheduled(item.date, auto.kind, auto.startTime, auto.endTime)
                                    }) {
                                        Text("Segna postazione / assenza")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShiftColorBox(
    primaryColor: Color,
    secondaryColor: Color? = null,
    cornerRadius: Dp = 4.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .drawWithCache {
                val hasSplit = secondaryColor != null && secondaryColor != primaryColor
                val topLeftPath = if (hasSplit) {
                    Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(0f, size.height)
                        close()
                    }
                } else null
                val bottomRightPath = if (hasSplit) {
                    Path().apply {
                        moveTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                } else null
                onDrawBehind {
                    if (topLeftPath != null && bottomRightPath != null && secondaryColor != null) {
                        drawPath(topLeftPath, color = primaryColor)
                        drawPath(bottomRightPath, color = secondaryColor)
                    } else {
                        drawRect(color = primaryColor)
                    }
                }
            },
        contentAlignment = contentAlignment,
        content = content
    )
}

fun resolveDayServiceBuckets(dayShifts: List<ShiftWithDetails>): List<ServiceBucket> {
    val active = dayShifts.filter { it.shift.status != ShiftStatus.SALTATA.code }
    if (active.isEmpty()) return emptyList()

    val bucketSet = active.flatMap { it.serviceBuckets }.toSet()
    return buildList {
        if (ServiceBucket.AVANZATA in bucketSet) add(ServiceBucket.AVANZATA)
        if (ServiceBucket.BASE in bucketSet) add(ServiceBucket.BASE)
        if (ServiceBucket.SECONDARI in bucketSet) add(ServiceBucket.SECONDARI)
        if (ServiceBucket.ASSISTENZA in bucketSet) add(ServiceBucket.ASSISTENZA)
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
