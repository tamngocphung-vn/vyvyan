package com.vyvyan.badminton.ui.drills

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.ui.trainees.labelRes

/** The category label, or null when it would just repeat the drill's name (e.g. "Smash" · Smash). */
@Composable
fun categoryLabelUnlessSameAs(category: DrillCategory, drillName: String): String? =
    stringResource(category.labelRes).takeUnless { it.equals(drillName.trim(), ignoreCase = true) }

/** A drill's tags for display: skills in display order, then level, then formats. */
@Composable
fun drillTagLabels(drill: Drill, includeLevel: Boolean = true): List<String> = buildList {
    drill.skills.sorted().forEach { add(stringResource(it.labelRes)) }
    if (includeLevel) drill.level?.let { add(stringResource(it.labelRes)) }
    drill.formats.sorted().forEach { add(stringResource(it.labelRes)) }
}

@get:StringRes
val DrillFormat.labelRes: Int
    get() = when (this) {
        DrillFormat.Solo -> R.string.drill_format_solo
        DrillFormat.Doubles -> R.string.drill_format_doubles
    }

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
