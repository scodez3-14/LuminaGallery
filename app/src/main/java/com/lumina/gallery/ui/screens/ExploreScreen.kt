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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.gallery.data.LabelGroup
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.Memory
import com.lumina.gallery.data.Person
import com.lumina.gallery.data.thumb
import com.lumina.gallery.ml.IndexProgress
import com.lumina.gallery.ml.SmartState
import com.lumina.gallery.ui.Place
import com.lumina.gallery.ui.components.EdgeFadeScrim
import com.lumina.gallery.ui.components.FaceAvatar
import com.lumina.gallery.ui.components.GlassSurface
import com.lumina.gallery.ui.components.LocalHazeState
import com.lumina.gallery.ui.components.LuminaMainTopBar
import com.lumina.gallery.ui.components.TopBarAction
import com.lumina.gallery.ui.components.bouncyClick
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.hazeSource

@Composable
fun ExploreScreen(
    media: List<MediaItem>,
    memories: List<Memory>,
    smart: SmartState,
    progress: IndexProgress,
    places: List<Place>,
    onMemoryClick: (Memory) -> Unit,
    onShuffleMemories: () -> Unit,
    onPersonClick: (Person) -> Unit,
    onLabelClick: (LabelGroup) -> Unit,
    onPlaceClick: (Place) -> Unit,
    onTriggerIndex: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = LocalLuminaColors.current
    val hazeState = LocalHazeState.current
    val mediaById = remember(media) { media.associateBy { it.id } }
    val visiblePeople = remember(smart.persons) { smart.persons.filter { !it.hidden } }

    Box(Modifier.fillMaxSize()) {
        val listMod = if (hazeState != null) Modifier.fillMaxSize().hazeSource(hazeState) else Modifier.fillMaxSize()

        LazyColumn(
            contentPadding = PaddingValues(top = 116.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = listMod,
        ) {
            // 1. On-device AI status card
            item("ai_card") {
                AiStatusCard(
                    indexed = smart.indexedCount,
                    total = media.size,
                    peopleCount = visiblePeople.size,
                    labelCount = smart.labelGroups.size,
                    progress = progress,
                    onRefresh = onTriggerIndex,
                )
            }

            // 2. Memories
            if (memories.isNotEmpty()) {
                item("memories") {
                    Column {
                        SectionHeader(
                            title = "Memories",
                            actionLabel = "Shuffle",
                            onAction = onShuffleMemories,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(memories, key = { it.key }) { mem ->
                                MemoryCard(mem, onClick = { onMemoryClick(mem) }, widthDp = 186, heightDp = 240)
                            }
                        }
                    }
                }
            }

            // 3. People
            if (visiblePeople.isNotEmpty()) {
                item("people") {
                    Column {
                        SectionHeader(title = "People", subtitle = "${visiblePeople.size} grouped on-device")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(visiblePeople.take(24), key = { it.id }) { person ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(84.dp)
                                        .bouncyClick { onPersonClick(person) }
                                ) {
                                    FaceAvatar(
                                        media = mediaById[person.coverMediaId],
                                        box = person.coverBox,
                                        size = 78.dp,
                                        borderColor = if (person.name != null) c.accent.copy(alpha = 0.7f) else c.glassBorder,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        person.name ?: "Add name",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (person.name != null) c.textPrimary else c.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        "${person.faceCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item("people_empty") {
                    GlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.People, null, tint = c.accent, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("People clustering", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                Text(
                                    if (progress.running) "Scanning faces privately on-device…" else "Tap refresh above to group faces on-device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Places
            if (places.isNotEmpty()) {
                item("places") {
                    Column {
                        SectionHeader(title = "Places", subtitle = "${places.size} locations")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(places.take(16), key = { it.key }) { place ->
                                PlaceCard(place, onClick = { onPlaceClick(place) })
                            }
                        }
                    }
                }
            }

            // 5. Things / Categories
            if (smart.labelGroups.isNotEmpty()) {
                item("things") {
                    Column {
                        SectionHeader(title = "Things & Scenes", subtitle = "${smart.labelGroups.size} detected")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(smart.labelGroups.take(24), key = { it.label }) { grp ->
                                ThingCard(grp, mediaById[grp.coverId], onClick = { onLabelClick(grp) })
                            }
                        }
                    }
                }
            }
        }

        EdgeFadeScrim(top = false, height = 104.dp, modifier = Modifier.align(Alignment.BottomCenter))

        LuminaMainTopBar(
            title = "For You",
            subtitle = if (visiblePeople.isNotEmpty()) "${memories.size} memories · ${visiblePeople.size} people" else "Memories & private AI",
            actions = listOf(
                TopBarAction(Icons.Rounded.Shuffle, "Shuffle memories", onClick = onShuffleMemories),
                TopBarAction(Icons.Rounded.Tune, "Settings", onClick = onOpenSettings),
            ),
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun AiStatusCard(
    indexed: Int,
    total: Int,
    peopleCount: Int,
    labelCount: Int,
    progress: IndexProgress,
    onRefresh: () -> Unit,
) {
    val c = LocalLuminaColors.current
    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(c.accent, c.accent2))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Shield, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Private On-Device AI", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    Text(
                        if (progress.running) "${progress.stage} (${progress.done}/${progress.total})"
                        else "$indexed of $total analyzed · $peopleCount people · $labelCount scenes",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(c.glassHighlight)
                        .bouncyClick(onClick = onRefresh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Refresh, "Index now", tint = c.textPrimary, modifier = Modifier.size(18.dp))
                }
            }
            if (progress.running) {
                Spacer(Modifier.height(12.dp))
                if (progress.total > 0) {
                    LinearProgressIndicator(
                        progress = { (progress.done.toFloat() / progress.total).coerceIn(0f, 1f) },
                        color = c.accent,
                        trackColor = c.glassHighlight,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    )
                } else {
                    LinearProgressIndicator(
                        color = c.accent,
                        trackColor = c.glassHighlight,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalLuminaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = c.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .bouncyClick(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun PlaceCard(place: Place, onClick: () -> Unit) {
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    val cover = place.items.first()
    val shape = RoundedCornerShape(20.dp)
    val req = remember(cover.id) {
        ImageRequest.Builder(ctx).data(cover.thumb(384)).size(384, 384).crossfade(150).build()
    }
    Box(
        modifier = Modifier
            .width(148.dp)
            .height(112.dp)
            .clip(shape)
            .background(c.placeholder)
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), shape)
            .bouncyClick(onClick = onClick)
    ) {
        AsyncImage(req, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.2f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))
            )
        )
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.LocationOn, null, tint = c.accent2, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Column {
                Text(
                    place.name ?: String.format("%.2f, %.2f", place.lat, place.lon),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${place.items.size} photos", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun ThingCard(group: LabelGroup, cover: MediaItem?, onClick: () -> Unit) {
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .width(126.dp)
            .height(126.dp)
            .clip(shape)
            .background(c.placeholder)
            .border(0.8.dp, Color.White.copy(alpha = 0.15f), shape)
            .bouncyClick(onClick = onClick)
    ) {
        if (cover != null) {
            val req = remember(cover.id) {
                ImageRequest.Builder(ctx).data(cover.thumb(320)).size(320, 320).crossfade(150).build()
            }
            AsyncImage(req, group.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))
            )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(group.label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${group.count}", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
        }
    }
}
