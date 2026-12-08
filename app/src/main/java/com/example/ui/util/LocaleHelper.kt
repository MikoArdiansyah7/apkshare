package com.example.ui.util

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.core.os.ConfigurationCompat
import com.example.R
import com.example.model.AppLanguage
import java.util.Locale

fun createLocalizedContext(base: Context, language: AppLanguage): Context {
    if (language == AppLanguage.SYSTEM) {
        val systemLocale = ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0]
            ?: Locale.getDefault()
        val config = Configuration(base.resources.configuration)
        config.setLocale(systemLocale)
        return base.createConfigurationContext(config)
    }
    val locale = Locale.forLanguageTag(language.code)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    return base.createConfigurationContext(config)
}

fun getLanguageDisplayName(context: Context, language: AppLanguage): String {
    return when (language) {
        AppLanguage.SYSTEM -> context.getString(R.string.language_system)
        AppLanguage.INDONESIAN -> language.nativeLabel
        AppLanguage.ENGLISH -> language.nativeLabel
        AppLanguage.JAPANESE -> language.nativeLabel
    }
}
