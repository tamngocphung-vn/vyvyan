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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vyvyan.badminton.navigation.TopLevelDestination
import com.vyvyan.badminton.ui.calendar.CalendarScreen
import com.vyvyan.badminton.ui.drills.DrillsScreen
import com.vyvyan.badminton.ui.trainees.TraineesScreen

/**
 * App shell: bottom navigation plus the screen for the selected tab. Each screen draws its own
 * top bar (which handles the status bar inset), so this Scaffold adds no window insets of its own.
 */
@Composable
fun VyvyanApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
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
            composable(TopLevelDestination.Calendar.route) { CalendarScreen() }
            composable(TopLevelDestination.Drills.route) { DrillsScreen() }
            composable(TopLevelDestination.Trainees.route) { TraineesScreen() }
        }
    }
}
