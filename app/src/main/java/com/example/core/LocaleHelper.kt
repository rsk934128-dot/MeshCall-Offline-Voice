package com.example.core

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

object LocaleHelper {
    fun wrapContext(base: Context, languageCode: String): Context {
        val locale = if (languageCode == AppPreferences.LANG_EN) Locale.ENGLISH else Locale("bn", "BD")
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
