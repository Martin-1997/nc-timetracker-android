package com.zeitler_it.nc_timetracker_android.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zeitler_it.nc_timetracker_android.R
import com.zeitler_it.nc_timetracker_android.ui.clients.ClientsScreen
import com.zeitler_it.nc_timetracker_android.ui.dashboard.DashboardScreen
import com.zeitler_it.nc_timetracker_android.ui.goals.GoalsScreen
import com.zeitler_it.nc_timetracker_android.ui.login.LoginScreen
import com.zeitler_it.nc_timetracker_android.ui.main.MainScaffold
import com.zeitler_it.nc_timetracker_android.ui.main.SessionViewModel
import com.zeitler_it.nc_timetracker_android.ui.projects.ProjectsScreen
import com.zeitler_it.nc_timetracker_android.ui.reports.ReportsScreen
import com.zeitler_it.nc_timetracker_android.ui.tags.TagsScreen
import com.zeitler_it.nc_timetracker_android.ui.timelines.TimelinesScreen
import com.zeitler_it.nc_timetracker_android.ui.timelinesadmin.TimelinesAdminScreen
import com.zeitler_it.nc_timetracker_android.ui.timer.TimerScreen

@Composable
fun TimeTrackerNavHost(isLoggedIn: Boolean) {
    val navController = rememberNavController()
    val sessionViewModel: SessionViewModel = hiltViewModel()

    fun goToDestination(destination: Destination) {
        navController.navigate(destination.route) {
            popUpTo(Destination.Timer.route) { inclusive = false }
            launchSingleTop = true
        }
    }

    fun onSignedOut() {
        sessionViewModel.signOut {
            navController.navigate(Destination.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (isLoggedIn) Destination.Timer.route else Destination.Login.route,
    ) {
        composable(Destination.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    // The pre-login check in SessionViewModel's init always
                    // resolves to false (no authenticated session yet).
                    sessionViewModel.refreshIsAdmin()
                    navController.navigate(Destination.Timer.route) {
                        popUpTo(Destination.Login.route) { inclusive = true }
                    }
                },
            )
        }

        composable(Destination.Timer.route) {
            MainScaffold(
                currentDestination = Destination.Timer,
                title = stringResource(R.string.nav_timer),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> TimerScreen(modifier = modifier) }
        }

        composable(Destination.Dashboard.route) {
            MainScaffold(
                currentDestination = Destination.Dashboard,
                title = stringResource(R.string.nav_dashboard),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> DashboardScreen(modifier = modifier) }
        }

        composable(Destination.Goals.route) {
            MainScaffold(
                currentDestination = Destination.Goals,
                title = stringResource(R.string.nav_goals),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> GoalsScreen(modifier = modifier) }
        }

        composable(Destination.Reports.route) {
            MainScaffold(
                currentDestination = Destination.Reports,
                title = stringResource(R.string.nav_reports),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> ReportsScreen(modifier = modifier) }
        }

        composable(Destination.Timelines.route) {
            MainScaffold(
                currentDestination = Destination.Timelines,
                title = stringResource(R.string.nav_timelines),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> TimelinesScreen(modifier = modifier) }
        }

        composable(Destination.TimelinesAdmin.route) {
            MainScaffold(
                currentDestination = Destination.TimelinesAdmin,
                title = stringResource(R.string.nav_timelines_admin),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> TimelinesAdminScreen(modifier = modifier) }
        }

        composable(Destination.Projects.route) {
            MainScaffold(
                currentDestination = Destination.Projects,
                title = stringResource(R.string.nav_projects),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> ProjectsScreen(modifier = modifier) }
        }

        composable(Destination.Clients.route) {
            MainScaffold(
                currentDestination = Destination.Clients,
                title = stringResource(R.string.nav_clients),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> ClientsScreen(modifier = modifier) }
        }

        composable(Destination.Tags.route) {
            MainScaffold(
                currentDestination = Destination.Tags,
                title = stringResource(R.string.nav_tags),
                isAdmin = sessionViewModel.isAdmin,
                onNavigate = ::goToDestination,
                onSignOut = ::onSignedOut,
            ) { modifier -> TagsScreen(modifier = modifier) }
        }
    }
}
