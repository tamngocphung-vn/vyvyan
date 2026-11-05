package com.vyvyan.badminton.domain.model

/** Stored by name: renaming an entry resets people's choice to [System]. */
enum class AppTheme { System, Light, Dark }

/** Stored by name: renaming an entry resets people's choice to [System]. [languageTag] is null for the phone's language. */
enum class AppLanguage(val languageTag: String?) {
    System(null),
    English("en"),
    Vietnamese("vi"),
}

data class AppSettings(val theme: AppTheme = AppTheme.System, val language: AppLanguage = AppLanguage.System)
