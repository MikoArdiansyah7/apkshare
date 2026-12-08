package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.R

/**
 * Renders the user-supplied Nagisa wallpaper completely sharp and unblurred,
 * with a minimal edge vignette so foreground Liquid Glass cards stay legible.
 */
@Composable
fun CrispWallpaperBackground(
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.bg_nagisa),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Very light subtle edge gradient (NO blur, wallpaper stays sharp and clear)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.14f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.20f)
                        )
                    )
                )
        )
    }
}

/**
 * Liquid Glass container with translucent crystal fill, diagonal specular sheen,
 * and luminous refractive rim border so the crisp background shines through.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tintColor: Color = Color(0x520B1118),
    highlightAlpha: Float = 0.16f,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glassSheen = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = highlightAlpha),
            Color.White.copy(alpha = 0.03f),
            Color(0xFF7DD3FC).copy(alpha = 0.07f)
        )
    )
    val glassRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.48f),
            Color(0xFF7DD3FC).copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.12f)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(tintColor)
            .background(glassSheen)
            .border(width = borderWidth, brush = glassRim, shape = shape),
        content = content
    )
}
