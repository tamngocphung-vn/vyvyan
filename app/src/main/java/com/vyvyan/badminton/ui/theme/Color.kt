package com.vyvyan.badminton.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Generated from the calendar.jpg palette with Material Color Utilities:
// primary = coral #D85430, secondary = teal #6CC0CC, tertiary = gold #E8B13A.
// Regenerate rather than hand-editing individual roles.

val lightPrimary = Color(0xFFA83210)
val lightOnPrimary = Color(0xFFFFFFFF)
val lightPrimaryContainer = Color(0xFFCA4A27)
val lightOnPrimaryContainer = Color(0xFFFFFBFF)
val lightSecondary = Color(0xFF006973)
val lightOnSecondary = Color(0xFFFFFFFF)
val lightSecondaryContainer = Color(0xFF9CF0FC)
val lightOnSecondaryContainer = Color(0xFF006F7A)
val lightTertiary = Color(0xFF785600)
val lightOnTertiary = Color(0xFFFFFFFF)
val lightTertiaryContainer = Color(0xFF976D00)
val lightOnTertiaryContainer = Color(0xFFFFFBFF)
val lightError = Color(0xFFBA1A1A)
val lightOnError = Color(0xFFFFFFFF)
val lightErrorContainer = Color(0xFFFFDAD6)
val lightOnErrorContainer = Color(0xFF93000A)
val lightBackground = Color(0xFFFFF8F6)
val lightOnBackground = Color(0xFF201A19)
val lightSurface = Color(0xFFFFF8F6)
val lightOnSurface = Color(0xFF201A19)
val lightSurfaceVariant = Color(0xFFF5DDD8)
val lightOnSurfaceVariant = Color(0xFF53433F)
val lightOutline = Color(0xFF85736E)
val lightOutlineVariant = Color(0xFFD8C2BC)
val lightScrim = Color(0xFF000000)
val lightInverseSurface = Color(0xFF362F2D)
val lightInverseOnSurface = Color(0xFFFBEEEB)
val lightInversePrimary = Color(0xFFFFB5A1)
val lightSurfaceDim = Color(0xFFE4D7D4)
val lightSurfaceBright = Color(0xFFFFF8F6)
val lightSurfaceContainerLowest = Color(0xFFFFFFFF)
val lightSurfaceContainerLow = Color(0xFFFEF1EE)
val lightSurfaceContainer = Color(0xFFF8EBE8)
val lightSurfaceContainerHigh = Color(0xFFF3E5E2)
val lightSurfaceContainerHighest = Color(0xFFEDE0DD)

val darkPrimary = Color(0xFFFFB5A1)
val darkOnPrimary = Color(0xFF601300)
val darkPrimaryContainer = Color(0xFFF0653F)
val darkOnPrimaryContainer = Color(0xFF310600)
val darkSecondary = Color(0xFF80D3E0)
val darkOnSecondary = Color(0xFF00363C)
val darkSecondaryContainer = Color(0xFF00717C)
val darkOnSecondaryContainer = Color(0xFF9EF1FE)
val darkTertiary = Color(0xFFF6BE46)
val darkOnTertiary = Color(0xFF412D00)
val darkTertiaryContainer = Color(0xFFBA880A)
val darkOnTertiaryContainer = Color(0xFF1E1300)
val darkError = Color(0xFFFFB4AB)
val darkOnError = Color(0xFF690005)
val darkErrorContainer = Color(0xFF93000A)
val darkOnErrorContainer = Color(0xFFFFDAD6)
val darkBackground = Color(0xFF181211)
val darkOnBackground = Color(0xFFEDE0DD)
val darkSurface = Color(0xFF181211)
val darkOnSurface = Color(0xFFEDE0DD)
val darkSurfaceVariant = Color(0xFF53433F)
val darkOnSurfaceVariant = Color(0xFFD8C2BC)
val darkOutline = Color(0xFFA08C88)
val darkOutlineVariant = Color(0xFF53433F)
val darkScrim = Color(0xFF000000)
val darkInverseSurface = Color(0xFFEDE0DD)
val darkInverseOnSurface = Color(0xFF362F2D)
val darkInversePrimary = Color(0xFFAB3412)
val darkSurfaceDim = Color(0xFF181211)
val darkSurfaceBright = Color(0xFF3F3736)
val darkSurfaceContainerLowest = Color(0xFF120D0B)
val darkSurfaceContainerLow = Color(0xFF201A19)
val darkSurfaceContainer = Color(0xFF251E1D)
val darkSurfaceContainerHigh = Color(0xFF2F2827)
val darkSurfaceContainerHighest = Color(0xFF3B3331)

// Brand colours used outside the M3 roles: the near-black header band from calendar.jpg.
val Ink = Color(0xFF141213)
val Teal = Color(0xFF6CC0CC)

// Chart colours, adjusted from coral, teal and gold until each set passed a colour-blindness and contrast check
// against its theme's surface. The M3 roles fail it: they're tuned for text, not for filled shapes.
val lightChartSeries = listOf(Color(0xFFD85430), Color(0xFF008EA8), Color(0xFFB87F00))
val lightChartOther = Color(0xFF7F8791)
val lightActivityLevels = listOf(Color(0xFFCDA94E), Color(0xFFB98D28), Color(0xFF9E7300), Color(0xFF7A5A00))
val darkChartSeries = listOf(Color(0xFFE8623E), Color(0xFF00A0BA), Color(0xFFBD8A10))
val darkChartOther = Color(0xFF868C96)
val darkActivityLevels = listOf(Color(0xFF6E5520), Color(0xFF957227), Color(0xFFBC8F2B), Color(0xFFE8B13A))

/**
 * The tactics board. A dark court in both themes, so the white lines and the coloured dots read the same way. Dots
 * also carry a letter, so the two teams don't rely on colour alone.
 */
@Immutable
data class BoardColors(
    val court: Color,
    val surround: Color,
    val line: Color,
    val ourTeam: Color,
    val opponents: Color,
    val onPlayer: Color,
    val shuttle: Color,
    val shot: Color,
)

val TacticBoardColors = BoardColors(
    court = Color(0xFF1E3A34),
    surround = Color(0xFF14231F),
    line = Color(0xFFE8EEEC),
    ourTeam = Color(0xFFF0653F),
    opponents = Color(0xFF6CC0CC),
    onPlayer = Ink,
    shuttle = Color.White,
    shot = Color(0xFFF6BE46),
)
