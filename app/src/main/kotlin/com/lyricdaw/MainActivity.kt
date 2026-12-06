package com.lyricdaw

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import com.lyricdaw.core.audio.AudioLifecycleObserver
import com.lyricdaw.ui.navigation.LyricDawNavHost
import com.lyricdaw.ui.theme.LyricDawTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var audioLifecycleObserver: AudioLifecycleObserver

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(audioLifecycleObserver)
        enableEdgeToEdge()

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            LyricDawTheme {
                LyricDawNavHost(windowSizeClass = windowSizeClass)
            }
        }
    }
}
