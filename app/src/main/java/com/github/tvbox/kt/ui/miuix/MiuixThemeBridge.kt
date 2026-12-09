package com.github.tvbox.kt.ui.miuix

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles

/**
 * Bridge between the app's legacy Material3 / tv-material3 tokens and Miuix.
 *
 * Screens keep calling `MaterialTheme.colorScheme.*` / `MaterialTheme.typography.*`;
 * this object resolves those names against the active Miuix theme, while all
 * rendering is performed by Miuix components.
 */
object MaterialTheme {
    val colorScheme: ColorSchemeTokens
        @Composable @ReadOnlyComposable
        get() = ColorSchemeTokens.from(MiuixTheme.colorScheme)

    val typography: TypographyTokens
        @Composable @ReadOnlyComposable
        get() = TypographyTokens
}

/** Material3-shaped color names backed by Miuix [Colors]. */
data class ColorSchemeTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryVariant: Color,
    val onPrimaryVariant: Color,
    val disabledPrimary: Color,
    val disabledOnPrimary: Color,
    val disabledPrimaryButton: Color,
    val disabledOnPrimaryButton: Color,
    val disabledPrimarySlider: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryVariant: Color,
    val onSecondaryVariant: Color,
    val disabledSecondary: Color,
    val disabledSecondaryVariant: Color,
    val disabledOnSecondaryVariant: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val onBackgroundVariant: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val onSurfaceSecondary: Color,
    val onSurfaceVariantSummary: Color,
    val onSurfaceVariantActions: Color,
    val disabledOnSurface: Color,
    val surfaceContainer: Color,
    val onSurfaceContainer: Color,
    val onSurfaceContainerVariant: Color,
    val surfaceContainerHigh: Color,
    val onSurfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val onSurfaceContainerHighest: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val borderVariant: Color,
    val outline: Color,
    val dividerLine: Color,
    val windowDimming: Color,
) {
    companion object {
        @Composable @ReadOnlyComposable
        fun from(c: Colors): ColorSchemeTokens = ColorSchemeTokens(
            primary = c.primary,
            onPrimary = c.onPrimary,
            primaryVariant = c.primaryVariant,
            onPrimaryVariant = c.onPrimaryVariant,
            disabledPrimary = c.disabledPrimary,
            disabledOnPrimary = c.disabledOnPrimary,
            disabledPrimaryButton = c.disabledPrimaryButton,
            disabledOnPrimaryButton = c.disabledOnPrimaryButton,
            disabledPrimarySlider = c.disabledPrimarySlider,
            primaryContainer = c.primaryContainer,
            onPrimaryContainer = c.onPrimaryContainer,
            secondary = c.secondary,
            onSecondary = c.onSecondary,
            secondaryVariant = c.secondaryVariant,
            onSecondaryVariant = c.onSecondaryVariant,
            disabledSecondary = c.disabledSecondary,
            disabledSecondaryVariant = c.disabledSecondaryVariant,
            disabledOnSecondaryVariant = c.disabledOnSecondaryVariant,
            secondaryContainer = c.secondaryContainer,
            onSecondaryContainer = c.onSecondaryContainer,
            tertiaryContainer = c.tertiaryContainer,
            onTertiaryContainer = c.onTertiaryContainer,
            background = c.background,
            onBackground = c.onBackground,
            onBackgroundVariant = c.onBackgroundVariant,
            surface = c.surface,
            onSurface = c.onSurface,
            surfaceVariant = c.surfaceVariant,
            onSurfaceVariant = c.onSurfaceVariantSummary,
            onSurfaceSecondary = c.onSurfaceSecondary,
            onSurfaceVariantSummary = c.onSurfaceVariantSummary,
            onSurfaceVariantActions = c.onSurfaceVariantActions,
            disabledOnSurface = c.disabledOnSurface,
            surfaceContainer = c.surfaceContainer,
            onSurfaceContainer = c.onSurfaceContainer,
            onSurfaceContainerVariant = c.onSurfaceContainerVariant,
            surfaceContainerHigh = c.surfaceContainerHigh,
            onSurfaceContainerHigh = c.onSurfaceContainerHigh,
            surfaceContainerHighest = c.surfaceContainerHighest,
            onSurfaceContainerHighest = c.onSurfaceContainerHighest,
            error = c.error,
            onError = c.onError,
            errorContainer = c.errorContainer,
            onErrorContainer = c.onErrorContainer,
            borderVariant = c.outline,
            outline = c.outline,
            dividerLine = c.dividerLine,
            windowDimming = c.windowDimming,
        )
    }
}

/** Material3-style typography facade backed by Miuix text styles. */
object TypographyTokens {
    val displaySmall: TextStyle get() = LegacyTextStyles.displaySmall
    val headlineMedium: TextStyle get() = LegacyTextStyles.headlineMedium
    val headlineSmall: TextStyle get() = LegacyTextStyles.headlineSmall
    val titleLarge: TextStyle get() = LegacyTextStyles.titleLarge
    val titleMedium: TextStyle get() = LegacyTextStyles.titleMedium
    val titleSmall: TextStyle get() = LegacyTextStyles.titleSmall
    val bodyLarge: TextStyle get() = LegacyTextStyles.bodyLarge
    val bodyMedium: TextStyle get() = LegacyTextStyles.bodyMedium
    val bodySmall: TextStyle get() = LegacyTextStyles.bodySmall
    val labelLarge: TextStyle get() = LegacyTextStyles.labelLarge
    val labelMedium: TextStyle get() = LegacyTextStyles.labelMedium
    val labelSmall: TextStyle get() = LegacyTextStyles.labelSmall
}

private object LegacyTextStyles {
    private fun style(size: Int, weight: FontWeight = FontWeight.Normal): TextStyle =
        TextStyle(fontSize = size.sp, fontWeight = weight)

    val displaySmall: TextStyle = style(32, FontWeight.SemiBold)
    val headlineMedium: TextStyle = style(26, FontWeight.SemiBold)
    val headlineSmall: TextStyle = style(24, FontWeight.SemiBold)
    val titleLarge: TextStyle = style(22, FontWeight.SemiBold)
    val titleMedium: TextStyle = style(18, FontWeight.Medium)
    val titleSmall: TextStyle = style(16, FontWeight.Medium)
    val bodyLarge: TextStyle = style(16)
    val bodyMedium: TextStyle = style(14)
    val bodySmall: TextStyle = style(12)
    val labelLarge: TextStyle = style(14, FontWeight.SemiBold)
    val labelMedium: TextStyle = style(12, FontWeight.Medium)
    val labelSmall: TextStyle = style(11, FontWeight.Medium)
}

/** App-wide Miuix color scheme: dark teal palette derived from the original TVBox accent. */
val AppMiuixColors: Colors = darkColorScheme(
    primary = Color(0xFF02F8E1),
    onPrimary = Color(0xFF003C36),
    primaryVariant = Color(0xFF00CDBA),
    onPrimaryVariant = Color(0xFF003C36),
    primaryContainer = Color(0xFF00594F),
    onPrimaryContainer = Color(0xFF8CFCEA),
    secondary = Color(0xFF67E8F9),
    onSecondary = Color(0xFF00363B),
    secondaryVariant = Color(0xFF1E2D38),
    onSecondaryVariant = Color(0xFFF5F7FA),
    secondaryContainer = Color(0xFF004F57),
    onSecondaryContainer = Color(0xFFA6F3FF),
    tertiaryContainer = Color(0xFF344578),
    onTertiaryContainer = Color(0xFFDEE2FF),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFF5F7FA),
    onBackgroundVariant = Color(0xFFB8C4CF),
    surface = Color(0xFF18232D),
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFF1E2D38),
    onSurfaceSecondary = Color(0xFFD6DEE6),
    onSurfaceVariantSummary = Color(0xFFB8C4CF),
    onSurfaceVariantActions = Color(0xFF9FE8FF),
    outline = Color(0xFF34434F),
    dividerLine = Color(0xFF263946),
    surfaceContainer = Color(0xFF1E2D38),
    onSurfaceContainer = Color(0xFFF5F7FA),
    onSurfaceContainerVariant = Color(0xFF9FE8FF),
    surfaceContainerHigh = Color(0xFF263946),
    onSurfaceContainerHigh = Color(0xFFF5F7FA),
    surfaceContainerHighest = Color(0xFF304552),
    onSurfaceContainerHighest = Color(0xFFF5F7FA),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** App-wide Miuix text styles built from the legacy TVBox scale. */
val AppMiuixTextStyles: TextStyles = defaultTextStyles(
    main = LegacyTextStyles.bodyMedium,
    paragraph = LegacyTextStyles.bodyMedium,
    body1 = LegacyTextStyles.bodyLarge,
    body2 = LegacyTextStyles.bodyMedium,
    button = LegacyTextStyles.labelLarge,
    footnote1 = LegacyTextStyles.labelMedium,
    footnote2 = LegacyTextStyles.labelSmall,
    headline1 = LegacyTextStyles.headlineSmall,
    headline2 = LegacyTextStyles.titleLarge,
    subtitle = LegacyTextStyles.titleMedium,
    title1 = LegacyTextStyles.titleLarge,
    title2 = LegacyTextStyles.titleMedium,
    title3 = LegacyTextStyles.titleSmall,
    title4 = LegacyTextStyles.bodyLarge,
)

/**
 * Drop-in replacement for the legacy `MaterialTheme { ... }` composables.
 * Everything inside is rendered with Miuix.
 */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MiuixTheme(colors = AppMiuixColors, textStyles = AppMiuixTextStyles, content = content)
}
