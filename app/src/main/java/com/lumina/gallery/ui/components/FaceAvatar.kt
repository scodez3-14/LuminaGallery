package com.lumina.gallery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.gallery.data.FaceBox
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.thumb
import com.lumina.gallery.ui.theme.LocalLuminaColors
import kotlin.math.max

/**
 * Displays a person's face cropped cleanly inside a circle using normalized [FaceBox] coordinates.
 */
@Composable
fun FaceAvatar(
    media: MediaItem?,
    box: FaceBox,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier,
    borderColor: Color = LocalLuminaColors.current.glassBorder,
) {
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(c.placeholder)
            .border(1.5.dp, borderColor, CircleShape)
    ) {
        if (media != null) {
            val req = remember(media.id, media.dateModified) {
                ImageRequest.Builder(ctx)
                    .data(media.thumb(384))
                    .size(384, 384)
                    .crossfade(150)
                    .build()
            }
            val cx = ((box.left + box.right) * 0.5f).coerceIn(0.05f, 0.95f)
            val cy = ((box.top + box.bottom) * 0.5f).coerceIn(0.05f, 0.95f)
            val faceSpan = max(box.right - box.left, box.bottom - box.top).coerceIn(0.15f, 0.95f)
            // Zoom so the face fills ~68% of the circle nicely
            val zoom = (0.68f / faceSpan).coerceIn(1.1f, 3.6f)
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = (0.5f - cx) * this.size.width * zoom
                        translationY = (0.5f - cy) * this.size.height * zoom
                    }
            )
        }
    }
}
