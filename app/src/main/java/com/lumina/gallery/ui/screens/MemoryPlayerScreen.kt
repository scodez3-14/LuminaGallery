package com.lumina.gallery.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.gallery.data.Memory
import com.lumina.gallery.ui.MediaActions
import com.lumina.gallery.ui.components.GlassActionPill
import com.lumina.gallery.ui.components.GlassChip
import com.lumina.gallery.ui.components.TopBarAction
import com.lumina.gallery.ui.theme.LocalAppSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/**
 * Full-screen Google Photos / iOS-style Memory story player with Ken Burns motion,
 * segmented progress bars, tap-left/right navigation, and hold-to-pause.
 */
@Composable
fun MemoryPlayerScreen(
    memory: Memory,
    onClose: () -> Unit,
    onViewAll: () -> Unit,
) {
    val items = memory.items
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val s = LocalAppSettings.current
    val ctx = LocalContext.current
    val slideMs = (s.slideshowSeconds.coerceIn(2, 10) * 1000)
    var index by remember(memory.key) { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val kenBurns = remember { Animatable(1.0f) }
    val hazeState = remember { HazeState() }

    val current = items[index.coerceIn(0, items.lastIndex)]

    LaunchedEffect(index, paused) {
        if (paused) return@LaunchedEffect
        val remaining = ((1f - progress.value) * slideMs).toInt().coerceAtLeast(100)
        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
        if (index < items.lastIndex) {
            progress.snapTo(0f)
            index++
        } else {
            onClose()
        }
    }

    LaunchedEffect(index) {
        progress.snapTo(0f)
        kenBurns.snapTo(1.0f)
        kenBurns.animateTo(1.10f, tween(slideMs, easing = LinearEasing))
    }

    androidx.compose.runtime.CompositionLocalProvider(com.lumina.gallery.ui.components.LocalHazeState provides hazeState) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(items.size) {
                detectTapGestures(
                    onPress = {
                        paused = true
                        tryAwaitRelease()
                        paused = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.35f) {
                            if (index > 0) {
                                index--
                            }
                        } else {
                            if (index < items.lastIndex) {
                                index++
                            } else {
                                onClose()
                            }
                        }
                    }
                )
            }
    ) {
        val req = remember(current.id) {
            ImageRequest.Builder(ctx).data(current.uri).crossfade(350).build()
        }
        AsyncImage(
            model = req,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .graphicsLayer {
                    scaleX = kenBurns.value
                    scaleY = kenBurns.value
                },
        )

        // Subtle vignette for text legibility
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.55f),
                    0.22f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.78f),
                )
            )
        )

        // Segmented story bars + close/pause controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val barCount = items.size.coerceAtMost(24)
            val activeBar = if (items.size <= 24) index else ((index.toFloat() / items.size) * 24).toInt().coerceIn(0, 23)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (i in 0 until barCount) {
                    val fill = when {
                        i < activeBar -> 1f
                        i == activeBar -> progress.value
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fill)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(memory.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(MediaActions.formatShortDate(current.date), color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                }
                GlassActionPill(
                    actions = listOf(
                        TopBarAction(
                            icon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Pause",
                            tint = Color.White,
                            onClick = { paused = !paused },
                        ),
                        TopBarAction(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            onClick = onClose,
                        ),
                    ),
                    hazeState = hazeState,
                )
            }
        }

        // Bottom caption & view all button
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(memory.subtitle, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("${index + 1} of ${items.size}", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            }
            GlassChip("View all", icon = Icons.Rounded.GridView, onClick = onViewAll)
        }
    }
    }
}
