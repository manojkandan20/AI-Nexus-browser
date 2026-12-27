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
    // Colour says who is acting: indigo is the person, amber is Nexus.
    // Light
    val Ground = Color(0xFFEEF0FA)
    val Ink = Color(0xFF17142E)
    val InkQuiet = Color(0xFF4B4766)
    val Outline = Color(0xFF7C7896)
    val Divider = Color(0xFFD3D4E6)
    val Indigo = Color(0xFF4030C8)
    val IndigoSoft = Color(0xFFDEDBFF)
    /** High-contrast light theme. */
    val IndigoDeep = Color(0xFF1B0F8A)

    // Nexus. Amber is a fill with ink on top; AmberInk is the same idea for text and thin lines on light surfaces.
    val Amber = Color(0xFFFFB938)
    val AmberInk = Color(0xFF7A4B00)
    val AmberSoft = Color(0xFFFFEBC2)
    val AmberSoftDark = Color(0xFF4A3714)

    val Red40 = Color(0xFFA8201A)
    val Red10 = Color(0xFF410002)
    val Red90 = Color(0xFFFFDAD6)

    // Dark
    val Night = Color(0xFF121026)
    val NightSurface = Color(0xFF211E40)
    val Moon = Color(0xFFF1F0FA)
    val MoonQuiet = Color(0xFFC4C1DB)
    val NightOutline = Color(0xFF8A86A8)
    val NightDivider = Color(0xFF3A3660)
    val IndigoLight = Color(0xFFBDB5FF)
    val IndigoSoftDark = Color(0xFF3A3468)
    val Red80 = Color(0xFFFFB4AB)
    val Red20 = Color(0xFF690005)
    val Red30 = Color(0xFF93000A)

    // Status (text-safe on surface in each theme)
    val SuccessLight = Color(0xFF14613A)
    val SuccessDark = Color(0xFF8BD89A)
    val WarningLight = Color(0xFF7A4B00)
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
    /** Main actions: buttons at the end of a task, the bar on the home page. */
    val action: Dp = 56.dp,
    /** Round markers on the trail. */
    val trailNode: Dp = 40.dp,
    val iconSm: Dp = 18.dp,
    val icon: Dp = 24.dp,
    val iconLg: Dp = 32.dp,
    val avatar: Dp = 40.dp,
    val omniboxHeight: Dp = 52.dp,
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
    /** Fill for anything Nexus is doing. Always pair with [onAiAccent]; never use it as text on a light surface. */
    val aiAccent: Color,
    val onAiAccent: Color,
    /** The same meaning for text, icons and thin lines. */
    val aiText: Color,
)

val LocalSpacing = staticCompositionLocalOf { Spacing() }
val LocalSizes = staticCompositionLocalOf { Sizes() }
val LocalRadii = staticCompositionLocalOf { Radii() }
val LocalMotion = staticCompositionLocalOf { Motion() }
val LocalExtraColors = staticCompositionLocalOf {
    NexusExtraColors(
        NexusPalette.SuccessLight, NexusPalette.WarningLight,
        NexusPalette.Amber, NexusPalette.Ink, NexusPalette.AmberInk,
    )
}
