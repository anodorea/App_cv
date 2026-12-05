package it.cvto.diario

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
        val topLevelIndex = mapOf(
            AppRoute.Home.route to 0,
            AppRoute.Calendar.route to 1,
            AppRoute.Stats.route to 2
        )
        val showBottomBar = currentRoute in topLevelRoutes

        val bottomItems = remember {
            listOf(
                CvBottomNavItem(AppRoute.Home.route, "Home", Icons.Default.Home),
                CvBottomNavItem(AppRoute.Calendar.route, "Calendario", Icons.Default.CalendarMonth),
                CvBottomNavItem(AppRoute.Stats.route, "Statistiche", Icons.Default.BarChart)
            )
        }

        val topLevelScreenMod = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = 64.dp)

        val subScreenMod = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()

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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    val fromTop = initialState.destination.route in topLevelRoutes
                    val toTop = targetState.destination.route in topLevelRoutes
                    if (fromTop && toTop) {
                        val forward = (topLevelIndex[targetState.destination.route] ?: 0) >=
                            (topLevelIndex[initialState.destination.route] ?: 0)
                        slideInHorizontally(tween(240, easing = CvMotionEasing)) { if (forward) it / 14 else -it / 14 } +
                            fadeIn(tween(220, easing = CvMotionEasing))
                    } else {
                        slideInHorizontally(tween(300, easing = CvMotionEasing)) { it }
                    }
                },
                exitTransition = {
                    val fromTop = initialState.destination.route in topLevelRoutes
                    val toTop = targetState.destination.route in topLevelRoutes
                    if (fromTop && toTop) {
                        val forward = (topLevelIndex[targetState.destination.route] ?: 0) >=
                            (topLevelIndex[initialState.destination.route] ?: 0)
                        slideOutHorizontally(tween(240, easing = CvMotionEasing)) { if (forward) -it / 14 else it / 14 } +
                            fadeOut(tween(220, easing = CvMotionEasing))
                    } else {
                        slideOutHorizontally(tween(300, easing = CvMotionEasing)) { -it / 4 } +
                            fadeOut(tween(300, easing = CvMotionEasing), targetAlpha = 0.85f)
                    }
                },
                popEnterTransition = {
                    val fromTop = initialState.destination.route in topLevelRoutes
                    val toTop = targetState.destination.route in topLevelRoutes
                    if (fromTop && toTop) {
                        fadeIn(tween(220, easing = CvMotionEasing))
                    } else {
                        slideInHorizontally(tween(280, easing = CvMotionEasing)) { -it / 4 } +
                            fadeIn(tween(280, easing = CvMotionEasing), initialAlpha = 0.85f)
                    }
                },
                popExitTransition = {
                    val fromTop = initialState.destination.route in topLevelRoutes
                    val toTop = targetState.destination.route in topLevelRoutes
                    if (fromTop && toTop) {
                        fadeOut(tween(220, easing = CvMotionEasing))
                    } else {
                        slideOutHorizontally(tween(280, easing = CvMotionEasing)) { it }
                    }
                }
            ) {
                composable(AppRoute.Onboarding.route) {
                    Box(modifier = subScreenMod) {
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
                }

                composable(AppRoute.Home.route) {
                    Box(modifier = topLevelScreenMod) {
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
                }

                composable(AppRoute.Calendar.route) {
                    Box(modifier = topLevelScreenMod) {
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
                }

                composable(AppRoute.Stats.route) {
                    Box(modifier = topLevelScreenMod) {
                        StatsScreen(
                            allShifts = uiState.allShifts,
                            customEquipment = uiState.customEquipment,
                            isDarkTheme = isDarkTheme
                        )
                    }
                }

                composable(route = AppRoute.Wallet.route) {
                    Box(modifier = subScreenMod) {
                        WalletScreen(
                            cards = uiState.walletCards,
                            onBack = { navController.popBackStack() },
                            onSaveCard = viewModel::saveWalletCard,
                            onDeleteCard = viewModel::deleteWalletCard
                        )
                    }
                }

                composable(route = AppRoute.Settings.route) {
                    Box(modifier = subScreenMod) {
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
                }

                composable(route = AppRoute.Info.route) {
                    Box(modifier = subScreenMod) {
                        InfoScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                composable(route = AppRoute.CodiciReference.route) {
                    Box(modifier = subScreenMod) {
                        CodiciReferenceScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                composable(
                    route = AppRoute.ShiftDetail.route,
                    arguments = listOf(navArgument("shiftId") { type = NavType.LongType })
                ) { entry ->
                    val shiftId = entry.arguments?.getLong("shiftId") ?: return@composable
                    val shiftBundle by viewModel.observeShift(shiftId)
                        .collectAsStateWithLifecycle(initialValue = null)

                    Box(modifier = subScreenMod) {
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

                    Box(modifier = subScreenMod) {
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

            AnimatedVisibility(
                visible = showBottomBar,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(260, easing = CvMotionEasing)) { it } +
                    fadeIn(tween(200, easing = CvMotionEasing)),
                exit = slideOutVertically(tween(220, easing = CvMotionEasing)) { it } +
                    fadeOut(tween(160))
            ) {
                CvBottomBar(
                    items = bottomItems,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onSelect = ::navigateTopLevel
                )
            }
        }
    }
}
