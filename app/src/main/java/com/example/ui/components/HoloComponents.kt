package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.MayaCoreState
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HoloSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MayaHolographicCore(
    coreState: MayaCoreState,
    voiceAmplitude: Float,
    modifier: Modifier = Modifier,
    coreSize: Dp = 264.dp
) {
    val infinite = rememberInfiniteTransition(label = "maya_core_anim")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (coreState == MayaCoreState.THINKING) 3600 else 18000,
                easing = LinearEasing
            )
        ),
        label = "outer_angle"
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (coreState == MayaCoreState.THINKING) 2400 else 12000,
                easing = LinearEasing
            )
        ),
        label = "inner_angle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (coreState) {
                    MayaCoreState.LISTENING, MayaCoreState.SPEAKING -> 650
                    MayaCoreState.THINKING -> 800
                    else -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    val primaryAccent = when (coreState) {
        MayaCoreState.LISTENING -> NeonCyan
        MayaCoreState.SPEAKING -> NeonMagenta
        MayaCoreState.THINKING -> NeonPurple
        MayaCoreState.WAKE_STANDBY -> NeonEmerald
        MayaCoreState.OFFLINE -> NeonAmber
        MayaCoreState.ERROR -> NeonRed
        else -> NeonCyan
    }
    val secondaryAccent = when (coreState) {
        MayaCoreState.LISTENING -> NeonPurple
        MayaCoreState.SPEAKING -> NeonCyan
        MayaCoreState.OFFLINE -> NeonPurple
        else -> NeonPurple
    }

    val ampBoost = 1f + (voiceAmplitude * 0.14f)

    Box(
        modifier = modifier.size(coreSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // Volumetric radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.28f * pulse),
                        secondaryAccent.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * 1.02f
                ),
                radius = maxR,
                center = center
            )

            // Outer segmented Jarvis ring
            rotate(degrees = outerAngle, pivot = center) {
                val r = maxR * 0.94f
                val arcSize = Size(r * 2f, r * 2f)
                val topLeft = Offset(center.x - r, center.y - r)
                for (i in 0 until 6) {
                    drawArc(
                        color = if (i % 2 == 0) primaryAccent.copy(alpha = 0.85f) else secondaryAccent.copy(alpha = 0.65f),
                        startAngle = i * 60f + 8f,
                        sweepAngle = 36f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Fine tick marks ring
            rotate(degrees = -outerAngle * 0.4f, pivot = center) {
                val innerTick = maxR * 0.84f
                val outerTick = maxR * 0.88f
                for (deg in 0 until 360 step 15) {
                    val rad = deg * PI / 180.0
                    val sx = center.x + (cos(rad) * innerTick).toFloat()
                    val sy = center.y + (sin(rad) * innerTick).toFloat()
                    val ex = center.x + (cos(rad) * outerTick).toFloat()
                    val ey = center.y + (sin(rad) * outerTick).toFloat()
                    drawLine(
                        color = primaryAccent.copy(alpha = if (deg % 45 == 0) 0.9f else 0.35f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (deg % 45 == 0) 2.5.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Inner counter-rotating arc ring
            rotate(degrees = innerAngle, pivot = center) {
                val r = maxR * 0.78f * ampBoost.coerceAtMost(1.06f)
                val arcSize = Size(r * 2f, r * 2f)
                val topLeft = Offset(center.x - r, center.y - r)
                drawArc(
                    brush = Brush.sweepGradient(listOf(primaryAccent, secondaryAccent, Color.Transparent, primaryAccent)),
                    startAngle = 0f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // 3D Female Anime Holographic Avatar Portrait
        val avatarSize = coreSize * 0.68f
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(listOf(DeepNavy, VoidBlack))
                )
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(listOf(primaryAccent, secondaryAccent, CyanGlow, primaryAccent)),
                    shape = CircleShape
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.maya_avatar_holo_1797841595341),
                contentDescription = "MAYA AI 3D holographic avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle holographic scan sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                primaryAccent.copy(alpha = 0.08f),
                                Color.Transparent,
                                secondaryAccent.copy(alpha = 0.16f)
                            )
                        )
                    )
            )
        }
    }
}

@Composable
fun HoloWaveformVisualizer(
    isActive: Boolean,
    amplitude: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 22
) {
    val infinite = rememberInfiniteTransition(label = "waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        val step = size.width / barCount
        val centerY = size.height / 2f
        val maxHalf = size.height * 0.44f
        val baseWidth = (step * 0.44f).coerceAtLeast(3.dp.toPx())

        for (i in 0 until barCount) {
            val wave = ((sin(phase + i * 0.55f) + 1f) / 2f)
            val env = sin((i.toFloat() / (barCount - 1)) * PI).toFloat()
            val heightFactor = if (isActive) {
                (0.20f + (wave * 0.5f + amplitude * 0.6f)) * env
            } else {
                0.08f + (wave * 0.08f * env)
            }
            val halfH = (maxHalf * heightFactor).coerceAtLeast(2.dp.toPx())
            val x = i * step + step / 2f
            val color = if (i % 2 == 0) NeonCyan else NeonPurple
            drawLine(
                color = color.copy(alpha = if (isActive) 0.92f else 0.42f),
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = baseWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun HoloGlassCard(
    modifier: Modifier = Modifier,
    borderAccent: Color = NeonCyan.copy(alpha = 0.35f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val baseMod = modifier
        .clip(RoundedCornerShape(20.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Surface(
        modifier = baseMod,
        shape = RoundedCornerShape(20.dp),
        color = HoloSurface.copy(alpha = 0.78f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(listOf(borderAccent, NeonPurple.copy(alpha = 0.25f)))
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(50),
        color = HoloSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
