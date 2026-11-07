package com.vyvyan.badminton.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vyvyan.badminton.navigation.TopLevelDestination
import com.vyvyan.badminton.ui.calendar.CalendarRoute
import com.vyvyan.badminton.ui.clips.ClipRoute
import com.vyvyan.badminton.ui.clips.ClipViewModel
import com.vyvyan.badminton.ui.clips.CompareClipsRoute
import com.vyvyan.badminton.ui.clips.CompareClipsViewModel
import com.vyvyan.badminton.ui.day.DayRoute
import com.vyvyan.badminton.ui.day.DayViewModel
import com.vyvyan.badminton.ui.drills.DrillEditorRoute
import com.vyvyan.badminton.ui.drills.DrillEditorViewModel
import com.vyvyan.badminton.ui.drills.DrillsRoute
import com.vyvyan.badminton.ui.profile.ProfileRoute
import com.vyvyan.badminton.ui.profile.ProfileViewModel
import com.vyvyan.badminton.ui.settings.SettingsRoute
import com.vyvyan.badminton.ui.technique.TechniqueRoute
import com.vyvyan.badminton.ui.trainees.TraineeEditorRoute
import com.vyvyan.badminton.ui.trainees.TraineeEditorViewModel
import com.vyvyan.badminton.ui.trainees.TraineesRoute
import java.time.LocalDate

/**
 * App shell: bottom navigation plus the screen for the selected tab. Each screen draws its own
 * top bar (which handles the status bar inset), so this Scaffold adds no window insets of its own.
 * The bottom bar shows only on the three tabs, not on detail screens like the drill editor.
 */
@Composable
fun VyvyanApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val onTopLevel = TopLevelDestination.entries.any { it.route == currentDestination?.route }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (onTopLevel) NavigationBar {
                TopLevelDestination.entries.forEach { destination ->
                    val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                painter = painterResource(if (selected) destination.selectedIconRes else destination.iconRes),
                                contentDescription = null, // the label below names the tab
                            )
                        },
                        label = { Text(stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.Calendar.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopLevelDestination.Calendar.route) {
                CalendarRoute(
                    onDayClick = { navController.navigate(dayRoute(it)) },
                    onOpenSettings = { navController.navigate(SETTINGS_ROUTE) },
                )
            }
            composable(SETTINGS_ROUTE) {
                SettingsRoute(onBack = { navController.popBackStackFrom(SETTINGS_ROUTE) })
            }
            composable(
                route = DAY_ROUTE,
                arguments = listOf(navArgument(DayViewModel.EPOCH_DAY_ARG) { type = NavType.LongType }),
            ) {
                DayRoute(onBack = { navController.popBackStackFrom(DAY_ROUTE) })
            }
            composable(TopLevelDestination.Drills.route) {
                DrillsRoute(
                    onAddDrill = { navController.navigate(drillEditorRoute(drillId = 0)) },
                    onOpenDrill = { navController.navigate(drillEditorRoute(it)) },
                )
            }
            composable(
                route = DRILL_EDITOR_ROUTE,
                arguments = listOf(navArgument(DrillEditorViewModel.DRILL_ID_ARG) { type = NavType.LongType; defaultValue = 0L }),
            ) {
                DrillEditorRoute(onClose = { navController.popBackStackFrom(DRILL_EDITOR_ROUTE) })
            }
            composable(TopLevelDestination.Trainees.route) {
                TraineesRoute(
                    onAddTrainee = { navController.navigate(traineeEditorRoute(traineeId = 0)) },
                    onOpenTrainee = { navController.navigate(profileRoute(it)) },
                )
            }
            composable(
                route = PROFILE_ROUTE,
                arguments = listOf(navArgument(ProfileViewModel.TRAINEE_ID_ARG) { type = NavType.LongType }),
            ) {
                ProfileRoute(
                    onBack = { navController.popBackStackFrom(PROFILE_ROUTE) },
                    onEdit = { navController.navigate(traineeEditorRoute(it)) },
                )
            }
            composable(TopLevelDestination.Technique.route) {
                TechniqueRoute(onOpenClip = { navController.navigate(clipRoute(it)) })
            }
            composable(
                route = CLIP_ROUTE,
                arguments = listOf(navArgument(ClipViewModel.CLIP_ID_ARG) { type = NavType.LongType }),
            ) {
                ClipRoute(
                    onBack = { navController.popBackStackFrom(CLIP_ROUTE) },
                    onCompare = { first, second -> navController.navigate(compareClipsRoute(first, second)) },
                )
            }
            composable(
                route = COMPARE_CLIPS_ROUTE,
                arguments = listOf(
                    navArgument(CompareClipsViewModel.FIRST_CLIP_ID_ARG) { type = NavType.LongType },
                    navArgument(CompareClipsViewModel.SECOND_CLIP_ID_ARG) { type = NavType.LongType },
                ),
            ) {
                CompareClipsRoute(onBack = { navController.popBackStackFrom(COMPARE_CLIPS_ROUTE) })
            }
            composable(
                route = TRAINEE_EDITOR_ROUTE,
                arguments = listOf(navArgument(TraineeEditorViewModel.TRAINEE_ID_ARG) { type = NavType.LongType; defaultValue = 0L }),
            ) {
                TraineeEditorRoute(onClose = { navController.popBackStackFrom(TRAINEE_EDITOR_ROUTE) })
            }
        }
    }
}

private const val SETTINGS_ROUTE = "settings"

private const val DAY_ROUTE = "day/{${DayViewModel.EPOCH_DAY_ARG}}"

private fun dayRoute(date: LocalDate) = "day/${date.toEpochDay()}"

private const val DRILL_EDITOR_ROUTE = "drills/edit?${DrillEditorViewModel.DRILL_ID_ARG}={${DrillEditorViewModel.DRILL_ID_ARG}}"

private fun drillEditorRoute(drillId: Long) = "drills/edit?${DrillEditorViewModel.DRILL_ID_ARG}=$drillId"

private const val PROFILE_ROUTE = "trainee/{${ProfileViewModel.TRAINEE_ID_ARG}}"

private fun profileRoute(traineeId: Long) = "trainee/$traineeId"

private const val CLIP_ROUTE = "clip/{${ClipViewModel.CLIP_ID_ARG}}"

private fun clipRoute(clipId: Long) = "clip/$clipId"

private const val COMPARE_CLIPS_ROUTE =
    "clips/compare/{${CompareClipsViewModel.FIRST_CLIP_ID_ARG}}/{${CompareClipsViewModel.SECOND_CLIP_ID_ARG}}"

private fun compareClipsRoute(first: Long, second: Long) = "clips/compare/$first/$second"

private const val TRAINEE_EDITOR_ROUTE ="trainees/edit?${TraineeEditorViewModel.TRAINEE_ID_ARG}={${TraineeEditorViewModel.TRAINEE_ID_ARG}}"

private fun traineeEditorRoute(traineeId: Long) = "trainees/edit?${TraineeEditorViewModel.TRAINEE_ID_ARG}=$traineeId"

/** Pops only if [route] is on top, so a double "close" (e.g. Save then back) can't pop the tab below. */
private fun NavHostController.popBackStackFrom(route: String) {
    if (currentBackStackEntry?.destination?.route == route) popBackStack()
}
