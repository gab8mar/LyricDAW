package com.lyricdaw.ui.navigation

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lyricdaw.ui.home.HomeScreen

@Composable
fun LyricDawNavHost(windowSizeClass: WindowSizeClass) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = ROUTES_HOME
    ) {
        composable(ROUTES_HOME) {
            HomeScreen(windowSizeClass = windowSizeClass)
        }
    }
}

private const val ROUTES_HOME = "home"
