package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val label: String, val shortLabel: String) {
    SYSTEM("System Default", "System"),
    LIGHT("Light Mode", "Light"),
    DARK("Dark Mode", "Dark"),
}

@Immutable
data class ConsistencyVisualTokens(
    val empty: Color,
    val low: Color,
    val moderate: Color,
    val high: Color,
    val primaryGreen: Color,
    val secondaryGreen: Color,
    val subtleGreenSurface: Color,
    val gridLine: Color,
    val axisLabel: Color,
    val distractionTone: Color,
)

private val LightConsistencyTokens = ConsistencyVisualTokens(
    empty = GreenScaleLightEmpty,
    low = GreenScaleLightLow,
    moderate = GreenScaleLightMid,
    high = GreenScaleLightHigh,
    primaryGreen = GreenScaleLightLine,
    secondaryGreen = LightSecondaryGreen,
    subtleGreenSurface = LightSubtleGreenSurface,
    gridLine = LightBorder,
    axisLabel = LightSecondaryText,
    distractionTone = MutedDistractionLight,
)

private val DarkConsistencyTokens = ConsistencyVisualTokens(
    empty = GreenScaleDarkEmpty,
    low = GreenScaleDarkLow,
    moderate = GreenScaleDarkMid,
    high = GreenScaleDarkHigh,
    primaryGreen = GreenScaleDarkLine,
    secondaryGreen = DarkSecondaryGreen,
    subtleGreenSurface = DarkSubtleGreenSurface,
    gridLine = DarkBorder,
    axisLabel = DarkSecondaryText,
    distractionTone = MutedDistractionDark,
)

val LocalConsistencyTokens = staticCompositionLocalOf { LightConsistencyTokens }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = LightPrimaryGreen,
    onPrimary = Color.White,
    primaryContainer = LightSubtleGreenSurface,
    onPrimaryContainer = LightPrimaryText,
    secondary = LightSecondaryAccent,
    onSecondary = LightPrimaryText,
    secondaryContainer = LightSecondaryAccentContainer,
    onSecondaryContainer = LightOnSecondaryAccentContainer,
    tertiary = LightSecondaryGreen,
    onTertiary = Color.White,
    tertiaryContainer = LightSecondaryBackground,
    onTertiaryContainer = LightPrimaryText,
    background = LightMainBackground,
    onBackground = LightPrimaryText,
    surface = LightCardBackground,
    onSurface = LightPrimaryText,
    surfaceVariant = LightSecondaryBackground,
    onSurfaceVariant = LightSecondaryText,
    outline = LightBorder,
    outlineVariant = LightBorder,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryGreen,
    onPrimary = DarkMainBackground,
    primaryContainer = DarkSubtleGreenSurface,
    onPrimaryContainer = DarkPrimaryText,
    secondary = DarkSecondaryAccent,
    onSecondary = DarkMainBackground,
    secondaryContainer = DarkSecondaryAccentContainer,
    onSecondaryContainer = DarkOnSecondaryAccentContainer,
    tertiary = DarkSecondaryGreen,
    onTertiary = DarkMainBackground,
    tertiaryContainer = DarkSecondaryBackground,
    onTertiaryContainer = DarkPrimaryText,
    background = DarkMainBackground,
    onBackground = DarkPrimaryText,
    surface = DarkCardBackground,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkSecondaryBackground,
    onSurfaceVariant = DarkSecondaryText,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun isThemeDark(mode: AppThemeMode): Boolean {
    return when (mode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun CadenceTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = isThemeDark(themeMode)
    val reducedMotion = rememberReducedMotion()
    val targetScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val targetConsistency = if (darkTheme) DarkConsistencyTokens else LightConsistencyTokens

    val animatedScheme = animateColorScheme(target = targetScheme, reducedMotion = reducedMotion)

    val animDuration = if (reducedMotion) 0 else 280
    val animEmpty by animateColorAsState(targetConsistency.empty, tween(animDuration), label = "c_empty")
    val animLow by animateColorAsState(targetConsistency.low, tween(animDuration), label = "c_low")
    val animMod by animateColorAsState(targetConsistency.moderate, tween(animDuration), label = "c_mod")
    val animHigh by animateColorAsState(targetConsistency.high, tween(animDuration), label = "c_high")
    val animPrimaryGreen by animateColorAsState(targetConsistency.primaryGreen, tween(animDuration), label = "c_pg")
    val animSecGreen by animateColorAsState(targetConsistency.secondaryGreen, tween(animDuration), label = "c_sg")
    val animSubtleGreen by animateColorAsState(targetConsistency.subtleGreenSurface, tween(animDuration), label = "c_subg")
    val animGrid by animateColorAsState(targetConsistency.gridLine, tween(animDuration), label = "c_grid")
    val animAxis by animateColorAsState(targetConsistency.axisLabel, tween(animDuration), label = "c_axis")
    val animDistraction by animateColorAsState(targetConsistency.distractionTone, tween(animDuration), label = "c_dist")

    val animatedConsistency = ConsistencyVisualTokens(
        empty = animEmpty,
        low = animLow,
        moderate = animMod,
        high = animHigh,
        primaryGreen = animPrimaryGreen,
        secondaryGreen = animSecGreen,
        subtleGreenSurface = animSubtleGreen,
        gridLine = animGrid,
        axisLabel = animAxis,
        distractionTone = animDistraction,
    )

    CompositionLocalProvider(
        LocalConsistencyTokens provides animatedConsistency,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = CadenceTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

@Composable
private fun animateColorScheme(
    target: ColorScheme,
    reducedMotion: Boolean,
): ColorScheme {
    val duration = if (reducedMotion) 0 else 280
    val spec = tween<Color>(durationMillis = duration)

    val primary by animateColorAsState(target.primary, spec, label = "cs_primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "cs_onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "cs_primaryCont")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "cs_onPrimaryCont")
    val secondary by animateColorAsState(target.secondary, spec, label = "cs_secondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "cs_onSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "cs_secCont")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "cs_onSecCont")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "cs_tertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "cs_onTertiary")
    val background by animateColorAsState(target.background, spec, label = "cs_bg")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "cs_onBg")
    val surface by animateColorAsState(target.surface, spec, label = "cs_surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "cs_onSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "cs_surfVar")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "cs_onSurfVar")
    val outline by animateColorAsState(target.outline, spec, label = "cs_outline")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outline,
    )
}
