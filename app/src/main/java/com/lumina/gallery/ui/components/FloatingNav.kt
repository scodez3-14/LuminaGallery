package com.lumina.gallery.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.gallery.ui.theme.LocalAppSettings
import com.lumina.gallery.ui.theme.LocalLuminaColors

enum class MainTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Photos("Photos", Icons.Outlined.PhotoLibrary, Icons.Rounded.PhotoLibrary),
    Albums("Albums", Icons.Outlined.Collections, Icons.Rounded.Collections),
    Explore("For You", Icons.Outlined.AutoAwesome, Icons.Rounded.AutoAwesome),
    Search("Search", Icons.Outlined.Search, Icons.Rounded.Search),
}

private val PRIMARY_TABS = listOf(MainTab.Photos, MainTab.Albums, MainTab.Explore)

/**
 * iOS 26 Liquid Glass navigation dock:
 *  - Compact floating Liquid Glass capsule for Photos · Albums · For You
 *    with a spring-gliding luminous glass lens behind the active tab
 *  - Detached circular Liquid Glass Search orb beside it
 */
@Composable
fun FloatingGlassNavBar(
    current: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalLuminaColors.current
    val s = LocalAppSettings.current
    val haptic = rememberHaptic()
    val compact = s.compactNavBar
    val barHeight = if (compact) 52.dp else 58.dp
    val isSearch = current == MainTab.Search
    val primaryIdx = PRIMARY_TABS.indexOf(current).coerceAtLeast(0)
    val lensAlpha by animateFloatAsState(if (isSearch) 0f else 1f, label = "lensA")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 3-tab Liquid Glass capsule
            GlassSurface(
                shape = CircleShape,
                tintBoost = 0.06f,
                elevated = true,
                modifier = Modifier
                    .width(if (compact) 196.dp else 258.dp)
                    .height(barHeight),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(4.dp)
                ) {
                    val slotWidth = maxWidth / PRIMARY_TABS.size
                    val indicatorOffset by animateDpAsState(
                        targetValue = slotWidth * primaryIdx,
                        animationSpec = spring(
                            dampingRatio = 0.76f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "navLens",
                    )

                    // Luminous gliding Liquid Glass lens
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .graphicsLayer { alpha = lensAlpha }
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        if (c.isDark) Color.White.copy(alpha = 0.20f) else c.accent.copy(alpha = 0.18f),
                                        if (c.isDark) Color.White.copy(alpha = 0.08f) else c.accent.copy(alpha = 0.07f),
                                    )
                                )
                            )
                            .border(
                                0.75.dp,
                                Brush.verticalGradient(
                                    listOf(
                                        if (c.isDark) Color.White.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.92f),
                                        Color.Transparent,
                                    )
                                ),
                                CircleShape,
                            )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PRIMARY_TABS.forEach { tab ->
                            val selected = tab == current
                            val tint by animateColorAsState(
                                when {
                                    selected && c.isDark -> Color.White
                                    selected -> c.accent
                                    else -> c.textSecondary
                                },
                                label = "navTint",
                            )
                            val iconScale by animateFloatAsState(
                                if (selected) 1.06f else 0.96f,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                                label = "iconSc",
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .bouncyClick(scaleDown = 0.91f) {
                                        if (!selected) haptic(false)
                                        onSelect(tab)
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    if (selected) tab.selectedIcon else tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier
                                        .size(if (compact) 22.dp else 20.dp)
                                        .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                                )
                                if (!compact) {
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        tab.label,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.1.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = tint,
                                        maxLines = 1,
                                    )
                                } else if (selected) {
                                    Spacer(Modifier.height(3.dp))
                                    Box(
                                        Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(c.accent)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Detached circular Liquid Glass Search orb
            val searchTint by animateColorAsState(
                if (isSearch) (if (c.isDark) Color.White else c.accent) else c.textPrimary.copy(alpha = 0.85f),
                label = "searchTint",
            )
            GlassSurface(
                shape = CircleShape,
                tintBoost = if (isSearch) 0.12f else 0.06f,
                elevated = true,
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(barHeight)
                    .bouncyClick(scaleDown = 0.88f) {
                        if (!isSearch) haptic(false)
                        onSelect(MainTab.Search)
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSearch) {
                                Brush.verticalGradient(
                                    listOf(c.accent.copy(alpha = 0.38f), c.accent2.copy(alpha = 0.18f))
                                )
                            } else {
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isSearch) Icons.Rounded.Search else Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = searchTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/**
 * Contextual Liquid Glass action dock when one or more items are selected.
 */
@Composable
fun SelectionGlassBar(
    count: Int,
    onClear: () -> Unit,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalLuminaColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            shape = CircleShape,
            tintBoost = 0.14f,
            elevated = true,
            modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(c.glassHighlight)
                        .bouncyClick(onClick = onClear),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Cancel selection", tint = c.textPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "$count selected",
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                ActionPill(Icons.Rounded.IosShare, "Share", c.textPrimary, onShare)
                Spacer(Modifier.width(6.dp))
                ActionPill(Icons.Rounded.FavoriteBorder, "Favorite", Color(0xFFFF5E8A), onFavorite)
                Spacer(Modifier.width(6.dp))
                ActionPill(Icons.Outlined.Delete, "Delete", Color(0xFFFF6B6B), onDelete)
            }
        }
    }
}

@Composable
private fun ActionPill(icon: ImageVector, cd: String, tint: Color, onClick: () -> Unit) {
    val c = LocalLuminaColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(c.glassHighlight)
            .bouncyClick(scaleDown = 0.90f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, cd, tint = tint, modifier = Modifier.size(20.dp))
    }
}
