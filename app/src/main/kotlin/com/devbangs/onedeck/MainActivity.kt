package com.devbangs.onedeck

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.devbangs.onedeck.settings.AppLocale
import com.devbangs.onedeck.ui.DeckApp
import com.devbangs.onedeck.ui.theme.OneDeckTheme

class MainActivity : ComponentActivity() {

    /**
     * Applies the chosen language before anything reads a resource. On
     * Android 13 and above this is a no-op -- the platform has already built
     * the context in the right language -- and below it is the whole backport.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Held until the vocabulary has been read, so the board appears
        // already filled rather than empty and then filling.
        val deck = (application as OneDeckApplication).deck
        installSplashScreen().setKeepOnScreenCondition { deck.deck.value == null }
        // Transparent scrims on both bars: the default adds a translucent band
        // behind 3-button navigation, which breaks the edge-to-edge surface.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        // Android still lays its own dark band behind 3-button navigation
        // unless asked not to, which cut every screen off above the buttons.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)
        setContent {
            OneDeckTheme {
                DeckApp()
            }
        }
    }
}
