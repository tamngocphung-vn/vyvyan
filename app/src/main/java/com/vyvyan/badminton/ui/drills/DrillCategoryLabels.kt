package com.vyvyan.badminton.ui.drills

import androidx.annotation.StringRes
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.DrillCategory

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
