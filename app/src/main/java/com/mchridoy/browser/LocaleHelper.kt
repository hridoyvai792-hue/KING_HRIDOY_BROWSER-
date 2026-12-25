package com.mchridoy.browser

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleHelper {
    fun localizedContext(base: Context, language: AppLanguage): Context {
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
