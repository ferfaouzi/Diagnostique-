package com.autoexpert.diagnostic

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.ui.AppNavigation
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.resolveLanguage
import com.autoexpert.diagnostic.ui.theme.AutoExpertTheme
import java.util.Locale

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AutoExpertApp).container
        setContent {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())
            val lang = resolveLanguage(settings.language, Locale.getDefault().language)
            CompositionLocalProvider(
                LocalLang provides lang,
                LocalLayoutDirection provides if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                AutoExpertTheme(settings.theme) {
                    AppNavigation(container, settings)
                }
            }
        }
    }
}
