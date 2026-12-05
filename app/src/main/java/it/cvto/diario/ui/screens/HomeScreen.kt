package it.cvto.diario.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.ui.components.ContributionGridCard
import it.cvto.diario.ui.components.ShiftColorBox
import it.cvto.diario.ui.components.resolveDayServiceBuckets
import it.cvto.diario.ui.theme.ColorAvanzataRed
import it.cvto.diario.ui.theme.ColorBaseBlue
import it.cvto.diario.ui.theme.ColorGrayShift
import it.cvto.diario.ui.theme.ColorGrayShiftDark
import it.cvto.diario.ui.theme.ColorSecondariGreen
import it.cvto.diario.ui.theme.serviceBucketColor
import it.cvto.diario.ui.theme.severityBgColor
import it.cvto.diario.ui.theme.severityContentColor
import it.cvto.diario.ui.theme.vehicleColorFromCode
import it.cvto.diario.ui.viewmodel.DiarioUiState
import it.cvto.diario.ui.viewmodel.NextShiftUi
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun HomeScreen(
    state: DiarioUiState,
    isDarkTheme: Boolean,
    onToggleDarkTheme: () -> Unit,
    onOpenSavedShift: (Long) -> Unit,
    onQuickAddIntervention: (Long) -> Unit,
    onQuickAddSecondaryTrip: (Long) -> Unit,
    onOpenOrCreateScheduled: (LocalDate, ShiftKind, LocalTime, LocalTime) -> Unit,
    onOpenCodiciReference: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val recentSavedShifts = remember(state.allShifts) {
        state.allShifts.filterNot { it.isAssistenza }.take(8)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Croce Verde Torino",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    val greeting = if (state.settings.userName.isBlank()) {
                        "Ciao"
                    } else {
                        "Ciao ${state.settings.userName}"
                    }
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(onClick = onToggleDarkTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Cambia tema chiaro/scuro"
                        )
                    }
                    FilledTonalIconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Impostazioni"
                        )
                    }
                }
            }
        }

        item {
            state.nextShift?.let { next ->
                NextShiftCard(
                    nextShift = next,
                    today = today,
                    showEarlyArrival = state.settings.showEarlyArrival,
                    onClickOpen = {
                        val saved = next.savedShift
                        if (saved != null) {
                            onOpenSavedShift(saved.shift.id)
                        } else {
                            onOpenOrCreateScheduled(next.date, next.kind, next.startTime, next.endTime)
                        }
                    },
                    onClickQuickAdd = {
                        val saved = next.savedShift
                        if (saved != null) {
                            onQuickAddIntervention(saved.shift.id)
                        }
                    },
                    onClickQuickAddSecondary = {
                        val saved = next.savedShift
                        if (saved != null) {
                            onQuickAddSecondaryTrip(saved.shift.id)
                        }
                    }
                )
            }
        }

        val isInGuardiaNow = state.nextShift?.isInProgress == true

        if (isInGuardiaNow) {
            state.nextShift?.let { activeShift ->
                item {
                    InGuardiaTilesRow(
                        nextShift = activeShift,
                        isDarkTheme = isDarkTheme,
                        onOpenActiveShift = {
                            val saved = activeShift.savedShift
                            if (saved != null) {
                                onOpenSavedShift(saved.shift.id)
                            } else {
                                onOpenOrCreateScheduled(
                                    activeShift.date,
                                    activeShift.kind,
                                    activeShift.startTime,
                                    activeShift.endTime
                                )
                            }
                        }
                    )
                }
            }
        } else {
            item {
                ContributionGridCard(
                    shiftsByDate = state.shiftsByDate,
                    anchorDate = state.settings.anchorDate,
                    isDarkTheme = isDarkTheme,
                    onOpenSavedShift = onOpenSavedShift,
                    onOpenOrCreateScheduled = { date, kind ->
                        val (start, end) = ShiftScheduleEngine.calculateNightShiftHours(date)
                        onOpenOrCreateScheduled(date, kind, start, end)
                    }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenStats),
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Basi vs Avanzate",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${state.stats.baseCount}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ColorBaseBlue
                                )
                                Text(
                                    text = " / ",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${state.stats.avanzataCount}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ColorAvanzataRed
                                )
                            }
                            Text(
                                text = if (state.stats.secondariCount > 0) {
                                    "${state.stats.secondariCount} secondari • ${state.stats.yearShifts} anno"
                                } else {
                                    "${state.stats.yearShifts} guardie nell'anno"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatPillCard(
                        title = "Interventi 118",
                        value = state.stats.totalInterventions.toString(),
                        subtitle = "solo emergenze (${state.stats.baseCount + state.stats.avanzataCount} g.)",
                        onClick = onOpenStats,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCodiciReference),
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tabella Codici & Prestazioni 118",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Patologie (Tab. A/B), prestazioni per patologia, dinamiche e località →",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (!isInGuardiaNow && recentSavedShifts.isNotEmpty()) {
            item {
                Text(
                    text = "Ultime guardie registrate",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(recentSavedShifts, key = { it.shift.id }) { bundle ->
                RecentShiftRow(
                    bundle = bundle,
                    onClick = { onOpenSavedShift(bundle.shift.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NextShiftCard(
    nextShift: NextShiftUi,
    today: LocalDate,
    showEarlyArrival: Boolean,
    onClickOpen: () -> Unit,
    onClickQuickAdd: () -> Unit,
    onClickQuickAddSecondary: () -> Unit
) {
    val italianLocale = remember { Locale("it", "IT") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE dd MMMM yyyy", italianLocale) }
    val timeFmt = ShiftScheduleEngine.timeFormatter

    val daysDiff = ChronoUnit.DAYS.between(today, nextShift.date)
    val remH = nextShift.remainingMinutes / 60
    val remM = nextShift.remainingMinutes % 60
    val remainingShort = when {
        remH > 0 && remM > 0 -> "Mancano ${remH}h ${remM}m"
        remH > 0 -> "Mancano ${remH}h"
        else -> "Mancano ${remM}m"
    }
    val countdownText = when {
        nextShift.isInProgress -> remainingShort
        daysDiff == 0L -> "OGGI"
        daysDiff == 1L -> "DOMANI"
        daysDiff < 0L -> "IN CORSO"
        else -> "TRA $daysDiff GIORNI"
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (nextShift.isInProgress) Icons.Default.DirectionsCar else Icons.Default.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (nextShift.isInProgress) "IN GUARDIA" else "PROSSIMA GUARDIA",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (nextShift.isInProgress) ColorSecondariGreen else MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = countdownText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = nextShift.date.format(dateFmt).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            val squadInfo = nextShift.savedShift?.shift?.supportSquad
                ?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            Text(
                text = "${nextShift.kind.label}$squadInfo",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                val officialRange = "${nextShift.startTime.format(timeFmt)} – ${nextShift.endTime.format(timeFmt)}"
                val early = ShiftScheduleEngine.earlyArrivalTime(nextShift.startTime).format(timeFmt)
                val endLabel = nextShift.endTime.format(timeFmt)
                Text(
                    text = if (nextShift.isInProgress) {
                        "Fine alle $endLabel"
                    } else if (showEarlyArrival) {
                        "$officialRange (ritrovo $early • Via Dorè, 4)"
                    } else {
                        officialRange
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            val stations = nextShift.savedShift?.orderedStations.orEmpty()
            if (!nextShift.isInProgress) {
                Spacer(modifier = Modifier.height(10.dp))
                if (stations.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stations.forEach { st ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = vehicleColorFromCode(st.vehicleType)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${st.stationCode} • ${st.vehicleType} (${st.location})",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    if (st.checklistDone) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Checklist fatta",
                                            tint = Color.White,
                                            modifier = Modifier.height(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Postazione non ancora segnata",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            val saved = nextShift.savedShift
            val onlySecondari = saved?.isOnlySecondari == true
            if (nextShift.isInProgress) {
                if (saved != null && stations.isNotEmpty() && !onlySecondari) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onClickQuickAdd,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Aggiungi intervento")
                        }
                        OutlinedButton(
                            onClick = onClickOpen,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Apri guardia")
                        }
                    }
                } else if (saved != null && onlySecondari) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onClickQuickAddSecondary,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Aggiungi uscita")
                        }
                        OutlinedButton(
                            onClick = onClickOpen,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Apri guardia")
                        }
                    }
                } else {
                    Button(
                        onClick = onClickOpen,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.AddLocationAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scegli prima la postazione")
                    }
                }
            } else {
                Button(
                    onClick = onClickOpen,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.AddLocationAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (saved == null) "Apri e segna postazione"
                        else if (onlySecondari) "Apri guardia (${saved.secondaryTrips.size} uscite)"
                        else "Apri guardia (${saved.emergencyInterventions.size} interventi)"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InGuardiaTilesRow(
    nextShift: NextShiftUi,
    isDarkTheme: Boolean,
    onOpenActiveShift: () -> Unit
) {
    val saved = nextShift.savedShift
    val onlySecondari = saved?.isOnlySecondari == true
    val emergIvs = saved?.emergencyInterventions.orEmpty()
    val secTrips = saved?.secondaryTrips.orEmpty()
    val stations = saved?.orderedStations.orEmpty()

    val grayColor = if (isDarkTheme) ColorGrayShiftDark else ColorGrayShift
    val buckets = saved?.let { resolveDayServiceBuckets(listOf(it)) }.orEmpty()
    val primaryCol = if (buckets.isEmpty()) grayColor else serviceBucketColor(buckets[0], isDarkTheme)
    val secondaryCol = buckets.getOrNull(1)?.let { serviceBucketColor(it, isDarkTheme) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onOpenActiveShift),
            shape = RoundedCornerShape(14.dp),
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Interventi stasera",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onlySecondari) {
                    Text(
                        text = "${secTrips.size}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = ColorSecondariGreen
                    )
                    Text(
                        text = "Trasporti secondari",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "${emergIvs.size}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            SeverityCode.ROSSO,
                            SeverityCode.GIALLO,
                            SeverityCode.VERDE,
                            SeverityCode.BIANCO
                        ).forEach { sev ->
                            val cnt = emergIvs.count { SeverityCode.fromCode(it.severity) == sev }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = severityBgColor(sev)
                            ) {
                                Text(
                                    text = "${sev.label.take(1)} $cnt",
                                    color = severityContentColor(sev),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Codici di chiamata",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (stations.isEmpty()) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClick = onOpenActiveShift),
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Postazione",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ShiftColorBox(
                            primaryColor = primaryCol,
                            secondaryColor = secondaryCol,
                            cornerRadius = 5.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Da scegliere",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tocca per assegnarla",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val tintAlpha = if (isDarkTheme) 0.24f else 0.16f
            ShiftColorBox(
                primaryColor = primaryCol.copy(alpha = tintAlpha),
                secondaryColor = secondaryCol?.copy(alpha = tintAlpha),
                cornerRadius = 14.dp,
                contentAlignment = Alignment.TopStart,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .border(
                        width = 1.dp,
                        color = primaryCol.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(onClick = onOpenActiveShift)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Postazione",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ShiftColorBox(
                            primaryColor = primaryCol,
                            secondaryColor = secondaryCol,
                            cornerRadius = 5.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = stations.joinToString(" / ") { it.stationCode },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val first = stations.first()
                    Text(
                        text = "${first.vehicleType} • ${first.location}${if (first.checklistDone) " ✓" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatPillCard(
    title: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentShiftRow(
    bundle: ShiftWithDetails,
    onClick: () -> Unit
) {
    val italianLocale = remember { Locale("it", "IT") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE dd MMM yyyy", italianLocale) }
    val parsedDate = remember(bundle.shift.dateIso) {
        runCatching { LocalDate.parse(bundle.shift.dateIso) }.getOrNull()
    }
    val status = ShiftStatus.fromCode(bundle.shift.status)

    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = parsedDate?.format(dateFmt)?.replaceFirstChar { it.uppercase() }
                        ?: bundle.shift.dateIso,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = when {
                        status == ShiftStatus.SALTATA -> "Assente"
                        bundle.isOnlySecondari -> "${bundle.secondaryTrips.size} uscite"
                        else -> "${bundle.emergencyInterventions.size} interv."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (status == ShiftStatus.SALTATA) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            val squadInfo = if (bundle.shift.supportSquad.isNotBlank()) " (${bundle.shift.supportSquad})" else ""
            Text(
                text = "${ShiftKind.fromCode(bundle.shift.kind).label}$squadInfo • ${bundle.shift.startTime}-${bundle.shift.endTime} • ${bundle.shift.role}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (bundle.orderedStations.isNotEmpty() && status != ShiftStatus.SALTATA) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    bundle.orderedStations.forEach { st ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = vehicleColorFromCode(st.vehicleType)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsCar,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.height(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${st.stationCode} ${st.vehicleType}${if (st.checklistDone) " ✓" else ""}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
