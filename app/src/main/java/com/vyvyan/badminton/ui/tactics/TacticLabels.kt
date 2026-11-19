package com.vyvyan.badminton.ui.tactics

import androidx.annotation.StringRes
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.Formation
import com.vyvyan.badminton.domain.model.TacticMode

@get:StringRes
val TacticMode.labelRes: Int
    get() = when (this) {
        TacticMode.Singles -> R.string.tactics_singles
        TacticMode.Doubles -> R.string.tactics_doubles
    }

@get:StringRes
val Formation.labelRes: Int
    get() = when (this) {
        Formation.DoublesServe, Formation.SinglesServe -> R.string.tactics_formation_serve
        Formation.DoublesAttack -> R.string.tactics_formation_attack
        Formation.DoublesDefence -> R.string.tactics_formation_defence
        Formation.SinglesBase -> R.string.tactics_formation_base
    }

/** For a court shown only as a picture next to text that already names it. */
fun Modifier.clearDescription(): Modifier = clearAndSetSemantics {}
