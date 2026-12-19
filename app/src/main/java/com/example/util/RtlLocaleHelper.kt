package com.example.util

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import android.view.View
import android.view.Window
import java.util.Locale

object RtlLocaleHelper {

    val PERSIAN_LOCALE: Locale = Locale.forLanguageTag("fa-IR")

    fun applyPersianRtlConfiguration(config: Configuration): Configuration {
        val updated = Configuration(config)
        updated.setLocale(PERSIAN_LOCALE)
        updated.setLocales(LocaleList(PERSIAN_LOCALE))
        updated.setLayoutDirection(PERSIAN_LOCALE)
        return updated
    }

    fun applyPersianRtlContext(base: Context): Context {
        val updatedConfig = applyPersianRtlConfiguration(base.resources.configuration)
        return base.createConfigurationContext(updatedConfig)
    }

    fun applyRtlToViewTree(view: View?) {
        var current: View? = view
        while (current != null) {
            if (current.layoutDirection != View.LAYOUT_DIRECTION_RTL) {
                current.layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            if (current.textDirection != View.TEXT_DIRECTION_RTL) {
                current.textDirection = View.TEXT_DIRECTION_RTL
            }
            current = current.parent as? View
        }
        val root = view?.rootView
        if (root != null) {
            if (root.layoutDirection != View.LAYOUT_DIRECTION_RTL) {
                root.layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            if (root.textDirection != View.TEXT_DIRECTION_RTL) {
                root.textDirection = View.TEXT_DIRECTION_RTL
            }
        }
    }

    fun applyRtlToWindow(window: Window?) {
        window ?: return
        applyRtlToViewTree(window.decorView)
    }
}
