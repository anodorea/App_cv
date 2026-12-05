package it.cvto.diario

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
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
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.screens.CalendarScreen
import it.cvto.diario.ui.screens.CodiciReferenceScreen
import it.cvto.diario.ui.screens.HomeScreen
import it.cvto.diario.ui.screens.InfoScreen
import it.cvto.diario.ui.screens.InterventionFormScreen
import it.cvto.diario.ui.screens.OnboardingScreen
import it.cvto.diario.ui.screens.SettingsScreen
import it.cvto.diario.ui.screens.ShiftDetailScreen
import it.cvto.diario.ui.screens.StatsScreen
import it.cvto.diario.ui.screens.WalletScreen
import it.cvto.diario.ui.theme.DiarioCvTheme
import it.cvto.diario.ui.viewmodel.AppThemeMode
import it.cvto.diario.ui.viewmodel.DiarioViewModel

@Composable
fun CvDiarioApp(viewModel: DiarioViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (uiState.settings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    DiarioCvTheme(darkTheme = isDarkTheme) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val topLevelRoutes = setOf(
            AppRoute.Home.route,
            AppRoute.Calendar.route,
            AppRoute.Stats.route
        )
        val showBottomBar = currentRoute in topLevelRoutes

        val bottomItems = remember {
            listOf(
                CvBottomNavItem(AppRoute.Home.route, "Home", Icons.Default.Home),
                CvBottomNavItem(AppRoute.Calendar.route, "Calendario", Icons.Default.CalendarMonth),
                CvBottomNavItem(AppRoute.Stats.route, "Statistiche", Icons.Default.BarChart)
            )
        }

        val subEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
            slideInHorizontally(tween(300, easing = CvMotionEasing)) { it / 5 } +
                fadeIn(tween(260, easing = CvMotionEasing))
        }
        val subExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
            slideOutHorizontally(tween(220, easing = CvMotionEasing)) { -it / 10 } +
                fadeOut(tween(180))
        }
        val subPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
            slideInHorizontally(tween(280, easing = CvMotionEasing)) { -it / 10 } +
                fadeIn(tween(240, easing = CvMotionEasing))
        }
        val subPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
            slideOutHorizontally(tween(260, easing = CvMotionEasing)) { it / 5 } +
                fadeOut(tween(200))
        }

        fun navigateTopLevel(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val startDestination = remember {
            if (uiState.settings.onboardingCompleted) AppRoute.Home.route else AppRoute.Onboarding.route
        }

        Scaffold(
            bottomBar = {
                AnimatedVisibility(
                    visible = showBottomBar,
                    enter = slideInVertically(tween(260, easing = CvMotionEasing)) { it } +
                        fadeIn(tween(220, easing = CvMotionEasing)),
                    exit = slideOutVertically(tween(200, easing = CvMotionEasing)) { it } +
                        fadeOut(tween(150))
                ) {
                    CvBottomBar(
                        items = bottomItems,
                        currentRoute = currentRoute,
                        isDarkTheme = isDarkTheme,
                        onSelect = ::navigateTopLevel
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(innerPadding),
                enterTransition = {
                    fadeIn(tween(240, easing = CvMotionEasing)) +
                        scaleIn(initialScale = 0.985f, animationSpec = tween(240, easing = CvMotionEasing))
                },
                exitTransition = { fadeOut(tween(150)) },
                popEnterTransition = {
                    fadeIn(tween(240, easing = CvMotionEasing)) +
                        scaleIn(initialScale = 0.985f, animationSpec = tween(240, easing = CvMotionEasing))
                },
                popExitTransition = { fadeOut(tween(150)) }
            ) {
                composable(AppRoute.Onboarding.route) {
                    OnboardingScreen(
                        onComplete = { name, squad ->
                            viewModel.completeOnboarding(name, squad)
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

                composable(AppRoute.Home.route) {
                    HomeScreen(
                        state = uiState,
                        isDarkTheme = isDarkTheme,
                        onToggleDarkTheme = {
                            viewModel.updateThemeMode(if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK)
                        },
                        onOpenSavedShift = { shiftId ->
                            navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                        },
                        onQuickAddIntervention = { shiftId ->
                            navController.navigate(AppRoute.InterventionForm.buildNew(shiftId))
                        },
                        onQuickAddSecondaryTrip = viewModel::addSecondaryTrip,
                        onOpenOrCreateScheduled = { date, kind, start, end ->
                            viewModel.openOrCreateScheduledShift(date, kind, start, end) { shiftId ->
                                navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                            }
                        },
                        onOpenCodiciReference = {
                            navController.navigate(AppRoute.CodiciReference.route)
                        },
                        onOpenStats = { navigateTopLevel(AppRoute.Stats.route) },
                        onOpenSettings = {
                            navController.navigate(AppRoute.Settings.route)
                        }
                    )
                }

                composable(AppRoute.Calendar.route) {
                    CalendarScreen(
                        state = uiState,
                        isDarkTheme = isDarkTheme,
                        onOpenSavedShift = { shiftId ->
                            navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                        },
                        onOpenOrCreateScheduled = { date, kind, start, end ->
                            viewModel.openOrCreateScheduledShift(date, kind, start, end) { shiftId ->
                                navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                            }
                        },
                        onCreateExtraShift = { date, kind, start, end, supportSquad ->
                            viewModel.createShift(date, kind, start, end, supportSquad) { shiftId ->
                                navController.navigate(AppRoute.ShiftDetail.build(shiftId))
                            }
                        },
                        onCreateAssistenza = { date, eventName, postazione, start, end ->
                            viewModel.createAssistenza(date, eventName, postazione, start, end)
                        },
                        onMarkNightSkipped = { date, kind, start, end ->
                            viewModel.markScheduledNightSkipped(date, kind, start, end)
                        },
                        onClearSkippedShift = { shift, hasDetails ->
                            viewModel.clearSkippedShift(shift, hasDetails)
                        }
                    )
                }

                composable(AppRoute.Stats.route) {
                    StatsScreen(
                        allShifts = uiState.allShifts,
                        customEquipment = uiState.customEquipment,
                        isDarkTheme = isDarkTheme
                    )
                }

                composable(
                    route = AppRoute.Wallet.route,
                    enterTransition = subEnter,
                    exitTransition = subExit,
                    popEnterTransition = subPopEnter,
                    popExitTransition = subPopExit
                ) {
                    WalletScreen(
                        cards = uiState.walletCards,
                        onBack = { navController.popBackStack() },
                        onSaveCard = viewModel::saveWalletCard,
                        onDeleteCard = viewModel::deleteWalletCard
                    )
                }

                composable(
                    route = AppRoute.Settings.route,
                    enterTransition = subEnter,
                    exitTransition = subExit,
                    popEnterTransition = subPopEnter,
                    popExitTransition = subPopExit
                ) {
                    SettingsScreen(
                        state = uiState,
                        onBack = { navController.popBackStack() },
                        onUpdateThemeMode = viewModel::updateThemeMode,
                        onUpdateUserName = viewModel::updateUserName,
                        onUpdateSquadNumber = viewModel::updateSquadNumber,
                        onOpenTessere = { navController.navigate(AppRoute.Wallet.route) },
                        onOpenInfo = { navController.navigate(AppRoute.Info.route) },
                        onExportBackup = viewModel::exportBackupJson,
                        onImportBackup = viewModel::importBackupJson
                    )
                }

                composable(
                    route = AppRoute.Info.route,
                    enterTransition = subEnter,
                    exitTransition = subExit,
                    popEnterTransition = subPopEnter,
                    popExitTransition = subPopExit
                ) {
                    InfoScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = AppRoute.CodiciReference.route,
                    enterTransition = subEnter,
                    exitTransition = subExit,
                    popEnterTransition = subPopEnter,
                    popExitTransition = subPopExit
                ) {
                    CodiciReferenceScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = AppRoute.ShiftDetail.route,
                    arguments = listOf(navArgument("shiftId") { type = NavType.LongType }),
                    enterTransition = subEnter,
                    exitTransition = subExit,
                    popEnterTransition = subPopEnter,
                    popExitTransition = subPopExit
                ) { entry ->
                    val shiftId = entry.arguments?.getLong("shiftId") ?: return@composable
                    val shiftBundle by viewModel.observeShift(shiftId)
                        .collectAsStateWithLifecycle(initialValue = null)

                    ShiftDetailScreen(
                        bundle = shiftBundle,
                        onBack = { navController.popBackStack() },
                        onUpdateShift = viewModel::updateShift,
                        onUpdateAssistenza = viewModel::updateAssistenzaStation,
                        onDeleteShift = { shift ->
                            viewModel.deleteShift(shift) {
                                navController.popBackStack()
                            }
                        },
                        onAddPresetStation = { preset, start, end, checklistDone ->
                            viewModel.addPresetStation(shiftId, preset, start, end, checklistDone)
                        },
                        onAddCustomStation = { code, type, loc, start, end, checklistDone ->
                            viewModel.addCustomStation(shiftId, code, type, loc, start, end, checklistDone)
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
                        onDeleteIntervention = viewModel::deleteIntervention
                    )
                }

                composable(
                    route = AppRoute.InterventionForm.route,
                    arguments = listOf(
                        navArgument("shiftId") { type = NavType.LongType },
                        navArgument("interventionId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    ),
                    enterTransition = subEnter,
                    exitTransition = subExit,
                    popEnterTransition = subPopEnter,
                    popExitTransition = subPopExit
                ) { entry ->
                    val shiftId = entry.arguments?.getLong("shiftId") ?: return@composable
                    val interventionId = entry.arguments?.getLong("interventionId") ?: -1L
                    val shiftBundle by viewModel.observeShift(shiftId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    var existingIntervention by remember(interventionId) {
                        mutableStateOf<InterventionEntity?>(null)
                    }

                    LaunchedEffect(interventionId) {
                        existingIntervention = if (interventionId > 0L) {
                            viewModel.getIntervention(interventionId)
                        } else {
                            null
                        }
                    }

                    InterventionFormScreen(
                        shiftId = shiftId,
                        existingIntervention = existingIntervention,
                        shiftBundle = shiftBundle,
                        customEquipment = uiState.customEquipment,
                        onBack = { navController.popBackStack() },
                        onSave = { intervention ->
                            viewModel.saveIntervention(intervention) {
                                navController.popBackStack()
                            }
                        }
                    )
                }
            }
        }
    }
}
