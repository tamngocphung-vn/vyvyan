package com.vyvyan.badminton.ui.settings

import com.vyvyan.badminton.domain.model.AppLanguage
import com.vyvyan.badminton.domain.model.AppSettings
import com.vyvyan.badminton.domain.model.AppTheme
import com.vyvyan.badminton.testing.FakeSettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {

    @Test
    fun `everything follows the phone until the coach chooses`() {
        assertEquals(AppSettings(AppTheme.System, AppLanguage.System), SettingsViewModel(FakeSettingsRepository()).uiState.value)
    }

    @Test
    fun `changing the theme keeps the language`() {
        val vm = SettingsViewModel(FakeSettingsRepository(AppSettings(language = AppLanguage.Vietnamese)))

        vm.setTheme(AppTheme.Dark)

        assertEquals(AppSettings(AppTheme.Dark, AppLanguage.Vietnamese), vm.uiState.value)
    }

    @Test
    fun `a new language asks the app to reopen`() {
        val vm = SettingsViewModel(FakeSettingsRepository())

        assertTrue(vm.setLanguage(AppLanguage.Vietnamese))
        assertEquals(AppLanguage.Vietnamese, vm.uiState.value.language)
    }

    @Test
    fun `tapping the current language doesn't reopen the app`() {
        val vm = SettingsViewModel(FakeSettingsRepository(AppSettings(language = AppLanguage.English)))

        assertFalse(vm.setLanguage(AppLanguage.English))
    }
}
