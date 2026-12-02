package com.wwwescape.notificationmanager.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.ui.components.CenteredCollapsingTopBar
import com.wwwescape.notificationmanager.ui.navigation.Destination
import com.wwwescape.notificationmanager.ui.screens.home.HomeScreen
import com.wwwescape.notificationmanager.ui.screens.log.HeldLogScreen
import com.wwwescape.notificationmanager.ui.screens.rule.NEW_RULE
import com.wwwescape.notificationmanager.ui.screens.rule.NEW_WORK_RULE
import com.wwwescape.notificationmanager.ui.screens.rule.RuleEditorScreen
import com.wwwescape.notificationmanager.ui.screens.settings.LicensesScreen
import com.wwwescape.notificationmanager.ui.screens.settings.SettingsScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationManagerApp(
    openLog: Boolean = false,
    onLogOpened: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    // Activity-scoped: Home, the rule editor and the log share one view of the rules and log.
    val main: MainViewModel = viewModel()
    val held by main.held.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = Destination.fromRoute(currentRoute)
    val isHome = currentRoute == null || currentDestination == Destination.Home
    val isSettingsFamily = currentDestination in setOf(Destination.Settings, Destination.Licenses)
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(openLog) {
        if (openLog) {
            navController.navigate(Destination.Log.route) { launchSingleTop = true }
            onLogOpened()
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val titleText = when (currentDestination) {
        Destination.Rule -> stringResource(
            when (backStackEntry?.arguments?.getString(Destination.RULE_ARG)) {
                NEW_RULE, NEW_WORK_RULE -> R.string.title_new_rule
                else -> R.string.title_edit_rule
            },
        )
        else -> stringResource(currentDestination.titleRes)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenteredCollapsingTopBar(
                title = titleText,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (isHome) {
                        Image(
                            painter = painterResource(R.drawable.ic_logo_mark),
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .size(28.dp),
                        )
                    } else {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    }
                },
                actions = {
                    if (isHome) {
                        IconButton(onClick = { navController.navigate(Destination.Log.route) }) {
                            Icon(imageVector = Icons.Rounded.Inbox, contentDescription = stringResource(R.string.title_log))
                        }
                    }
                    if (currentDestination == Destination.Log && held.isNotEmpty()) {
                        IconButton(onClick = { confirmClear = true }) {
                            Icon(imageVector = Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.log_clear))
                        }
                    }
                    if (!isSettingsFamily) {
                        IconButton(onClick = { navController.navigate(Destination.Settings.route) }) {
                            Icon(imageVector = Icons.Rounded.Settings, contentDescription = stringResource(R.string.title_settings))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Home.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { slideInHorizontally(tween(320)) { it / 6 } + fadeIn(tween(320)) },
            exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(320)) },
            popExitTransition = { slideOutHorizontally(tween(260)) { it / 6 } + fadeOut(tween(260)) },
        ) {
            composable(Destination.Home.route) {
                HomeScreen(
                    viewModel = main,
                    onEditRule = { navController.navigate(Destination.ruleRoute(it)) },
                    onNewRule = { navController.navigate(Destination.ruleRoute(NEW_RULE)) },
                    onNewWorkRule = { navController.navigate(Destination.ruleRoute(NEW_WORK_RULE)) },
                    onOpenLog = { navController.navigate(Destination.Log.route) },
                )
            }
            composable(
                route = Destination.Rule.route,
                arguments = listOf(navArgument(Destination.RULE_ARG) { type = NavType.StringType }),
            ) { entry ->
                RuleEditorScreen(
                    ruleId = entry.arguments?.getString(Destination.RULE_ARG) ?: NEW_RULE,
                    viewModel = main,
                    onDone = { navController.popBackStack() },
                )
            }
            composable(Destination.Log.route) { HeldLogScreen(viewModel = main) }
            composable(Destination.Settings.route) {
                SettingsScreen(onNavigateToLicenses = { navController.navigate(Destination.Licenses.route) })
            }
            composable(Destination.Licenses.route) { LicensesScreen() }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.log_clear_title)) },
            text = { Text(stringResource(R.string.log_clear_body)) },
            confirmButton = {
                TextButton(onClick = { main.clearHeld(); confirmClear = false }) { Text(stringResource(R.string.log_clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
