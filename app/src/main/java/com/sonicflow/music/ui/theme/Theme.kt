package com.sonicflow.music.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Palette(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val accent: Color,
    val secondary: Color,
    val onBackground: Color,
    val muted: Color,
    val light: Boolean = false,
)

private val Palettes = mapOf(
    AppThemeMode.DARK to Palette(Color(0xFF0A100D), Color(0xFF111A15), Color(0xFF1B2920), Color(0xFFC8F36A), Color(0xFF9DB8A0), Color(0xFFF4F5EC), Color(0xFFA3B0A5), false),
    AppThemeMode.MIDNIGHT to Palette(Color(0xFF090D18), Color(0xFF11182A), Color(0xFF1A2540), Color(0xFF87D7FF), Color(0xFFB6A6FF), Color(0xFFF1F3FC), Color(0xFFA3AEC6), false),
    AppThemeMode.OBSIDIAN to Palette(Color(0xFF100F0D), Color(0xFF191815), Color(0xFF28251F), Color(0xFFE8D2A7), Color(0xFFC7AE87), Color(0xFFF6F0E5), Color(0xFFB2AA9D), false),
    AppThemeMode.AURORA to Palette(Color(0xFF071313), Color(0xFF0F2020), Color(0xFF18302F), Color(0xFF72E4C5), Color(0xFF93C9BE), Color(0xFFE9F5F0), Color(0xFF9BB8B0), false),
    AppThemeMode.NEON to Palette(Color(0xFF0B0913), Color(0xFF161222), Color(0xFF241B35), Color(0xFFE77CFF), Color(0xFF67F2D1), Color(0xFFF8EFFB), Color(0xFFB9A8C4), false),
    AppThemeMode.AMOLED to Palette(Color.Black, Color(0xFF080A08), Color(0xFF151915), Color(0xFFD2FF68), Color(0xFF9AC48F), Color(0xFFF4F5EF), Color(0xFF9DA69A), false),
    AppThemeMode.LIGHT to Palette(Color(0xFFF5F5EF), Color(0xFFFFFFFF), Color(0xFFE8EADF), Color(0xFF506C18), Color(0xFF65705A), Color(0xFF1A2017), Color(0xFF697064), true),
    AppThemeMode.MINIMAL_LIGHT to Palette(Color(0xFFF7F7F5), Color(0xFFFFFFFF), Color(0xFFEFEFED), Color(0xFF272E2A), Color(0xFF5D6561), Color(0xFF1A201D), Color(0xFF727A76), true),
    AppThemeMode.DYNAMIC to Palette(Color(0xFF11141C), Color(0xFF1B1F2A), Color(0xFF292E3A), Color(0xFFB6C7FF), Color(0xFFD7B4F4), Color(0xFFF3F0FA), Color(0xFFB7B2C1), false),
)

data class ThemePreviewColors(val background: Color, val surface: Color, val accent: Color)

fun themePreviewColors(mode: AppThemeMode, accent: AccentColor): ThemePreviewColors {
    val palette = Palettes[mode] ?: Palettes.getValue(AppThemeMode.DARK)
    val tint = when {
        mode == AppThemeMode.NEON -> Color(0xFFE77CFF)
        palette.light -> accent.color.darken(.48f)
        else -> accent.color
    }
    return ThemePreviewColors(palette.background, palette.surface, tint)
}

fun AppThemeMode.displayName(): String = when (this) {
    AppThemeMode.SYSTEM -> "System"
    AppThemeMode.LIGHT -> "Pistachio"
    AppThemeMode.DARK -> "Afterglow"
    AppThemeMode.AMOLED -> "Pure Black"
    AppThemeMode.NEON -> "Ultraviolet"
    AppThemeMode.MIDNIGHT -> "Midnight"
    AppThemeMode.OBSIDIAN -> "Obsidian"
    AppThemeMode.AURORA -> "Aurora"
    AppThemeMode.MINIMAL_LIGHT -> "Paper"
    AppThemeMode.DYNAMIC -> "Material You"
}

fun AppThemeMode.description(): String = when (this) {
    AppThemeMode.SYSTEM -> "Follow your device"
    AppThemeMode.LIGHT -> "Warm and botanical"
    AppThemeMode.DARK -> "Deep green and lime"
    AppThemeMode.AMOLED -> "True black, vivid art"
    AppThemeMode.NEON -> "Electric violet and aqua"
    AppThemeMode.MIDNIGHT -> "Blue hour, soft cyan"
    AppThemeMode.OBSIDIAN -> "Charcoal and champagne"
    AppThemeMode.AURORA -> "Forest glass and jade"
    AppThemeMode.MINIMAL_LIGHT -> "Quiet monochrome"
    AppThemeMode.DYNAMIC -> "Colors from your wallpaper"
}

@Composable
fun SonicFlowTheme(
    mode: AppThemeMode = AppThemeMode.SYSTEM,
    accent: AccentColor = AccentColor.MINT,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (mode) {
        AppThemeMode.LIGHT, AppThemeMode.MINIMAL_LIGHT -> false
        AppThemeMode.SYSTEM, AppThemeMode.DYNAMIC -> systemDark
        else -> true
    }
    val dynamic = mode == AppThemeMode.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val palette = if (mode == AppThemeMode.SYSTEM) {
        if (systemDark) Palettes.getValue(AppThemeMode.DARK) else Palettes.getValue(AppThemeMode.LIGHT)
    } else {
        Palettes[mode] ?: if (useDark) Palettes.getValue(AppThemeMode.DARK) else Palettes.getValue(AppThemeMode.LIGHT)
    }
    val accentColor = when {
        mode == AppThemeMode.NEON -> palette.accent
        palette.light -> accent.color.darken(.48f)
        else -> accent.color
    }
    val baseScheme: ColorScheme = when {
        dynamic -> if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        palette.light -> lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.raised,
            onPrimaryContainer = palette.onBackground,
            secondary = palette.secondary,
            secondaryContainer = palette.raised,
            onSecondaryContainer = palette.onBackground,
            tertiary = palette.secondary,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.raised,
            onBackground = palette.onBackground,
            onSurface = palette.onBackground,
            onSurfaceVariant = palette.muted,
            outline = palette.muted.copy(alpha = .35f),
        )
        else -> darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF172000),
            primaryContainer = palette.raised,
            onPrimaryContainer = palette.onBackground,
            secondary = palette.secondary,
            secondaryContainer = palette.raised,
            onSecondaryContainer = palette.onBackground,
            tertiary = palette.secondary,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.raised,
            onBackground = palette.onBackground,
            onSurface = palette.onBackground,
            onSurfaceVariant = palette.muted,
            outline = palette.muted.copy(alpha = .35f),
        )
    }
    val scheme = if (dynamic) {
        baseScheme
    } else {
        baseScheme.copy(
            primary = accentColor,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.raised,
            surfaceContainerHighest = palette.raised,
        )
    }
    val base = Typography()
    val typography = Typography(
        // Expressive display/headline: heavier weight, tighter optical tracking.
        displayLarge = base.displayLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.6).sp),
        displayMedium = base.displayMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp),
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1.0).sp),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-.9).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-.6).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-.3).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-.1).sp),
        bodyLarge = base.bodyLarge.copy(letterSpacing = (-.1).sp),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        // Overline-style small labels: airy tracking for section headers ("NOW PLAYING").
        labelSmall = base.labelSmall.copy(letterSpacing = 1.1.sp, fontWeight = FontWeight.SemiBold),
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = typography,
        shapes = Shapes(
            // Expressive shape scale: rounder, more variation across sizes.
            extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            small = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
            extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(40.dp),
        ),
        content = content,
    )
}

private fun Color.darken(factor: Float): Color = Color(red * factor, green * factor, blue * factor, alpha)
