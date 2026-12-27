package com.manoj.nexus.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.manoj.nexus.designsystem.NexusPalette as P

/** The five product modes from the AI Nexus concept. Each tints the brand accent. */
enum class NexusMode(val label: String, val description: String) {
    Explore("Explore", "Search and discovery"),
    Work("Work", "Research, automation and productivity"),
    Personal("Personal", "Your memory and assistance"),
    Learn("Learn", "Interactive learning"),
    Creative("Creative", "Ideas, design and content"),
}

/** Mood presets (feature 13). They change density, accent and what the home page shows. */
enum class Mood(val label: String) { Default("Default"), Focus("Focus"), Relax("Relax"), Creative("Creative"), Learning("Learning"), Professional("Professional") }

enum class ThemeChoice(val label: String) { System("Follow system"), Light("Light"), Dark("Dark") }

private val LightScheme = lightColorScheme(
    primary = P.Indigo40, onPrimary = Color.White,
    primaryContainer = P.Indigo90, onPrimaryContainer = P.Indigo10,
    secondary = P.Slate40, onSecondary = Color.White,
    secondaryContainer = P.Slate90, onSecondaryContainer = P.Slate10,
    tertiary = P.Teal40, onTertiary = Color.White,
    tertiaryContainer = P.Teal90, onTertiaryContainer = P.Teal10,
    error = P.Red40, onError = Color.White,
    errorContainer = P.Red90, onErrorContainer = P.Red10,
    background = P.Neutral98, onBackground = P.Neutral10,
    surface = P.Neutral98, onSurface = P.Neutral10,
    surfaceVariant = Color(0xFFE4E1EC), onSurfaceVariant = P.NeutralVariant30,
    outline = P.NeutralVariant50, outlineVariant = P.NeutralVariant80,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF4),
    surfaceContainerHigh = Color(0xFFEAE7EF),
    surfaceContainerHighest = Color(0xFFE4E1E9),
)

private val DarkScheme = darkColorScheme(
    primary = P.Indigo80, onPrimary = P.Indigo20,
    primaryContainer = P.Indigo30, onPrimaryContainer = P.Indigo90,
    secondary = P.Slate80, onSecondary = P.Slate20,
    secondaryContainer = P.Slate30, onSecondaryContainer = P.Slate90,
    tertiary = P.Teal80, onTertiary = P.Teal20,
    tertiaryContainer = P.Teal30, onTertiaryContainer = P.Teal90,
    error = P.Red80, onError = P.Red20,
    errorContainer = P.Red30, onErrorContainer = P.Red90,
    background = P.Neutral6, onBackground = P.Neutral90,
    surface = P.Neutral6, onSurface = P.Neutral90,
    surfaceVariant = Color(0xFF47464F), onSurfaceVariant = P.NeutralVariant80,
    outline = P.NeutralVariant60, outlineVariant = P.NeutralVariant30,
    surfaceContainerLowest = Color(0xFF0D0B14),
    surfaceContainerLow = Color(0xFF1B1B21),
    surfaceContainer = Color(0xFF1F1F25),
    surfaceContainerHigh = Color(0xFF2A2930),
    surfaceContainerHighest = Color(0xFF35343B),
)

/** High-contrast variants push secondary text and outlines to AAA levels. */
private fun ColorScheme.highContrast(dark: Boolean): ColorScheme = if (dark) copy(
    primary = P.Indigo90, onPrimary = P.Indigo10,
    onSurfaceVariant = Color(0xFFF2EFF7), outline = P.NeutralVariant80,
    surface = Color.Black, background = Color.Black, onSurface = Color.White,
) else copy(
    primary = P.Indigo20, onPrimary = Color.White,
    onSurfaceVariant = P.Neutral10, outline = P.NeutralVariant30,
    surface = Color.White, background = Color.White, onSurface = Color.Black,
)

/** Mode accent: a light touch on the tertiary role so the brand stays consistent. */
private fun ColorScheme.withMode(mode: NexusMode, dark: Boolean): ColorScheme = when (mode) {
    NexusMode.Explore, NexusMode.Personal -> this
    NexusMode.Work -> copy(tertiary = if (dark) P.Slate80 else P.Slate40, onTertiary = if (dark) P.Slate20 else Color.White)
    NexusMode.Learn -> copy(
        tertiary = if (dark) P.SuccessDark else P.SuccessLight,
        onTertiary = if (dark) Color(0xFF00390F) else Color.White,
    )
    NexusMode.Creative -> copy(
        tertiary = if (dark) P.WarningDark else P.WarningLight,
        onTertiary = if (dark) Color(0xFF3F2E00) else Color.White,
    )
}

/** Type scale. Every size is in sp so it follows the system font size. */
fun nexusTypography(readingFamily: FontFamily = FontFamily.SansSerif): Typography {
    val base = Typography()
    val ui = FontFamily.SansSerif
    return base.copy(
        displaySmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 44.sp),
        headlineMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
        headlineSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.01.em),
        titleSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = readingFamily, fontSize = 16.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontFamily = readingFamily, fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontFamily = ui, fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
        labelSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    )
}

@Composable
fun NexusTheme(
    dark: Boolean,
    highContrast: Boolean = false,
    reducedMotion: Boolean = false,
    mode: NexusMode = NexusMode.Explore,
    dynamicScheme: ColorScheme? = null,
    glass: Boolean = true,
    aiActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    var scheme = dynamicScheme ?: if (dark) DarkScheme else LightScheme
    if (dynamicScheme == null) scheme = scheme.withMode(mode, dark)
    if (highContrast) scheme = scheme.highContrast(dark)
    // While AI works, the accent moves to the AI colours (teal), so the change is visible across the app.
    val ms = if (reducedMotion) 0 else 400
    val primary by animateColorAsState(if (aiActive && !highContrast) (if (dark) P.Teal80 else P.Teal35) else scheme.primary, tween(ms), label = "primary")
    val onPrimary by animateColorAsState(if (aiActive && !highContrast) (if (dark) P.Teal20 else Color.White) else scheme.onPrimary, tween(ms), label = "onPrimary")
    val primaryContainer by animateColorAsState(if (aiActive && !highContrast) (if (dark) P.Teal30 else P.Teal90) else scheme.primaryContainer, tween(ms), label = "pc")
    val onPrimaryContainer by animateColorAsState(if (aiActive && !highContrast) (if (dark) P.Teal90 else P.Teal10) else scheme.onPrimaryContainer, tween(ms), label = "opc")
    scheme = scheme.copy(primary = primary, onPrimary = onPrimary, primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer)
    val radii = Radii()
    val extras = NexusExtraColors(
        success = if (dark) P.SuccessDark else P.SuccessLight,
        warning = if (dark) P.WarningDark else P.WarningLight,
        aiAccent = scheme.tertiary,
        onAiAccent = scheme.onTertiary,
    )
    CompositionLocalProvider(
        LocalSpacing provides Spacing(),
        LocalSizes provides Sizes(),
        LocalRadii provides radii,
        LocalMotion provides Motion(reduced = reducedMotion),
        LocalExtraColors provides extras,
        LocalGlass provides (glass && !highContrast),
        LocalAiActive provides aiActive,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = nexusTypography(),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(radii.xs),
                small = RoundedCornerShape(radii.sm),
                medium = RoundedCornerShape(radii.md),
                large = RoundedCornerShape(radii.lg),
                extraLarge = RoundedCornerShape(radii.xl),
            ),
            content = content,
        )
    }
}

/** Short accessors so screens read `Nexus.spacing.lg`. */
object Nexus {
    val spacing: Spacing @Composable get() = LocalSpacing.current
    val sizes: Sizes @Composable get() = LocalSizes.current
    val radii: Radii @Composable get() = LocalRadii.current
    val motion: Motion @Composable get() = LocalMotion.current
    val extra: NexusExtraColors @Composable get() = LocalExtraColors.current
}
