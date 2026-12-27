package com.manoj.nexus.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Nexus Design System: raw tokens.
 *
 * Every screen reads spacing, shape, size and motion from these tokens and never
 * hard-codes a number. Colour pairs were checked for WCAG 2.2 contrast
 * (see docs/DESIGN_SYSTEM.md for the measured ratios).
 */
object NexusPalette {
    // Light
    val Indigo40 = Color(0xFF4A3AD9)
    val Indigo10 = Color(0xFF150067)
    val Indigo90 = Color(0xFFE4DFFF)
    val Slate40 = Color(0xFF5D5C72)
    val Slate10 = Color(0xFF1A1A2C)
    val Slate90 = Color(0xFFE2E0F9)
    val Teal40 = Color(0xFF006B5E)
    /** Darker teal for AI-mode text drawn straight on the glass backdrop (5.6:1 at worst). */
    val Teal35 = Color(0xFF00574C)
    val Teal10 = Color(0xFF00201B)
    val Teal90 = Color(0xFF9EF2E0)
    val Red40 = Color(0xFFBA1A1A)
    val Red10 = Color(0xFF410002)
    val Red90 = Color(0xFFFFDAD6)
    val Neutral98 = Color(0xFFFBF8FF)
    val Neutral10 = Color(0xFF1B1B21)
    val NeutralVariant30 = Color(0xFF47464F)
    val NeutralVariant50 = Color(0xFF787680)
    val NeutralVariant80 = Color(0xFFC8C5D0)

    // Dark
    val Indigo80 = Color(0xFFC6BFFF)
    val Indigo20 = Color(0xFF2A1A9E)
    val Indigo30 = Color(0xFF3B29C2)
    val Slate80 = Color(0xFFC6C4DD)
    val Slate20 = Color(0xFF2F2F42)
    val Slate30 = Color(0xFF45455A)
    val Teal80 = Color(0xFF82D5C4)
    val Teal20 = Color(0xFF00382F)
    val Teal30 = Color(0xFF005047)
    val Red80 = Color(0xFFFFB4AB)
    val Red20 = Color(0xFF690005)
    val Red30 = Color(0xFF93000A)
    val Neutral6 = Color(0xFF121019)
    val Neutral90 = Color(0xFFE4E1E9)
    val NeutralVariant60 = Color(0xFF918F9A)

    // Status (text-safe on surface in each theme)
    val SuccessLight = Color(0xFF1E6B32)
    val SuccessDark = Color(0xFF8BD89A)
    val WarningLight = Color(0xFF7A5900)
    val WarningDark = Color(0xFFF5BF48)
}

/** 4dp base grid. Use these names, never raw dp, for padding and gaps. */
@Immutable
data class Spacing(
    val none: Dp = 0.dp,
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 48.dp,
    /** Horizontal page margin for phone widths. */
    val gutter: Dp = 16.dp,
)

/** Sizes that protect accessibility. */
@Immutable
data class Sizes(
    /** Minimum touch target (WCAG 2.5.8 / Material: 48dp). */
    val touchTarget: Dp = 48.dp,
    val iconSm: Dp = 18.dp,
    val icon: Dp = 24.dp,
    val iconLg: Dp = 32.dp,
    val avatar: Dp = 40.dp,
    val omniboxHeight: Dp = 52.dp,
    val bottomBarHeight: Dp = 64.dp,
    val progressHeight: Dp = 3.dp,
    val focusRing: Dp = 3.dp,
)

@Immutable
data class Radii(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 28.dp,
    val pill: Dp = 999.dp,
)

/** Motion tokens. When reduced motion is on every duration collapses to 0. */
@Immutable
data class Motion(
    val reduced: Boolean = false,
    val short: Int = 150,
    val medium: Int = 250,
    val long: Int = 400,
) {
    fun duration(ms: Int): Int = if (reduced) 0 else ms
}

/** Extra semantic colours Material 3 does not name. */
@Immutable
data class NexusExtraColors(
    val success: Color,
    val warning: Color,
    val aiAccent: Color,
    val onAiAccent: Color,
)

val LocalSpacing = staticCompositionLocalOf { Spacing() }
val LocalSizes = staticCompositionLocalOf { Sizes() }
val LocalRadii = staticCompositionLocalOf { Radii() }
val LocalMotion = staticCompositionLocalOf { Motion() }
val LocalExtraColors = staticCompositionLocalOf {
    NexusExtraColors(
        NexusPalette.SuccessLight, NexusPalette.WarningLight,
        NexusPalette.Teal40, Color.White,
    )
}
