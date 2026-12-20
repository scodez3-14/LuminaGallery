package com.lumina.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.gallery.data.GridShape
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.thumb
import com.lumina.gallery.ui.MediaActions
import com.lumina.gallery.ui.Timeline
import com.lumina.gallery.ui.TimelineEntry
import com.lumina.gallery.ui.theme.LocalAppSettings
import com.lumina.gallery.ui.theme.LocalLuminaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * High-performance photo/video timeline grid with:
 * - Pre-sized MediaStore thumbnails for 120Hz smooth scrolling
 * - Pinch-to-zoom column adjustment (2..6 columns)
 * - Fast scroller thumb with frosted glass date bubble
 * - Multi-select mode with springy visual feedback
 */
@Composable
fun TimelineMediaGrid(
    timeline: Timeline,
    favorites: Set<Long>,
    selectedIds: Set<Long>,
    onItemClick: (index: Int, item: MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onColumnsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(top = 100.dp, bottom = 120.dp),
    topBanner: (@Composable () -> Unit)? = null,
) {
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val columns = s.gridColumns.coerceIn(2, 6)
    val spacing = s.gridSpacing.dp
    val tileShape = when (s.gridShape) {
        GridShape.Square -> RoundedCornerShape(0.dp)
        GridShape.Rounded -> RoundedCornerShape(8.dp)
        GridShape.Squircle -> RoundedCornerShape(16.dp)
    }
    val density = LocalDensity.current
    val thumbPx = remember(columns, density) {
        // Aim for crisp thumbnails without over-decoding
        val screenPx = (420f * density.density)
        (screenPx / columns * 1.25f).roundToInt().coerceIn(192, 512)
    }

    // Pinch-to-zoom column switcher (non-intrusive: only fires on 2-finger pinch)
    var pinchAccum by remember { mutableFloatStateOf(1f) }
    val haptic = rememberHaptic()
    val pinchModifier = if (s.pinchToZoomGrid) {
        Modifier.pointerInput(columns) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val pointers = event.changes.filter { it.pressed }
                    if (pointers.size == 2) {
                        val p0 = pointers[0]
                        val p1 = pointers[1]
                        val prevDist = (p0.previousPosition - p1.previousPosition).getDistance()
                        val curDist = (p0.position - p1.position).getDistance()
                        if (prevDist > 10f && curDist > 10f) {
                            pinchAccum *= curDist / prevDist
                            if (pinchAccum > 1.28f && columns > 2) {
                                haptic(false)
                                onColumnsChange(columns - 1)
                                pinchAccum = 1f
                            } else if (pinchAccum < 0.78f && columns < 6) {
                                haptic(false)
                                onColumnsChange(columns + 1)
                                pinchAccum = 1f
                            }
                        }
                    } else {
                        pinchAccum = 1f
                    }
                }
            }
        }
    } else Modifier

    val hasBanner = topBanner != null
    val bannerOffset = if (hasBanner) 1 else 0

    Box(modifier.fillMaxSize().then(pinchModifier)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (topBanner != null) {
                item(key = "top_banner", span = { GridItemSpan(maxLineSpan) }, contentType = "banner") {
                    topBanner()
                }
            }
            items(
                items = timeline.entries,
                key = { it.key },
                span = { entry ->
                    when (entry) {
                        is TimelineEntry.Header -> GridItemSpan(maxLineSpan)
                        is TimelineEntry.Cell -> GridItemSpan(1)
                    }
                },
                contentType = { entry ->
                    when (entry) {
                        is TimelineEntry.Header -> "header"
                        is TimelineEntry.Cell -> "cell"
                    }
                }
            ) { entry ->
                when (entry) {
                    is TimelineEntry.Header -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = entry.subtitle,
                                style = MaterialTheme.typography.labelSmall.merge(TextStyle(fontFeatureSettings = "tnum")),
                                color = c.textSecondary.copy(alpha = 0.85f),
                            )
                        }
                    }
                    is TimelineEntry.Cell -> {
                        MediaGridTile(
                            item = entry.item,
                            thumbPx = thumbPx,
                            shape = tileShape,
                            isFavorite = s.showFavoriteBadge && entry.item.id in favorites,
                            showDuration = s.showVideoDuration,
                            selected = entry.item.id in selectedIds,
                            selectionMode = selectedIds.isNotEmpty(),
                            onClick = { onItemClick(entry.index, entry.item) },
                            onLongClick = { onItemLongClick(entry.item) },
                        )
                    }
                }
            }
        }

        if (s.showFastScroller && timeline.entries.size > 40) {
            FastScroller(
                gridState = gridState,
                totalItems = timeline.entries.size + bannerOffset,
                labelForIndex = { idx ->
                    val real = (idx - bannerOffset).coerceIn(0, (timeline.scrollLabels.size - 1).coerceAtLeast(0))
                    timeline.scrollLabels.getOrNull(real) ?: ""
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 110.dp, bottom = 120.dp),
            )
        }
    }
}

@Composable
fun MediaGridTile(
    item: MediaItem,
    thumbPx: Int,
    shape: RoundedCornerShape,
    isFavorite: Boolean,
    showDuration: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    val req = remember(item.id, thumbPx, item.dateModified) {
        ImageRequest.Builder(ctx)
            .data(item.thumb(thumbPx))
            .size(thumbPx, thumbPx)
            .crossfade(120)
            .build()
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(c.placeholder)
            .then(
                if (shape != RoundedCornerShape(0.dp)) {
                    Modifier.border(0.5.dp, c.glassBorder.copy(alpha = 0.55f), shape)
                } else Modifier
            )
            .pointerInput(item.id, onClick, onLongClick) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongClick() },
                )
            }
    ) {
        AsyncImage(
            model = req,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val sc = if (selected) 0.86f else 1f
                    scaleX = sc; scaleY = sc
                }
                .clip(if (selected) RoundedCornerShape(10.dp) else shape),
        )

        if (item.isVideo && showDuration) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(10.dp))
                if (item.durationMs > 0) {
                    Spacer(Modifier.width(2.dp))
                    Text(
                        MediaActions.formatDuration(item.durationMs),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        } else if (item.isGif) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("GIF", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (isFavorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Favorite, null, tint = Color(0xFFFF5E8A), modifier = Modifier.size(11.dp))
            }
        }

        if (selectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (selected) c.accent.copy(alpha = 0.18f) else Color.Transparent)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) c.accent else Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun FastScroller(
    gridState: LazyGridState,
    totalItems: Int,
    labelForIndex: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val c = LocalLuminaColors.current
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val scrollFraction by remember(gridState, totalItems) {
        derivedStateOf {
            if (totalItems <= 1) 0f
            else (gridState.firstVisibleItemIndex.toFloat() / (totalItems - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
    }
    val currentLabel by remember(gridState) {
        derivedStateOf { labelForIndex(gridState.firstVisibleItemIndex) }
    }

    LaunchedEffect(gridState.isScrollInProgress, dragging) {
        if (gridState.isScrollInProgress || dragging) {
            visible = true
        } else {
            delay(1200)
            visible = false
        }
    }

    val frac = if (dragging) dragFraction else scrollFraction

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxHeight()
                .width(34.dp)
                .pointerInput(totalItems) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            val f = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            dragFraction = f
                            scope.launch { gridState.scrollToItem((f * (totalItems - 1)).roundToInt()) }
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val f = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            dragFraction = f
                            scope.launch { gridState.scrollToItem((f * (totalItems - 1)).roundToInt()) }
                        }
                    )
                }
        ) {
            val trackH = constraints.maxHeight
            val thumbH = with(LocalDensity.current) { 52.dp.roundToPx() }
            val y = ((trackH - thumbH) * frac).roundToInt().coerceIn(0, (trackH - thumbH).coerceAtLeast(0))

            if (dragging && currentLabel.isNotBlank()) {
                GlassSurface(
                    shape = RoundedCornerShape(50),
                    tintBoost = 0.25f,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(-with(density) { 44.dp.roundToPx() }, y + thumbH / 4) }
                ) {
                    Text(
                        currentLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            GlassSurface(
                shape = CircleShape,
                tintBoost = 0.25f,
                elevated = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp)
                    .offset { IntOffset(0, y) }
                    .width(if (dragging) 10.dp else 6.dp)
                    .height(52.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(c.accent.copy(alpha = 0.9f), c.accent2.copy(alpha = 0.85f))
                            )
                        )
                )
            }
        }
    }
}
