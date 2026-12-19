package com.example.util

import android.content.Context
import com.example.domain.model.AppFontFamily
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings

object SettingsStartupSnapshot {

    private const val PREFS_NAME = "startup_appearance_snapshot"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_APP_FONT = "app_font"

    fun read(context: Context): UserSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val themeName = prefs.getString(KEY_THEME_MODE, null)
        val fontName = prefs.getString(KEY_APP_FONT, null)
        val themeMode = themeName?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.LIGHT
        val appFont = fontName?.let { runCatching { AppFontFamily.valueOf(it) }.getOrNull() }
            ?: AppFontFamily.VAZIRMATN
        return UserSettings(
            themeMode = themeMode,
            appFont = appFont
        )
    }

    fun saveAppearance(
        context: Context,
        themeMode: ThemeMode,
        appFont: AppFontFamily
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, themeMode.name)
            .putString(KEY_APP_FONT, appFont.name)
            .apply()
    }

    fun resetToDefault(context: Context) {
        val defaults = UserSettings()
        saveAppearance(context, defaults.themeMode, defaults.appFont)
    }
}
