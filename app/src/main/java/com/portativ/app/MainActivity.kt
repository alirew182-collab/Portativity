package com.portativ.app

import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.portativ.app.ui.AppViewModel
import com.portativ.app.ui.PortativApp
import com.portativ.app.ui.theme.LocalReduceMotion
import com.portativ.app.ui.theme.PortativTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val reduce = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        setContent {
            val vm: AppViewModel = hiltViewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalReduceMotion provides reduce) {
                PortativTheme(s?.theme ?: "system", s?.dynamicColor ?: false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        androidx.compose.foundation.layout.Box(Modifier.systemBarsPadding()) { PortativApp(vm) }
                    }
                }
            }
        }
    }
}
