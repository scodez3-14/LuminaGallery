package com.lumina.gallery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.HazeState

@Immutable
data class TopBarAction(
    val icon: ImageVector,
    val contentDescription: String,
    val tint: Color? = null,
    val onClick: () -> Unit,
)

/**
 * Unified Liquid Glass top bar for root tabs (Photos, Albums, For You).
 *
 * Design:
 * - Soft full-bleed top fade backdrop (no bulky bubble trapping the title!)
 * - Crisp editorial typography on the left (title + subtle tabular subtitle)
 * - Signature iOS 26 Liquid Glass grouped action pill on the right
 */
@Composable
fun LuminaMainTopBar(
    title: String,
    subtitle: String? = null,
    actions: List<TopBarAction> = emptyList(),
    hazeState: HazeState? = LocalHazeState.current,
    modifier: Modifier = Modifier,
) {
    val c = LocalLuminaColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to c.background.copy(alpha = 0.86f),
                    0.62f to c.background.copy(alpha = 0.52f),
                    1.0f to Color.Transparent,
                )
            )
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (actions.isNotEmpty()) {
                Spacer(Modifier.width(12.dp))
                GlassActionPill(actions = actions, hazeState = hazeState)
            }
        }
    }
}

/**
 * Unified Liquid Glass top bar for sub-screens (Album, Person, Trash, Favorites, Settings, etc.).
 *
 * Design:
 * - Circular 40dp Liquid Glass Back chevron on the left
 * - Clean unboxed Title + Subtitle beside it (never stretched into an empty oval pill!)
 * - Grouped Liquid Glass action capsule on the right when actions exist
 */
@Composable
fun LuminaSubTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: List<TopBarAction> = emptyList(),
    hazeState: HazeState? = LocalHazeState.current,
    modifier: Modifier = Modifier,
) {
    val c = LocalLuminaColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to c.background.copy(alpha = 0.88f),
                    0.65f to c.background.copy(alpha = 0.56f),
                    1.0f to Color.Transparent,
                )
            )
            .statusBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassSurface(
                shape = CircleShape,
                hazeState = hazeState,
                tintBoost = 0.06f,
                elevated = true,
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .bouncyClick(scaleDown = 0.88f, onClick = onBack),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = c.textPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (actions.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                GlassActionPill(actions = actions, hazeState = hazeState)
            }
        }
    }
}

/**
 * Signature iOS 26 Liquid Glass action capsule: groups 1..3 icon actions cleanly inside
 * one continuous frosted pill with delicate hairline dividers.
 */
@Composable
fun GlassActionPill(
    actions: List<TopBarAction>,
    hazeState: HazeState? = LocalHazeState.current,
    modifier: Modifier = Modifier,
) {
    val c = LocalLuminaColors.current
    if (actions.isEmpty()) return
    GlassSurface(
        shape = CircleShape,
        hazeState = hazeState,
        tintBoost = 0.06f,
        elevated = true,
        contentAlignment = Alignment.Center,
        modifier = modifier.height(40.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = if (actions.size == 1) 0.dp else 4.dp),
        ) {
            actions.forEachIndexed { index, action ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .width(0.75.dp)
                            .height(16.dp)
                            .background(c.glassBorder.copy(alpha = 0.7f))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = if (actions.size == 1) 40.dp else 42.dp, height = 40.dp)
                        .clip(CircleShape)
                        .bouncyClick(scaleDown = 0.86f, onClick = action.onClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.contentDescription,
                        tint = action.tint ?: c.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
