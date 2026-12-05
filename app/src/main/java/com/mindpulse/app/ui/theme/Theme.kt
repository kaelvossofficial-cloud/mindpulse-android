package com.mindpulse.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.ThemePreference

@Immutable
data class MindPulseExtendedColors(
    val canvas: Color,
    val card: Color,
    val subtleSurface: Color,
    val border: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val cobalt: Color,
    val cobaltSoft: Color,
    val fresh: Color,
    val freshSoft: Color,
    val strained: Color,
    val strainedSoft: Color,
    val cracking: Color,
    val crackingSoft: Color,
    val fried: Color,
    val friedSoft: Color,
    val isDark: Boolean
) {
    fun colorFor(state: NeuroState): Color = when (state) {
        NeuroState.FRESH -> fresh
        NeuroState.STRAINED -> strained
        NeuroState.CRACKING -> cracking
        NeuroState.FRIED -> fried
    }

    fun softColorFor(state: NeuroState): Color = when (state) {
        NeuroState.FRESH -> freshSoft
        NeuroState.STRAINED -> strainedSoft
        NeuroState.CRACKING -> crackingSoft
        NeuroState.FRIED -> friedSoft
    }
}

private val LightExtendedColors = MindPulseExtendedColors(
    canvas = AlabasterCanvas,
    card = PureWhiteCard,
    subtleSurface = SubtleSurface,
    border = HairlineBorder,
    inkPrimary = ObsidianInk,
    inkSecondary = SlateSecondary,
    cobalt = ElectricCobalt,
    cobaltSoft = CobaltSoft,
    fresh = EmeraldFresh,
    freshSoft = EmeraldSoft,
    strained = AmberStrained,
    strainedSoft = AmberSoft,
    cracking = CoralCracking,
    crackingSoft = CoralSoft,
    fried = CrimsonFried,
    friedSoft = CrimsonSoft,
    isDark = false
)

private val DarkExtendedColors = MindPulseExtendedColors(
    canvas = DarkSlateCanvas,
    card = DarkCardSurface,
    subtleSurface = DarkSubtleSurface,
    border = DarkHairlineBorder,
    inkPrimary = DarkInkPrimary,
    inkSecondary = DarkInkSecondary,
    cobalt = DarkCobalt,
    cobaltSoft = DarkCobaltSoft,
    fresh = EmeraldFresh,
    freshSoft = Color(0xFF064E3B),
    strained = AmberStrained,
    strainedSoft = Color(0xFF78350F),
    cracking = CoralCracking,
    crackingSoft = Color(0xFF7C2D12),
    fried = CrimsonFried,
    friedSoft = Color(0xFF7F1D1D),
    isDark = true
)

private val LightMaterialColors = lightColorScheme(
    primary = ElectricCobalt,
    onPrimary = PureWhiteCard,
    primaryContainer = CobaltSoft,
    onPrimaryContainer = ObsidianInk,
    secondary = EmeraldFresh,
    onSecondary = PureWhiteCard,
    background = AlabasterCanvas,
    onBackground = ObsidianInk,
    surface = PureWhiteCard,
    onSurface = ObsidianInk,
    surfaceVariant = SubtleSurface,
    onSurfaceVariant = SlateSecondary,
    outline = HairlineBorder,
    error = CrimsonFried,
    onError = PureWhiteCard
)

private val DarkMaterialColors = darkColorScheme(
    primary = DarkCobalt,
    onPrimary = DarkSlateCanvas,
    primaryContainer = DarkCobaltSoft,
    onPrimaryContainer = DarkInkPrimary,
    secondary = EmeraldFresh,
    onSecondary = DarkSlateCanvas,
    background = DarkSlateCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkCardSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSubtleSurface,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkHairlineBorder,
    error = CrimsonFried,
    onError = DarkInkPrimary
)

val LocalMindPulseColors = staticCompositionLocalOf { LightExtendedColors }

object MindPulseTheme {
    val colors: MindPulseExtendedColors
        @Composable
        get() = LocalMindPulseColors.current
}

@Composable
fun MindPulseTheme(
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val colorScheme = if (darkTheme) DarkMaterialColors else LightMaterialColors

    CompositionLocalProvider(LocalMindPulseColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MindPulseTypography,
            shapes = MindPulseShapes,
            content = content
        )
    }
}
