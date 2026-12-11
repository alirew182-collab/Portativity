package com.portativ.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.portativ.app.R
import com.portativ.app.ui.screens.*
import com.portativ.app.ui.theme.LocalReduceMotion

private data class Tab(val route: String, val label: Int, val icon: ImageVector)
private val TABS = listOf(
    Tab("home", R.string.nav_home, Icons.Rounded.Home), Tab("pick", R.string.nav_pick, Icons.Rounded.AutoAwesome),
    Tab("catalog", R.string.nav_catalog, Icons.Rounded.GridView), Tab("favorites", R.string.nav_favorites, Icons.Rounded.Favorite),
    Tab("more", R.string.nav_more, Icons.Rounded.Tune),
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PortativApp(vm: AppViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    val nav = rememberNavController()
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBars = route in TABS.map { it.route }
    val reduce = LocalReduceMotion.current
    val enter = if (reduce) EnterTransition.None else fadeIn() + slideInHorizontally(spring(stiffness = 500f)) { it / 8 }
    val exit = if (reduce) ExitTransition.None else fadeOut()

    Row(Modifier.fillMaxSize()) {
        if (wide && showBars) NavigationRail { Spacer(Modifier.weight(1f)); TABS.forEach { t -> NavigationRailItem(route == t.route, { go(nav, t.route) }, { Icon(t.icon, null) }, label = { Text(stringResource(t.label)) }) }; Spacer(Modifier.weight(1f)) }
        Scaffold(
            modifier = Modifier.weight(1f),
            bottomBar = { if (!wide && showBars) NavigationBar { TABS.forEach { t -> NavigationBarItem(route == t.route, { go(nav, t.route) }, { Icon(t.icon, null) }, label = { Text(stringResource(t.label), maxLines = 1) }) } } },
            contentWindowInsets = WindowInsets(0),
        ) { pad ->
            SharedTransitionLayout {
                CompositionLocalProvider(LocalShared provides this) {
                    NavHost(nav, if (s.onboarded) "home" else "onboarding", Modifier.padding(pad), enterTransition = { enter }, exitTransition = { exit }, popEnterTransition = { if (reduce) EnterTransition.None else fadeIn() }, popExitTransition = { exit }) {
                        fun screen(r: String, c: @Composable (androidx.navigation.NavBackStackEntry) -> Unit) = composable(r) { e -> CompositionLocalProvider(LocalNavScope provides this) { c(e) } }
                        screen("onboarding") { OnboardingScreen(vm) { nav.navigate("home") { popUpTo("onboarding") { inclusive = true } } } }
                        screen("home") { HomeScreen(vm, nav) }
                        screen("pick") { PickScreen(vm, nav) }
                        screen("catalog") { CatalogScreen(vm, nav) }
                        screen("favorites") { FavoritesScreen(vm, nav) }
                        screen("more") { SettingsScreen(vm, nav) }
                        screen("detail/{id}") { DetailScreen(vm, nav, hiltViewModel()) }
                        screen("buy/{id}") { WhereToBuyScreen(vm, nav, it.arguments?.getString("id") ?: "") }
                        screen("compare") { CompareScreen(vm, nav) }
                        screen("chart") { ChartScreen(vm, nav) }
                        screen("firmware") { FirmwareScreen(vm, nav) }
                        screen("calc") { CalculatorScreen(vm, nav) }
                        screen("info/{kind}") { InfoScreen(vm, nav, it.arguments?.getString("kind") ?: "how") }
                    }
                }
            }
        }
    }
}

private fun go(nav: NavHostController, route: String) = nav.navigate(route) {
    popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true
}
