package com.lumina.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.gallery.data.Album
import com.lumina.gallery.data.AlbumSort
import com.lumina.gallery.data.thumb
import com.lumina.gallery.ui.components.EdgeFadeScrim
import com.lumina.gallery.ui.components.GlassSurface
import com.lumina.gallery.ui.components.LocalHazeState
import com.lumina.gallery.ui.components.LuminaMainTopBar
import com.lumina.gallery.ui.components.TopBarAction
import com.lumina.gallery.ui.components.bouncyClick
import com.lumina.gallery.ui.theme.LocalAppSettings
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.hazeSource

@Composable
fun AlbumsScreen(
    albums: List<Album>,
    favoriteCount: Int,
    videoCount: Int,
    screenshotCount: Int,
    trashCount: Int,
    onOpenAlbum: (Album) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenScreenshots: () -> Unit,
    onOpenTrash: () -> Unit,
    onTogglePin: (Long) -> Unit,
    onHideAlbum: (Long) -> Unit,
    onCycleSort: (AlbumSort) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val hazeState = LocalHazeState.current
    var menuAlbum by remember { mutableStateOf<Album?>(null) }

    Box(Modifier.fillMaxSize()) {
        val gridMod = if (hazeState != null) Modifier.fillMaxSize().hazeSource(hazeState) else Modifier.fillMaxSize()

        LazyVerticalGrid(
            columns = GridCells.Fixed(s.albumColumns.coerceIn(2, 3)),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 116.dp, bottom = 128.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = gridMod,
        ) {
            item(key = "smart_row", span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 6.dp),
                ) {
                    item("favs") {
                        SmartPillCard("Favorites", favoriteCount, Icons.Rounded.Favorite, Color(0xFFFF5E8A), onOpenFavorites)
                    }
                    item("vids") {
                        SmartPillCard("Videos", videoCount, Icons.Rounded.Videocam, Color(0xFF4DA3FF), onOpenVideos)
                    }
                    item("shots") {
                        SmartPillCard("Screenshots", screenshotCount, Icons.Rounded.Screenshot, Color(0xFF3DDC97), onOpenScreenshots)
                    }
                    item("trash") {
                        SmartPillCard("Trash", trashCount, Icons.Rounded.DeleteOutline, Color(0xFFFF9F43), onOpenTrash)
                    }
                }
            }

            items(albums, key = { it.id }) { album ->
                val pinned = album.id.toString() in s.pinnedAlbums
                AlbumCard(
                    album = album,
                    pinned = pinned,
                    onClick = { onOpenAlbum(album) },
                    onLongClick = { menuAlbum = album },
                )
            }
        }

        EdgeFadeScrim(top = false, height = 104.dp, modifier = Modifier.align(Alignment.BottomCenter))

        LuminaMainTopBar(
            title = "Albums",
            subtitle = "${albums.size} albums · ${s.albumSort.label}",
            actions = listOf(
                TopBarAction(Icons.AutoMirrored.Rounded.Sort, "Sort albums") {
                    val values = AlbumSort.entries
                    onCycleSort(values[(values.indexOf(s.albumSort) + 1) % values.size])
                },
                TopBarAction(Icons.Rounded.Tune, "Settings", onClick = onOpenSettings),
            ),
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    menuAlbum?.let { alb ->
        val pinned = alb.id.toString() in s.pinnedAlbums
        AlertDialog(
            onDismissRequest = { menuAlbum = null },
            title = { Text(alb.name) },
            text = { Text("${alb.count} items · ${alb.relativePath.ifBlank { "Device storage" }}") },
            confirmButton = {
                TextButton(onClick = { onTogglePin(alb.id); menuAlbum = null }) {
                    Icon(Icons.Rounded.PushPin, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (pinned) "Unpin" else "Pin to top")
                }
            },
            dismissButton = {
                TextButton(onClick = { onHideAlbum(alb.id); menuAlbum = null }) {
                    Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Hide album")
                }
            },
        )
    }
}

@Composable
private fun SmartPillCard(
    title: String,
    count: Int,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val c = LocalLuminaColors.current
    GlassSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.bouncyClick(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                Text("$count", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun AlbumCard(
    album: Album,
    pinned: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(s.cornerRadius.coerceIn(14f, 26f).dp)
    val req = remember(album.cover.id, album.cover.dateModified) {
        ImageRequest.Builder(ctx)
            .data(album.cover.thumb(480))
            .size(480, 480)
            .crossfade(160)
            .build()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClick(scaleDown = 0.96f, onLongClick = onLongClick, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(c.placeholder)
                .border(0.8.dp, c.glassBorder, shape)
        ) {
            AsyncImage(
                model = req,
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.55f),
                        )
                    )
            )
            if (pinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PushPin, null, tint = c.accent, modifier = Modifier.size(14.dp))
                }
            }
            Text(
                "${album.count}",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            album.name,
            style = MaterialTheme.typography.titleSmall,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
