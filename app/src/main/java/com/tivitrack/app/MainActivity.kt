package com.tivitrack.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tivitrack.app.ui.navigation.TiviTrackNavHost
import com.tivitrack.app.ui.theme.TiviTrackTheme

class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels {
        AppViewModel.factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition {
            !appViewModel.uiState.value.isProfileLoaded
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val appUiState by appViewModel.uiState.collectAsStateWithLifecycle()

            TiviTrackTheme {
                if (appUiState.isProfileLoaded) {
                    TiviTrackNavHost(
                        appUiState = appUiState,
                        onCompleteOnboarding = appViewModel::completeOnboarding
                    )
                }
            }
        }
    }
}
