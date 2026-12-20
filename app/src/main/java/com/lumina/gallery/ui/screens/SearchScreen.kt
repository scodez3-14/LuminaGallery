package com.lumina.gallery.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.gallery.data.GroupBy
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.ui.MainViewModel
import androidx.compose.foundation.shape.CircleShape
import com.lumina.gallery.ui.components.EdgeFadeScrim
import com.lumina.gallery.ui.components.GlassChip
import com.lumina.gallery.ui.components.GlassSurface
import com.lumina.gallery.ui.components.LocalHazeState
import com.lumina.gallery.ui.components.TimelineMediaGrid
import com.lumina.gallery.ui.components.bouncyClick
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    vm: MainViewModel,
    favorites: Set<Long>,
    selectedIds: Set<Long>,
    onOpenResult: (items: List<MediaItem>, index: Int) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onColumnsChange: (Int) -> Unit,
) {
    val c = LocalLuminaColors.current
    val hazeState = LocalHazeState.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    val suggestions = remember(vm.smartState.value, vm.albums.value) { vm.suggestions() }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = emptyList()
        } else {
            delay(180)
            results = vm.search(query)
        }
    }

    val resultTimeline = remember(results) { MainViewModel.buildTimeline(results, GroupBy.Month) }

    Box(Modifier.fillMaxSize()) {
        val bodyMod = if (hazeState != null) Modifier.fillMaxSize().hazeSource(hazeState) else Modifier.fillMaxSize()

        if (query.isBlank()) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 160.dp, bottom = 132.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = bodyMod,
            ) {
                item("quick") {
                    Column {
                        Text("Quick filters", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GlassChip("Videos", icon = Icons.Rounded.Videocam) { query = "videos" }
                            GlassChip("Favorites", icon = Icons.Rounded.Favorite) { query = "favorites" }
                            GlassChip("People", icon = Icons.Rounded.People) { query = "people" }
                            GlassChip("Screenshots", icon = Icons.Rounded.Screenshot) { query = "screenshots" }
                            GlassChip("GIFs", icon = Icons.Rounded.AutoAwesome) { query = "gif" }
                        }
                    }
                }
                if (suggestions.people.isNotEmpty()) {
                    item("people") {
                        Column {
                            Text("Named people", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                suggestions.people.forEach { (_, name) ->
                                    GlassChip(name, icon = Icons.Rounded.People) { query = name }
                                }
                            }
                        }
                    }
                }
                if (suggestions.things.isNotEmpty()) {
                    item("things") {
                        Column {
                            Text("Things & scenes", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                suggestions.things.forEach { t ->
                                    GlassChip(t, icon = Icons.Rounded.AutoAwesome) { query = t }
                                }
                            }
                        }
                    }
                }
                if (suggestions.years.isNotEmpty()) {
                    item("years") {
                        Column {
                            Text("Years", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                suggestions.years.forEach { y ->
                                    GlassChip(y) { query = y }
                                }
                            }
                        }
                    }
                }
                if (suggestions.albums.isNotEmpty()) {
                    item("albums") {
                        Column {
                            Text("Albums", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                suggestions.albums.forEach { a ->
                                    GlassChip(a, icon = Icons.Rounded.PhotoLibrary) { query = a }
                                }
                            }
                        }
                    }
                }
            }
        } else if (results.isEmpty()) {
            EmptyGalleryState(
                title = "No matches for \"$query\"",
                subtitle = "Try a year, month, album name, scene (like beach or food), or person name.",
                modifier = bodyMod,
            )
        } else {
            TimelineMediaGrid(
                timeline = resultTimeline,
                favorites = favorites,
                selectedIds = selectedIds,
                onItemClick = { idx, _ -> onOpenResult(results, idx) },
                onItemLongClick = onItemLongClick,
                onColumnsChange = onColumnsChange,
                contentPadding = PaddingValues(top = 160.dp, bottom = 128.dp),
                modifier = bodyMod,
            )
        }

        EdgeFadeScrim(top = false, height = 104.dp, modifier = Modifier.align(Alignment.BottomCenter))

        // Unified Editorial Search Header + sleek Liquid Glass search capsule
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to c.background.copy(alpha = 0.90f),
                        0.72f to c.background.copy(alpha = 0.62f),
                        1.0f to Color.Transparent,
                    )
                )
                .statusBarsPadding()
                .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Search",
                    color = c.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    modifier = Modifier.weight(1f),
                )
                if (query.isNotBlank()) {
                    Text(
                        "${results.size} found",
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = c.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            GlassSurface(
                shape = CircleShape,
                tintBoost = 0.08f,
                elevated = true,
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, null, tint = c.textSecondary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                "People, places, scenes, dates…",
                                color = c.textSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = c.textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(c.glassHighlight)
                                .bouncyClick { query = "" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "Clear", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}
