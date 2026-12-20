package com.lumina.gallery.ui.screens

import android.view.LayoutInflater
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.gallery.R
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.Person
import com.lumina.gallery.data.ViewerBackground
import com.lumina.gallery.data.thumb
import com.lumina.gallery.ml.SmartState
import com.lumina.gallery.ui.ExifInfo
import com.lumina.gallery.ui.MediaActions
import com.lumina.gallery.ui.components.GlassChip
import com.lumina.gallery.ui.components.GlassIconButton
import com.lumina.gallery.ui.components.GlassSurface
import com.lumina.gallery.ui.components.bouncyClick
import com.lumina.gallery.ui.components.rememberHaptic
import com.lumina.gallery.ui.theme.LocalAppSettings
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.media3.common.MediaItem as ExoMediaItem

private val PLAYBACK_SPEEDS = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ViewerScreen(
    items: List<MediaItem>,
    initialIndex: Int,
    favorites: Set<Long>,
    smart: SmartState,
    onBack: () -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onJumpToPerson: (Person) -> Unit,
    onJumpToLabel: (String) -> Unit,
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val haptic = rememberHaptic()

    DisposableEffect(s.keepScreenOn) {
        val prev = view.keepScreenOn
        if (s.keepScreenOn) view.keepScreenOn = true
        onDispose { view.keepScreenOn = prev }
    }

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size },
    )
    var chromeVisible by remember { mutableStateOf(true) }
    var showInfo by remember { mutableStateOf(false) }
    var slideshow by remember { mutableStateOf(false) }
    var pageZoomed by remember { mutableStateOf(false) }
    val dismissOffsetY = remember { Animatable(0f) }
    val viewerHaze = remember { HazeState() }

    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    val isFav = currentItem.id in favorites

    // Hoisted active-video playback state (zero overlap with bottom dock!)
    var vidPlaying by remember(currentItem.id) { mutableStateOf(s.autoPlayVideos) }
    var vidMuted by remember(currentItem.id) { mutableStateOf(s.muteVideos) }
    var vidSpeedIdx by remember(currentItem.id) { mutableIntStateOf(1) } // 1.0x
    var vidFill by remember(currentItem.id) { mutableStateOf(false) }
    var vidPosMs by remember(currentItem.id) { mutableLongStateOf(0L) }
    var vidDurMs by remember(currentItem.id) { mutableLongStateOf(currentItem.durationMs.coerceAtLeast(1L)) }
    var vidBuffering by remember(currentItem.id) { mutableStateOf(false) }
    var vidScrubbing by remember(currentItem.id) { mutableStateOf(false) }
    var vidScrubFrac by remember(currentItem.id) { mutableFloatStateOf(0f) }
    var vidSeekHud by remember(currentItem.id) { mutableStateOf<String?>(null) }
    var vidInteractionTick by remember(currentItem.id) { mutableIntStateOf(0) }
    var activeExoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    val favScale by animateFloatAsState(
        if (isFav) 1.18f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "favPop"
    )

    // Slideshow timer (photos)
    LaunchedEffect(slideshow, pagerState.currentPage) {
        if (slideshow) {
            chromeVisible = false
            delay(s.slideshowSeconds * 1000L)
            if (pagerState.currentPage < items.lastIndex) {
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            } else {
                slideshow = false
                chromeVisible = true
            }
        }
    }

    // Auto-hide chrome during active video playback
    LaunchedEffect(currentItem.id, currentItem.isVideo, chromeVisible, vidPlaying, vidScrubbing, vidInteractionTick) {
        if (currentItem.isVideo && chromeVisible && vidPlaying && !vidScrubbing) {
            delay(3500)
            chromeVisible = false
        }
    }

    // Dismiss seek HUD after 650ms
    LaunchedEffect(vidSeekHud) {
        if (vidSeekHud != null) {
            delay(650)
            vidSeekHud = null
        }
    }

    fun seekVideoBy(deltaMs: Long) {
        val p = activeExoPlayer ?: return
        val target = (p.currentPosition + deltaMs).coerceIn(0L, vidDurMs)
        p.seekTo(target)
        vidPosMs = target
        vidSeekHud = if (deltaMs > 0) "+10s" else "−10s"
        haptic(false)
        vidInteractionTick++
    }

    val bgAlpha = (1f - abs(dismissOffsetY.value) / 600f).coerceIn(0.25f, 1f)
    val baseBg = when (s.viewerBackground) {
        ViewerBackground.Black -> Color.Black
        ViewerBackground.Ambient -> Color(0xFF06060A)
        ViewerBackground.Theme -> c.background
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBg.copy(alpha = bgAlpha))
    ) {
        // Ambient blurred backdrop (photos)
        if (s.viewerBackground == ViewerBackground.Ambient && !currentItem.isVideo) {
            val ambReq = remember(currentItem.id) {
                ImageRequest.Builder(ctx).data(currentItem.thumb(128)).crossfade(350).build()
            }
            AsyncImage(
                model = ambReq,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.42f * bgAlpha }
                    .blur(64.dp),
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * bgAlpha)))
        }

        // LAYER 1: Pure media pager (wrapped in hazeSource so ALL glass HUDs genuinely blur live media!)
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !pageZoomed,
            beyondViewportPageCount = 1,
            key = { items[it].id },
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(viewerHaze)
                .graphicsLayer {
                    translationY = dismissOffsetY.value
                    val sc = (1f - abs(dismissOffsetY.value) / 1800f).coerceIn(0.82f, 1f)
                    scaleX = sc; scaleY = sc
                },
        ) { page ->
            val item = items[page]
            val isActive = page == pagerState.currentPage
            if (item.isVideo) {
                TextureVideoPage(
                    item = item,
                    isActive = isActive,
                    playing = if (isActive) vidPlaying else false,
                    muted = if (isActive) vidMuted else true,
                    speed = PLAYBACK_SPEEDS[vidSpeedIdx],
                    fillScreen = if (isActive) vidFill else false,
                    loop = s.loopVideos,
                    scrubbing = if (isActive) vidScrubbing else false,
                    onPlayerReady = { p -> if (isActive) activeExoPlayer = p },
                    onPositionUpdate = { pos, dur ->
                        if (isActive) {
                            vidPosMs = pos
                            if (dur > 0) vidDurMs = dur
                        }
                    },
                    onBufferingChange = { b -> if (isActive) vidBuffering = b },
                    onEnded = { if (isActive) { vidPlaying = false; chromeVisible = true } },
                    onTap = { chromeVisible = !chromeVisible },
                    onDoubleTapSeek = { delta -> seekVideoBy(delta) },
                    onDoubleTapCenter = {
                        vidPlaying = !vidPlaying
                        haptic(false)
                        vidInteractionTick++
                    },
                )
            } else {
                ZoomablePhotoPage(
                    item = item,
                    doubleTapZoom = s.doubleTapZoom,
                    swipeToDismiss = s.swipeToDismiss,
                    onZoomChange = { z -> if (isActive) pageZoomed = z },
                    onTap = {
                        if (slideshow) slideshow = false
                        chromeVisible = !chromeVisible
                    },
                    onVerticalDrag = { dy ->
                        scope.launch { dismissOffsetY.snapTo(dismissOffsetY.value + dy) }
                    },
                    onVerticalDragEnd = {
                        if (abs(dismissOffsetY.value) > 220f) {
                            onBack()
                        } else {
                            scope.launch { dismissOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                        }
                    },
                )
            }
        }

        // LAYER 2: Gentle top & bottom readability scrims (BELOW all controls!)
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(128.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.65f), Color.Black.copy(alpha = 0.20f), Color.Transparent)
                        )
                    )
            )
        }
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (currentItem.isVideo) 220.dp else 130.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
        }

        // LAYER 3: Center Video HUD (Buffering / Seek / Live-Blurred Liquid Glass Play-Pause Orb)
        if (currentItem.isVideo) {
            AnimatedVisibility(
                visible = vidBuffering,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                GlassSurface(
                    shape = CircleShape,
                    hazeState = viewerHaze,
                    tintBoost = 0.14f,
                    elevated = true,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(58.dp),
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = (chromeVisible || !vidPlaying) && !vidBuffering && vidSeekHud == null,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                GlassSurface(
                    shape = CircleShape,
                    hazeState = viewerHaze,
                    tintBoost = 0.12f,
                    elevated = true,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(66.dp)
                        .bouncyClick(scaleDown = 0.88f) {
                            vidPlaying = !vidPlaying
                            haptic(false)
                            vidInteractionTick++
                        },
                ) {
                    Icon(
                        if (vidPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (vidPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = vidSeekHud != null,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                GlassSurface(
                    shape = CircleShape,
                    hazeState = viewerHaze,
                    tintBoost = 0.18f,
                    elevated = true,
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        vidSeekHud ?: "",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    )
                }
            }
        }

        // LAYER 4: Top Chrome — airy iOS Photos layout (Circular Back | Clean Centered Date | Circular Action)
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            val textShadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 1.5f), blurRadius = 6f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    size = 40.dp,
                    hazeState = viewerHaze,
                    tint = Color.White,
                    onClick = onBack,
                )
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        MediaActions.formatShortDate(currentItem.date),
                        style = TextStyle(shadow = textShadow),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    val meta = buildString {
                        if (currentItem.bucketName.isNotBlank()) append(currentItem.bucketName)
                        if (items.size > 1) {
                            if (isNotEmpty()) append(" · ")
                            append("${pagerState.currentPage + 1} of ${items.size}")
                        }
                    }
                    if (meta.isNotEmpty()) {
                        Text(
                            meta,
                            style = TextStyle(fontFeatureSettings = "tnum", shadow = textShadow),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (currentItem.isVideo) {
                    GlassIconButton(
                        icon = Icons.Rounded.AspectRatio,
                        contentDescription = "Fit or Fill screen",
                        size = 40.dp,
                        hazeState = viewerHaze,
                        tint = if (vidFill) c.accent else Color.White,
                        onClick = {
                            vidFill = !vidFill
                            haptic(false)
                            vidInteractionTick++
                        },
                    )
                } else {
                    GlassIconButton(
                        icon = Icons.Rounded.Slideshow,
                        contentDescription = "Slideshow",
                        size = 40.dp,
                        hazeState = viewerHaze,
                        tint = if (slideshow) c.accent else Color.White,
                        onClick = { slideshow = !slideshow },
                    )
                }
            }
        }

        // LAYER 5: Unified Bottom Stack — Video Player Capsule (if video) + Clean Gap + Action Dock
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (currentItem.isVideo) {
                    val frac = if (vidScrubbing) vidScrubFrac else (vidPosMs.toFloat() / vidDurMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    val displayPos = if (vidScrubbing) (vidScrubFrac * vidDurMs).toLong() else vidPosMs

                    // Floating live timestamp bubble while scrubbing
                    AnimatedVisibility(visible = vidScrubbing, enter = fadeIn(), exit = fadeOut()) {
                        GlassSurface(
                            shape = CircleShape,
                            hazeState = viewerHaze,
                            tintBoost = 0.16f,
                            elevated = true,
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            Text(
                                "${MediaActions.formatDuration(displayPos)}  /  ${MediaActions.formatDuration(vidDurMs)}",
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // Unified Liquid Glass Video Player Capsule (ZERO clipped circles, ZERO overlap!)
                    GlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        hazeState = viewerHaze,
                        tintBoost = 0.10f,
                        elevated = true,
                        modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            CinematicScrubBar(
                                fraction = frac,
                                scrubbing = vidScrubbing,
                                accent = c.accent,
                                onScrubStart = { f ->
                                    vidScrubbing = true
                                    vidScrubFrac = f
                                    vidInteractionTick++
                                },
                                onScrubMove = { f -> vidScrubFrac = f },
                                onScrubEnd = { f ->
                                    val target = (f * vidDurMs).toLong()
                                    vidPosMs = target
                                    activeExoPlayer?.seekTo(target)
                                    vidScrubbing = false
                                    vidInteractionTick++
                                },
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Play / Pause mini toggle
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .bouncyClick(scaleDown = 0.86f) {
                                            vidPlaying = !vidPlaying
                                            haptic(false)
                                            vidInteractionTick++
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (vidPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    MediaActions.formatDuration(displayPos),
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    " / ${MediaActions.formatDuration(vidDurMs)}",
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp,
                                )
                                Spacer(Modifier.weight(1f))

                                // Only show ±10s skip controls on videos >= 15 seconds (double-tap always works!)
                                if (vidDurMs >= 15_000L) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .bouncyClick(scaleDown = 0.86f) { seekVideoBy(-10_000L) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Replay10, "Back 10s", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .bouncyClick(scaleDown = 0.86f) { seekVideoBy(10_000L) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Forward10, "Forward 10s", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(2.dp))
                                }

                                // Speed badge pill
                                val sp = PLAYBACK_SPEEDS[vidSpeedIdx]
                                val spText = if (sp == sp.toInt().toFloat()) "${sp.toInt()}×" else "${sp}×"
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (vidSpeedIdx != 1) c.accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.12f))
                                        .bouncyClick(scaleDown = 0.88f) {
                                            vidSpeedIdx = (vidSpeedIdx + 1) % PLAYBACK_SPEEDS.size
                                            haptic(false)
                                            vidInteractionTick++
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        spText,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        color = if (vidSpeedIdx != 1) c.accent else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                Spacer(Modifier.width(6.dp))

                                // Mute toggle
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .bouncyClick(scaleDown = 0.86f) {
                                            vidMuted = !vidMuted
                                            haptic(false)
                                            vidInteractionTick++
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (vidMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Mute",
                                        tint = if (vidMuted) Color(0xFFFF6B6B) else Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                // Sleek iOS-style Liquid Glass Action Pill
                GlassSurface(
                    shape = CircleShape,
                    hazeState = viewerHaze,
                    tintBoost = 0.10f,
                    elevated = true,
                    modifier = Modifier
                        .widthIn(max = if (currentItem.isVideo) 270.dp else 320.dp)
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ViewerDockButton(Icons.Rounded.IosShare, "Share", Color.White) {
                            MediaActions.share(ctx, listOf(currentItem))
                        }
                        ViewerDockButton(
                            icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            cd = "Favorite",
                            tint = if (isFav) Color(0xFFFF5E8A) else Color.White,
                            iconScale = favScale,
                        ) {
                            haptic(false)
                            onToggleFavorite(currentItem)
                        }
                        if (!currentItem.isVideo) {
                            ViewerDockButton(Icons.Rounded.Wallpaper, "Wallpaper", Color.White) {
                                scope.launch {
                                    val ok = MediaActions.setWallpaper(ctx, currentItem)
                                    Toast.makeText(ctx, if (ok) "Wallpaper updated" else "Could not set wallpaper", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        ViewerDockButton(Icons.Outlined.Info, "Info", Color.White) { showInfo = true }
                        ViewerDockButton(Icons.Outlined.Delete, "Delete", Color(0xFFFF6B6B)) {
                            onDelete(currentItem)
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var exif by remember(currentItem.id) { mutableStateOf(ExifInfo()) }
        LaunchedEffect(currentItem.id) { exif = MediaActions.readExif(ctx, currentItem) }
        val labels = smart.labelsByMedia[currentItem.id].orEmpty()
        val personIds = smart.personsByMedia[currentItem.id].orEmpty()
        val people = smart.persons.filter { it.id in personIds }

        ModalBottomSheet(
            onDismissRequest = { showInfo = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Details", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                DetailRow("Filename", currentItem.name)
                DetailRow("Date", MediaActions.formatFullDate(currentItem.date))
                DetailRow("Dimensions", "${currentItem.displayWidth} × ${currentItem.displayHeight} · ${MediaActions.formatSize(ctx, currentItem.size)}")
                DetailRow("Location on device", currentItem.relativePath.ifBlank { currentItem.bucketName })
                exif.camera?.let { DetailRow("Camera", it) }
                val specs = listOfNotNull(exif.aperture, exif.shutter, exif.iso, exif.focalLength).joinToString("  ·  ")
                if (specs.isNotBlank()) DetailRow("Exposure", specs)
                exif.gps?.let { DetailRow("GPS", it) }

                if (people.isNotEmpty()) {
                    Text("People in this photo", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        people.forEach { p ->
                            GlassChip(p.name ?: "Person #${p.id}", icon = Icons.Rounded.People) {
                                showInfo = false
                                onJumpToPerson(p)
                            }
                        }
                    }
                }
                if (labels.isNotEmpty()) {
                    Text("Detected scenes & objects", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        labels.forEach { l ->
                            GlassChip(l, icon = Icons.Rounded.AutoAwesome) {
                                showInfo = false
                                onJumpToLabel(l)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val c = LocalLuminaColors.current
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
    }
}

@Composable
private fun ViewerDockButton(
    icon: ImageVector,
    cd: String,
    tint: Color,
    iconScale: Float = 1f,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .bouncyClick(scaleDown = 0.85f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = cd,
            tint = tint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
        )
    }
}

@Composable
private fun ZoomablePhotoPage(
    item: MediaItem,
    doubleTapZoom: Float,
    swipeToDismiss: Boolean,
    onZoomChange: (Boolean) -> Unit,
    onTap: () -> Unit,
    onVerticalDrag: (Float) -> Unit,
    onVerticalDragEnd: () -> Unit,
) {
    val ctx = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(scale) { onZoomChange(scale > 1.03f) }

    val req = remember(item.id, item.dateModified) {
        ImageRequest.Builder(ctx)
            .data(item.uri)
            .crossfade(180)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id, doubleTapZoom) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f; offsetX = 0f; offsetY = 0f
                        } else {
                            scale = doubleTapZoom
                        }
                    }
                )
            }
            .pointerInput(item.id, swipeToDismiss) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var verticalDragging = false
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        if (pressed >= 2 || scale > 1.03f) {
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            if (newScale > 1.03f) {
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else {
                                offsetX = 0f; offsetY = 0f
                            }
                        } else if (swipeToDismiss && pressed == 1) {
                            if (!verticalDragging && abs(pan.y) > abs(pan.x) * 1.4f && abs(pan.y) > 8f) {
                                verticalDragging = true
                            }
                            if (verticalDragging) {
                                onVerticalDrag(pan.y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (verticalDragging) onVerticalDragEnd()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = req,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
        )
    }
}

/**
 * Pure TextureView video surface inside HorizontalPager:
 * - Only instantiates ExoPlayer when active (off-screen pages render a crisp thumbnail, preventing
 *   multi-decoder glitches and SurfaceView black holes).
 * - Uses TextureView via view_video_player.xml so Haze live glass blur works over live playing video!
 */
@Composable
private fun TextureVideoPage(
    item: MediaItem,
    isActive: Boolean,
    playing: Boolean,
    muted: Boolean,
    speed: Float,
    fillScreen: Boolean,
    loop: Boolean,
    scrubbing: Boolean,
    onPlayerReady: (ExoPlayer?) -> Unit,
    onPositionUpdate: (Long, Long) -> Unit,
    onBufferingChange: (Boolean) -> Unit,
    onEnded: () -> Unit,
    onTap: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onDoubleTapCenter: () -> Unit,
) {
    val ctx = LocalContext.current

    if (!isActive) {
        val thumbReq = remember(item.id) {
            ImageRequest.Builder(ctx).data(item.thumb(720)).crossfade(120).build()
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = thumbReq,
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }

    val player = remember(item.id) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(ExoMediaItem.fromUri(item.uri))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            volume = if (muted) 0f else 1f
            prepare()
        }
    }

    DisposableEffect(player) {
        onPlayerReady(player)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                onBufferingChange(state == Player.STATE_BUFFERING)
                if (state == Player.STATE_ENDED && !loop) onEnded()
            }
        }
        player.addListener(listener)
        onDispose {
            onPlayerReady(null)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(playing) { player.playWhenReady = playing }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(speed) { player.playbackParameters = PlaybackParameters(speed) }

    LaunchedEffect(player, scrubbing) {
        while (true) {
            if (!scrubbing) {
                onPositionUpdate(player.currentPosition.coerceAtLeast(0L), player.duration)
            }
            delay(120)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { offset ->
                        when {
                            offset.x < size.width * 0.36f -> onDoubleTapSeek(-10_000L)
                            offset.x > size.width * 0.64f -> onDoubleTapSeek(10_000L)
                            else -> onDoubleTapCenter()
                        }
                    }
                )
            }
    ) {
        AndroidView(
            factory = { context ->
                (LayoutInflater.from(context).inflate(R.layout.view_video_player, null) as PlayerView).apply {
                    this.player = player
                }
            },
            update = { pv ->
                pv.resizeMode = if (fillScreen) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CinematicScrubBar(
    fraction: Float,
    scrubbing: Boolean,
    accent: Color,
    onScrubStart: (Float) -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
) {
    val trackHeight by animateDpAsState(if (scrubbing) 7.dp else 4.dp, label = "scrubH")
    val thumbSize by animateDpAsState(if (scrubbing) 14.dp else 0.dp, label = "thumbS")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onScrubEnd(f)
                }
            }
            .pointerInput(Unit) {
                var latestF = fraction
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        latestF = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onScrubStart(latestF)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        latestF = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onScrubMove(latestF)
                    },
                    onDragEnd = { onScrubEnd(latestF) },
                    onDragCancel = { onScrubEnd(latestF) },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val widthPx = constraints.maxWidth.coerceAtLeast(1)
        val clamped = fraction.coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.24f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color.White, accent)))
            )
        }

        if (thumbSize > 0.dp) {
            val thumbPx = (clamped * widthPx).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbPx - (thumbSize.roundToPx() / 2), 0) }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape)
            )
        }
    }
}
