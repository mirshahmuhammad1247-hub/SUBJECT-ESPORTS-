package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeonEmber
import com.example.ui.theme.SurfaceDark
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ThermalFlame = Color(0xFFFF7A00)

private data class EmberParticle(
    val xSeed: Float,
    val phaseOffset: Float,
    val speed: Float,
    val radius: Float,
    val sway: Float,
    val isFlameTint: Boolean
)

@Composable
fun FireEmberCanvas(
    modifier: Modifier = Modifier,
    emberCount: Int = 24,
    intensity: Float = 1f
) {
    val particles = remember(emberCount) {
        List(emberCount) { idx ->
            val seed = (idx * 37 % 100) / 100f
            EmberParticle(
                xSeed = ((idx * 61 + 17) % 100) / 100f,
                phaseOffset = (idx * 0.137f) % 1f,
                speed = 0.75f + (idx % 5) * 0.16f,
                radius = 2.2f + (idx % 4) * 1.35f,
                sway = 14f + (idx % 3) * 10f,
                isFlameTint = idx % 4 == 0
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "fire_embers")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ember_progress"
    )
    val slashSweep by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slash_sweep"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Ambient bottom thermal heat glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    NeonEmber.copy(alpha = 0.05f * intensity),
                    ThermalFlame.copy(alpha = 0.12f * intensity)
                )
            )
        )

        // Diagonal electric slash beam matching Subject Esports logo energy
        val beamX = w * slashSweep
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, NeonEmber.copy(alpha = 0.18f * intensity), Color.Transparent),
                start = Offset(beamX - w * 0.18f, h),
                end = Offset(beamX + w * 0.18f, 0f)
            ),
            start = Offset(beamX - w * 0.2f, h),
            end = Offset(beamX + w * 0.2f, 0f),
            strokeWidth = 18f
        )

        particles.forEach { p ->
            val life = (progress * p.speed + p.phaseOffset) % 1f
            val y = h * (1f - life)
            val x = (p.xSeed * w) + sin((life * 2f * PI).toDouble()).toFloat() * p.sway
            val alpha = (sin((life * PI).toDouble()).toFloat().coerceIn(0f, 1f)) * 0.85f * intensity
            val coreColor = if (p.isFlameTint) ThermalFlame else NeonEmber

            // Outer heat halo
            drawCircle(
                color = coreColor.copy(alpha = alpha * 0.28f),
                radius = p.radius * 3.1f,
                center = Offset(x, y)
            )
            // Bright spark core
            drawCircle(
                color = if (p.isFlameTint) GoldAccent.copy(alpha = alpha) else coreColor.copy(alpha = alpha),
                radius = p.radius,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun FireShimmerSweep(
    modifier: Modifier = Modifier,
    color: Color = NeonEmber
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val x = w * shift
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    color.copy(alpha = 0.14f),
                    CyberCyan.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                start = Offset(x - w * 0.22f, h),
                end = Offset(x + w * 0.22f, 0f)
            )
        )
    }
}

fun Modifier.firePressScale(): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun FireGlowCard(
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    glowColor: Color = NeonEmber,
    secondaryColor: Color = ThermalFlame,
    containerColor: Color = SurfaceDark,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_press_scale"
    )

    val transition = rememberInfiniteTransition(label = "fire_card_border")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "border_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "border_pulse"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val clickableMod = if (onClick != null) {
        Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .drawBehind {
                val cr = cornerRadius.toPx()
                if (isActive) {
                    val rad = (angle * PI / 180.0).toFloat()
                    val r = size.maxDimension * 0.7f
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val start = Offset(cx + cos(rad) * r, cy + sin(rad) * r)
                    val end = Offset(cx - cos(rad) * r, cy - sin(rad) * r)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                glowColor.copy(alpha = pulse),
                                secondaryColor.copy(alpha = pulse * 0.8f),
                                CyberCyan.copy(alpha = 0.45f),
                                glowColor.copy(alpha = pulse)
                            ),
                            start = start,
                            end = end
                        ),
                        cornerRadius = CornerRadius(cr, cr),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                } else {
                    drawRoundRect(
                        color = BorderSlate,
                        cornerRadius = CornerRadius(cr, cr),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
            .then(clickableMod)
    ) {
        Surface(
            color = containerColor,
            shape = shape,
            border = if (isActive) null else BorderStroke(1.dp, BorderSlate),
            modifier = Modifier.padding(1.5.dp),
            content = { Box(content = content) }
        )
    }
}

@Composable
fun FireLivePulseBadge(
    label: String,
    color: Color = EmeraldLive,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val ringScale by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 2.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_scale"
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_alpha"
    )

    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(modifier = Modifier.size(12.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = color.copy(alpha = ringAlpha),
                    radius = (size.minDimension / 4f) * ringScale,
                    center = c
                )
                drawCircle(
                    color = color,
                    radius = size.minDimension / 4f,
                    center = c
                )
            }
            Text(
                text = label,
                color = color,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun StaggeredFireEntrance(
    index: Int,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceIn(0, 8) * 45).toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(240)) +
            slideInVertically(
                initialOffsetY = { it / 4 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        content()
    }
}

@Composable
fun FireMessageEntrance(
    messageKey: Any,
    content: @Composable () -> Unit
) {
    val scaleAnim = remember(messageKey) { Animatable(0.90f) }
    val alphaAnim = remember(messageKey) { Animatable(0f) }
    val offsetY = remember(messageKey) { Animatable(28f) }

    LaunchedEffect(messageKey) {
        alphaAnim.animateTo(1f, tween(220))
    }
    LaunchedEffect(messageKey) {
        scaleAnim.animateTo(
            1f,
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(messageKey) {
        offsetY.animateTo(
            0f,
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Box(
        modifier = Modifier.graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
            alpha = alphaAnim.value
            translationY = offsetY.value
        }
    ) {
        content()
    }
}
