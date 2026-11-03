package com.vyvyan.badminton.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.vyvyan.badminton.R

/**
 * A trainee avatar sticker. [key] is what the database stores, so it must never change once
 * shipped (see assets/STICKERS.md). Add new stickers instead of renaming.
 */
data class Sticker(
    val key: String,
    @DrawableRes val imageRes: Int,
    @StringRes val nameRes: Int,
)

object Stickers {
    val all: List<Sticker> = listOf(
        Sticker("lycanroc", R.drawable.sticker_lycanroc, R.string.sticker_lycanroc),
        Sticker("reuniclus", R.drawable.sticker_reuniclus, R.string.sticker_reuniclus),
        Sticker("eternatus", R.drawable.sticker_eternatus, R.string.sticker_eternatus),
        Sticker("rayquaza_shiny", R.drawable.sticker_rayquaza_shiny, R.string.sticker_rayquaza_shiny),
        Sticker("eevee", R.drawable.sticker_eevee, R.string.sticker_eevee),
        Sticker("chewtle", R.drawable.sticker_chewtle, R.string.sticker_chewtle),
        Sticker("duskull", R.drawable.sticker_duskull, R.string.sticker_duskull),
        Sticker("mimikyu", R.drawable.sticker_mimikyu, R.string.sticker_mimikyu),
        Sticker("deoxys", R.drawable.sticker_deoxys, R.string.sticker_deoxys),
        Sticker("smeargle", R.drawable.sticker_smeargle, R.string.sticker_smeargle),
        Sticker("flareon", R.drawable.sticker_flareon, R.string.sticker_flareon),
        Sticker("toxapex", R.drawable.sticker_toxapex, R.string.sticker_toxapex),
        Sticker("whirlipede", R.drawable.sticker_whirlipede, R.string.sticker_whirlipede),
        Sticker("shuppet", R.drawable.sticker_shuppet, R.string.sticker_shuppet),
        Sticker("cubone", R.drawable.sticker_cubone, R.string.sticker_cubone),
        Sticker("furret", R.drawable.sticker_furret, R.string.sticker_furret),
        Sticker("chesnaught", R.drawable.sticker_chesnaught, R.string.sticker_chesnaught),
        Sticker("zangoose_shiny", R.drawable.sticker_zangoose_shiny, R.string.sticker_zangoose_shiny),
        Sticker("purrloin", R.drawable.sticker_purrloin, R.string.sticker_purrloin),
        Sticker("shellder", R.drawable.sticker_shellder, R.string.sticker_shellder),
        Sticker("kangaskhan", R.drawable.sticker_kangaskhan, R.string.sticker_kangaskhan),
        Sticker("snorlax", R.drawable.sticker_snorlax, R.string.sticker_snorlax),
        Sticker("totodile_shiny", R.drawable.sticker_totodile_shiny, R.string.sticker_totodile_shiny),
        Sticker("greavard", R.drawable.sticker_greavard, R.string.sticker_greavard),
        Sticker("goomy", R.drawable.sticker_goomy, R.string.sticker_goomy),
        Sticker("raichu", R.drawable.sticker_raichu, R.string.sticker_raichu),
        Sticker("capsakid", R.drawable.sticker_capsakid, R.string.sticker_capsakid),
        Sticker("totodile", R.drawable.sticker_totodile, R.string.sticker_totodile),
        Sticker("sprigatito", R.drawable.sticker_sprigatito, R.string.sticker_sprigatito),
    )

    private val byKey = all.associateBy { it.key }

    val fallback: Sticker = byKey.getValue("eevee")

    /** Unknown or missing keys (e.g. a removed sticker) fall back to Eevee instead of crashing. */
    fun fromKey(key: String?): Sticker = byKey[key] ?: fallback
}
