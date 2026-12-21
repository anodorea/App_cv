package it.cvto.diario

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import it.cvto.diario.data.db.InterventionEntity
import it.cvto.diario.navigation.AppRoute
import it.cvto.diario.ui.components.CvBottomBar
import it.cvto.diario.ui.components.CvBottomNavItem
import it.cvto.diario.ui.screens.CalendarScreen
import it.cvto.diario.ui.screens.CodiciReferenceScreen
import it.cvto.diario.ui.screens.GearTrackerScreen
import it.cvto.diario.ui.screens.HomeScreen
import it.cvto.diario.ui.screens.InfoScreen
import it.cvto.diario.ui.screens.InterventionFormScreen
import it.cvto.diario.ui.screens.OnboardingScreen
import it.cvto.diario.ui.screens.ProfileScreen
import it.cvto.diario.ui.screens.SettingsScreen
import it.cvto.diario.ui.screens.ShiftDetailScreen
import it.cvto.diario.ui.screens.StatsScreen
import it.cvto.diario.ui.screens.TppScreen
import it.cvto.diario.ui.screens.WalletScreen
import it.cvto.diario.ui.theme.DiarioCvTheme
import it.cvto.diario.ui.viewmodel.AppThemeMode
import it.cvto.diario.ui.viewmodel.DiarioViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun CvDiarioApp(viewModel: DiarioViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (uiState.settings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !isDarkTheme
        controller.isAppearanceLightNavigationBars = !isDarkTheme
    }

    DiarioCvTheme(darkTheme = isDarkTheme) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
        val coroutineScope = rememberCoroutineScope()

        val rootGraphicsLayer = rememberGraphicsLayer()
        var captureSnapshot by remember { mutableStateOf(false) }
        var themeSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
        val snapshotAlpha = remember { Animatable(0f) }
        var themeAnimJob by remember { mutableStateOf<Job?>(null) }

        var isOpeningShift by remember { mutableStateOf(false) }

        fun safePopBackStack(entry: NavBackStackEntry) {
            if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                navController.popBackStack()
            }
        }

        fun switchThemeSmoothly(newMode: AppThemeMode) {
            val willBeDark = when (newMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
            }
            if (willBeDark == isDarkTheme) {
                viewModel.updateThemeMode(newMode)
                return
            }
            themeAnimJob?.cancel()
            themeSnapshot = null
            themeAnimJob = coroutineScope.launch {
                try {
                    val bmp = try {
                        captureSnapshot = true
                        withFrameNanos { }
                        runCatching { rootGraphicsLayer.toImageBitmap() }.getOrNull()
                    } finally {
                        captureSnapshot = false
                    }
                    if (bmp != null) {
                        themeSnapshot = bmp
                        snapshotAlpha.snapTo(1f)
                    }
                    viewModel.updateThemeMode(newMode)
                    if (bmp != null) {
                        withFrameNanos { }
                        snapshotAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(240, easing = FastOutSlowInEasing)
                        )
                    }
                } finally {
                    themeSnapshot = null
                }
            }
        }

        val showBottomBar = currentRoute == AppRoute.Home.route
        val canPopPagerBack by remember(showBottomBar) {
            derivedStateOf { showBottomBar && pagerState.currentPage != 0 }
        }
        val activeBottomRoute by remember {
            derivedStateOf {
                when (pagerState.targetPage) {
                    1 -> AppRoute.Calendar.route
                    2 -> AppRoute.Stats.route
                    else -> AppRoute.Home.route
                }
            }
        }

        BackHandler(enabled = canPopPagerBack) {
            coroutineScope.launch {
                pagerState.animateScrollToPage(
                    page = 0,
                    animationSpec = tween(360, easing = FastOutSlowInEasing)
                )
            }
        }

        val bottomItems = remember {
            listOf(
                CvBottomNavItem(AppRoute.Home.route, "Home", Icons.Default.Home),
                CvBottomNavItem(AppRoute.Calendar.route, "Calendario", Icons.Default.CalendarMonth),
                CvBottomNavItem(AppRoute.Stats.route, "Statistiche", Icons.Default.BarChart)
            )
        }

        val startDestination = remember {
            if (uiState.settings.onboardingCompleted) AppRoute.Home.route else AppRoute.Onboarding.route
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        if (captureSnapshot) {
                            rootGraphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(rootGraphicsLayer)
                        } else {
                            drawContent()
                        }
                    },
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { it } +
                            fadeIn(tween(220, easing = FastOutSlowInEasing))
                    },
                    exitTransition = {
                        slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { -it / 3 } +
                            fadeOut(tween(320, easing = FastOutSlowInEasing), targetAlpha = 0.75f)
                    },
                    popEnterTransition = {
                        slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it / 3 } +
                            fadeIn(tween(300, easing = FastOutSlowInEasing), initialAlpha = 0.75f)
                    },
                    popExitTransition = {
                        slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { it } +
                            fadeOut(tween(240, easing = FastOutSlowInEasing))
                    }
                ) {
                    composable(AppRoute.Onboarding.route) {
                        ScreenContainer(reserveBottomBar = false) {
                            OnboardingScreen(
                                onComplete = { name, squad, role ->
                                    viewModel.completeOnboarding(name, squad, role)
                                    navController.navigate(AppRoute.Home.route) {
                                        popUpTo(AppRoute.Onboarding.route) { inclusive = true }
                                    }
                                },
                                onImportBackup = viewModel::importBackupJson,
                                onImportedSuccess = {
                                    navController.navigate(AppRoute.Home.route) {
                                        popUpTo(AppRoute.Onboarding.route) { inclusive = true }
                                    }
                                }
                            )
                        }
                    }

                    composable(AppRoute.Home.route) {
                        ScreenContainer(reserveBottomBar = true) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                when (page) {
                                    0 -> HomeScreen(
                                        state = uiState,
                                        isDarkTheme = isDarkTheme,
                                        onToggleDarkTheme = {
                                            switchThemeSmoothly(
                                                if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
                                            )
                                        },
                                        onOpenSavedShift = { shiftId ->
                                            navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                                        },
                                        onQuickAddIntervention = { shiftId ->
                                            navController.navigate(AppRoute.InterventionForm.buildNew(shiftId))
                                        },
                                        onQuickAddSecondaryTrip = viewModel::addSecondaryTrip,
                                        onOpenOrCreateScheduled = { date, kind, start, end ->
                                            if (!isOpeningShift) {
                                                isOpeningShift = true
                                                viewModel.openOrCreateScheduledShift(date, kind, start, end) { shiftId ->
                                                    isOpeningShift = false
                                                    navController.navigate(AppRoute.ShiftDetail.build(shiftId)) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }
                                        },
                                        onOpenCodiciReference = {
                                            navController.navigate(AppRoute.CodiciReference.route)
                                        },
                                        onOpenStats = {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(
                                                    page = 2,
                                                    animationSpec = tween(360, easing = FastOutSlowInEasing)
                                                )
                                            }
                                        },
                                        onOpenSettings = {
                                            navController.navigate(AppRoute.Settings.route)
                                        },
                                        onOpenTpp = {
                                            navController.navigate(AppRoute.Tpp.route)
                                        }
                                    )

                                    1 -> CalendarScreen(
                                        state = uiState,
                                        isDarkTheme = isDarkTheme,
                                        onOpenSavedShift = { shiftId ->
                                            navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                                        },
                                        onOpenOrCreateScheduled = { date, kind, start, end ->
                                            if (!isOpeningShift) {
                                                isOpeningShift = true
                                                viewModel.openOrCreateScheduledShift(date, kind, start, end) { shiftId ->
                                                    isOpeningShift = false
                                                    navController.navigate(AppRoute.ShiftDetail.build(shiftId)) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }
                                        },
                                        onCreateExtraShift = { date, kind, start, end, supportSquad ->
                                            if (!isOpeningShift) {
                                                isOpeningShift = true
                                                viewModel.createShift(date, kind, start, end, supportSquad) { shiftId ->
                                                    isOpeningShift = false
                                                    navController.navigate(AppRoute.ShiftDetail.build(shiftId)) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }
                                        },
                                        onCreateAssistenza = { date, eventName, location, postazione, start, end ->
                                            if (!isOpeningShift) {
                                                isOpeningShift = true
                                                viewModel.createAssistenza(date, eventName, location, postazione, start, end) { shiftId ->
                                                    isOpeningShift = false
                                                    navController.navigate(AppRoute.ShiftDetail.build(shiftId)) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }
                                        },
                                        onMarkNightSkipped = { date, kind, start, end ->
                                            viewModel.markScheduledNightSkipped(date, kind, start, end)
                                        },
                                        onClearSkippedShift = { shift, hasDetails ->
                                            viewModel.clearSkippedShift(shift, hasDetails)
                                        }
                                    )

                                    else -> StatsScreen(
                                        allShifts = uiState.allShifts,
                                        customEquipment = uiState.customEquipment,
                                        settings = uiState.settings,
                                        tppProgress = uiState.tppProgress,
                                        isDarkTheme = isDarkTheme
                                    )
                                }
                            }
                        }
                    }

                    composable(route = AppRoute.Wallet.route) { entry ->
                        ScreenContainer(reserveBottomBar = false) {
                            WalletScreen(
                                cards = uiState.walletCards,
                                onBack = { safePopBackStack(entry) },
                                onSaveCard = viewModel::saveWalletCard,
                                onDeleteCard = viewModel::deleteWalletCard
                            )
                        }
                    }

                    composable(route = AppRoute.Settings.route) { entry ->
                        ScreenContainer(reserveBottomBar = false) {
                            SettingsScreen(
                                state = uiState,
                                onBack = { safePopBackStack(entry) },
                                onUpdateThemeMode = ::switchThemeSmoothly,
                                onUpdateHomeSummaryPeriod = viewModel::updateHomeSummaryPeriod,
                                onUpdatePreShiftNotifications = viewModel::updatePreShiftNotifications,
                                onUpdateExpiryNotifications = viewModel::updateExpiryNotifications,
                                onOpenProfile = { navController.navigate(AppRoute.Profile.route) },
                                onOpenTessere = { navController.navigate(AppRoute.Wallet.route) },
                                onOpenGearTracker = { navController.navigate(AppRoute.GearTracker.route) },
                                onOpenInfo = { navController.navigate(AppRoute.Info.route) },
                                onExportBackup = viewModel::exportBackupJson,
                                onImportBackup = viewModel::importBackupJson,
                                isDarkTheme = isDarkTheme
                            )
                        }
                    }

                    composable(route = AppRoute.Profile.route) { entry ->
                        ScreenContainer(reserveBottomBar = false) {
                            ProfileScreen(
                                state = uiState,
                                onBack = { safePopBackStack(entry) },
                                onUpdateUserName = viewModel::updateUserName,
                                onUpdateProfilePhotoPath = viewModel::updateProfilePhotoPath,
                                onUpdateSquadNumber = viewModel::updateSquadNumber,
                                onUpdateUserRole = viewModel::updateUserRole,
                                onUpdateTppConfig = viewModel::updateTppConfig,
                                onOpenTpp = { navController.navigate(AppRoute.Tpp.route) }
                            )
                        }
                    }

                    composable(route = AppRoute.Tpp.route) { entry ->
                        ScreenContainer(reserveBottomBar = false) {
                            TppScreen(
                                state = uiState,
                                isDarkTheme = isDarkTheme,
                                onBack = { safePopBackStack(entry) },
                                onOpenShift = { shiftId ->
                                    navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                                },
                                onUpdateTppConfig = viewModel::updateTppConfig,
                                onSaveTppEvaluation = viewModel::saveTppEvaluation
                            )
                        }
                    }

                    composable(route = AppRoute.GearTracker.route) { entry ->
                        ScreenContainer(reserveBottomBar = false) {
                            GearTrackerScreen(
                                state = uiState.gearState,
                                onBack = { safePopBackStack(entry) },
                                onToggleChecklistItem = viewModel::toggleGearChecklistItem,
                                onResetChecklist = viewModel::resetGearChecklist,
                                onSaveChecklistItem = viewModel::saveGearChecklistItem,
                                onDeleteChecklistItem = viewModel::deleteGearChecklistItem,
                                onIncrementDpiWash = viewModel::incrementDpiWash,
                                onDecrementDpiWash = viewModel::decrementDpiWash,
                                onToggleDpiNeedsMaintenance = viewModel::toggleDpiNeedsMaintenance,
                                onSaveDpiItem = viewModel::saveDpiItem,
                                onDeleteDpiItem = viewModel::deleteDpiItem
                            )
                        }
                    }

                    composable(route = AppRoute.Info.route) { entry ->
                        ScreenContainer(reserveBottomBar = false) {
                            InfoScreen(
                                onBack = { safePopBackStack(entry) }
                            )
                        }
                    }

                    composable(route = AppRoute.CodiciReference.route) { entry ->
                        ScreenContainer(reserveBottomBar = false) {
                            CodiciReferenceScreen(
                                onBack = { safePopBackStack(entry) }
                            )
                        }
                    }

                    composable(
                        route = AppRoute.ShiftDetail.route,
                        arguments = listOf(navArgument("shiftId") { type = NavType.LongType })
                    ) { entry ->
                        val shiftId = entry.arguments?.getLong("shiftId") ?: return@composable
                        val shiftBundle by remember(shiftId) { viewModel.observeShift(shiftId) }
                            .collectAsStateWithLifecycle(initialValue = null)

                        ScreenContainer(reserveBottomBar = false) {
                            ShiftDetailScreen(
                                bundle = shiftBundle,
                                onBack = { safePopBackStack(entry) },
                                onUpdateShift = viewModel::updateShift,
                                onUpdateAssistenza = viewModel::updateAssistenzaStation,
                                onDeleteShift = { shift ->
                                    viewModel.deleteShift(shift) {
                                        safePopBackStack(entry)
                                    }
                                },
                                onAddPresetStation = { preset, start, end, checklistDone ->
                                    viewModel.addPresetStation(shiftId, preset, start, end, checklistDone)
                                },
                                onToggleStationChecklist = viewModel::toggleStationChecklist,
                                onDeleteStation = viewModel::deleteStation,
                                onNewIntervention = {
                                    navController.navigate(AppRoute.InterventionForm.buildNew(shiftId))
                                },
                                onAddSecondaryTrip = {
                                    viewModel.addSecondaryTrip(shiftId)
                                },
                                onEditIntervention = { ivId ->
                                    navController.navigate(AppRoute.InterventionForm.buildEdit(shiftId, ivId))
                                },
                                onDeleteIntervention = viewModel::deleteIntervention,
                                onSaveTppEvaluation = viewModel::saveTppEvaluation,
                                settings = uiState.settings,
                                tppProgress = uiState.tppProgress,
                                customEquipment = uiState.customEquipment,
                                isDarkTheme = isDarkTheme
                            )
                        }
                    }

                    composable(
                        route = AppRoute.InterventionForm.route,
                        arguments = listOf(
                            navArgument("shiftId") { type = NavType.LongType },
                            navArgument("interventionId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            }
                        )
                    ) { entry ->
                        val shiftId = entry.arguments?.getLong("shiftId") ?: return@composable
                        val interventionId = entry.arguments?.getLong("interventionId") ?: -1L
                        val shiftBundle by remember(shiftId) { viewModel.observeShift(shiftId) }
                            .collectAsStateWithLifecycle(initialValue = null)
                        var existingIntervention by remember(interventionId) {
                            mutableStateOf<InterventionEntity?>(null)
                        }
                        var isLoadingIntervention by remember(interventionId) {
                            mutableStateOf(interventionId > 0L)
                        }

                        LaunchedEffect(interventionId) {
                            if (interventionId > 0L) {
                                isLoadingIntervention = true
                                existingIntervention = viewModel.getIntervention(interventionId)
                            } else {
                                existingIntervention = null
                            }
                            isLoadingIntervention = false
                        }

                        ScreenContainer(reserveBottomBar = false) {
                            if (!isLoadingIntervention) {
                                if (interventionId > 0L && existingIntervention == null) {
                                    LaunchedEffect(interventionId) {
                                        safePopBackStack(entry)
                                    }
                                } else {
                                    InterventionFormScreen(
                                        shiftId = shiftId,
                                        existingIntervention = existingIntervention,
                                        shiftBundle = shiftBundle,
                                        customEquipment = uiState.customEquipment,
                                        onBack = { safePopBackStack(entry) },
                                        onSave = { intervention ->
                                            viewModel.saveIntervention(intervention) {
                                                safePopBackStack(entry)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showBottomBar,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it } +
                        fadeIn(tween(220, easing = FastOutSlowInEasing)),
                    exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it } +
                        fadeOut(tween(160))
                ) {
                    CvBottomBar(
                        items = bottomItems,
                        currentRoute = activeBottomRoute,
                        isDarkTheme = isDarkTheme,
                        onSelect = { route ->
                            val targetIdx = when (route) {
                                AppRoute.Calendar.route -> 1
                                AppRoute.Stats.route -> 2
                                else -> 0
                            }
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(
                                    page = targetIdx,
                                    animationSpec = tween(360, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                    )
                }
            }
            }

            themeSnapshot?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = snapshotAlpha.value }
                )
            }
        }
    }
}

@Composable
private fun ScreenContainer(
    reserveBottomBar: Boolean,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(
                    if (reserveBottomBar) Modifier
                    else Modifier
                        .navigationBarsPadding()
                        .imePadding()
                )
        ) {
            content()
        }
    }
}
