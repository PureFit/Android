package com.purefit.app.ui.theme

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

enum class ThemeMode { DARK, LIGHT, SYSTEM, GRADIENT }

object ThemeManager {

    private val _mode = MutableStateFlow(ThemeMode.GRADIENT)
    val mode: StateFlow<ThemeMode> = _mode

    // Legacy: isDark reflects DARK/LIGHT; for SYSTEM callers should use mode + system check
    val isDark: StateFlow<Boolean> = MutableStateFlow(true).also { flow ->
        // Note: isDark stays true when SYSTEM — MainActivity handles SYSTEM via isSystemInDarkTheme()
    }

    private val _vibrationEnabled = MutableStateFlow(true)
    val vibrationEnabled: StateFlow<Boolean> = _vibrationEnabled

    fun setMode(m: ThemeMode) { _mode.value = m }

    fun toggle() {
        _mode.value = if (_mode.value == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
    }

    fun setVibration(enabled: Boolean) { _vibrationEnabled.value = enabled }
}
