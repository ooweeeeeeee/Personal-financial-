package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AuroraCoral
import com.example.ui.theme.AuroraCrimson
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraJade
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.AuroraRose
import com.example.ui.theme.AuroraSeafoam
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.PorcelainCanvas
import com.example.ui.theme.PorcelainNegativeCanvas
import com.example.ui.theme.PureWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-FPS, fluidly flowing, Gaussian-softened Aurora Borealis live wallpaper over a calm
 * cool-mist canvas.
 *
 * Visual & Performance Architecture:
 * 1. Animated Borealis Layer: Isolated inside a hardware `graphicsLayer` with zero per-frame
 *    Composable recompositions. Uses compound dual-harmonic waves across 4 sweeping curtains and
 *    4 luminous silk filaments so the aurora flows organically and remains clearly visible behind
 *    translucent glass cards.
 * 2. Subtle GPU Gaussian Blur Layer (API 31+): Applies a balanced `14.dp` hardware `BlurEffect`
 *    with `TileMode.Mirror` — soft and refined without washing out the flowing color currents.
 * 3. Static Mist Veil & Fine Matte Grain Overlay: Keeps tactile depth crisp with 0 animation cost.
 */
@Composable
fun GeminiAuraBackground(
    modifier: Modifier = Modifier,
    isPositiveCashFlow: Boolean = true,
    intensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val colorAnimSpec = tween<Color>(durationMillis = 1000)

    val canvasBaseState = animateColorAsState(
        targetValue = if (isPositiveCashFlow) PorcelainCanvas else PorcelainNegativeCanvas,
        animationSpec = colorAnimSpec,
        label = "aurora_canvas_base"
    )
    val primaryState = animateColorAsState(
        targetValue = if (isPositiveCashFlow) AuroraEmerald else AuroraCrimson,
        animationSpec = colorAnimSpec,
        label = "aurora_primary"
    )
    val secondaryState = animateColorAsState(
        targetValue = if (isPositiveCashFlow) AuroraTeal else AuroraRose,
        animationSpec = colorAnimSpec,
        label = "aurora_secondary"
    )
    val highlightState = animateColorAsState(
        targetValue = if (isPositiveCashFlow) AuroraMint else AuroraCoral,
        animationSpec = colorAnimSpec,
        label = "aurora_highlight"
    )
    val softMistState = animateColorAsState(
        targetValue = if (isPositiveCashFlow) AuroraSeafoam else AuroraCoral,
        animationSpec = colorAnimSpec,
        label = "aurora_mist"
    )
    val wispState = animateColorAsState(
        targetValue = if (isPositiveCashFlow) AuroraJade else AuroraRose,
        animationSpec = colorAnimSpec,
        label = "aurora_wisp"
    )

    val transition = rememberInfiniteTransition(label = "aurora_borealis_fluid_live")

    // Livelier, fluid multi-harmonic flow phases so the aurora visibly glides across the screen
    val flowPhaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 13500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_flow_phase"
    )

    val driftPhaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift_phase"
    )

    val shimmerPhaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_shimmer_phase"
    )

    val grainBrush = remember {
        val tile = createSubtleGrainTile(sizePx = 128)
        ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Fluidly animated Aurora Borealis with subtle 14.dp hardware Gaussian blur
        SoftAuroraCanvasLayer(
            canvasBaseState = canvasBaseState,
            primaryState = primaryState,
            secondaryState = secondaryState,
            highlightState = highlightState,
            softMistState = softMistState,
            wispState = wispState,
            flowPhaseState = flowPhaseState,
            driftPhaseState = driftPhaseState,
            shimmerPhaseState = shimmerPhaseState,
            intensity = intensity
        )

        // Layer 2: Light static mist veil & tactile matte grain (keeps darkened tone + crisp texture)
        AtmosphericVeilAndGrainLayer(grainBrush = grainBrush)

        // Layer 3: Foreground UI
        content()
    }
}

@Composable
private fun SoftAuroraCanvasLayer(
    canvasBaseState: State<Color>,
    primaryState: State<Color>,
    secondaryState: State<Color>,
    highlightState: State<Color>,
    softMistState: State<Color>,
    wispState: State<Color>,
    flowPhaseState: State<Float>,
    driftPhaseState: State<Float>,
    shimmerPhaseState: State<Float>,
    intensity: Float
) {
    val curtainPath = remember { Path() }
    val wispPath = remember { Path() }
    val hasHardwareGaussianBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val blurPx = 14.dp.toPx()
                    renderEffect = BlurEffect(
                        radiusX = blurPx,
                        radiusY = blurPx,
                        edgeTreatment = TileMode.Mirror
                    )
                }
            }
            .drawWithCache {
                val strokeThin = (if (hasHardwareGaussianBlur) 3.2.dp else 2.2.dp).toPx()
                val strokeMed = (if (hasHardwareGaussianBlur) 4.8.dp else 3.2.dp).toPx()
                val haloWidth = (if (hasHardwareGaussianBlur) 26.dp else 20.dp).toPx()
                val blurBoost = if (hasHardwareGaussianBlur) 1.25f else 0.96f
                val scale = (intensity * 0.92f * blurBoost).coerceIn(0.65f, 1.30f)

                onDrawBehind {
                    val w = size.width
                    val h = size.height
                    val flowPhase = flowPhaseState.value
                    val driftPhase = driftPhaseState.value
                    val shimmerPhase = shimmerPhaseState.value

                    val canvasBase = canvasBaseState.value
                    val primary = primaryState.value
                    val secondary = secondaryState.value
                    val highlight = highlightState.value
                    val softMist = softMistState.value
                    val wisp = wispState.value

                    // 1. Calm darkened mist-slate base canvas (noticeably richer than stark white)
                    drawRect(color = canvasBase)

                    // 2. Sweeping upper-left atmospheric bloom (drifts fluidly behind the hero card)
                    val upperCenter = Offset(
                        x = w * (0.30f + 0.24f * sin(driftPhase)),
                        y = h * (0.14f + 0.05f * cos(shimmerPhase))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = (0.34f * scale).coerceAtMost(0.55f)),
                                softMist.copy(alpha = (0.20f * scale).coerceAtMost(0.36f)),
                                Color.Transparent
                            ),
                            center = upperCenter,
                            radius = w * 0.92f
                        ),
                        radius = w * 0.92f,
                        center = upperCenter
                    )

                    // 3. Sweeping mid-right emerald/teal counter-bloom
                    val midCenter = Offset(
                        x = w * (0.78f - 0.24f * cos(flowPhase * 0.85f)),
                        y = h * (0.48f + 0.08f * sin(driftPhase))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                highlight.copy(alpha = (0.30f * scale).coerceAtMost(0.48f)),
                                secondary.copy(alpha = (0.17f * scale).coerceAtMost(0.32f)),
                                Color.Transparent
                            ),
                            center = midCenter,
                            radius = w * 0.86f
                        ),
                        radius = w * 0.86f,
                        center = midCenter
                    )

                    // 4. Sweeping lower atmospheric bloom
                    val lowerCenter = Offset(
                        x = w * (0.36f + 0.22f * sin(shimmerPhase + 1.2f)),
                        y = h * (0.86f - 0.05f * cos(flowPhase))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondary.copy(alpha = (0.32f * scale).coerceAtMost(0.50f)),
                                primary.copy(alpha = (0.16f * scale).coerceAtMost(0.28f)),
                                Color.Transparent
                            ),
                            center = lowerCenter,
                            radius = w * 0.88f
                        ),
                        radius = w * 0.88f,
                        center = lowerCenter
                    )

                    // 5. Four fluidly undulating Borealis curtains (pronounced dual-harmonic waves)
                    drawFluidCurtain(
                        path = curtainPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.16f,
                        ribbonHeight = h * 0.26f,
                        amplitude = h * 0.058f,
                        freq = 1.25f,
                        phase = flowPhase,
                        harmonicPhase = -driftPhase,
                        slope = -0.11f,
                        topColor = primary.copy(alpha = (0.34f * scale).coerceAtMost(0.52f)),
                        midColor = secondary.copy(alpha = (0.22f * scale).coerceAtMost(0.38f))
                    )

                    drawFluidCurtain(
                        path = curtainPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.37f,
                        ribbonHeight = h * 0.28f,
                        amplitude = h * 0.064f,
                        freq = 1.15f,
                        phase = -flowPhase + 1.4f,
                        harmonicPhase = shimmerPhase,
                        slope = 0.13f,
                        topColor = highlight.copy(alpha = (0.36f * scale).coerceAtMost(0.54f)),
                        midColor = primary.copy(alpha = (0.22f * scale).coerceAtMost(0.36f))
                    )

                    drawFluidCurtain(
                        path = curtainPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.62f,
                        ribbonHeight = h * 0.28f,
                        amplitude = h * 0.060f,
                        freq = 1.35f,
                        phase = driftPhase + 2.1f,
                        harmonicPhase = flowPhase,
                        slope = -0.10f,
                        topColor = secondary.copy(alpha = (0.32f * scale).coerceAtMost(0.48f)),
                        midColor = softMist.copy(alpha = (0.20f * scale).coerceAtMost(0.34f))
                    )

                    drawFluidCurtain(
                        path = curtainPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.86f,
                        ribbonHeight = h * 0.24f,
                        amplitude = h * 0.050f,
                        freq = 1.45f,
                        phase = -shimmerPhase + 0.9f,
                        harmonicPhase = driftPhase,
                        slope = 0.09f,
                        topColor = primary.copy(alpha = (0.28f * scale).coerceAtMost(0.44f)),
                        midColor = highlight.copy(alpha = (0.18f * scale).coerceAtMost(0.30f))
                    )

                    // 6. Four glowing Borealis silk wisps (clearly visible flowing strands behind translucent cards)
                    drawFluidSilkWisp(
                        path = wispPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.17f,
                        amplitude = h * 0.054f,
                        freq = 1.35f,
                        phase = flowPhase + 0.45f,
                        harmonicPhase = -driftPhase,
                        slope = -0.10f,
                        haloColor = primary.copy(alpha = (0.20f * scale).coerceAtMost(0.32f)),
                        coreColor = wisp.copy(alpha = (0.50f * scale).coerceAtMost(0.68f)),
                        haloWidthPx = haloWidth,
                        coreWidthPx = strokeMed
                    )

                    drawFluidSilkWisp(
                        path = wispPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.36f,
                        amplitude = h * 0.060f,
                        freq = 1.20f,
                        phase = -flowPhase + 1.65f,
                        harmonicPhase = shimmerPhase,
                        slope = 0.12f,
                        haloColor = secondary.copy(alpha = (0.18f * scale).coerceAtMost(0.30f)),
                        coreColor = highlight.copy(alpha = (0.52f * scale).coerceAtMost(0.70f)),
                        haloWidthPx = haloWidth,
                        coreWidthPx = strokeMed * 0.88f
                    )

                    drawFluidSilkWisp(
                        path = wispPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.61f,
                        amplitude = h * 0.054f,
                        freq = 1.40f,
                        phase = driftPhase + 2.3f,
                        harmonicPhase = flowPhase,
                        slope = -0.11f,
                        haloColor = highlight.copy(alpha = (0.18f * scale).coerceAtMost(0.30f)),
                        coreColor = secondary.copy(alpha = (0.46f * scale).coerceAtMost(0.64f)),
                        haloWidthPx = haloWidth * 0.9f,
                        coreWidthPx = strokeThin
                    )

                    drawFluidSilkWisp(
                        path = wispPath,
                        width = w,
                        height = h,
                        baseYFraction = 0.84f,
                        amplitude = h * 0.044f,
                        freq = 1.50f,
                        phase = -shimmerPhase + 1.1f,
                        harmonicPhase = driftPhase,
                        slope = 0.08f,
                        haloColor = primary.copy(alpha = (0.16f * scale).coerceAtMost(0.28f)),
                        coreColor = wisp.copy(alpha = (0.44f * scale).coerceAtMost(0.62f)),
                        haloWidthPx = haloWidth * 0.85f,
                        coreWidthPx = strokeThin
                    )
                }
            }
    ) {
        // Drawing handled in drawWithCache.onDrawBehind
    }
}

/**
 * Light static mist veil + tactile fine grain overlay so the darkened cool-mist palette
 * stays velvety without washing out the flowing Borealis ribbons underneath.
 */
@Composable
private fun AtmosphericVeilAndGrainLayer(
    grainBrush: ShaderBrush
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val veilBrush = Brush.verticalGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = 0.14f),
                        PureWhite.copy(alpha = 0.07f),
                        PureWhite.copy(alpha = 0.11f)
                    )
                )
                onDrawBehind {
                    drawRect(brush = veilBrush)
                    drawRect(brush = grainBrush)
                }
            }
    ) {
        // Static cached overlay
    }
}

private fun DrawScope.drawFluidCurtain(
    path: Path,
    width: Float,
    height: Float,
    baseYFraction: Float,
    ribbonHeight: Float,
    amplitude: Float,
    freq: Float,
    phase: Float,
    harmonicPhase: Float,
    slope: Float,
    topColor: Color,
    midColor: Color
) {
    path.reset()
    val steps = 20
    val baseY = height * baseYFraction
    var minY = Float.MAX_VALUE
    var maxY = Float.MIN_VALUE

    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val x = -width * 0.06f + width * 1.12f * u
        val wave = sin(u * 2f * PI.toFloat() * freq + phase) * amplitude +
            sin(u * 2f * PI.toFloat() * (freq * 1.85f) + harmonicPhase) * (amplitude * 0.36f)
        val y = baseY + (u - 0.5f) * height * slope + wave - ribbonHeight * 0.5f
        if (y < minY) minY = y
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }

    for (i in steps downTo 0) {
        val u = i / steps.toFloat()
        val x = -width * 0.06f + width * 1.12f * u
        val wave = sin(u * 2f * PI.toFloat() * freq + phase + 0.72f) * (amplitude * 0.84f) +
            sin(u * 2f * PI.toFloat() * (freq * 1.85f) + harmonicPhase + 0.5f) * (amplitude * 0.28f)
        val y = baseY + (u - 0.5f) * height * slope + wave + ribbonHeight * 0.5f
        if (y > maxY) maxY = y
        path.lineTo(x, y)
    }
    path.close()

    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, topColor, midColor, Color.Transparent),
            startY = minY,
            endY = maxY
        )
    )
}

private fun DrawScope.drawFluidSilkWisp(
    path: Path,
    width: Float,
    height: Float,
    baseYFraction: Float,
    amplitude: Float,
    freq: Float,
    phase: Float,
    harmonicPhase: Float,
    slope: Float,
    haloColor: Color,
    coreColor: Color,
    haloWidthPx: Float,
    coreWidthPx: Float
) {
    path.reset()
    val steps = 22
    val baseY = height * baseYFraction

    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val x = -width * 0.05f + width * 1.10f * u
        val wave = sin(u * 2f * PI.toFloat() * freq + phase) * amplitude +
            sin(u * 2f * PI.toFloat() * (freq * 1.9f) + harmonicPhase) * (amplitude * 0.34f)
        val y = baseY + (u - 0.5f) * height * slope + wave
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }

    drawPath(
        path = path,
        color = haloColor,
        style = Stroke(width = haloWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = coreColor,
        style = Stroke(width = coreWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun createSubtleGrainTile(sizePx: Int): ImageBitmap {
    val pixels = IntArray(sizePx * sizePx)
    var seed = 0x5EED42A1
    for (i in pixels.indices) {
        seed = seed * 1664525 + 1013904223
        val v = (seed ushr 24) and 0xFF
        pixels[i] = when {
            v > 205 -> 0x09FFFFFF // soft matte highlight micro-grain
            v < 46 -> 0x090B1324  // soft cool-slate tactile micro-grain
            else -> 0x00000000
        }
    }
    return android.graphics.Bitmap.createBitmap(
        pixels,
        sizePx,
        sizePx,
        android.graphics.Bitmap.Config.ARGB_8888
    ).asImageBitmap()
}
