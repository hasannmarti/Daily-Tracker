package com.daily.tracker

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val vm: TrackerViewModel by viewModels()
    override fun attachBaseContext(base: Context) {
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale("ar")) }
        super.attachBaseContext(base.createConfigurationContext(config))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val s by vm.state.collectAsStateWithLifecycle()
            val d = LocalDensity.current
            val colors = if (s.dark) darkColorScheme(primary = Color(0xFF8FB8DE))
                else lightColorScheme(primary = Color(0xFF1F4E6B), background = Color(0xFFF6F8FA), surface = Color(0xFFF6F8FA))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalDensity provides Density(d.density, d.fontScale * s.scale)) {
                MaterialTheme(colors) {
                    Surface { if (!s.loading) { if (s.start == null) SetupScreen(vm::begin) else App(s, vm) } }
                }
            }
        }
    }
}
