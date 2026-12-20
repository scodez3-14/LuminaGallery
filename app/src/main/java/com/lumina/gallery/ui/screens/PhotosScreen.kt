package com.lumina.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.Memory
import com.lumina.gallery.data.thumb
import com.lumina.gallery.ui.Timeline
import com.lumina.gallery.ui.components.EdgeFadeScrim
import com.lumina.gallery.ui.components.LocalHazeState
import com.lumina.gallery.ui.components.LuminaMainTopBar
import com.lumina.gallery.ui.components.TimelineMediaGrid
import com.lumina.gallery.ui.components.TopBarAction
import com.lumina.gallery.ui.components.bouncyClick
import com.lumina.gallery.ui.theme.LocalAppSettings
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.hazeSource

@Composable
fun PhotosScreen(
    timeline: Timeline,
    memories: List<Memory>,
    favorites: Set<Long>,
    selectedIds: Set<Long>,
    onItemClick: (index: Int, item: MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onMemoryClick: (Memory) -> Unit,
    onShuffleMemories: () -> Unit,
    onColumnsChange: (Int) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val hazeState = LocalHazeState.current
    val gridState = rememberLazyGridState()

    Box(Modifier.fillMaxSize()) {
        val gridMod = if (hazeState != null) Modifier.fillMaxSize().hazeSource(hazeState) else Modifier.fillMaxSize()

        if (timeline.media.isEmpty()) {
            EmptyGalleryState(
                title = "Your library is empty",
                subtitle = "Photos and videos on your device will appear here.",
                modifier = gridMod,
            )
        } else {
            TimelineMediaGrid(
                timeline = timeline,
                favorites = favorites,
                selectedIds = selectedIds,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onColumnsChange = onColumnsChange,
                gridState = gridState,
                contentPadding = PaddingValues(top = 116.dp, bottom = 128.dp),
                modifier = gridMod,
                topBanner = if (s.memoriesEnabled && memories.isNotEmpty()) {
                    {
                        MemoriesCarouselStrip(
                            memories = memories,
                            onMemoryClick = onMemoryClick,
                            onShuffle = onShuffleMemories,
                        )
                    }
                } else null,
            )
        }

        EdgeFadeScrim(top = false, height = 104.dp, modifier = Modifier.align(Alignment.BottomCenter))

        LuminaMainTopBar(
            title = "Lumina",
            subtitle = if (timeline.media.isNotEmpty()) "${timeline.media.size} items · ${s.gridColumns} cols" else "Library",
            actions = listOf(
                TopBarAction(Icons.Rounded.GridView, "Cycle grid columns") {
                    val next = if (s.gridColumns >= 5) 3 else s.gridColumns + 1
                    onColumnsChange(next)
                },
                TopBarAction(Icons.Rounded.Tune, "Customize", onClick = onOpenSettings),
            ),
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
fun MemoriesCarouselStrip(
    memories: List<Memory>,
    onMemoryClick: (Memory) -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalLuminaColors.current
    Column(modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = c.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Memories",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(c.glassHighlight)
                    .bouncyClick(onClick = onShuffle)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shuffle, null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Shuffle", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(memories, key = { it.key }) { mem ->
                MemoryCard(memory = mem, onClick = { onMemoryClick(mem) })
            }
        }
    }
}

@Composable
fun MemoryCard(
    memory: Memory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    widthDp: Int = 162,
    heightDp: Int = 212,
) {
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(s.cornerRadius.coerceIn(16f, 28f).dp)
    val req = remember(memory.cover.id, memory.cover.dateModified) {
        ImageRequest.Builder(ctx)
            .data(memory.cover.thumb(512))
            .size(512, 640)
            .crossfade(180)
            .build()
    }
    Box(
        modifier = modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(shape)
            .background(c.placeholder)
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .bouncyClick(scaleDown = 0.96f, onClick = onClick)
    ) {
        AsyncImage(
            model = req,
            contentDescription = memory.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.08f),
                        0.45f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.82f),
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Text(
                memory.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                memory.subtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun EmptyGalleryState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    val c = LocalLuminaColors.current
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        }
    }
}
