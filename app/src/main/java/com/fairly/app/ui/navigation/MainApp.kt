package com.fairly.app.ui.navigation

import androidx.navigation.NavController
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fairly.app.ui.activity.ActivityScreen
import com.fairly.app.ui.groups.CreateGroupScreen
import com.fairly.app.ui.groups.GroupDetailScreen
import com.fairly.app.ui.groups.GroupsScreen
import com.fairly.app.ui.home.HomeScreen
import com.fairly.app.ui.receipt.ReceiptDetailScreen
import com.fairly.app.ui.scan.AssignItemsScreen
import com.fairly.app.ui.scan.ReviewReceiptScreen
import com.fairly.app.ui.scan.ScanScreen
import com.fairly.app.ui.scan.SplitSummaryScreen
import com.fairly.app.ui.settings.HelpScreen
import com.fairly.app.ui.settings.PrivacyScreen
import com.fairly.app.ui.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val GROUPS = "groups"
    const val ACTIVITY = "activity"
    const val SETTINGS = "settings"
    const val SCAN = "scan?groupId={groupId}"
    const val REVIEW = "scan/review"
    const val ASSIGN = "scan/assign"
    const val SUMMARY = "scan/summary"
    const val GROUP = "group/{id}"
    const val NEW_GROUP = "group/new"
    const val RECEIPT = "receipt/{id}"
    const val HELP = "help"
    const val PRIVACY = "privacy"

    fun scan(groupId: String? = null) = if (groupId == null) "scan" else "scan?groupId=$groupId"
    fun group(id: String) = "group/$id"
    fun receipt(id: String) = "receipt/$id"
}

/**
 * Switches to a top-level tab (Home, Groups, Activity, Settings) the way the bottom bar
 * does: one copy of each tab, each tab remembers its own scroll and sub-screens.
 * ALWAYS use this to reach a tab, including from buttons like "See all". A plain
 * navigate() would stack the tab on top of the current one and corrupt the back stack.
 */
fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    Tab(Routes.GROUPS, "Groups", Icons.Outlined.Groups, Icons.Filled.Groups),
    Tab(Routes.ACTIVITY, "Activity", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    Tab(Routes.SETTINGS, "Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
)

/**
 * One message bar for the whole app, so confirmations and "Undo" look and behave the
 * same everywhere (Nielsen #1 and #3). Lives above the NavHost so a message survives
 * the screen that triggered it being popped.
 */
class Messenger(private val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(message: String, action: String? = null, onAction: () -> Unit = {}) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(message, actionLabel = action, withDismissAction = action == null, duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

val LocalMessenger = staticCompositionLocalOf<Messenger> { error("No messenger") }

@Composable
fun MainApp() {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val messenger = remember { Messenger(snackbar, scope) }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = route in tabs.map { it.route }

    CompositionLocalProvider(LocalMessenger provides messenger) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                AnimatedVisibility(showBar, enter = fadeIn(), exit = fadeOut()) {
                    BottomBar(route, nav)
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
                enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } },
            ) {
                composable(Routes.HOME) { HomeScreen(nav) }
                composable(Routes.GROUPS) { GroupsScreen(nav) }
                composable(Routes.ACTIVITY) { ActivityScreen(nav) }
                composable(Routes.SETTINGS) { SettingsScreen(nav) }

                composable(
                    Routes.SCAN,
                    arguments = listOf(navArgument("groupId") { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { ScanScreen(nav, it.arguments?.getString("groupId")) }
                composable(Routes.REVIEW) { ReviewReceiptScreen(nav) }
                composable(Routes.ASSIGN) { AssignItemsScreen(nav) }
                composable(Routes.SUMMARY) { SplitSummaryScreen(nav) }

                composable(Routes.NEW_GROUP) { CreateGroupScreen(nav) }
                composable(Routes.GROUP) { GroupDetailScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable(Routes.RECEIPT) { ReceiptDetailScreen(nav, it.arguments?.getString("id").orEmpty()) }

                composable(Routes.HELP) { HelpScreen(nav) }
                composable(Routes.PRIVACY) { PrivacyScreen(nav) }
            }
        }
    }
}

@Composable
private fun BottomBar(route: String?, nav: NavHostController) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        tabs.take(2).forEach { TabItem(it, route, nav) }
        // The primary job of the app gets the centre slot and the strongest colour.
        NavigationBarItem(
            selected = false,
            onClick = { nav.navigate(Routes.scan()) },
            icon = {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.DocumentScanner, null, tint = MaterialTheme.colorScheme.onPrimary)
                }
            },
            label = { Text("Scan") },
        )
        tabs.drop(2).forEach { TabItem(it, route, nav) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(tab: Tab, route: String?, nav: NavHostController) {
    val selected = route == tab.route
    NavigationBarItem(
        selected = selected,
        onClick = { nav.navigateToTab(tab.route) },
        icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
        label = { Text(tab.label) },
        colors = NavigationBarItemDefaults.colors(
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}
