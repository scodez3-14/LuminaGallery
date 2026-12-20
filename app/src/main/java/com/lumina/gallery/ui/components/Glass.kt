package com.lumina.gallery.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lumina.gallery.data.GlassStyle
import com.lumina.gallery.ui.theme.LocalAppSettings
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * True iOS Liquid Glass surface:
 * - Clean Haze real-time blur (no muddy shadow layer corrupting the blur pass)
 * - Luminous translucent tint so blurred content actually glows through
 * - Top-lit specular glass rim + subtle inner light catch
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LocalAppSettings.current.cornerRadius.dp),
    hazeState: HazeState? = LocalHazeState.current,
    tintBoost: Float = 0f,
    border: Boolean = true,
    elevated: Boolean = false,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val blurOn = hazeState != null && s.glassStyle != GlassStyle.Solid && s.blurRadius >= 1f
    val baseAlpha = (c.glass.alpha + tintBoost).coerceIn(0.12f, 0.88f)
    val tint = when (s.glassStyle) {
        GlassStyle.Clear -> c.glass.copy(alpha = (baseAlpha * 0.48f).coerceAtLeast(0.10f))
        GlassStyle.Frosted -> c.glass.copy(alpha = baseAlpha)
        GlassStyle.Tinted -> lerp(c.glass, c.accent, 0.24f).copy(alpha = baseAlpha)
        GlassStyle.Solid -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val noise = when (s.glassStyle) {
        GlassStyle.Clear -> 0.02f
        GlassStyle.Frosted -> 0.05f
        GlassStyle.Tinted -> 0.04f
        GlassStyle.Solid -> 0f
    }

    val clipped = modifier.clip(shape)
    val blurred = if (blurOn) {
        clipped.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = if (c.isDark) Color(0xFF12121A) else Color(0xFFF2F2F7),
                tints = listOf(HazeTint(tint)),
                blurRadius = s.blurRadius.dp,
                noiseFactor = noise,
            ),
        )
    } else {
        clipped.background(
            if (s.glassStyle == GlassStyle.Solid) tint
            else tint.copy(alpha = (tint.alpha + 0.32f).coerceAtMost(0.92f))
        )
    }

    // Subtle specular sheen so curved pill surfaces catch top light like real glass
    val withSheen = if (s.glassStyle != GlassStyle.Solid) {
        blurred.background(
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (c.isDark) (if (elevated) 0.14f else 0.10f) else 0.42f),
                0.42f to Color.White.copy(alpha = if (c.isDark) 0.02f else 0.08f),
                1.0f to Color.Black.copy(alpha = if (c.isDark) 0.12f else 0.03f),
            )
        )
    } else blurred

    val rimBrush = Brush.verticalGradient(
        0.0f to (if (c.isDark) Color.White.copy(alpha = if (elevated) 0.36f else 0.24f) else Color.White.copy(alpha = 0.92f)),
        0.48f to (if (c.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)),
        1.0f to (if (c.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.09f)),
    )

    Box(
        modifier = if (border) withSheen.border(0.85.dp, rimBrush, shape) else withSheen,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/** Ultra-delicate edge scrim so status bar & floating glass stay legible while preserving colorful glass refraction. */
@Composable
fun EdgeFadeScrim(
    top: Boolean,
    height: Dp = 96.dp,
    modifier: Modifier = Modifier,
) {
    val bg = LocalLuminaColors.current.background
    val colors = if (top) {
        listOf(bg.copy(alpha = 0.56f), bg.copy(alpha = 0.16f), Color.Transparent)
    } else {
        listOf(Color.Transparent, bg.copy(alpha = 0.14f), bg.copy(alpha = 0.44f))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colors))
    )
}

/** Clickable with a springy scale-down on press and optional haptic tick. */
fun Modifier.bouncyClick(
    enabled: Boolean = true,
    scaleDown: Float = 0.94f,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val anims = LocalAppSettings.current.animations
    val scale by animateFloatAsState(
        if (pressed && anims) scaleDown else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "press"
    )
    val haptic = rememberHaptic()
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick?.let { { haptic(true); it() } },
            onClick = onClick,
        )
}

@Composable
fun rememberHaptic(): (Boolean) -> Unit {
    val h = LocalHapticFeedback.current
    val on = LocalAppSettings.current.haptics
    return remember(h, on) {
        { strong: Boolean ->
            if (on) h.performHapticFeedback(if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        }
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    hazeState: HazeState? = LocalHazeState.current,
    tint: Color = LocalLuminaColors.current.textPrimary,
    onClick: () -> Unit,
) {
    GlassSurface(
        modifier = modifier
            .size(size)
            .bouncyClick(scaleDown = 0.88f, onClick = onClick),
        shape = CircleShape,
        hazeState = hazeState,
        elevated = true,
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

@Composable
fun GlassChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val c = LocalLuminaColors.current
    val shape = RoundedCornerShape(50)
    val inner = @Composable {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(16.dp), tint = if (selected) MaterialTheme.colorScheme.onPrimary else c.textPrimary)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else c.textPrimary
            )
        }
    }
    if (selected) {
        Box(
            modifier
                .clip(shape)
                .background(Brush.linearGradient(listOf(c.accent, lerp(c.accent, c.accent2, 0.55f))))
                .border(0.75.dp, Color.White.copy(alpha = 0.25f), shape)
                .bouncyClick(onClick = onClick)
        ) { inner() }
    } else {
        GlassSurface(modifier.bouncyClick(onClick = onClick), shape = shape) { inner() }
    }
}

/** A subtle top-edge aurora glow behind screens so glass headers have soft color to refract. */
fun Modifier.accentGlow(color: Color, alpha: Float = 0.16f): Modifier = this.background(
    Brush.verticalGradient(
        0.0f to color.copy(alpha = alpha),
        0.28f to color.copy(alpha = alpha * 0.25f),
        0.60f to Color.Transparent,
    )
)
