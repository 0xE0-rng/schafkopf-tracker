package eu.neondrift.schafkopf.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun SchafkopfNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "sessions") {
        composable("sessions") {
            // TODO: SessionListScreen(navController)
        }
        composable("session/{id}") {
            // TODO: SessionDetailScreen(navController)
        }
        composable("players") {
            // TODO: PlayerListScreen(navController)
        }
        composable("settings") {
            // TODO: SettingsScreen(navController)
        }
    }
}
