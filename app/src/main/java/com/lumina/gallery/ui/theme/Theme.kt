package com.lumina.gallery.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lumina.gallery.data.AppSettings
import com.lumina.gallery.data.ThemeMode

@Immutable
data class Accent(val name: String, val color: Color, val secondary: Color)

val Accents = listOf(
    Accent("Aurora", Color(0xFF8B7CFF), Color(0xFF5EE7FF)),
    Accent("Ocean", Color(0xFF4DA3FF), Color(0xFF7CF5D6)),
    Accent("Mint", Color(0xFF3DDC97), Color(0xFFB8F35E)),
    Accent("Sunset", Color(0xFFFF7A59), Color(0xFFFFC56B)),
    Accent("Rose", Color(0xFFFF5E8A), Color(0xFFFFA6C9)),
    Accent("Gold", Color(0xFFFFC24B), Color(0xFFFF8A3D)),
    Accent("Lavender", Color(0xFFC792EA), Color(0xFF82AAFF)),
    Accent("Glacier", Color(0xFF7FDBFF), Color(0xFFB4A7FF)),
    Accent("Crimson", Color(0xFFFF4D5E), Color(0xFFFF9F43)),
    Accent("Graphite", Color(0xFFB8BCCB), Color(0xFF8E93A6)),
)

/** Extra, non-Material tokens used by the glass UI. */
@Immutable
data class LuminaColors(
    val isDark: Boolean,
    val accent: Color,
    val accent2: Color,
    val glass: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val placeholder: Color,
    val background: Color,
)

val LocalLuminaColors = staticCompositionLocalOf {
    LuminaColors(true, Accents[0].color, Accents[0].secondary, Color(0x66161620), Color(0x33FFFFFF), Color(0x1FFFFFFF), Color.White, Color(0xB3FFFFFF), Color(0xFF1A1A22), Color(0xFF07070B))
}
val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

private fun luminaTypography(): Typography {
    val base = Typography()
    return base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, fontSize = 34.sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    )
}

@Composable
fun LuminaTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Light -> false
        ThemeMode.Dark, ThemeMode.Amoled -> true
    }
    val amoled = settings.themeMode == ThemeMode.Amoled
    val context = LocalContext.current
    val accent = Accents[settings.accentIndex.coerceIn(Accents.indices)]

    val scheme: ColorScheme = remember(dark, amoled, accent, settings.dynamicColor) {
        val dyn = settings.dynamicColor && Build.VERSION.SDK_INT >= 31
        val base = when {
            dyn && dark -> dynamicDarkColorScheme(context)
            dyn -> dynamicLightColorScheme(context)
            dark -> darkColorScheme(
                primary = accent.color,
                onPrimary = Color(0xFF0B0B12),
                secondary = accent.secondary,
                background = Color(0xFF09090D),
                surface = Color(0xFF111118),
                surfaceVariant = Color(0xFF1B1B25),
                surfaceContainer = Color(0xFF15151D),
                surfaceContainerHigh = Color(0xFF1C1C26),
                surfaceContainerHighest = Color(0xFF242430),
                onBackground = Color(0xFFF4F4F8),
                onSurface = Color(0xFFF4F4F8),
                onSurfaceVariant = Color(0xFFA9A9B8),
                outline = Color(0xFF3A3A48),
                outlineVariant = Color(0xFF2A2A36),
            )
            else -> lightColorScheme(
                primary = lerp(accent.color, Color.Black, 0.18f),
                onPrimary = Color.White,
                secondary = lerp(accent.secondary, Color.Black, 0.2f),
                background = Color(0xFFF6F6FA),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFECECF3),
                surfaceContainer = Color(0xFFF0F0F6),
                surfaceContainerHigh = Color(0xFFE9E9F1),
                surfaceContainerHighest = Color(0xFFE2E2EC),
                onBackground = Color(0xFF101016),
                onSurface = Color(0xFF101016),
                onSurfaceVariant = Color(0xFF5B5B6B),
                outline = Color(0xFFC9C9D6),
                outlineVariant = Color(0xFFDADAE4),
            )
        }
        if (amoled) base.copy(background = Color.Black, surface = Color(0xFF050507), surfaceContainer = Color(0xFF0A0A0E)) else base
    }

    val lumina = remember(scheme, dark, settings.glassTintAlpha) {
        val primary = scheme.primary
        LuminaColors(
            isDark = dark,
            accent = primary,
            accent2 = scheme.secondary,
            glass = if (dark) Color(0xFF222230).copy(alpha = settings.glassTintAlpha)
            else Color(0xFFFFFFFF).copy(alpha = (settings.glassTintAlpha + 0.24f).coerceAtMost(0.92f)),
            glassBorder = if (dark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.08f),
            glassHighlight = if (dark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.78f),
            textPrimary = scheme.onBackground,
            textSecondary = scheme.onSurfaceVariant,
            placeholder = if (dark) Color(0xFF17171F) else Color(0xFFE6E6EE),
            background = scheme.background,
        )
    }

    CompositionLocalProvider(
        LocalLuminaColors provides lumina,
        LocalAppSettings provides settings,
    ) {
        MaterialTheme(colorScheme = scheme, typography = luminaTypography(), content = content)
    }
}
