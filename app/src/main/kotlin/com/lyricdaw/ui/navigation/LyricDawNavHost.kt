package com.lyricdaw.ui.navigation

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lyricdaw.ui.home.HomeScreen
import com.lyricdaw.ui.studio.StudioScreen

@Composable
fun LyricDawNavHost(windowSizeClass: WindowSizeClass) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                windowSizeClass = windowSizeClass,
                onOpenProject = { projectId ->
                    navController.navigate("studio/$projectId")
                }
            )
        }
        composable(
            route = ROUTE_STUDIO,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) {
            StudioScreen(
                windowSizeClass = windowSizeClass,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

private const val ROUTE_HOME = "home"
private const val ROUTE_STUDIO = "studio/{projectId}"
