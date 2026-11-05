package com.vyvyan.badminton.data.settings

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.core.content.edit
import com.vyvyan.badminton.domain.model.AppLanguage
import com.vyvyan.badminton.domain.model.AppSettings
import com.vyvyan.badminton.domain.model.AppTheme
import com.vyvyan.badminton.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val PREFS_NAME = "settings"
private const val KEY_THEME = "theme"
private const val KEY_LANGUAGE = "language"

/**
 * Plain preferences rather than Room: the language has to be known before the first screen exists, in
 * [withAppLanguage], and before Hilt can provide anything.
 */
private fun readSettings(context: Context): AppSettings {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val theme = prefs.getString(KEY_THEME, null)
    val language = prefs.getString(KEY_LANGUAGE, null)
    return AppSettings(
        theme = AppTheme.entries.firstOrNull { it.name == theme } ?: AppTheme.System,
        language = AppLanguage.entries.firstOrNull { it.name == language } ?: AppLanguage.System,
    )
}

/**
 * This context with the chosen language applied, for [android.app.Activity.attachBaseContext]. The phone's
 * region is kept, so the week still starts on the day it does on the rest of the phone. Also sets the
 * default locale, which ViewModels read for the first day of the week.
 */
fun Context.withAppLanguage(): Context {
    val system = Resources.getSystem().configuration.locales[0]
    val tag = readSettings(this).language.languageTag
    if (tag == null) {
        Locale.setDefault(system)
        return this
    }
    val locale = Locale.Builder().setLanguage(tag).setRegion(system.country).build()
    Locale.setDefault(locale)
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
}

@Singleton
class SharedPrefsSettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : SettingsRepository {
    private val state = MutableStateFlow(readSettings(context))
    override val settings: StateFlow<AppSettings> = state

    override fun setTheme(theme: AppTheme) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putString(KEY_THEME, theme.name) }
        state.update { it.copy(theme = theme) }
    }

    override fun setLanguage(language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putString(KEY_LANGUAGE, language.name) }
        state.update { it.copy(language = language) }
    }
}
