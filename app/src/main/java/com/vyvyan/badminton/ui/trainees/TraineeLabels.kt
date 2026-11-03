package com.vyvyan.badminton.ui.trainees

import androidx.annotation.StringRes
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.Hand
import com.vyvyan.badminton.domain.model.Level

@get:StringRes
val Level.labelRes: Int
    get() = when (this) {
        Level.Beginner -> R.string.level_beginner
        Level.Intermediate -> R.string.level_intermediate
        Level.Advanced -> R.string.level_advanced
    }

@get:StringRes
val Hand.labelRes: Int
    get() = when (this) {
        Hand.Right -> R.string.hand_right
        Hand.Left -> R.string.hand_left
    }
