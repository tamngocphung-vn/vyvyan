package com.vyvyan.badminton.testing

import com.vyvyan.badminton.domain.model.AppLanguage
import com.vyvyan.badminton.domain.model.AppSettings
import com.vyvyan.badminton.domain.model.AppTheme
import com.vyvyan.badminton.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(initial)

    override fun setTheme(theme: AppTheme) = settings.update { it.copy(theme = theme) }
    override fun setLanguage(language: AppLanguage) = settings.update { it.copy(language = language) }
}
