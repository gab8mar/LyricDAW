package com.lyricdaw.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lyricdaw.ui.home.HomeScreen
import com.lyricdaw.ui.onboarding.OnboardingScreen
import com.lyricdaw.ui.studio.StudioScreen

@Composable
fun LyricDawNavHost(
    windowSizeClass: WindowSizeClass,
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val startupState by mainViewModel.startupState.collectAsStateWithLifecycle()

    when (startupState) {
        StartupState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        StartupState.NeedsOnboarding,
        is StartupState.Ready -> {
            val startDestination = if (startupState is StartupState.NeedsOnboarding) {
                ROUTE_ONBOARDING
            } else {
                ROUTE_HOME
            }
            val navController = rememberNavController()
            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable(ROUTE_ONBOARDING) {
                    OnboardingScreen(
                        onFinished = {
                            navController.navigate(ROUTE_HOME) {
                                popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }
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
    }
}

private const val ROUTE_ONBOARDING = "onboarding"
private const val ROUTE_HOME = "home"
private const val ROUTE_STUDIO = "studio/{projectId}"
