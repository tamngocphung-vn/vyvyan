package com.vyvyan.badminton.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.Badge

@get:StringRes
val Badge.nameRes: Int
    get() = when (this) {
        Badge.FirstServe -> R.string.badge_first_serve
        Badge.CourtExplorer -> R.string.badge_court_explorer
        Badge.ShuttleHunter -> R.string.badge_shuttle_hunter
        Badge.RallyRanger -> R.string.badge_rally_ranger
        Badge.CourtConqueror -> R.string.badge_court_conqueror
        Badge.ShuttleDemon -> R.string.badge_shuttle_demon
    }

@get:DrawableRes
val Badge.imageRes: Int
    get() = when (this) {
        Badge.FirstServe -> R.drawable.badge_first_serve
        Badge.CourtExplorer -> R.drawable.badge_court_explorer
        Badge.ShuttleHunter -> R.drawable.badge_shuttle_hunter
        Badge.RallyRanger -> R.drawable.badge_rally_ranger
        Badge.CourtConqueror -> R.drawable.badge_court_conqueror
        Badge.ShuttleDemon -> R.drawable.badge_shuttle_demon
    }

/** How the badge is earned, like "Trained for 20 hours". */
@Composable
fun badgeHowText(badge: Badge): String =
    if (badge.hoursNeeded == 0) {
        stringResource(R.string.badge_how_first_session)
    } else {
        stringResource(R.string.badge_how_hours, badge.hoursNeeded)
    }
