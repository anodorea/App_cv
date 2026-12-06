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
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.ui.theme.ColorGrayShift
import it.cvto.diario.ui.theme.ColorGrayShiftDark
import it.cvto.diario.ui.theme.pastelGridBgColor
import it.cvto.diario.ui.theme.serviceBucketColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ShiftSquareItem(
    val date: LocalDate,
    val savedShifts: List<ShiftWithDetails>,
    val autoNightKind: ShiftKind?,
    val buckets: List<ServiceBucket>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContributionGridCard(
    shiftsByDate: Map<LocalDate, List<ShiftWithDetails>>,
    anchorDate: LocalDate,
    isDarkTheme: Boolean,
    today: LocalDate = LocalDate.now(),
    onOpenSavedShift: (Long) -> Unit,
    onOpenOrCreateScheduled: (LocalDate, ShiftKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val shiftSquares = remember(shiftsByDate, anchorDate, today) {
        val startDate = LocalDate.of(today.year, 1, 1)
        val items = mutableListOf<ShiftSquareItem>()
        var cursor = startDate
        while (!cursor.isAfter(today)) {
            val saved = shiftsByDate[cursor].orEmpty().filterNot { it.isAssistenza }
            val autoNight = ShiftScheduleEngine.scheduledNightForDate(cursor, anchorDate)
            if (saved.isNotEmpty() || autoNight != null) {
                val buckets = resolveDayServiceBuckets(saved)
                items.add(
                    ShiftSquareItem(
                        date = cursor,
                        savedShifts = saved,
                        autoNightKind = autoNight?.kind,
                        buckets = buckets
                    )
                )
            }
            cursor = cursor.plusDays(1)
        }
        items
    }

    var selectedItem by remember { mutableStateOf<ShiftSquareItem?>(null) }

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
                    text = "Anno ${today.year}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (shiftSquares.isEmpty()) {
                Text(
                    text = "Nessuna guardia ancora nel ${today.year}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Quadretti più ravvicinati (4.dp) con eventuale taglio diagonale bicolore
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val grayColor = if (isDarkTheme) ColorGrayShiftDark else ColorGrayShift
                    shiftSquares.forEach { item ->
                        val isSelected = selectedItem?.date == item.date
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
                            modifier = Modifier
                                .size(20.dp)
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
                                .clickable {
                                    selectedItem = if (isSelected) null else item
                                }
                        )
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
                                    TextButton(onClick = { selectedItem = null }) {
                                        Text("Chiudi")
                                    }
                                }

                                if (item.savedShifts.isNotEmpty()) {
                                    item.savedShifts.forEach { bundle ->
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
                                } else if (item.autoNightKind != null) {
                                    Text(
                                        text = "${item.autoNightKind.label} — non ancora segnata",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Button(onClick = { onOpenOrCreateScheduled(item.date, item.autoNightKind) }) {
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
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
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
