package io.github.solarappshowcase.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.solarappshowcase.app.ui.theme.DarkBackground

@Composable
fun MoonNightIllustration(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(140.dp)
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.width * 0.38f
                val glowRadius = radius * 1.6f
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.20f),
                        Color(0xFF0284C7).copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = glowRadius
                )
                val shadowCenter = Offset(
                    center.x + radius * 0.45f,
                    center.y - radius * 0.25f
                )
                val starColor = Color(0xFF93C5FD).copy(alpha = 0.7f)
                val starPositions = listOf(
                    Offset(center.x - radius * 0.9f, center.y - radius * 0.7f),
                    Offset(center.x + radius * 0.8f, center.y + radius * 0.8f),
                    Offset(center.x - radius * 0.6f, center.y + radius * 0.7f)
                )
                val starRadii = listOf(2.5.dp.toPx(), 1.8.dp.toPx(), 2.0.dp.toPx())
                val moonColor = Color(0xFFE2E8F0)

                onDrawBehind {
                    drawCircle(
                        brush = glowBrush,
                        radius = glowRadius,
                        center = center
                    )

                    drawCircle(
                        color = moonColor,
                        radius = radius,
                        center = center
                    )

                    drawCircle(
                        color = DarkBackground,
                        radius = radius * 0.88f,
                        center = shadowCenter
                    )

                    starPositions.forEachIndexed { index, position ->
                        drawCircle(
                            color = starColor,
                            radius = starRadii[index],
                            center = position
                        )
                    }
                }
            }
    ) {}
}
