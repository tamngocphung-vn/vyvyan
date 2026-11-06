package com.vyvyan.badminton.ui.profile

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.Badge
import com.vyvyan.badminton.domain.EarnedBadge
import com.vyvyan.badminton.ui.components.weekdayDateText

private val BadgeSize = 52.dp
private val BadgeDetailSize = 160.dp

@get:StringRes
private val Badge.nameRes: Int
    get() = when (this) {
        Badge.FirstServe -> R.string.badge_first_serve
        Badge.CourtExplorer -> R.string.badge_court_explorer
        Badge.ShuttleHunter -> R.string.badge_shuttle_hunter
        Badge.RallyRanger -> R.string.badge_rally_ranger
        Badge.CourtConqueror -> R.string.badge_court_conqueror
        Badge.ShuttleDemon -> R.string.badge_shuttle_demon
    }

@get:DrawableRes
private val Badge.imageRes: Int
    get() = when (this) {
        Badge.FirstServe -> R.drawable.badge_first_serve
        Badge.CourtExplorer -> R.drawable.badge_court_explorer
        Badge.ShuttleHunter -> R.drawable.badge_shuttle_hunter
        Badge.RallyRanger -> R.drawable.badge_rally_ranger
        Badge.CourtConqueror -> R.drawable.badge_court_conqueror
        Badge.ShuttleDemon -> R.drawable.badge_shuttle_demon
    }

/** Only earned badges show, so a new trainee's card has no empty spaces. Tapping one shows its details. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BadgeRow(badges: List<EarnedBadge>) {
    var openBadge by rememberSaveable { mutableStateOf<Badge?>(null) }
    if (badges.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.badges_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            badges.forEach { earned ->
                Image(
                    painter = painterResource(earned.badge.imageRes),
                    contentDescription = stringResource(earned.badge.nameRes),
                    modifier = Modifier
                        .size(BadgeSize)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) { openBadge = earned.badge }
                        .padding(4.dp),
                )
            }
        }
    }
    badges.firstOrNull { it.badge == openBadge }?.let { earned -> BadgeSheet(earned) { openBadge = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BadgeSheet(earned: EarnedBadge, onClose: () -> Unit) {
    val hours = earned.badge.hoursNeeded
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        ) {
            Image(
                painter = painterResource(earned.badge.imageRes),
                contentDescription = null, // the name is right below
                modifier = Modifier.size(BadgeDetailSize),
            )
            Text(
                text = stringResource(earned.badge.nameRes),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (hours == 0) stringResource(R.string.badge_how_first_session) else stringResource(R.string.badge_how_hours, hours),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.badge_earned_on, weekdayDateText(earned.earnedOn, showYear = true)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
