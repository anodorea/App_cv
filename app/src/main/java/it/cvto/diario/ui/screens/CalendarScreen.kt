package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.cvSpring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.CvTorinoCatalog
import it.cvto.diario.data.db.ServiceBucket
import it.cvto.diario.data.db.ShiftEntity
import it.cvto.diario.data.db.ShiftGridCategory
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.ui.components.ShiftColorBox
import it.cvto.diario.ui.components.resolveDayServiceBuckets
import it.cvto.diario.ui.theme.ColorAssistenzaViolet
import it.cvto.diario.ui.theme.ColorFutureShift
import it.cvto.diario.ui.theme.ColorFutureShiftDark
import it.cvto.diario.ui.theme.ColorGrayShift
import it.cvto.diario.ui.theme.ColorGrayShiftDark
import it.cvto.diario.ui.theme.pastelGridBgColor
import it.cvto.diario.ui.theme.serviceBucketColor
import it.cvto.diario.ui.viewmodel.DiarioUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class CalendarCellUi(
    val date: LocalDate,
    val primaryColor: Color,
    val secondaryColor: Color?,
    val textColor: Color,
    val dotColor: Color?,
    val hasBorderByDefault: Boolean,
    val isBoldByDefault: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    state: DiarioUiState,
    isDarkTheme: Boolean,
    onOpenSavedShift: (Long) -> Unit,
    onOpenOrCreateScheduled: (LocalDate, ShiftKind, LocalTime, LocalTime) -> Unit,
    onCreateExtraShift: (LocalDate, ShiftKind, LocalTime, LocalTime, String) -> Unit,
    onCreateAssistenza: (LocalDate, String, String, String, LocalTime, LocalTime) -> Unit,
    onMarkNightSkipped: (LocalDate, ShiftKind, LocalTime, LocalTime) -> Unit,
    onClearSkippedShift: (ShiftEntity, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var currentMonth by remember { mutableStateOf(YearMonth.from(state.currentDate)) }
    var selectedDate by remember { mutableStateOf(state.currentDate) }
    var addDialogInitialKind by remember { mutableStateOf<ShiftKind?>(null) }
    var showAssistenzaDialog by remember { mutableStateOf(false) }

    val dayHeaders = remember { listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom") }
    val italianLocale = Locale.ITALY
    val monthTitleFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", italianLocale) }
    val selectedDayFmt = remember { DateTimeFormatter.ofPattern("EEEE dd MMMM yyyy", italianLocale) }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 18.dp,
            end = 16.dp,
            bottom = 94.dp + navBarBottom
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Mese precedente")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = currentMonth.format(monthTitleFmt).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = ShiftScheduleEngine.squadLabel(state.settings.squadNumber),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Mese successivo")
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    dayHeaders.forEach { d ->
                        Text(
                            text = d,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Vista mensile a cubetti animata sul cambio mese
            item {
                AnimatedContent(
                    targetState = currentMonth,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally(tween(280, easing = CvMotionEasing)) { if (forward) it / 6 else -it / 6 } +
                            fadeIn(tween(240, easing = CvMotionEasing))) togetherWith
                            (slideOutHorizontally(tween(220, easing = CvMotionEasing)) { if (forward) -it / 6 else it / 6 } +
                                fadeOut(tween(160)))
                    },
                    label = "calMonthAnim"
                ) { monthToDraw ->
                    val monthShifts = remember(monthToDraw, state.settings.squadNumber) {
                        ShiftScheduleEngine.scheduledShiftsInMonth(monthToDraw, state.settings.squadNumber)
                    }
                    val firstOfMonth = monthToDraw.atDay(1)
                    val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
                    val daysInMonth = monthToDraw.lengthOfMonth()
                    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
                    val today = state.currentDate
                    val nonShiftCellBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                    val errorColor = MaterialTheme.colorScheme.error
                    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
                    val primaryThemeColor = MaterialTheme.colorScheme.primary

                    val cells = remember(
                        monthToDraw,
                        state.shiftsByDate,
                        state.settings.squadNumber,
                        today,
                        isDarkTheme,
                        nonShiftCellBg,
                        errorColor,
                        onSurfaceColor,
                        primaryThemeColor
                    ) {
                        val grayColor = if (isDarkTheme) ColorGrayShiftDark else ColorGrayShift
                        val futureBgColor = if (isDarkTheme) ColorFutureShiftDark else ColorFutureShift
                        val todayNeutralBg = if (isDarkTheme) Color(0xFF333D36) else Color(0xFFD9E1DC)
                        val pastUnassignedTextColor = if (isDarkTheme) Color(0xFFE1E3DF) else Color(0xFF263238)

                        (1..daysInMonth).map { dayNum ->
                            val date = monthToDraw.atDay(dayNum)
                            val savedShifts = state.shiftsByDate[date].orEmpty()
                            val autoShift = monthShifts[date]
                            val isToday = date == today
                            val isFestivo = ShiftScheduleEngine.isFestivo(date)
                            val dayBuckets = if (savedShifts.isNotEmpty()) {
                                resolveDayServiceBuckets(savedShifts)
                            } else {
                                emptyList()
                            }
                            val nonAssShifts = savedShifts.filterNot { it.isAssistenza }
                            val hasSkippedNonAss = nonAssShifts.any { it.shift.status == ShiftStatus.SALTATA.code }
                            val isFutureScheduled = dayBuckets.isEmpty() && !hasSkippedNonAss && date.isAfter(today) &&
                                (autoShift != null || nonAssShifts.isNotEmpty())
                            val isPastUnassigned = dayBuckets.isEmpty() && !isFutureScheduled &&
                                (nonAssShifts.isNotEmpty() || (autoShift != null && !date.isAfter(today)))
                            val primaryColor = when {
                                dayBuckets.isNotEmpty() -> serviceBucketColor(dayBuckets[0], isDarkTheme)
                                isPastUnassigned -> grayColor
                                isFutureScheduled -> futureBgColor
                                isToday -> todayNeutralBg
                                else -> nonShiftCellBg
                            }
                            val secondaryColor = dayBuckets.getOrNull(1)?.let {
                                serviceBucketColor(it, isDarkTheme)
                            }
                            val isShiftDay = dayBuckets.isNotEmpty() || isPastUnassigned || isFutureScheduled
                            val dayTextColor = when {
                                dayBuckets.isNotEmpty() -> Color.White
                                isPastUnassigned -> pastUnassignedTextColor
                                isFestivo -> errorColor
                                else -> onSurfaceColor
                            }
                            val dotColor = if (isToday) {
                                if (dayBuckets.isNotEmpty()) Color.White else primaryThemeColor
                            } else {
                                null
                            }
                            CalendarCellUi(
                                date = date,
                                primaryColor = primaryColor,
                                secondaryColor = secondaryColor,
                                textColor = dayTextColor,
                                dotColor = dotColor,
                                hasBorderByDefault = isToday,
                                isBoldByDefault = isToday || isShiftDay
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (row in 0 until (totalCells / 7)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                for (col in 0..6) {
                                    val cellIdx = row * 7 + col
                                    val dayNum = cellIdx - leadingEmpty + 1
                                    if (dayNum !in 1..daysInMonth) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val cell = cells[dayNum - 1]
                                        val isSelected = cell.date == selectedDate
                                        val borderColor = when {
                                            isSelected -> onSurfaceColor
                                            cell.hasBorderByDefault -> primaryThemeColor
                                            else -> Color.Transparent
                                        }

                                        ShiftColorBox(
                                            primaryColor = cell.primaryColor,
                                            secondaryColor = cell.secondaryColor,
                                            cornerRadius = 8.dp,
                                            onClick = { selectedDate = cell.date },
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .then(
                                                    if (borderColor != Color.Transparent) {
                                                        Modifier.border(
                                                            width = if (isSelected) 2.2.dp else 1.6.dp,
                                                            color = borderColor,
                                                            shape = RoundedCornerShape(8.dp)
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSelected || cell.isBoldByDefault) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                color = cell.textColor
                                            )
                                            if (cell.dotColor != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .padding(bottom = 3.dp)
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(cell.dotColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legenda colori
            item {
                val empty = MaterialTheme.colorScheme.surfaceVariant
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CalLegendDot(
                        color = pastelGridBgColor(ShiftGridCategory.BASE_BLUE, isDarkTheme, empty),
                        label = "Base"
                    )
                    CalLegendDot(
                        color = pastelGridBgColor(ShiftGridCategory.AVANZATA_RED, isDarkTheme, empty),
                        label = "Avanzata"
                    )
                    CalLegendDot(
                        color = pastelGridBgColor(ShiftGridCategory.SECONDARI_GREEN, isDarkTheme, empty),
                        label = "Secondari"
                    )
                    CalLegendDot(
                        color = pastelGridBgColor(ShiftGridCategory.ASSISTENZA_VIOLET, isDarkTheme, empty),
                        label = "Assistenza"
                    )
                    CalLegendDot(
                        color = if (isDarkTheme) ColorFutureShiftDark else ColorFutureShift,
                        label = "Futura"
                    )
                    CalLegendDot(
                        color = pastelGridBgColor(ShiftGridCategory.GRAY_UNASSIGNED_OR_ABSENT, isDarkTheme, empty),
                        label = "Ass./N.S."
                    )
                }
            }

            // Dettaglio giorno selezionato
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(cvSpring())
                ) {
                    AnimatedContent(
                        targetState = selectedDate,
                        transitionSpec = {
                            (fadeIn(tween(220, easing = CvMotionEasing)) +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(220, easing = CvMotionEasing))) togetherWith
                                fadeOut(tween(130))
                        },
                        label = "calDayDetailAnim"
                    ) { day ->
                        val savedForDay = state.shiftsByDate[day].orEmpty()
                        val autoShift = ShiftScheduleEngine.scheduledShiftForDate(day, state.settings.squadNumber)

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = day.format(selectedDayFmt).replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            if (savedForDay.isNotEmpty()) {
                                savedForDay.forEach { bundle ->
                                    if (bundle.isAssistenza) {
                                        val stCode = bundle.orderedStations.firstOrNull()?.stationCode.orEmpty()
                                        val assAccent = serviceBucketColor(ServiceBucket.ASSISTENZA, isDarkTheme)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = assAccent.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                                            border = BorderStroke(1.dp, assAccent.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = assAccent
                                                    ) {
                                                        Text(
                                                            text = "Assistenza",
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = bundle.eventName.ifBlank { "Assistenza sanitaria" },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                val locPart = if (bundle.eventLocation.isNotBlank()) " • ${bundle.eventLocation}" else ""
                                                Text(
                                                    text = "${bundle.shift.startTime} – ${bundle.shift.endTime}" +
                                                        (if (stCode.isNotBlank()) " • Postazione $stCode" else "") +
                                                        locPart,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Button(onClick = { onOpenSavedShift(bundle.shift.id) }) {
                                                    Text("Apri dettaglio")
                                                }
                                            }
                                        }
                                    } else {
                                        val status = ShiftStatus.fromCode(bundle.shift.status)
                                        val statusText = when (status) {
                                            ShiftStatus.COMPLETATA -> "Presente"
                                            ShiftStatus.SALTATA -> "Assente"
                                            ShiftStatus.PROGRAMMATA -> "Programmata"
                                        }
                                        val kindText = ShiftKind.fromCode(bundle.shift.kind).label
                                        val squadText = if (bundle.shift.supportSquad.isNotBlank()) {
                                            " • ${bundle.shift.supportSquad}"
                                        } else {
                                            ""
                                        }
                                        val hasDetails = bundle.stations.isNotEmpty() || bundle.interventions.isNotEmpty()
                                        val firstDayBucket = remember(bundle) {
                                            resolveDayServiceBuckets(listOf(bundle)).firstOrNull()
                                        }
                                        val shiftAccent = firstDayBucket
                                            ?.let { serviceBucketColor(it, isDarkTheme) }
                                            ?: MaterialTheme.colorScheme.primary
                                        val shiftBadgeTextColor = if (firstDayBucket == null) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            Color.White
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = shiftAccent.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                                            border = BorderStroke(1.dp, shiftAccent.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = shiftAccent
                                                    ) {
                                                        Text(
                                                            text = kindText,
                                                            color = shiftBadgeTextColor,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant
                                                    ) {
                                                        Text(
                                                            text = statusText,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Medium,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                val countLabel = if (bundle.isOnlySecondari) {
                                                    "${bundle.secondaryTrips.size} uscite"
                                                } else {
                                                    "${bundle.emergencyInterventions.size} interventi"
                                                }
                                                Text(
                                                    text = "${bundle.shift.startTime} – ${bundle.shift.endTime}$squadText • ${bundle.orderedStations.size} postazioni • $countLabel",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(onClick = { onOpenSavedShift(bundle.shift.id) }) {
                                                        Text("Apri dettaglio")
                                                    }
                                                    if (status == ShiftStatus.SALTATA) {
                                                        OutlinedButton(
                                                            onClick = { onClearSkippedShift(bundle.shift, hasDetails) }
                                                        ) {
                                                            Text("Rimuovi assenza")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (autoShift != null && savedForDay.none { it.shift.kind == autoShift.kind.code }) {
                                val timeFmt = ShiftScheduleEngine.timeFormatter
                                val autoAccent = MaterialTheme.colorScheme.primary
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = autoAccent.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                                    border = BorderStroke(1.dp, autoAccent.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = autoAccent
                                            ) {
                                                Text(
                                                    text = "Turnazione",
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = autoShift.kind.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            text = "Orario ufficiale: ${autoShift.startTime.format(timeFmt)} – ${autoShift.endTime.format(timeFmt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    onOpenOrCreateScheduled(
                                                        day,
                                                        autoShift.kind,
                                                        autoShift.startTime,
                                                        autoShift.endTime
                                                    )
                                                }
                                            ) {
                                                Text("Segna postazione")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onMarkNightSkipped(
                                                        day,
                                                        autoShift.kind,
                                                        autoShift.startTime,
                                                        autoShift.endTime
                                                    )
                                                }
                                            ) {
                                                Text("Segna assente")
                                            }
                                        }
                                    }
                                }
                            }

                            if (savedForDay.isEmpty() && autoShift == null) {
                                val nightSquad = ShiftScheduleEngine.nightSquadOnDate(day)
                                val turnInfo = if (day.dayOfWeek == DayOfWeek.SATURDAY) {
                                    "In turno: Squadra del sabato (diurna) • Squadra $nightSquad (notturna)"
                                } else {
                                    "In turno: Squadra $nightSquad"
                                }
                                Text(
                                    text = turnInfo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { addDialogInitialKind = ShiftKind.FESTIVA_DIURNA },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("+ Festivo")
                                }
                                OutlinedButton(
                                    onClick = { addDialogInitialKind = ShiftKind.SUPPORTO },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("+ Supporto")
                                }
                            }
                            OutlinedButton(
                                onClick = { showAssistenzaDialog = true },
                                border = BorderStroke(1.dp, ColorAssistenzaViolet),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "+ Assistenza sanitaria (evento)",
                                    color = ColorAssistenzaViolet
                                )
                            }
                        }
                    }
                }
            }
        }

    addDialogInitialKind?.let { initialKind ->
        AddFestiveOrSupportDialog(
            date = selectedDate,
            initialKind = initialKind,
            onDismiss = { addDialogInitialKind = null },
            onConfirm = { kind, start, end, supportSquad ->
                addDialogInitialKind = null
                onCreateExtraShift(selectedDate, kind, start, end, supportSquad)
            }
        )
    }

    if (showAssistenzaDialog) {
        AddAssistenzaDialog(
            date = selectedDate,
            onDismiss = { showAssistenzaDialog = false },
            onConfirm = { eventName, location, postazione, start, end ->
                showAssistenzaDialog = false
                onCreateAssistenza(selectedDate, eventName, location, postazione, start, end)
            }
        )
    }
}

@Composable
private fun CalLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddFestiveOrSupportDialog(
    date: LocalDate,
    initialKind: ShiftKind,
    onDismiss: () -> Unit,
    onConfirm: (ShiftKind, LocalTime, LocalTime, String) -> Unit
) {
    val timeFmt = ShiftScheduleEngine.timeFormatter
    val defaultNight = remember(date) { ShiftScheduleEngine.calculateNightShiftHours(date) }

    var selectedKind by remember(initialKind) { mutableStateOf(initialKind) }
    var selectedSquadNumber by remember(date) { mutableStateOf(ShiftScheduleEngine.nightSquadOnDate(date)) }
    var startText by remember(initialKind, date) {
        mutableStateOf(
            if (initialKind == ShiftKind.FESTIVA_DIURNA) "08:00"
            else defaultNight.first.format(timeFmt)
        )
    }
    var endText by remember(initialKind, date) {
        mutableStateOf(
            if (initialKind == ShiftKind.FESTIVA_DIURNA) "19:00"
            else defaultNight.second.format(timeFmt)
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aggiungi guardia (${date.format(ShiftScheduleEngine.dateFormatterIt)})") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedKind == ShiftKind.FESTIVA_DIURNA,
                        onClick = {
                            selectedKind = ShiftKind.FESTIVA_DIURNA
                            startText = "08:00"
                            endText = "19:00"
                        },
                        label = { Text("Festiva diurna") }
                    )
                    FilterChip(
                        selected = selectedKind == ShiftKind.SUPPORTO,
                        onClick = {
                            selectedKind = ShiftKind.SUPPORTO
                            val (s, e) = if (ShiftScheduleEngine.isSaturdaySquad(selectedSquadNumber)) {
                                ShiftScheduleEngine.calculateSaturdayShiftHours(date)
                            } else {
                                defaultNight
                            }
                            startText = s.format(timeFmt)
                            endText = e.format(timeFmt)
                        },
                        label = { Text("Supporto squadra") }
                    )
                }

                if (selectedKind == ShiftKind.SUPPORTO) {
                    Text(
                        text = "Quale squadra supporti?",
                        style = MaterialTheme.typography.labelMedium
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShiftScheduleEngine.ALL_SQUADS.forEach { sq ->
                            FilterChip(
                                selected = selectedSquadNumber == sq,
                                onClick = {
                                    selectedSquadNumber = sq
                                    val (s, e) = if (ShiftScheduleEngine.isSaturdaySquad(sq)) {
                                        ShiftScheduleEngine.calculateSaturdayShiftHours(date)
                                    } else {
                                        defaultNight
                                    }
                                    startText = s.format(timeFmt)
                                    endText = e.format(timeFmt)
                                },
                                label = { Text(ShiftScheduleEngine.squadShortLabel(sq)) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it; errorMsg = null },
                        label = { Text("Inizio (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it; errorMsg = null },
                        label = { Text("Fine (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val s = runCatching { LocalTime.parse(startText.trim(), timeFmt) }.getOrNull()
                    val e = runCatching { LocalTime.parse(endText.trim(), timeFmt) }.getOrNull()
                    if (s == null || e == null) {
                        errorMsg = "Inserisci gli orari nel formato HH:mm (es. 08:00)"
                    } else {
                        val squadLabel = if (selectedKind == ShiftKind.SUPPORTO) {
                            ShiftScheduleEngine.squadLabel(selectedSquadNumber)
                        } else {
                            ""
                        }
                        onConfirm(selectedKind, s, e, squadLabel)
                    }
                }
            ) {
                Text("Crea guardia")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAssistenzaDialog(
    date: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, LocalTime, LocalTime) -> Unit
) {
    val timeFmt = ShiftScheduleEngine.timeFormatter
    var eventName by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var selectedStation by remember { mutableStateOf(CvTorinoCatalog.assistenzaStations.first()) }
    var startText by remember { mutableStateOf("08:00") }
    var endText by remember { mutableStateOf("18:00") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuova assistenza (${date.format(ShiftScheduleEngine.dateFormatterIt)})") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = eventName,
                    onValueChange = { eventName = it; errorMsg = null },
                    label = { Text("Evento") },
                    placeholder = { Text("es. Concerto, Maratona, Partita") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Luogo (opzionale)") },
                    placeholder = { Text("es. Stadio Olimpico, Piazza Castello") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Postazione",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CvTorinoCatalog.assistenzaStations.forEach { st ->
                        FilterChip(
                            selected = selectedStation == st,
                            onClick = { selectedStation = st },
                            label = { Text(st) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it; errorMsg = null },
                        label = { Text("Inizio (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it; errorMsg = null },
                        label = { Text("Fine (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val s = runCatching { LocalTime.parse(startText.trim(), timeFmt) }.getOrNull()
                    val e = runCatching { LocalTime.parse(endText.trim(), timeFmt) }.getOrNull()
                    when {
                        eventName.isBlank() -> errorMsg = "Inserisci il nome dell'evento"
                        s == null || e == null -> errorMsg = "Inserisci gli orari nel formato HH:mm (es. 08:00)"
                        else -> onConfirm(eventName.trim(), location.trim(), selectedStation, s, e)
                    }
                }
            ) {
                Text("Salva assistenza")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}
