package io.github.solarappshowcase.app.ui.components

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solarappshowcase.app.ui.theme.DarkBackground
import io.github.solarappshowcase.app.ui.theme.DarkTextSecondary
import io.github.solarappshowcase.app.ui.theme.HeroEnergyGreen
import io.github.solarappshowcase.app.ui.theme.HeroUnitGray
import io.github.solarappshowcase.app.ui.theme.HeroPanelBlue
import io.github.solarappshowcase.app.ui.theme.HeroWindowLight
import io.github.solarappshowcase.app.util.HeroSceneLogic
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val SceneHeightDp = 224
private const val EnergyParticleCount = 3

data class HeroScenePalette(
    val cardContainer: Color,
    val cardBorder: Color,
    val roof: Color,
    val roofParapet: Color,
    val facadeLit: Color,
    val facadeShade: Color,
    val roofOutline: Color,
    val houseCornerLine: Color,
    val windowStart: Color,
    val windowEnd: Color,
    val windowFrame: Color,
    val socketTop: Color,
    val socketSide: Color,
    val socketFace: Color,
    val socketRecess: Color,
    val socketPins: Color,
    val terraceTop: Color,
    val terraceLeftEdge: Color,
    val terraceRightEdge: Color,
    val terraceEdgeHighlight: Color,
    val terraceEdgeShadow: Color,
    val rail: Color,
    val cableOuter: Color,
    val cableInner: Color,
    val cellGrid: Color,
    val unitSide: Color,
    val unitFront: Color,
    val unitOutline: Color,
    val unitFins: Color,
    val unitInactiveLed: Color,
    val panelBottomFrame: Color,
    val panelSideFrame: Color,
    val panelGradientColors: List<Color>,
    val panelOutline: Color,
    val hook: Color,
    val energy: Color,
    val energyParticleRing: Color?,
    val sunRay: Color,
    val sunRayBaseAlpha: Float,
    val sunRayPowerAlpha: Float,
    val pointerLine: Color,
    val pointerTop: Color,
    val pointerBottom: Color,
    val wattText: Color,
    val solarText: Color
) {
    companion object {
        fun dark() = HeroScenePalette(
            cardContainer = DarkBackground,
            cardBorder = Color.White.copy(alpha = 0.06f),
            roof = Color(0xFF252830),
            roofParapet = Color(0xFF191B20),
            facadeLit = Color(0xFF20232A),
            facadeShade = Color(0xFF191B21),
            roofOutline = Color.White.copy(alpha = 0.09f),
            houseCornerLine = Color.White.copy(alpha = 0.06f),
            windowStart = HeroWindowLight.copy(alpha = 0.95f),
            windowEnd = Color(0xFFF59E0B).copy(alpha = 0.78f),
            windowFrame = Color(0xFF121418),
            socketTop = Color(0xFFCBD5E1),
            socketSide = Color(0xFF64748B),
            socketFace = HeroUnitGray,
            socketRecess = Color(0xFF1E222A),
            socketPins = DarkBackground,
            terraceTop = Color(0xFF23262E),
            terraceLeftEdge = Color(0xFF1B1D24),
            terraceRightEdge = Color(0xFF16181E),
            terraceEdgeHighlight = Color.White.copy(alpha = 0.08f),
            terraceEdgeShadow = Color.White.copy(alpha = 0.05f),
            rail = Color(0xFF7B8494).copy(alpha = 0.72f),
            cableOuter = Color(0xFF525B6B),
            cableInner = Color(0xFF15171C),
            cellGrid = Color(0xFF60A5FA).copy(alpha = 0.22f),
            unitSide = Color(0xFF1E222B),
            unitFront = Color(0xFF333946),
            unitOutline = HeroUnitGray.copy(alpha = 0.65f),
            unitFins = DarkBackground.copy(alpha = 0.75f),
            unitInactiveLed = DarkTextSecondary.copy(alpha = 0.35f),
            panelBottomFrame = Color(0xFF475569),
            panelSideFrame = Color(0xFF334155),
            panelGradientColors = listOf(
                Color(0xFF163A63),
                HeroPanelBlue,
                Color(0xFF0A1D33)
            ),
            panelOutline = HeroUnitGray.copy(alpha = 0.90f),
            hook = HeroUnitGray,
            energy = HeroEnergyGreen,
            energyParticleRing = null,
            sunRay = HeroWindowLight,
            sunRayBaseAlpha = 0.14f,
            sunRayPowerAlpha = 0.28f,
            pointerLine = DarkTextSecondary.copy(alpha = 0.58f),
            pointerTop = HeroUnitGray,
            pointerBottom = DarkTextSecondary.copy(alpha = 0.85f),
            wattText = Color.White,
            solarText = DarkTextSecondary
        )

        fun light() = HeroScenePalette(
            cardContainer = Color(0xFFF4F6F9),
            cardBorder = Color.Black.copy(alpha = 0.08f),
            roof = Color(0xFFE2E8F0),
            roofParapet = Color(0xFFCBD5E1),
            facadeLit = Color(0xFFF1F5F9),
            facadeShade = Color(0xFFE2E8F0),
            roofOutline = Color(0xFF94A3B8).copy(alpha = 0.40f),
            houseCornerLine = Color(0xFF94A3B8).copy(alpha = 0.40f),
            windowStart = Color(0xFFBAE6FD),
            windowEnd = Color(0xFF7DD3FC),
            windowFrame = Color(0xFF334155),
            socketTop = Color(0xFFE2E8F0),
            socketSide = Color(0xFF64748B),
            socketFace = Color(0xFF334155),
            socketRecess = Color(0xFF1E293B),
            socketPins = Color(0xFF0F172A),
            terraceTop = Color(0xFFE5E7EB),
            terraceLeftEdge = Color(0xFFD1D5DB),
            terraceRightEdge = Color(0xFF9CA3AF),
            terraceEdgeHighlight = Color(0xFF94A3B8).copy(alpha = 0.40f),
            terraceEdgeShadow = Color(0xFF94A3B8).copy(alpha = 0.40f),
            rail = Color(0xFF64748B),
            cableOuter = Color(0xFF334155),
            cableInner = Color(0xFF0F172A),
            cellGrid = Color(0xFF93C5FD).copy(alpha = 0.45f),
            unitSide = Color(0xFF1E293B),
            unitFront = Color(0xFF334155),
            unitOutline = Color(0xFF64748B),
            unitFins = Color(0xFF0F172A),
            unitInactiveLed = Color(0xFF64748B).copy(alpha = 0.55f),
            panelBottomFrame = Color(0xFF64748B),
            panelSideFrame = Color(0xFF475569),
            panelGradientColors = listOf(
                Color(0xFF1E3A8A),
                Color(0xFF0F294A)
            ),
            panelOutline = Color(0xFF64748B),
            hook = Color(0xFF64748B),
            energy = HeroEnergyGreen,
            energyParticleRing = Color(0xFF065F46).copy(alpha = 0.45f),
            sunRay = Color(0xFFF59E0B),
            sunRayBaseAlpha = 0.12f,
            sunRayPowerAlpha = 0.26f,
            pointerLine = Color(0xFF475569),
            pointerTop = Color(0xFF64748B),
            pointerBottom = Color(0xFF475569),
            wattText = Color(0xFF0F172A),
            solarText = Color(0xFF475569)
        )
    }
}

@Composable
fun SolarHeroSection(
    power: Double?,
    modifier: Modifier = Modifier
) {
    val safePower = remember(power) { HeroSceneLogic.safePower(power) }
    val animationPower = HeroSceneLogic.normalizedAnimationPower(safePower)
    val intensity by animateFloatAsState(
        targetValue = animationPower,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "heroLightIntensity"
    )
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { owner, _ ->
            isStarted = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Akku-Schutz: Bei 0 W / Nacht laufen keine Animations-Frames.
    val animationsEnabled = safePower > 0.0 && isStarted
    val flowPhase = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "EnergyFlow")
        val durationMillis = (2600 - animationPower * 1700).toInt().coerceAtLeast(850)
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "energyPhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val isDarkTheme = MaterialTheme.colorScheme.background == DarkBackground
    val palette = remember(isDarkTheme) {
        if (isDarkTheme) HeroScenePalette.dark() else HeroScenePalette.light()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardContainer),
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SceneHeightDp.dp)
                    .graphicsLayer()
                    .drawWithCache {
                        val geometry = createTeslaTerraceGeometry(size)
                        val windowBrush = Brush.verticalGradient(
                            colors = listOf(palette.windowStart, palette.windowEnd),
                            startY = geometry.windowTopY,
                            endY = geometry.windowBottomY
                        )
                        val panelBrush = Brush.linearGradient(
                            colors = palette.panelGradientColors,
                            start = geometry.panelTopLeft,
                            end = geometry.panelBottomRight
                        )
                        val energyGlow = palette.energy.copy(alpha = 0.22f)
                        val panelGlowBrush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, energyGlow, Color.Transparent),
                            start = geometry.panelTopLeft,
                            end = geometry.panelBottomRight
                        )
                        val cableGlowBrush = Brush.linearGradient(
                            colors = listOf(
                                energyGlow.copy(alpha = energyGlow.alpha * 0.3f),
                                energyGlow,
                                energyGlow.copy(alpha = energyGlow.alpha * 0.3f)
                            ),
                            start = geometry.cableMeasure.getPosition(0f),
                            end = geometry.cableMeasure.getPosition(geometry.cableLength)
                        )
                        val panelGlowStroke = Stroke(
                            width = size.width * 0.020f,
                            join = StrokeJoin.Round
                        )
                        val cableGlowStroke = Stroke(
                            width = size.width * 0.034f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        val baseSunRayBrushes = geometry.sunRays.map { ray ->
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    palette.sunRay.copy(alpha = 1f),
                                    Color.Transparent
                                ),
                                start = ray.start,
                                end = ray.end
                            )
                        }
                        val goldSunRayBrushes = geometry.sunRays.map { ray ->
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFFFC857),
                                    Color.Transparent
                                ),
                                start = ray.start,
                                end = ray.end
                            )
                        }

                        onDrawBehind {
                            val w = size.width
                            val phase = flowPhase.value
                            val transition = ((intensity - 0.13f) / (0.73f - 0.13f))
                                .coerceIn(0f, 1f)
                            val rayAlpha = 0.02f +
                                intensity * (palette.sunRayBaseAlpha + palette.sunRayPowerAlpha)
                            val particleIntensity = 0.12f + intensity * 0.88f

                    // 1. Moderner Flachdach-Baukörper (kein Geschoss darüber)
                    drawPath(geometry.houseLeftFacade, color = palette.facadeLit)
                    drawPath(geometry.houseRightFacade, color = palette.facadeShade)
                    drawPath(geometry.houseRoof, color = palette.roof)
                    drawPath(geometry.houseRoofParapet, color = palette.roofParapet)
                    drawPath(
                        path = geometry.houseRoof,
                        color = palette.roofOutline,
                        style = Stroke(width = w * 0.0028f, join = StrokeJoin.Round)
                    )
                    drawLine(
                        color = palette.houseCornerLine,
                        start = geometry.houseCornerTop,
                        end = geometry.houseCornerBottom,
                        strokeWidth = w * 0.0025f
                    )

                    // 2. Tesla-Architekturfenster auf der linken Fassade (komplett unverdeckt)
                    drawPath(
                        path = geometry.windowGlass,
                        brush = windowBrush
                    )
                    drawPath(
                        path = geometry.windowGlass,
                        color = palette.windowFrame,
                        style = Stroke(width = w * 0.0055f, join = StrokeJoin.Round)
                    )
                    geometry.windowMullions.forEach { (start, end) ->
                        drawLine(
                            color = palette.windowFrame,
                            start = start,
                            end = end,
                            strokeWidth = w * 0.0042f
                        )
                    }

                    // 3. Schuko-Steckdose an der rechten Hauswand (3D-Gehäuse mit Oberseite)
                    drawPath(geometry.socketTop, color = palette.socketTop)
                    drawPath(geometry.socketSide, color = palette.socketSide)
                    drawPath(geometry.socketFace, color = palette.socketFace)
                    drawPath(geometry.socketRecess, color = palette.socketRecess)
                    geometry.socketPins.forEach { pin ->
                        drawPath(pin, color = palette.socketPins)
                    }

                    // 4. Offener Terrassenbalkon (Bodenplatte + 3D-Kanten)
                    drawPath(geometry.terraceLeftEdge, color = palette.terraceLeftEdge)
                    drawPath(geometry.terraceRightEdge, color = palette.terraceRightEdge)
                    drawPath(geometry.terraceTop, color = palette.terraceTop)
                    drawLine(
                        color = palette.terraceEdgeHighlight,
                        start = geometry.terraceLeftCorner,
                        end = geometry.terraceFrontCorner,
                        strokeWidth = w * 0.0028f
                    )
                    drawLine(
                        color = palette.terraceEdgeShadow,
                        start = geometry.terraceFrontCorner,
                        end = geometry.terraceRightCorner,
                        strokeWidth = w * 0.0028f
                    )

                    // 5. Hinteres & rechtes Terrassengeländer
                    geometry.backRailings.forEach { segment ->
                        drawLine(
                            color = palette.rail.copy(alpha = segment.alpha),
                            start = segment.start,
                            end = segment.end,
                            strokeWidth = w * segment.widthFactor,
                            cap = StrokeCap.Round
                        )
                    }

                    // 6. Stromkabel entlang der unteren Geländerkante bis zur Schuko-Steckdose
                    // (liegt hinter den vorderen Geländerpfosten für realistische Tiefenstaffelung)
                    if (animationsEnabled) {
                        drawPath(
                            path = geometry.cablePath,
                            brush = cableGlowBrush,
                            style = cableGlowStroke,
                            alpha = transition
                        )
                    }
                    drawPath(
                        path = geometry.cablePath,
                        color = palette.cableOuter,
                        style = Stroke(
                            width = w * 0.0082f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = geometry.cablePath,
                        color = palette.cableInner,
                        style = Stroke(
                            width = w * 0.0038f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // 7. Vorderes Terrassengeländer (vor dem Kabel, hinter dem äußeren Solarpanel)
                    geometry.frontRailings.forEach { segment ->
                        drawLine(
                            color = palette.rail.copy(alpha = segment.alpha),
                            start = segment.start,
                            end = segment.end,
                            strokeWidth = w * segment.widthFactor,
                            cap = StrokeCap.Round
                        )
                    }

                    // 8. Leistungselektronik an der Unterkante des Solarpanels
                    drawPath(geometry.unitSide, color = palette.unitSide)
                    drawPath(geometry.unitFront, color = palette.unitFront)
                    drawPath(
                        path = geometry.unitFront,
                        color = palette.unitOutline,
                        style = Stroke(width = w * 0.0026f, join = StrokeJoin.Round)
                    )
                    geometry.unitFins.forEach { (top, bottom) ->
                        drawLine(
                            color = palette.unitFins,
                            start = top,
                            end = bottom,
                            strokeWidth = w * 0.0022f
                        )
                    }
                    drawCircle(
                        color = if (intensity > 0f) {
                            palette.energy
                        } else {
                            palette.unitInactiveLed
                        },
                        radius = w * 0.0048f,
                        center = geometry.unitLed
                    )

                    // 9. 45°-geneigtes 300-Wp-Solarpanel außen am vorderen Terrassengeländer
                    drawPath(geometry.panelBottomFrame, color = palette.panelBottomFrame)
                    drawPath(geometry.panelSideFrame, color = palette.panelSideFrame)
                    drawPath(
                        path = geometry.panelSurface,
                        brush = panelBrush
                    )
                    if (animationsEnabled) {
                        drawPath(
                            path = geometry.panelSurface,
                            brush = panelGlowBrush,
                            alpha = transition
                        )
                        drawPath(
                            path = geometry.panelSurface,
                            color = palette.energy,
                            style = panelGlowStroke,
                            alpha = transition * 0.75f
                        )
                    }
                    drawPath(
                        path = geometry.panelSurface,
                        color = palette.panelOutline,
                        style = Stroke(width = w * 0.0065f, join = StrokeJoin.Round)
                    )
                    // Feine Solarzellen-Linien (4 Spalten x 3 Reihen)
                    for (col in 1..3) {
                        val t = col / 4f
                        drawLine(
                            color = palette.cellGrid,
                            start = lerp(geometry.panelTopLeft, geometry.panelTopRight, t),
                            end = lerp(geometry.panelBottomLeft, geometry.panelBottomRight, t),
                            strokeWidth = w * 0.0022f
                        )
                    }
                    for (row in 1..2) {
                        val t = row / 3f
                        drawLine(
                            color = palette.cellGrid,
                            start = lerp(geometry.panelTopLeft, geometry.panelBottomLeft, t),
                            end = lerp(geometry.panelTopRight, geometry.panelBottomRight, t),
                            strokeWidth = w * 0.0022f
                        )
                    }

                    // 10. Zwei obere Montageklammern über dem Handlauf
                    geometry.topHooks.forEach { hook ->
                        drawPath(
                            path = hook,
                            color = palette.hook,
                            style = Stroke(
                                width = w * 0.0068f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // 11. Animierte Sonnenstrahlen & smaragdgrüne Energie-Impulse (#10B981)
                    if (animationsEnabled) {
                        val drift = phase * w * 0.015f
                        geometry.sunRays.forEachIndexed { index, ray ->
                            val start = Offset(ray.start.x + drift, ray.start.y + drift * 0.58f)
                            val end = Offset(ray.end.x + drift, ray.end.y + drift * 0.58f)
                            drawLine(
                                brush = baseSunRayBrushes[index],
                                start = start,
                                end = end,
                                strokeWidth = w * (0.006f + intensity * 0.012f),
                                cap = StrokeCap.Round,
                                alpha = rayAlpha * (1f - transition)
                            )
                            drawLine(
                                brush = goldSunRayBrushes[index],
                                start = start,
                                end = end,
                                strokeWidth = w * (0.006f + intensity * 0.012f),
                                cap = StrokeCap.Round,
                                alpha = rayAlpha * transition
                            )
                        }

                        for (index in 0 until EnergyParticleCount) {
                            val progress = (phase + index / EnergyParticleCount.toFloat()) % 1f
                            val point =
                                geometry.cableMeasure.getPosition(geometry.cableLength * progress)
                            val alpha = particleIntensity
                            drawCircle(
                                color = palette.energy.copy(alpha = alpha * 0.30f),
                                radius = w * 0.0105f,
                                center = point
                            )
                            palette.energyParticleRing?.let { ringColor ->
                                drawCircle(
                                    color = ringColor.copy(alpha = ringColor.alpha * particleIntensity),
                                    radius = w * 0.0062f,
                                    center = point,
                                    style = Stroke(width = w * 0.0014f)
                                )
                            }
                            drawCircle(
                                color = palette.energy.copy(alpha = alpha),
                                radius = w * 0.0044f,
                                center = point
                            )
                        }
                    }

                    // 12. Minimalistische, senkrechte Zeigerlinie zum Callout
                    drawLine(
                        color = palette.pointerLine,
                        start = geometry.pointerTop,
                        end = geometry.pointerBottom,
                        strokeWidth = w * 0.0026f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = palette.pointerTop,
                        radius = w * 0.0042f,
                        center = geometry.pointerTop
                    )
                    drawCircle(
                        color = palette.pointerBottom,
                        radius = w * 0.0042f,
                        center = geometry.pointerBottom
                    )
                        }
                    }
            ) {
                }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = HeroSceneLogic.formatPower(power),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.wattText
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = "SOLAR",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp
                    ),
                    color = palette.solarText
                )
            }
        }
    }
}

private data class RailLine(
    val start: Offset,
    val end: Offset,
    val widthFactor: Float,
    val alpha: Float
)

private data class SunRay(val start: Offset, val end: Offset)

private data class SceneGeometry(
    val houseLeftFacade: Path,
    val houseRightFacade: Path,
    val houseRoof: Path,
    val houseRoofParapet: Path,
    val houseCornerTop: Offset,
    val houseCornerBottom: Offset,
    val windowGlass: Path,
    val windowTopY: Float,
    val windowBottomY: Float,
    val windowMullions: List<Pair<Offset, Offset>>,
    val socketFace: Path,
    val socketSide: Path,
    val socketTop: Path,
    val socketRecess: Path,
    val socketPins: List<Path>,
    val terraceTop: Path,
    val terraceLeftEdge: Path,
    val terraceRightEdge: Path,
    val terraceLeftCorner: Offset,
    val terraceFrontCorner: Offset,
    val terraceRightCorner: Offset,
    val backRailings: List<RailLine>,
    val frontRailings: List<RailLine>,
    val cablePath: Path,
    val cableMeasure: PathMeasure,
    val cableLength: Float,
    val unitFront: Path,
    val unitSide: Path,
    val unitFins: List<Pair<Offset, Offset>>,
    val unitLed: Offset,
    val panelSurface: Path,
    val panelBottomFrame: Path,
    val panelSideFrame: Path,
    val panelTopLeft: Offset,
    val panelTopRight: Offset,
    val panelBottomLeft: Offset,
    val panelBottomRight: Offset,
    val topHooks: List<Path>,
    val sunRays: List<SunRay>,
    val pointerTop: Offset,
    val pointerBottom: Offset
)

private fun createTeslaTerraceGeometry(size: Size): SceneGeometry {
    val w = size.width
    val h = size.height

    // Standard-Isometrie:
    // +X = nach unten-rechts (\)
    // +Y = nach unten-links (/)
    // +Z = vertikal nach oben (|)
    // Exakt eingepasste Bounding-Box (u in [-5.0 .. +8.2], v in [-4.52 .. +7.90]),
    // damit auf 360dp und breiten Displays nichts oben oder unten abgeschnitten wird.
    val sx = min(w * 0.068f, h * 0.0757f)
    val sy = sx * 0.56f
    val sz = sx * 1.04f
    val origin = Offset(
        x = w * 0.50f - 1.60f * sx,
        y = h * 0.50f - 1.69f * sx
    )

    fun iso(x: Float, y: Float, z: Float): Offset = Offset(
        x = origin.x + (x - y) * sx,
        y = origin.y + (x + y) * sy - z * sz
    )

    // --- 1. Moderner Flachdach-Baukörper (kein Geschoss darüber) ---
    val hx1 = 0.0f
    val hx2 = 4.2f
    val hy1 = 0.0f
    val hy2 = 5.0f
    val hzTop = 4.35f
    val parapetInset = 0.28f

    val houseCornerTop = iso(hx2, hy2, hzTop)
    val houseCornerBottom = iso(hx2, hy2, 0f)

    val houseLeftFacade = pathOf(
        listOf(
            iso(hx1, hy2, hzTop),
            iso(hx2, hy2, hzTop),
            iso(hx2, hy2, 0f),
            iso(hx1, hy2, 0f)
        )
    )
    val houseRightFacade = pathOf(
        listOf(
            iso(hx2, hy2, hzTop),
            iso(hx2, hy1, hzTop),
            iso(hx2, hy1, 0f),
            iso(hx2, hy2, 0f)
        )
    )
    val houseRoof = pathOf(
        listOf(
            iso(hx1, hy1, hzTop),
            iso(hx2, hy1, hzTop),
            iso(hx2, hy2, hzTop),
            iso(hx1, hy2, hzTop)
        )
    )
    val houseRoofParapet = pathOf(
        listOf(
            iso(hx1 + parapetInset, hy1 + parapetInset, hzTop),
            iso(hx2 - parapetInset, hy1 + parapetInset, hzTop),
            iso(hx2 - parapetInset, hy2 - parapetInset, hzTop),
            iso(hx1 + parapetInset, hy2 - parapetInset, hzTop)
        )
    )

    // --- 2. Tesla-Architekturfenster auf der linken Fassade (y = hy2) ---
    val wx1 = 1.05f
    val wx2 = 3.15f
    val wz1 = 1.25f
    val wz2 = 3.45f
    val wxMid = (wx1 + wx2) / 2f
    val wzRow1 = wz1 + (wz2 - wz1) / 3f
    val wzRow2 = wz1 + (wz2 - wz1) * 2f / 3f

    val winTopLeft = iso(wx1, hy2, wz2)
    val winBottomRight = iso(wx2, hy2, wz1)
    val windowGlass = pathOf(
        listOf(
            winTopLeft,
            iso(wx2, hy2, wz2),
            winBottomRight,
            iso(wx1, hy2, wz1)
        )
    )
    val windowMullions = listOf(
        iso(wxMid, hy2, wz2) to iso(wxMid, hy2, wz1),
        iso(wx1, hy2, wzRow1) to iso(wx2, hy2, wzRow1),
        iso(wx1, hy2, wzRow2) to iso(wx2, hy2, wzRow2)
    )

    // --- 3. Kompakte 3D-Schuko-Steckdose an der rechten Hauswand (x = hx2) ---
    val sy1 = 3.65f
    val sy2 = 4.25f
    val sz1 = 1.05f
    val sz2 = 1.75f
    val sockX = hx2 + 0.08f
    val sockCenterY = (sy1 + sy2) / 2f
    val sockCenterZ = (sz1 + sz2) / 2f

    val socketFace = pathOf(
        listOf(
            iso(sockX, sy2, sz2),
            iso(sockX, sy1, sz2),
            iso(sockX, sy1, sz1),
            iso(sockX, sy2, sz1)
        )
    )
    val socketSide = pathOf(
        listOf(
            iso(hx2, sy2, sz2),
            iso(sockX, sy2, sz2),
            iso(sockX, sy2, sz1),
            iso(hx2, sy2, sz1)
        )
    )
    val socketTop = pathOf(
        listOf(
            iso(hx2, sy2, sz2),
            iso(hx2, sy1, sz2),
            iso(sockX, sy1, sz2),
            iso(sockX, sy2, sz2)
        )
    )
    val socketRecess = rightWallEllipse(
        x = sockX + 0.01f,
        centerY = sockCenterY,
        centerZ = sockCenterZ,
        radiusY = 0.18f,
        radiusZ = 0.22f,
        iso = ::iso
    )
    val socketPins = listOf(-0.075f, 0.075f).map { dy ->
        rightWallEllipse(
            x = sockX + 0.02f,
            centerY = sockCenterY + dy,
            centerZ = sockCenterZ,
            radiusY = 0.028f,
            radiusZ = 0.036f,
            iso = ::iso
        )
    }

    // --- 4. Offener Terrassenbalkon (x in [4.2..8.6], y in [0.4..5.0], z in [0..0.38]) ---
    val tx1 = hx2
    val tx2 = 8.6f
    val ty1 = 0.4f
    val ty2 = hy2
    val tzTop = 0.38f
    val tzBottom = 0.0f

    val terraceLeftCorner = iso(tx1, ty2, tzTop)
    val terraceFrontCorner = iso(tx2, ty2, tzTop)
    val terraceRightCorner = iso(tx2, ty1, tzTop)

    val terraceTop = pathOf(
        listOf(
            iso(tx1, ty1, tzTop),
            terraceRightCorner,
            terraceFrontCorner,
            terraceLeftCorner
        )
    )
    val terraceLeftEdge = pathOf(
        listOf(
            terraceLeftCorner,
            terraceFrontCorner,
            iso(tx2, ty2, tzBottom),
            iso(tx1, ty2, tzBottom)
        )
    )
    val terraceRightEdge = pathOf(
        listOf(
            terraceFrontCorner,
            terraceRightCorner,
            iso(tx2, ty1, tzBottom),
            iso(tx2, ty2, tzBottom)
        )
    )

    // --- 5. Terrassengeländer (z = 0.38 .. 2.05) ---
    val railLowZ = 0.68f
    val railTopZ = 2.05f

    val backRailings = buildList {
        // Hinteres Geländer (y = ty1, x in [tx1..tx2])
        add(RailLine(iso(tx1, ty1, railTopZ), iso(tx2, ty1, railTopZ), 0.0085f, 0.65f))
        add(RailLine(iso(tx1, ty1, railLowZ), iso(tx2, ty1, railLowZ), 0.0055f, 0.50f))
        for (i in 1..4) {
            val rx = tx1 + (tx2 - tx1) * (i / 4f)
            add(RailLine(iso(rx, ty1, railTopZ), iso(rx, ty1, tzTop), 0.0038f, 0.45f))
        }
        // Rechtes Geländer (x = tx2, y in [ty1..ty2])
        add(RailLine(iso(tx2, ty1, railTopZ), iso(tx2, ty2, railTopZ), 0.0095f, 0.75f))
        add(RailLine(iso(tx2, ty1, railLowZ), iso(tx2, ty2, railLowZ), 0.0060f, 0.55f))
        for (i in 1..4) {
            val ry = ty1 + (ty2 - ty1) * (i / 4f)
            add(RailLine(iso(tx2, ry, railTopZ), iso(tx2, ry, tzTop), 0.0040f, 0.50f))
        }
    }

    val frontRailings = buildList {
        // Vorderes Geländer (y = ty2, x in [tx1..tx2])
        add(RailLine(iso(tx1, ty2, railTopZ), iso(tx2, ty2, railTopZ), 0.0105f, 0.85f))
        add(RailLine(iso(tx1, ty2, railLowZ), iso(tx2, ty2, railLowZ), 0.0065f, 0.62f))
        for (i in 0..4) {
            val rx = tx1 + (tx2 - tx1) * (i / 4f)
            add(RailLine(iso(rx, ty2, railTopZ), iso(rx, ty2, tzTop), 0.0042f, 0.55f))
        }
    }

    // --- 6. 45°-Solarpanel außen am vorderen Terrassengeländer (y = ty2) ---
    val px1 = 4.85f
    val px2 = 8.15f
    val pTopY = ty2 + 0.14f
    val pTopZ = 2.08f
    val pBotY = ty2 + 1.28f
    val pBotZ = 0.94f
    val pThick = 0.11f

    val panelTopLeft = iso(px1, pTopY, pTopZ)
    val panelTopRight = iso(px2, pTopY, pTopZ)
    val panelBottomRight = iso(px2, pBotY, pBotZ)
    val panelBottomLeft = iso(px1, pBotY, pBotZ)

    val panelSurface = pathOf(
        listOf(panelTopLeft, panelTopRight, panelBottomRight, panelBottomLeft)
    )
    val panelBottomFrame = pathOf(
        listOf(
            panelBottomLeft,
            panelBottomRight,
            iso(px2, pBotY - pThick, pBotZ - pThick),
            iso(px1, pBotY - pThick, pBotZ - pThick)
        )
    )
    val panelSideFrame = pathOf(
        listOf(
            panelTopRight,
            panelBottomRight,
            iso(px2, pBotY - pThick, pBotZ - pThick),
            iso(px2, pTopY - pThick, pTopZ - pThick)
        )
    )

    val topHooks = listOf(5.45f, 7.55f).map { hx ->
        polylinePath(
            listOf(
                iso(hx, pTopY, pTopZ),
                iso(hx, pTopY, railTopZ + 0.16f),
                iso(hx, ty2 - 0.12f, railTopZ + 0.16f),
                iso(hx, ty2 - 0.12f, railTopZ - 0.22f)
            )
        )
    }

    // --- 7. Leistungselektronik unterhalb des Panels ---
    val ix1 = 5.80f
    val ix2 = 7.10f
    val iyFront = pBotY - 0.12f
    val iyBack = pBotY - 0.45f
    val izTop = pBotZ - 0.04f
    val izBot = pBotZ - 0.44f

    val unitFront = pathOf(
        listOf(
            iso(ix1, iyFront, izTop),
            iso(ix2, iyFront, izTop),
            iso(ix2, iyFront, izBot),
            iso(ix1, iyFront, izBot)
        )
    )
    val unitSide = pathOf(
        listOf(
            iso(ix2, iyFront, izTop),
            iso(ix2, iyBack, izTop),
            iso(ix2, iyBack, izBot),
            iso(ix2, iyFront, izBot)
        )
    )
    val unitFins = (1..3).map { idx ->
        val fx = ix1 + (ix2 - ix1) * (idx / 4.4f)
        iso(fx, iyFront, izTop - 0.07f) to iso(fx, iyFront, izBot + 0.07f)
    }
    val unitLed = iso(ix2 - 0.18f, iyFront, (izTop + izBot) / 2f)

    // --- 8. Kabelpfad vom Leistungselektronik entlang des Geländers bis in die Steckdose ---
    val cableWaypoints = listOf(
        iso(ix1, iyBack, (izTop + izBot) / 2f),
        iso(5.45f, ty2 - 0.06f, railLowZ - 0.10f),
        iso(hx2 + 0.06f, ty2 - 0.06f, railLowZ - 0.10f),
        iso(hx2 + 0.06f, sockCenterY, railLowZ - 0.10f),
        iso(sockX, sockCenterY, sz1 + 0.04f)
    )
    val cablePath = smoothPolylinePath(cableWaypoints, cornerBlend = 0.22f)
    val cableMeasure = PathMeasure().apply { setPath(cablePath, false) }

    // --- 9. Sonnenstrahlen ---
    val sunRays = (0..3).map { index ->
        val start = Offset(
            x = panelTopLeft.x - w * 0.045f + index * w * 0.056f,
            y = panelTopLeft.y - h * 0.15f + index * h * 0.030f
        )
        SunRay(
            start = start,
            end = Offset(start.x + w * 0.11f, start.y + h * 0.19f)
        )
    }

    // --- 10. Saubere, geradlinige Zeigerlinie zum Callout ---
    val pointerTop = iso((ix1 + ix2) / 2f, iyFront, izBot - 0.04f)
    val pointerBottom = Offset(pointerTop.x, pointerTop.y + sx * 1.32f)

    return SceneGeometry(
        houseLeftFacade = houseLeftFacade,
        houseRightFacade = houseRightFacade,
        houseRoof = houseRoof,
        houseRoofParapet = houseRoofParapet,
        houseCornerTop = houseCornerTop,
        houseCornerBottom = houseCornerBottom,
        windowGlass = windowGlass,
        windowTopY = winTopLeft.y,
        windowBottomY = winBottomRight.y,
        windowMullions = windowMullions,
        socketFace = socketFace,
        socketSide = socketSide,
        socketTop = socketTop,
        socketRecess = socketRecess,
        socketPins = socketPins,
        terraceTop = terraceTop,
        terraceLeftEdge = terraceLeftEdge,
        terraceRightEdge = terraceRightEdge,
        terraceLeftCorner = terraceLeftCorner,
        terraceFrontCorner = terraceFrontCorner,
        terraceRightCorner = terraceRightCorner,
        backRailings = backRailings,
        frontRailings = frontRailings,
        cablePath = cablePath,
        cableMeasure = cableMeasure,
        cableLength = cableMeasure.length,
        unitFront = unitFront,
        unitSide = unitSide,
        unitFins = unitFins,
        unitLed = unitLed,
        panelSurface = panelSurface,
        panelBottomFrame = panelBottomFrame,
        panelSideFrame = panelSideFrame,
        panelTopLeft = panelTopLeft,
        panelTopRight = panelTopRight,
        panelBottomLeft = panelBottomLeft,
        panelBottomRight = panelBottomRight,
        topHooks = topHooks,
        sunRays = sunRays,
        pointerTop = pointerTop,
        pointerBottom = pointerBottom
    )
}

private fun rightWallEllipse(
    x: Float,
    centerY: Float,
    centerZ: Float,
    radiusY: Float,
    radiusZ: Float,
    iso: (Float, Float, Float) -> Offset
): Path = Path().apply {
    val segments = 20
    for (i in 0..segments) {
        val angle = i * 2f * PI.toFloat() / segments
        val pt = iso(
            x,
            centerY + cos(angle) * radiusY,
            centerZ + sin(angle) * radiusZ
        )
        if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
    }
    close()
}

private fun smoothPolylinePath(points: List<Offset>, cornerBlend: Float): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        lineTo(points[1].x, points[1].y)
        return@apply
    }
    for (i in 1 until points.lastIndex) {
        val prev = points[i - 1]
        val curr = points[i]
        val next = points[i + 1]
        val enter = lerp(curr, prev, cornerBlend)
        val exit = lerp(curr, next, cornerBlend)
        lineTo(enter.x, enter.y)
        quadraticTo(curr.x, curr.y, exit.x, exit.y)
    }
    lineTo(points.last().x, points.last().y)
}

private fun pathOf(points: List<Offset>): Path = Path().apply {
    moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
    close()
}

private fun polylinePath(points: List<Offset>): Path = Path().apply {
    moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
}

private fun lerp(start: Offset, end: Offset, fraction: Float): Offset =
    Offset(
        x = start.x + (end.x - start.x) * fraction,
        y = start.y + (end.y - start.y) * fraction
    )