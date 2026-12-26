package com.purefit.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.local.LangDataStore
import com.purefit.app.navigation.NavGraph
import com.purefit.app.ui.theme.PureFitTheme
import com.purefit.app.ui.theme.ThemeManager
import com.purefit.app.ui.theme.ThemeMode
import com.purefit.app.util.LocaleHelper
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val langCode = runBlocking { LangDataStore(newBase).getLang() }
        if (langCode == LangDataStore.LANG_SYSTEM) {
            super.attachBaseContext(newBase)
        } else {
            super.attachBaseContext(LocaleHelper.applyLocale(newBase, langCode))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiClient.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            val themeMode by ThemeManager.mode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isGradient = themeMode == ThemeMode.GRADIENT
            val isDark = when (themeMode) {
                ThemeMode.DARK     -> true
                ThemeMode.LIGHT    -> false
                ThemeMode.SYSTEM   -> systemDark
                ThemeMode.GRADIENT -> true
            }
            PureFitTheme(darkTheme = isDark, gradientMode = isGradient) {
                NavGraph()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        MainViewModelHolder.viewModel?.loadSubscriptionStatus()
    }
}

object MainViewModelHolder {
    var viewModel: com.purefit.app.ui.screens.main.MainViewModel? = null
}
