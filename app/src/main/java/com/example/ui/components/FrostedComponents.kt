package com.example.ui.components

import android.graphics.BlurMaskFilter
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.DebtType
import com.example.ui.theme.CrispDivider
import com.example.ui.theme.GlassTintSurface
import com.example.ui.theme.HardDebtBlue
import com.example.ui.theme.HardDebtContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftDebtContainer
import com.example.ui.theme.SoftDebtViolet
import com.example.ui.theme.SubtleSurfaceVariant
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

private val usdFormatter: NumberFormat
    get() = NumberFormat.getCurrencyInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

fun formatCurrency(amount: Double, showSign: Boolean = false): String {
    val formatted = usdFormatter.format(abs(amount))
    return when {
        amount < -0.004 -> "-$formatted"
        showSign && amount > 0.004 -> "+$formatted"
        else -> formatted
    }
}

fun formatOrdinalDay(day: Long): String {
    if (day !in 1L..31L) return "Flexible"
    val suffix = when {
        day in 11L..13L -> "th"
        day % 10L == 1L -> "st"
        day % 10L == 2L -> "nd"
        day % 10L == 3L -> "rd"
        else -> "th"
    }
    return "$day$suffix"
}

/**
 * Enforces Title Case ("Capital Then Space Then Capital") on every word as the user types,
 * working reliably across both soft IME keyboards and physical/emulator keyboards.
 */
fun capitalizeEveryWord(input: String): String {
    if (input.isEmpty()) return input
    val sb = StringBuilder(input.length)
    var capitalizeNext = true
    for (ch in input) {
        if (capitalizeNext && ch.isLetter()) {
            sb.append(ch.titlecaseChar())
            capitalizeNext = false
        } else {
            sb.append(ch)
            if (ch.isWhitespace() || ch == '(' || ch == '/' || ch == '-') {
                capitalizeNext = true
            } else if (ch.isLetterOrDigit()) {
                capitalizeNext = false
            }
        }
    }
    return sb.toString()
}

/**
 * Tactile haptic helper using Android's zero-permission View haptic constants.
 */
@Immutable
class HapticPerformer(private val view: View) {
    fun tick() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(code)
    }

    fun confirm() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    fun click() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

@Composable
fun rememberHapticPerformer(): HapticPerformer {
    val view = LocalView.current
    return remember(view) { HapticPerformer(view) }
}

/**
 * Tactile GPU-only Pop & Fade press animation modifier.
 * Compresses with a subtle alpha fade on press and springs back with a lively elastic pop on release.
 */
fun Modifier.popFadePress(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.94f,
    pressedAlpha: Float = 0.78f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pop_press_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) pressedAlpha else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "fade_press_alpha"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}

/**
 * Material 3 filled button enhanced with bouncy Pop & Fade press feedback.
 */
@Composable
fun AuraPopButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(14.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = InkPrimary,
        contentColor = PureWhite
    ),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        modifier = modifier.popFadePress(interactionSource),
        content = content
    )
}

/**
 * Material 3 outlined button enhanced with bouncy Pop & Fade press feedback.
 */
@Composable
fun AuraPopOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(14.dp),
    border: BorderStroke? = BorderStroke(1.dp, CrispDivider.copy(alpha = 0.9f)),
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        border = border,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        modifier = modifier.popFadePress(interactionSource),
        content = content
    )
}

/**
 * High-craft Translucent Material Glass Card with a realistic, physically grounded drop shadow.
 *
 * Realistic Shadow Architecture:
 * - Uses true Gaussian `BlurMaskFilter.Blur.NORMAL` (smooth natural falloff with zero ring artifacts)
 *   split into a tight umbra ground shadow + wide soft penumbra ambient shadow, slightly narrower
 *   than the card to mimic overhead daylight lifting glass off the canvas.
 * - Clips out the card's interior using a single pre-cached `cardPath` + `ClipOp.Difference`
 *   inside `drawWithCache` (zero per-frame allocations), keeping the translucent glass 100% free
 *   of muddy shadow bleed while letting the flowing Aurora Borealis shine clearly through.
 */
@Composable
fun AuraCard(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    cornerRadius: Dp = 24.dp,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }

    // Noticeably more transparent frosted glass so the live Aurora Borealis breathes behind cards
    val topAlpha = if (strong) 0.72f else 0.65f
    val midAlpha = if (strong) 0.60f else 0.53f
    val bottomAlpha = if (strong) 0.68f else 0.61f

    // Realistic neutral photographic drop shadow colors (cool deep slate — never neon/muddy)
    val penumbraColor = InkPrimary.copy(alpha = if (strong) 0.22f else 0.17f)
    val umbraColor = InkPrimary.copy(alpha = if (strong) 0.14f else 0.11f)

    val interactiveModifier = if (onClick != null) {
        Modifier
            .popFadePress(interactionSource, pressedScale = 0.975f, pressedAlpha = 0.88f)
    } else {
        Modifier
    }

    val glassModifier = modifier
        .then(interactiveModifier)
        .drawWithCache {
            val radiusPx = cornerRadius.toPx()
            val cardPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(0f, 0f, size.width, size.height),
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                )
            }

            val penumbraBlurPx = (if (strong) 28.dp else 22.dp).toPx()
            val penumbraOffsetYPx = (if (strong) 13.dp else 9.dp).toPx()
            val penumbraInsetXPx = (if (strong) 6.dp else 5.dp).toPx()

            val umbraBlurPx = (if (strong) 9.dp else 7.dp).toPx()
            val umbraOffsetYPx = (if (strong) 3.5.dp else 2.5.dp).toPx()
            val umbraInsetXPx = 2.dp.toPx()

            val useBlurShadow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

            val penumbraPaint = if (useBlurShadow) {
                Paint().also { p ->
                    val fw = p.asFrameworkPaint()
                    fw.isAntiAlias = true
                    fw.color = penumbraColor.toArgb()
                    fw.maskFilter = BlurMaskFilter(penumbraBlurPx, BlurMaskFilter.Blur.NORMAL)
                }
            } else null

            val umbraPaint = if (useBlurShadow) {
                Paint().also { p ->
                    val fw = p.asFrameworkPaint()
                    fw.isAntiAlias = true
                    fw.color = umbraColor.toArgb()
                    fw.maskFilter = BlurMaskFilter(umbraBlurPx, BlurMaskFilter.Blur.NORMAL)
                }
            } else null

            onDrawBehind {
                if (penumbraPaint != null && umbraPaint != null) {
                    drawIntoCanvas { canvas ->
                        canvas.save()
                        // Exclude card interior so shadow never muddies the translucent glass
                        canvas.clipPath(cardPath, ClipOp.Difference)

                        // 1. Wide, soft atmospheric penumbra shadow cast gently downward
                        canvas.drawRoundRect(
                            left = penumbraInsetXPx,
                            top = penumbraOffsetYPx,
                            right = (size.width - penumbraInsetXPx).coerceAtLeast(penumbraInsetXPx),
                            bottom = size.height + penumbraOffsetYPx,
                            radiusX = radiusPx,
                            radiusY = radiusPx,
                            paint = penumbraPaint
                        )

                        // 2. Tighter ground umbra shadow anchoring the bottom edge realistically
                        canvas.drawRoundRect(
                            left = umbraInsetXPx,
                            top = umbraOffsetYPx,
                            right = (size.width - umbraInsetXPx).coerceAtLeast(umbraInsetXPx),
                            bottom = size.height + umbraOffsetYPx,
                            radiusX = radiusPx,
                            radiusY = radiusPx,
                            paint = umbraPaint
                        )

                        canvas.restore()
                    }
                }
            }
        }
        .clip(shape)
        // Translucent frosted glass body tinted slightly cool-mist (less stark white)
        .background(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to GlassTintSurface.copy(alpha = topAlpha),
                    0.46f to GlassTintSurface.copy(alpha = midAlpha),
                    1.0f to GlassTintSurface.copy(alpha = bottomAlpha)
                )
            )
        )
        // Subtle specular top glass reflection
        .background(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to PureWhite.copy(alpha = if (strong) 0.34f else 0.26f),
                    0.24f to PureWhite.copy(alpha = 0.04f),
                    1.0f to Color.Transparent
                )
            )
        )
        // Delicate refractive color wash along the top glass bevel
        .then(
            if (accentGlow != null) {
                Modifier.background(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to accentGlow.copy(alpha = if (strong) 0.06f else 0.045f),
                            0.36f to accentGlow.copy(alpha = 0.015f),
                            1.0f to Color.Transparent
                        )
                    )
                )
            } else {
                Modifier
            }
        )
        // Etched optical glass rim (luminous white top bevel → refined slate bottom edge)
        .border(
            width = 1.25.dp,
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to PureWhite.copy(alpha = 0.88f),
                    0.45f to PureWhite.copy(alpha = 0.45f),
                    1.0f to InkPrimary.copy(alpha = 0.14f)
                )
            ),
            shape = shape
        )
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = (accentGlow ?: InkPrimary).copy(alpha = 0.12f)),
                    onClick = onClick
                )
            } else {
                Modifier
            }
        )

    Column(
        modifier = glassModifier,
        content = content
    )
}

/**
 * Translucent frosted glass inset tile with built-in Pop & Fade press animation when clickable.
 */
@Composable
fun FrostedInsetTile(
    modifier: Modifier = Modifier,
    tint: Color = PureWhite,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val isNeutral = tint == PureWhite
    val interactionSource = remember { MutableInteractionSource() }

    val baseMod = modifier
        .then(
            if (onClick != null) {
                Modifier.popFadePress(interactionSource, pressedScale = 0.955f, pressedAlpha = 0.80f)
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    if (isNeutral) GlassTintSurface.copy(alpha = 0.62f) else tint.copy(alpha = 0.13f),
                    if (isNeutral) SubtleSurfaceVariant.copy(alpha = 0.44f) else tint.copy(alpha = 0.06f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    if (isNeutral) PureWhite.copy(alpha = 0.82f) else tint.copy(alpha = 0.24f),
                    if (isNeutral) InkPrimary.copy(alpha = 0.10f) else tint.copy(alpha = 0.12f)
                )
            ),
            shape = shape
        )
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = (if (isNeutral) InkPrimary else tint).copy(alpha = 0.12f)),
                    onClick = onClick
                )
            } else {
                Modifier
            }
        )

    Column(modifier = baseMod, content = content)
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = InkPrimary
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(pillShape)
            .background(containerColor.copy(alpha = 0.88f))
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = 0.80f),
                        contentColor.copy(alpha = 0.16f)
                    )
                ),
                shape = pillShape
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}

@Composable
fun DebtTypeBadge(
    debtType: DebtType,
    balance: Double,
    modifier: Modifier = Modifier
) {
    if (debtType == DebtType.NONE || balance <= 0.0) return
    val (bg, fg, label) = when (debtType) {
        DebtType.SOFT -> Triple(SoftDebtContainer, SoftDebtViolet, "Soft • ${formatCurrency(balance)}")
        DebtType.HARD -> Triple(HardDebtContainer, HardDebtBlue, "Hard • ${formatCurrency(balance)}")
        DebtType.NONE -> Triple(SubtleSurfaceVariant, InkSecondary, "")
    }
    StatusPill(
        text = label,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier
    )
}
