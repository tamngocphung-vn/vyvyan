package com.vyvyan.badminton.ui.settings

import androidx.lifecycle.ViewModel
import com.vyvyan.badminton.domain.model.AppLanguage
import com.vyvyan.badminton.domain.model.AppSettings
import com.vyvyan.badminton.domain.model.AppTheme
import com.vyvyan.badminton.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    val uiState: StateFlow<AppSettings> = repository.settings

    fun setTheme(theme: AppTheme) = repository.setTheme(theme)

    /** Returns whether the language changed, in which case the app has to reopen to use it. */
    fun setLanguage(language: AppLanguage): Boolean {
        if (language == uiState.value.language) return false
        repository.setLanguage(language)
        return true
    }
}
