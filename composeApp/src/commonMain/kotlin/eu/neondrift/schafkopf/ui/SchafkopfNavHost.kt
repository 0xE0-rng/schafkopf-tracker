package eu.neondrift.schafkopf.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import eu.neondrift.schafkopf.data.repository.SettingsRepository
import eu.neondrift.schafkopf.ui.screens.PlayerDetailScreen
import eu.neondrift.schafkopf.ui.screens.PlayerListScreen
import eu.neondrift.schafkopf.ui.screens.RulesetEditorScreen
import eu.neondrift.schafkopf.ui.screens.RulesetListScreen
import eu.neondrift.schafkopf.ui.screens.SessionDetailScreen
import eu.neondrift.schafkopf.ui.screens.SessionListScreen
import eu.neondrift.schafkopf.ui.screens.AboutScreen
import eu.neondrift.schafkopf.ui.screens.SettingsScreen
import eu.neondrift.schafkopf.ui.screens.SyncScreen
import eu.neondrift.schafkopf.ui.screens.YamlViewScreen
import org.koin.compose.koinInject

@Composable
fun SchafkopfNavHost() {
    val settingsRepository = koinInject<SettingsRepository>()
    val displayInCents by settingsRepository.displayInCents.collectAsState()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val topLevelRoutes = listOf("sessions", "players", "settings")
    val showBottomBar = currentDestination?.hierarchy?.any { it.route in topLevelRoutes } == true

    CompositionLocalProvider(
        LocalDisplayInCents provides displayInCents,
    ) {
    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Star, contentDescription = "Sessions") },
                        label = { Text("Sessions") },
                        selected = currentDestination?.hierarchy?.any { it.route == "sessions" } == true,
                        onClick = {
                            navController.navigate("sessions") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Person, contentDescription = "Spieler") },
                        label = { Text("Spieler") },
                        selected = currentDestination?.hierarchy?.any { it.route == "players" } == true,
                        onClick = {
                            navController.navigate("players") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Einstellungen") },
                        label = { Text("Einstellungen") },
                        selected = currentDestination?.hierarchy?.any { it.route == "settings" } == true,
                        onClick = {
                            navController.navigate("settings") {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "sessions",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("sessions") {
                SessionListScreen(
                    onSessionClick = { sessionId -> navController.navigate("sessions/$sessionId") },
                )
            }
            composable(
                route = "sessions/{sessionId}",
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: return@composable
                SessionDetailScreen(
                    sessionId = sessionId,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("players") {
                PlayerListScreen(
                    onPlayerClick = { playerId -> navController.navigate("players/$playerId") },
                )
            }
            composable(
                route = "players/{playerId}",
                arguments = listOf(navArgument("playerId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val playerId = backStackEntry.arguments?.getLong("playerId") ?: return@composable
                PlayerDetailScreen(
                    playerId = playerId,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("settings") {
                SettingsScreen(
                    onRulesetsClick = { navController.navigate("settings/rulesets") },
                    onAboutClick = { navController.navigate("settings/about") },
                    onSyncClick = { navController.navigate("settings/sync") },
                )
            }
            composable("settings/about") {
                AboutScreen(onBack = { navController.popBackStack() })
            }
            composable("settings/sync") {
                SyncScreen(onBack = { navController.popBackStack() })
            }
            composable("settings/rulesets") {
                RulesetListScreen(
                    onRulesetClick = { configId -> navController.navigate("settings/rulesets/$configId") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "settings/rulesets/{configId}",
                arguments = listOf(navArgument("configId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val configId = backStackEntry.arguments?.getLong("configId") ?: return@composable
                RulesetEditorScreen(
                    configId = configId,
                    onBack = { navController.popBackStack() },
                    onYamlClick = { navController.navigate("settings/rulesets/$configId/yaml") },
                )
            }
            composable(
                route = "settings/rulesets/{configId}/yaml",
                arguments = listOf(navArgument("configId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val configId = backStackEntry.arguments?.getLong("configId") ?: return@composable
                YamlViewScreen(
                    configId = configId,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
    }
}
