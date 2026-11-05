package com.vyvyan.badminton.data

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vyvyan.badminton.R
import com.vyvyan.badminton.data.settings.SharedPrefsSettingsRepository
import com.vyvyan.badminton.data.settings.withAppLanguage
import com.vyvyan.badminton.domain.model.AppLanguage
import com.vyvyan.badminton.domain.model.AppSettings
import com.vyvyan.badminton.domain.model.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class SettingsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val systemLocale = Locale.getDefault()

    @Before
    @After
    fun reset() {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
        Locale.setDefault(systemLocale)
    }

    @Test
    fun choicesAreStillThereAfterTheAppRestarts() {
        val before = SharedPrefsSettingsRepository(context)
        before.setTheme(AppTheme.Dark)
        before.setLanguage(AppLanguage.Vietnamese)

        val after = SharedPrefsSettingsRepository(context)

        assertEquals(AppSettings(AppTheme.Dark, AppLanguage.Vietnamese), after.settings.value)
    }

    @Test
    fun anUnknownStoredValueFallsBackToThePhone() {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putString("theme", "Sepia").putString("language", "Klingon").commit()

        assertEquals(AppSettings(), SharedPrefsSettingsRepository(context).settings.value)
    }

    @Test
    fun vietnameseLoadsVietnameseText() {
        SharedPrefsSettingsRepository(context).setLanguage(AppLanguage.Vietnamese)

        val localized = context.withAppLanguage()

        assertEquals("Lịch", localized.getString(R.string.nav_calendar))
        assertEquals("vi", Locale.getDefault().language)
    }

    @Test
    fun englishLoadsEnglishTextWhateverThePhoneUses() {
        val onVietnamesePhone = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("vi-VN")) },
        )
        SharedPrefsSettingsRepository(context).setLanguage(AppLanguage.English)

        val localized = onVietnamesePhone.withAppLanguage()

        assertEquals("Calendar", localized.getString(R.string.nav_calendar))
        assertEquals("en", Locale.getDefault().language)
    }

    @Test
    fun plainNamesStayTheSameInEveryLanguage() {
        SharedPrefsSettingsRepository(context).setLanguage(AppLanguage.Vietnamese)

        val localized = context.withAppLanguage()

        assertEquals("Vyvyan", localized.getString(R.string.app_name))
        assertEquals("Eevee", localized.getString(R.string.sticker_eevee))
        assertEquals("Tiếng Việt", localized.getString(R.string.language_vietnamese))
    }
}
