package com.vyvyan.badminton.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.vyvyan.badminton.R

/** The bottom-navigation tabs. */
enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    @DrawableRes val selectedIconRes: Int,
) {
    Calendar("calendar", R.string.nav_calendar, R.drawable.ic_calendar, R.drawable.ic_calendar_filled),
    Drills("drills", R.string.nav_drills, R.drawable.ic_drills, R.drawable.ic_drills_filled),
    Trainees("trainees", R.string.nav_trainees, R.drawable.ic_trainees, R.drawable.ic_trainees_filled),
    Technique("technique", R.string.nav_technique, R.drawable.ic_technique, R.drawable.ic_technique_filled),
    Tactics("tactics", R.string.nav_tactics, R.drawable.ic_tactics, R.drawable.ic_tactics_filled),
}
