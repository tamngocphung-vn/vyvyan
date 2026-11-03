package com.vyvyan.badminton.ui.drills

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.DrillCategory

/** The category label, or null when it would just repeat the drill's name (e.g. "Smash" · Smash). */
@Composable
fun categoryLabelUnlessSameAs(category: DrillCategory, drillName: String): String? =
    stringResource(category.labelRes).takeUnless { it.equals(drillName.trim(), ignoreCase = true) }

@get:StringRes
val DrillCategory.labelRes: Int
    get() = when (this) {
        DrillCategory.Serve -> R.string.drill_category_serve
        DrillCategory.Clear -> R.string.drill_category_clear
        DrillCategory.Drive -> R.string.drill_category_drive
        DrillCategory.Drop -> R.string.drill_category_drop
        DrillCategory.Smash -> R.string.drill_category_smash
        DrillCategory.Net -> R.string.drill_category_net
        DrillCategory.Defense -> R.string.drill_category_defense
        DrillCategory.Footwork -> R.string.drill_category_footwork
        DrillCategory.Fitness -> R.string.drill_category_fitness
        DrillCategory.GamePlay -> R.string.drill_category_game_play
    }
