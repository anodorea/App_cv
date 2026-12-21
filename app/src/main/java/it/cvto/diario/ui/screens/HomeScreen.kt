package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.export.ReportExportBuilder
import it.cvto.diario.data.profile.ProfilePhotoHelper
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.ui.components.ContributionGridCard
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.ShiftColorBox
import it.cvto.diario.ui.components.cvSpring
import it.cvto.diario.ui.components.resolveDayServiceBuckets
import it.cvto.diario.ui.theme.ColorAssistenzaViolet
import it.cvto.diario.ui.theme.ColorAssistenzaVioletDark
import it.cvto.diario.ui.theme.ColorAvanzataRed
import it.cvto.diario.ui.theme.ColorBaseBlue
import it.cvto.diario.ui.theme.ColorGrayShift
import it.cvto.diario.ui.theme.ColorGrayShiftDark
import it.cvto.diario.ui.theme.ColorSecondariGreen
import it.cvto.diario.ui.theme.CvVioletBadgeDark
import it.cvto.diario.ui.theme.CvVioletContainer
import it.cvto.diario.ui.theme.CvVioletContainerDark
import it.cvto.diario.ui.theme.CvVioletOnBadgeDark
import it.cvto.diario.ui.theme.CvVioletOnContainer
import it.cvto.diario.ui.theme.CvVioletOnContainerDark
import it.cvto.diario.ui.theme.serviceBucketColor
import it.cvto.diario.ui.theme.severityBgColor
import it.cvto.diario.ui.theme.severityContentColor
import it.cvto.diario.ui.theme.vehicleColorFromCode
import it.cvto.diario.ui.viewmodel.DiarioUiState
import it.cvto.diario.ui.viewmodel.NextAssistenzaUi
import it.cvto.diario.ui.viewmodel.NextShiftUi
import it.cvto.diario.ui.viewmodel.TppProgressUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    onOpenTpp: () -> Unit = onOpenSettings,
    modifier: Modifier = Modifier
) {
    val today = state.currentDate
    val pagerScope = rememberCoroutineScope()
    var avatarBitmap by remember(state.settings.profilePhotoPath) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }
    LaunchedEffect(state.settings.profilePhotoPath) {
        val path = state.settings.profilePhotoPath
        avatarBitmap = if (path.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ProfilePhotoHelper.decodeAvatarBitmap(path, maxSize = 160)
            }
        }
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 20.dp,
            end = 16.dp,
            bottom = 94.dp + navBarBottom
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "Croce Verde Torino",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val greeting = if (state.settings.userName.isBlank()) {
                        "Ciao"
                    } else {
                        "Ciao ${state.settings.userName}"
                    }
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(onClick = onToggleDarkTheme) {
                        AnimatedContent(
                            targetState = isDarkTheme,
                            transitionSpec = {
                                (fadeIn(tween(240, easing = CvMotionEasing)) +
                                    scaleIn(initialScale = 0.7f, animationSpec = tween(240, easing = CvMotionEasing))) togetherWith
                                    (fadeOut(tween(180)) + scaleOut(targetScale = 0.7f, animationSpec = tween(180)))
                            },
                            label = "homeThemeIconAnim"
                        ) { dark ->
                            Icon(
                                imageVector = if (dark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Cambia tema chiaro/scuro"
                            )
                        }
                    }
                    val currentAvatar = avatarBitmap
                    if (currentAvatar != null) {
                        Surface(
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clip(CircleShape)
                                .clickable(onClick = onOpenSettings)
                        ) {
                            Image(
                                bitmap = currentAvatar.asImageBitmap(),
                                contentDescription = "Impostazioni",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        FilledTonalIconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Impostazioni"
                            )
                        }
                    }
                }
            }
        }

        val nextShift = state.nextShift
        val nextAssistenza = state.nextAssistenza
        if (nextShift != null && nextAssistenza != null) {
            item(key = "next_shift_carousel") {
                val cardPagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
                var page0HeightPx by remember { mutableIntStateOf(0) }
                var page1HeightPx by remember { mutableIntStateOf(0) }
                val density = LocalDensity.current
                val matchedMinHeight = with(density) { maxOf(page0HeightPx, page1HeightPx).toDp() }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalPager(
                        state = cardPagerState,
                        pageSpacing = 12.dp,
                        beyondViewportPageCount = 1,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        if (page == 0) {
                            NextShiftCard(
                                nextShift = nextShift,
                                today = today,
                                minHeight = matchedMinHeight,
                                onContentHeightPx = { page0HeightPx = it },
                                onClickOpen = {
                                    val saved = nextShift.savedShift
                                    if (saved != null) {
                                        onOpenSavedShift(saved.shift.id)
                                    } else {
                                        onOpenOrCreateScheduled(
                                            nextShift.date,
                                            nextShift.kind,
                                            nextShift.startTime,
                                            nextShift.endTime
                                        )
                                    }
                                },
                                onClickQuickAdd = {
                                    val saved = nextShift.savedShift
                                    if (saved != null) {
                                        onQuickAddIntervention(saved.shift.id)
                                    }
                                },
                                onClickQuickAddSecondary = {
                                    val saved = nextShift.savedShift
                                    if (saved != null) {
                                        onQuickAddSecondaryTrip(saved.shift.id)
                                    }
                                }
                            )
                        } else {
                            NextAssistenzaCard(
                                nextAssistenza = nextAssistenza,
                                today = today,
                                isDarkTheme = isDarkTheme,
                                minHeight = matchedMinHeight,
                                onContentHeightPx = { page1HeightPx = it },
                                onClickOpen = { onOpenSavedShift(nextAssistenza.shiftId) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val activeColor = if (cardPagerState.currentPage == 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        if (isDarkTheme) CvVioletBadgeDark else ColorAssistenzaViolet
                    }
                    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(2) { idx ->
                            val isActive = cardPagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .size(if (isActive) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) activeColor else inactiveColor)
                                    .clickable {
                                        pagerScope.launch {
                                            cardPagerState.animateScrollToPage(
                                                page = idx,
                                                animationSpec = tween(280, easing = CvMotionEasing)
                                            )
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        } else if (nextShift != null) {
            item(key = "next_shift_single") {
                NextShiftCard(
                    nextShift = nextShift,
                    today = today,
                    onClickOpen = {
                        val saved = nextShift.savedShift
                        if (saved != null) {
                            onOpenSavedShift(saved.shift.id)
                        } else {
                            onOpenOrCreateScheduled(
                                nextShift.date,
                                nextShift.kind,
                                nextShift.startTime,
                                nextShift.endTime
                            )
                        }
                    },
                    onClickQuickAdd = {
                        val saved = nextShift.savedShift
                        if (saved != null) {
                            onQuickAddIntervention(saved.shift.id)
                        }
                    },
                    onClickQuickAddSecondary = {
                        val saved = nextShift.savedShift
                        if (saved != null) {
                            onQuickAddSecondaryTrip(saved.shift.id)
                        }
                    }
                )
            }
        } else if (nextAssistenza != null) {
            item(key = "next_assistenza_single") {
                NextAssistenzaCard(
                    nextAssistenza = nextAssistenza,
                    today = today,
                    isDarkTheme = isDarkTheme,
                    onClickOpen = { onOpenSavedShift(nextAssistenza.shiftId) }
                )
            }
        }

        val isInGuardiaNow = state.nextShift?.isInProgress == true

        if (isInGuardiaNow) {
            item(key = "in_guardia_tiles") {
                state.nextShift?.let { activeShift ->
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

            item(key = "codici_ref") {
                CodiciReferenceTile(onClick = onOpenCodiciReference)
            }

            item(key = "summary_section") {
                HomeSummarySection(
                    state = state,
                    today = today,
                    isDarkTheme = isDarkTheme,
                    onOpenSavedShift = onOpenSavedShift,
                    onOpenOrCreateScheduled = onOpenOrCreateScheduled,
                    onOpenStats = onOpenStats
                )
            }
        } else {
            item(key = "summary_section") {
                HomeSummarySection(
                    state = state,
                    today = today,
                    isDarkTheme = isDarkTheme,
                    onOpenSavedShift = onOpenSavedShift,
                    onOpenOrCreateScheduled = onOpenOrCreateScheduled,
                    onOpenStats = onOpenStats
                )
            }

            item(key = "codici_ref") {
                CodiciReferenceTile(onClick = onOpenCodiciReference)
            }
        }

        if (VolontarioRole.fromCode(state.settings.defaultRole) == VolontarioRole.TPP) {
            item(key = "home_tpp_progress") {
                HomeTppProgressTile(
                    tpp = state.tppProgress,
                    onClick = onOpenTpp
                )
            }
        }
    }
}

@Composable
private fun HomeSummarySection(
    state: DiarioUiState,
    today: LocalDate,
    isDarkTheme: Boolean,
    onOpenSavedShift: (Long) -> Unit,
    onOpenOrCreateScheduled: (LocalDate, ShiftKind, LocalTime, LocalTime) -> Unit,
    onOpenStats: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        ContributionGridCard(
            shiftsByDate = state.shiftsByDate,
            squadNumber = state.settings.squadNumber,
            period = state.settings.homeSummaryPeriod,
            isDarkTheme = isDarkTheme,
            today = today,
            onOpenSavedShift = onOpenSavedShift,
            onOpenOrCreateScheduled = onOpenOrCreateScheduled
        )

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
                            "${state.stats.secondariCount} secondari • ${state.settings.homeSummaryPeriod.label}"
                        } else {
                            state.settings.homeSummaryPeriod.label
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatPillCard(
                title = "Interventi 118",
                value = state.stats.totalInterventions.toString(),
                subtitle = state.settings.homeSummaryPeriod.label,
                onClick = onOpenStats,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HomeTppProgressTile(
    tpp: TppProgressUi,
    onClick: () -> Unit
) {
    val extraNote = if (tpp.extraHours > 0) " + ${tpp.extraHours}h pregresse" else ""
    val statusText = when {
        tpp.overTargetMinutes > 0L ->
            "Minimo 100h superato (+${ReportExportBuilder.formatDurationMinutes(tpp.overTargetMinutes)})"
        tpp.isCompleted -> "Minimo 100h raggiunto ✓"
        else -> "Mancano ${ReportExportBuilder.formatDurationMinutes(tpp.remainingMinutes)}"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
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
                    text = "Tirocinio TPP",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${tpp.totalHoursFormatted} / ${tpp.targetHours}h",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { tpp.progressFraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Text(
                text = "${tpp.countedShifts} guardie$extraNote • $statusText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CodiciReferenceTile(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                    text = "Patologie (Tab. A/B), prestazioni, dinamiche, località e parametri vitali →",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    minHeight: Dp = 0.dp,
    onContentHeightPx: ((Int) -> Unit)? = null,
    onClickOpen: () -> Unit,
    onClickQuickAdd: () -> Unit,
    onClickQuickAddSecondary: () -> Unit
) {
    val italianLocale = remember { Locale("it", "IT") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE dd MMMM yyyy", italianLocale) }
    val timeFmt = ShiftScheduleEngine.timeFormatter

    val daysDiff = ChronoUnit.DAYS.between(today, nextShift.date)
    val remainingShort = NextShiftResolver.formatRemaining(nextShift.remainingMinutes)
    val countdownText = when {
        nextShift.isInProgress -> remainingShort
        daysDiff == 0L -> "OGGI"
        daysDiff == 1L -> "DOMANI"
        daysDiff < 0L -> "IN CORSO"
        else -> "TRA $daysDiff GIORNI"
    }

    Card(
        onClick = onClickOpen,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .animateContentSize(cvSpring())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onContentHeightPx != null) {
                        Modifier.onSizeChanged { onContentHeightPx(it.height) }
                    } else {
                        Modifier
                    }
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (nextShift.isInProgress) "IN GUARDIA" else "PROSSIMA GUARDIA",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (nextShift.isInProgress) ColorSecondariGreen else MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = countdownText,
                        color = if (nextShift.isInProgress) Color.White else MaterialTheme.colorScheme.onPrimary,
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
                val endLabel = nextShift.endTime.format(timeFmt)
                Text(
                    text = if (nextShift.isInProgress) {
                        "Fine alle $endLabel"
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
                                            modifier = Modifier.size(14.dp)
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

            val saved = nextShift.savedShift
            val onlySecondari = saved?.isOnlySecondari == true
            if (nextShift.isInProgress) {
                Spacer(modifier = Modifier.height(12.dp))
                if (saved != null && stations.isNotEmpty() && !onlySecondari) {
                    Button(
                        onClick = onClickQuickAdd,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Aggiungi intervento")
                    }
                } else if (saved != null && onlySecondari) {
                    Button(
                        onClick = onClickQuickAddSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Aggiungi uscita")
                    }
                } else {
                    Button(
                        onClick = onClickOpen,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Scegli prima la postazione")
                    }
                }
            } else if (saved == null || stations.isEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onClickOpen,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apri e segna postazione")
                }
            }
        }
    }
}

@Composable
private fun NextAssistenzaCard(
    nextAssistenza: NextAssistenzaUi,
    today: LocalDate,
    isDarkTheme: Boolean,
    minHeight: Dp = 0.dp,
    onContentHeightPx: ((Int) -> Unit)? = null,
    onClickOpen: () -> Unit
) {
    val italianLocale = remember { Locale("it", "IT") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE dd MMMM yyyy", italianLocale) }
    val timeFmt = ShiftScheduleEngine.timeFormatter

    val daysDiff = ChronoUnit.DAYS.between(today, nextAssistenza.date)
    val remainingShort = NextShiftResolver.formatRemaining(nextAssistenza.remainingMinutes)
    val countdownText = when {
        nextAssistenza.isInProgress -> remainingShort
        daysDiff == 0L -> "OGGI"
        daysDiff == 1L -> "DOMANI"
        daysDiff < 0L -> "IN CORSO"
        else -> "TRA $daysDiff GIORNI"
    }

    val containerCol = if (isDarkTheme) CvVioletContainerDark else CvVioletContainer
    val onContainerCol = if (isDarkTheme) CvVioletOnContainerDark else CvVioletOnContainer
    val badgeBg = when {
        nextAssistenza.isInProgress -> ColorSecondariGreen
        isDarkTheme -> CvVioletBadgeDark
        else -> ColorAssistenzaViolet
    }
    val badgeFg = when {
        nextAssistenza.isInProgress -> Color.White
        isDarkTheme -> CvVioletOnBadgeDark
        else -> Color.White
    }
    val chipBg = if (isDarkTheme) ColorAssistenzaVioletDark else ColorAssistenzaViolet

    Card(
        onClick = onClickOpen,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerCol),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .animateContentSize(cvSpring())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onContentHeightPx != null) {
                        Modifier.onSizeChanged { onContentHeightPx(it.height) }
                    } else {
                        Modifier
                    }
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (nextAssistenza.isInProgress) "IN ASSISTENZA" else "PROSSIMA ASSISTENZA",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainerCol
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = countdownText,
                        color = badgeFg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = nextAssistenza.date.format(dateFmt).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = onContainerCol
            )
            Text(
                text = nextAssistenza.eventName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = onContainerCol
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = onContainerCol
                )
                Spacer(modifier = Modifier.width(6.dp))
                val officialRange = "${nextAssistenza.startTime.format(timeFmt)} – ${nextAssistenza.endTime.format(timeFmt)}"
                val endLabel = nextAssistenza.endTime.format(timeFmt)
                Text(
                    text = if (nextAssistenza.isInProgress) {
                        "Fine alle $endLabel"
                    } else {
                        officialRange
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = onContainerCol
                )
            }

            if (nextAssistenza.location.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = onContainerCol,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = nextAssistenza.location,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onContainerCol
                    )
                }
            }

            if (nextAssistenza.stationCode.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = chipBg
                ) {
                    Text(
                        text = "Postazione ${nextAssistenza.stationCode}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
    val onlySecondari = remember(saved) { saved?.isOnlySecondari == true }
    val emergIvs = remember(saved) { saved?.emergencyInterventions.orEmpty() }
    val secTrips = remember(saved) { saved?.secondaryTrips.orEmpty() }
    val stations = remember(saved) { saved?.orderedStations.orEmpty() }

    val grayColor = if (isDarkTheme) ColorGrayShiftDark else ColorGrayShift
    val buckets = remember(saved) { saved?.let { resolveDayServiceBuckets(listOf(it)) }.orEmpty() }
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
                    text = "Interventi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onlySecondari) {
                    Text(
                        text = "${secTrips.size}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = ColorSecondariGreen
                    )
                    Text(
                        text = "Trasporti secondari",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "${emergIvs.size}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val nonZeroSevs = remember(emergIvs) {
                        listOf(
                            SeverityCode.ROSSO,
                            SeverityCode.GIALLO,
                            SeverityCode.VERDE,
                            SeverityCode.BIANCO
                        ).mapNotNull { sev ->
                            val cnt = emergIvs.count { SeverityCode.fromCode(it.severity) == sev }
                            if (cnt > 0) sev to cnt else null
                        }
                    }
                    if (nonZeroSevs.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            nonZeroSevs.forEach { (sev, cnt) ->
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
                    }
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
                    Text(
                        text = "Postazione",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Da scegliere",
                        style = MaterialTheme.typography.labelMedium,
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
                    Text(
                        text = "Postazione",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stations.joinToString(" / ") { it.stationCode },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val first = stations.first()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = vehicleColorFromCode(first.vehicleType)
                        ) {
                            Text(
                                text = first.vehicleType,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "${first.location}${if (first.checklistDone) " ✓" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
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
