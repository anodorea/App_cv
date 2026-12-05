package it.cvto.diario

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

        val navItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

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
                    enter = slideInVertically(tween(220)) { it } + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140))
                ) {
                    NavigationBar(tonalElevation = 6.dp) {
                        val homeSelected = currentRoute == AppRoute.Home.route
                        val calSelected = currentRoute == AppRoute.Calendar.route
                        val statsSelected = currentRoute == AppRoute.Stats.route

                        NavigationBarItem(
                            selected = homeSelected,
                            onClick = { navigateTopLevel(AppRoute.Home.route) },
                            colors = navItemColors,
                            icon = { Icon(Icons.Default.Home, contentDescription = null) },
                            label = {
                                Text(
                                    text = "Home",
                                    fontWeight = if (homeSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                        NavigationBarItem(
                            selected = calSelected,
                            onClick = { navigateTopLevel(AppRoute.Calendar.route) },
                            colors = navItemColors,
                            icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                            label = {
                                Text(
                                    text = "Calendario",
                                    fontWeight = if (calSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                        NavigationBarItem(
                            selected = statsSelected,
                            onClick = { navigateTopLevel(AppRoute.Stats.route) },
                            colors = navItemColors,
                            icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                            label = {
                                Text(
                                    text = "Statistiche",
                                    fontWeight = if (statsSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(innerPadding),
                enterTransition = {
                    fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 16 }
                },
                exitTransition = { fadeOut(tween(150)) },
                popEnterTransition = {
                    fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 16 }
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
                    enterTransition = { slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)) },
                    exitTransition = { slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(150)) },
                    popEnterTransition = { slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(180)) }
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
                    enterTransition = { slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)) },
                    exitTransition = { slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(150)) },
                    popEnterTransition = { slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(180)) }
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
                    enterTransition = { slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)) },
                    exitTransition = { slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(150)) },
                    popEnterTransition = { slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(180)) }
                ) {
                    InfoScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = AppRoute.CodiciReference.route,
                    enterTransition = { slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)) },
                    exitTransition = { slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(150)) },
                    popEnterTransition = { slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(180)) }
                ) {
                    CodiciReferenceScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = AppRoute.ShiftDetail.route,
                    arguments = listOf(navArgument("shiftId") { type = NavType.LongType }),
                    enterTransition = { slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)) },
                    exitTransition = { slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(150)) },
                    popEnterTransition = { slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(180)) }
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
                    enterTransition = { slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)) },
                    exitTransition = { slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(150)) },
                    popEnterTransition = { slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(180)) }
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
