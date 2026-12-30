package com.groovedeck.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.groovedeck.app.model.VinylAlbum
import kotlin.math.abs

/**
 * Renders either the real Spotify Album/Playlist cover artwork via Coil,
 * or a bold minimalist geometric/editorial vinyl jacket design for Demo pressings.
 */
@Composable
fun AlbumArtworkSurface(
    album: VinylAlbum,
    modifier: Modifier = Modifier,
    showTextOverlay: Boolean = true
) {
    val accent = Color(album.accentColor)
    val secondary = Color(album.secondaryColor)
    val seed = abs(album.id.hashCode())

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(accent, secondary, Color(0xFF0E0D0E))
            )
        )
    ) {
        if (!album.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = album.coverUrl,
                contentDescription = "${album.title} artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Swiss / Japanese minimalist editorial cover art tailored per Demo pressing
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val variant = seed % 4

                // Deep ambient tone wash
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.85f),
                            secondary.copy(alpha = 0.95f),
                            Color(0xFF0D0C0E)
                        ),
                        center = Offset(w * (0.28f + (variant * 0.14f)), h * 0.30f),
                        radius = maxOf(w, h) * 0.92f
                    )
                )

                when (variant) {
                    0 -> {
                        // Bold Bauhaus sun & offset acoustic arcs
                        drawCircle(
                            color = Color(0xFFF7F2E8).copy(alpha = 0.92f),
                            radius = w * 0.27f,
                            center = Offset(w * 0.68f, h * 0.34f)
                        )
                        drawCircle(
                            color = Color(0xFF0D0C0E).copy(alpha = 0.78f),
                            radius = w * 0.20f,
                            center = Offset(w * 0.56f, h * 0.42f)
                        )
                        for (i in 1..4) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.16f),
                                radius = w * (0.24f + i * 0.11f),
                                center = Offset(w * 0.5f, h * 0.5f),
                                style = Stroke(width = 1.6f)
                            )
                        }
                    }
                    1 -> {
                        // Horizon retrowave sun lines & bold graphic split
                        drawCircle(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFFFE07D), accent)
                            ),
                            radius = w * 0.30f,
                            center = Offset(w * 0.5f, h * 0.44f)
                        )
                        for (i in 0..5) {
                            val y = h * (0.48f + i * 0.055f)
                            drawLine(
                                color = secondary,
                                start = Offset(w * 0.16f, y),
                                end = Offset(w * 0.84f, y),
                                strokeWidth = (3f + i * 2.2f)
                            )
                        }
                    }
                    2 -> {
                        // Minimalist zen concentric rings & asymmetric diagonal
                        for (i in 1..6) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.24f - i * 0.025f),
                                radius = w * (0.10f * i),
                                center = Offset(w * 0.35f, h * 0.38f),
                                style = Stroke(width = 2.4f)
                            )
                        }
                        drawCircle(
                            color = accent.copy(alpha = 0.9f),
                            radius = w * 0.14f,
                            center = Offset(w * 0.72f, h * 0.68f)
                        )
                    }
                    else -> {
                        // Editorial geometric wave bands
                        for (i in 0..7) {
                            val y = h * (0.14f + i * 0.10f)
                            drawLine(
                                color = if (i % 2 == 0) Color.White.copy(alpha = 0.18f) else accent.copy(alpha = 0.5f),
                                start = Offset(0f, y),
                                end = Offset(w, y + h * 0.12f),
                                strokeWidth = h * 0.045f
                            )
                        }
                        drawCircle(
                            color = Color(0xFF0E0D0F).copy(alpha = 0.65f),
                            radius = w * 0.22f,
                            center = Offset(w * 0.5f, h * 0.5f)
                        )
                    }
                }
            }

            if (showTextOverlay) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "${album.catalogCode}  •  ${album.year}",
                        color = Color.White.copy(alpha = 0.78f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        maxLines = 1
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = album.title,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            lineHeight = 25.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = album.artist.uppercase(),
                            color = Color.White.copy(alpha = 0.80f),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
