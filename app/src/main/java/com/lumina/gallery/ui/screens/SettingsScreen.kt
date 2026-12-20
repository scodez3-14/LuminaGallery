package com.lumina.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lumina.gallery.data.Album
import com.lumina.gallery.data.AlbumSort
import com.lumina.gallery.data.AppSettings
import com.lumina.gallery.data.GlassStyle
import com.lumina.gallery.data.GridShape
import com.lumina.gallery.data.GroupBy
import com.lumina.gallery.data.ThemeMode
import com.lumina.gallery.data.ViewerBackground
import com.lumina.gallery.ui.components.GlassChip
import com.lumina.gallery.ui.components.GlassSurface
import com.lumina.gallery.ui.components.LocalHazeState
import com.lumina.gallery.ui.components.LuminaSubTopBar
import com.lumina.gallery.ui.components.bouncyClick
import com.lumina.gallery.ui.theme.Accents
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    allAlbums: List<Album>,
    indexedCount: Int,
    totalCount: Int,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onRecluster: () -> Unit,
    onResetIndex: () -> Unit,
    onResetSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLuminaColors.current
    val hazeState = LocalHazeState.current

    Box(Modifier.fillMaxSize()) {
        val listMod = if (hazeState != null) Modifier.fillMaxSize().hazeSource(hazeState) else Modifier.fillMaxSize()

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 112.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = listMod,
        ) {
            // Live glass preview banner
            item("preview") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(settings.cornerRadius.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(c.accent.copy(alpha = 0.75f), c.accent2.copy(alpha = 0.55f), c.background)
                            )
                        )
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassSurface(
                        shape = RoundedCornerShape((settings.cornerRadius * 0.8f).coerceAtLeast(12f).dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = c.accent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Live Glass Preview", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                Text(
                                    "${settings.glassStyle.label} · ${settings.blurRadius.roundToInt()}dp blur · ${settings.cornerRadius.roundToInt()}dp radius",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // APPEARANCE & GLASS
            item("appearance") {
                SettingsGroup("Appearance & Glass") {
                    Text("Theme", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { m ->
                            GlassChip(m.label, selected = settings.themeMode == m) { onUpdate { it.copy(themeMode = m) } }
                        }
                    }
                    SettingsDivider()
                    Text("Accent color", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(Accents) { idx, acc ->
                            val sel = settings.accentIndex == idx && !settings.dynamicColor
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(acc.color, acc.secondary)))
                                    .border(if (sel) 2.5.dp else 0.dp, if (sel) Color.White else Color.Transparent, CircleShape)
                                    .bouncyClick { onUpdate { it.copy(accentIndex = idx, dynamicColor = false) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (sel) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    SettingsDivider()
                    SwitchRow("Dynamic wallpaper colors", "Use Material You palette", settings.dynamicColor) { v ->
                        onUpdate { it.copy(dynamicColor = v) }
                    }
                    SettingsDivider()
                    Text("Glass finish", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassStyle.entries.forEach { g ->
                            GlassChip(g.label, selected = settings.glassStyle == g) { onUpdate { it.copy(glassStyle = g) } }
                        }
                    }
                    SettingsDivider()
                    SliderRow("Blur strength", "${settings.blurRadius.roundToInt()} dp", settings.blurRadius, 0f..48f) { v ->
                        onUpdate { it.copy(blurRadius = v) }
                    }
                    SliderRow("Glass opacity", "${(settings.glassTintAlpha * 100).roundToInt()}%", settings.glassTintAlpha, 0.15f..0.90f) { v ->
                        onUpdate { it.copy(glassTintAlpha = v) }
                    }
                    SliderRow("Corner roundness", "${settings.cornerRadius.roundToInt()} dp", settings.cornerRadius, 8f..34f) { v ->
                        onUpdate { it.copy(cornerRadius = v) }
                    }
                    SwitchRow("Ambient aura background", "Soft accent glow behind glass bars", settings.showAmbientBackground) { v ->
                        onUpdate { it.copy(showAmbientBackground = v) }
                    }
                    SwitchRow("Compact navigation dock", "Ultra-minimal icon-only floating pill", settings.compactNavBar) { v ->
                        onUpdate { it.copy(compactNavBar = v) }
                    }
                }
            }

            // GRID & LAYOUT
            item("grid") {
                SettingsGroup("Grid & Layout") {
                    SliderRow("Photos per row", "${settings.gridColumns} columns", settings.gridColumns.toFloat(), 2f..6f, steps = 3) { v ->
                        onUpdate { it.copy(gridColumns = v.roundToInt()) }
                    }
                    SliderRow("Grid spacing", "${settings.gridSpacing.roundToInt()} dp", settings.gridSpacing, 0f..10f, steps = 9) { v ->
                        onUpdate { it.copy(gridSpacing = v) }
                    }
                    SettingsDivider()
                    Text("Tile corners", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GridShape.entries.forEach { sh ->
                            GlassChip(sh.label, selected = settings.gridShape == sh) { onUpdate { it.copy(gridShape = sh) } }
                        }
                    }
                    SettingsDivider()
                    Text("Group timeline by", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GroupBy.entries.forEach { g ->
                            GlassChip(g.label, selected = settings.groupBy == g) { onUpdate { it.copy(groupBy = g) } }
                        }
                    }
                    SettingsDivider()
                    Text("Album sort order", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AlbumSort.entries.forEach { srt ->
                            GlassChip(srt.label, selected = settings.albumSort == srt) { onUpdate { it.copy(albumSort = srt) } }
                        }
                    }
                    SettingsDivider()
                    SliderRow("Album columns", "${settings.albumColumns} columns", settings.albumColumns.toFloat(), 2f..3f, steps = 0) { v ->
                        onUpdate { it.copy(albumColumns = v.roundToInt()) }
                    }
                    SwitchRow("Pinch grid to resize", "Two-finger pinch changes column count", settings.pinchToZoomGrid) { v ->
                        onUpdate { it.copy(pinchToZoomGrid = v) }
                    }
                    SwitchRow("Fast date scroller", "Draggable thumb with floating date pill", settings.showFastScroller) { v ->
                        onUpdate { it.copy(showFastScroller = v) }
                    }
                    SwitchRow("Video duration badges", "Show length on video thumbnails", settings.showVideoDuration) { v ->
                        onUpdate { it.copy(showVideoDuration = v) }
                    }
                    SwitchRow("Favorite heart badges", "Mark favorited photos in the grid", settings.showFavoriteBadge) { v ->
                        onUpdate { it.copy(showFavoriteBadge = v) }
                    }
                }
            }

            // VIEWER & PLAYBACK
            item("viewer") {
                SettingsGroup("Viewer & Playback") {
                    Text("Viewer backdrop", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ViewerBackground.entries.forEach { bg ->
                            GlassChip(bg.label, selected = settings.viewerBackground == bg) { onUpdate { it.copy(viewerBackground = bg) } }
                        }
                    }
                    SettingsDivider()
                    SliderRow("Double-tap zoom", "${String.format("%.1f", settings.doubleTapZoom)}×", settings.doubleTapZoom, 1.5f..4.0f) { v ->
                        onUpdate { it.copy(doubleTapZoom = v) }
                    }
                    SliderRow("Slideshow speed", "${settings.slideshowSeconds}s per photo", settings.slideshowSeconds.toFloat(), 2f..10f, steps = 7) { v ->
                        onUpdate { it.copy(slideshowSeconds = v.roundToInt()) }
                    }
                    SwitchRow("Auto-play videos", "Start playback when swiping to a video", settings.autoPlayVideos) { v ->
                        onUpdate { it.copy(autoPlayVideos = v) }
                    }
                    SwitchRow("Mute videos by default", "Tap speaker icon in viewer to unmute", settings.muteVideos) { v ->
                        onUpdate { it.copy(muteVideos = v) }
                    }
                    SwitchRow("Loop videos", "Replay videos automatically", settings.loopVideos) { v ->
                        onUpdate { it.copy(loopVideos = v) }
                    }
                    SwitchRow("Swipe down to close", "Drag photo vertically to return to grid", settings.swipeToDismiss) { v ->
                        onUpdate { it.copy(swipeToDismiss = v) }
                    }
                    SwitchRow("Keep screen awake", "Prevent sleep while viewing media", settings.keepScreenOn) { v ->
                        onUpdate { it.copy(keepScreenOn = v) }
                    }
                }
            }

            // ON-DEVICE AI & MEMORIES
            item("ai") {
                SettingsGroup("Private On-Device AI & Memories") {
                    Text(
                        "$indexedCount of $totalCount photos indexed locally. Zero cloud uploads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.accent,
                    )
                    Spacer(Modifier.height(8.dp))
                    SwitchRow("On-device AI indexing", "Detect scenes, places & faces locally", settings.aiEnabled) { v ->
                        onUpdate { it.copy(aiEnabled = v) }
                    }
                    SwitchRow("People face grouping", "Cluster similar faces with MobileFaceNet", settings.faceGrouping) { v ->
                        onUpdate { it.copy(faceGrouping = v) }
                    }
                    SwitchRow("Index only while charging", "Save battery during large library scans", settings.indexOnlyCharging) { v ->
                        onUpdate { it.copy(indexOnlyCharging = v) }
                    }
                    SwitchRow("Show Memories", "Curated stories from dates, trips & people", settings.memoriesEnabled) { v ->
                        onUpdate { it.copy(memoriesEnabled = v) }
                    }
                    SliderRow("Face matching strictness", "${(settings.faceSensitivity * 100).roundToInt()}%", settings.faceSensitivity, 0.45f..0.75f) { v ->
                        onUpdate { it.copy(faceSensitivity = v) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassChip("Regroup faces", icon = Icons.Rounded.Refresh, onClick = onRecluster)
                        GlassChip("Rebuild index", icon = Icons.Rounded.RestartAlt, onClick = onResetIndex)
                    }
                }
            }

            // PRIVACY & SYSTEM
            item("privacy") {
                SettingsGroup("Privacy & System") {
                    SwitchRow("Biometric app lock", "Require fingerprint or face unlock", settings.appLock) { v ->
                        onUpdate { it.copy(appLock = v) }
                    }
                    SwitchRow("Block screenshots", "Enable FLAG_SECURE across the app", settings.secureWindow) { v ->
                        onUpdate { it.copy(secureWindow = v) }
                    }
                    SwitchRow("Move deleted items to Trash", "Keep deleted media recoverable for 30 days", settings.useTrash) { v ->
                        onUpdate { it.copy(useTrash = v) }
                    }
                    SwitchRow("Haptic feedback", "Subtle tactile ticks on interactions", settings.haptics) { v ->
                        onUpdate { it.copy(haptics = v) }
                    }
                    SwitchRow("Spring animations", "Bouncy glass & gesture physics", settings.animations) { v ->
                        onUpdate { it.copy(animations = v) }
                    }
                    if (settings.hiddenAlbums.isNotEmpty()) {
                        SettingsDivider()
                        Text("Hidden albums (${settings.hiddenAlbums.size})", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            allAlbums.filter { it.id.toString() in settings.hiddenAlbums }.forEach { alb ->
                                GlassChip("Unhide ${alb.name}") {
                                    onUpdate { it.copy(hiddenAlbums = it.hiddenAlbums - alb.id.toString()) }
                                }
                            }
                        }
                    }
                    SettingsDivider()
                    GlassChip("Reset all settings to defaults", icon = Icons.Rounded.RestartAlt, onClick = onResetSettings)
                }
            }
        }

        LuminaSubTopBar(
            title = "Customize",
            subtitle = "Glass, layout, viewer & AI",
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    val c = LocalLuminaColors.current
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = c.accent,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        GlassSurface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = LocalLuminaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = c.accent),
        )
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    val c = LocalLuminaColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = c.accent)
        }
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent),
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = LocalLuminaColors.current.glassBorder,
        modifier = Modifier.padding(vertical = 10.dp),
    )
}
