package com.aqua.groove.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aqua.groove.core.util.AquaGreeting

/**
 * Minimalist clickable Aqua ocean-wave emblem shown on the Home header.
 * Also serves as the signature motif of the app launcher icon.
 */
@Composable
fun AquaWaveEmblem(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    pulseTrigger: Int = 0,
    onClick: (() -> Unit)? = null
) {
    val scale by animateFloatAsState(
        targetValue = if (pulseTrigger % 2 == 1) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "emblem_bounce"
    )
    val clickableMod = if (onClick != null) {
        modifier
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(4.dp)
    } else {
        modifier
    }

    Canvas(modifier = clickableMod.size(24.dp)) {
        val w = size.width
        val h = size.height
        val wave1 = Path().apply {
            moveTo(w * 0.08f, h * 0.56f)
            cubicTo(w * 0.28f, h * 0.20f, w * 0.52f, h * 0.88f, w * 0.92f, h * 0.40f)
        }
        val wave2 = Path().apply {
            moveTo(w * 0.16f, h * 0.80f)
            cubicTo(w * 0.36f, h * 0.50f, w * 0.58f, h * 0.98f, w * 0.90f, h * 0.66f)
        }
        drawPath(wave1, color = color, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(
            wave2,
            color = color.copy(alpha = 0.48f),
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Rounded-square vector App Icon matching `ic_launcher_background` + `ic_launcher_foreground`,
 * used on the About dialog.
 */
@Composable
fun AquaAppIcon(
    size: Dp = 84.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF4DD8FF), Color(0xFF009FE8), Color(0xFF045FB2)),
                    start = Offset(w * 0.08f, h * 0.08f),
                    end = Offset(w * 0.92f, h * 0.92f)
                )
            )

            // Same dual-wave geometry centered cleanly inside the squircle
            val ox = w * 0.19f
            val oy = h * 0.17f
            val sw = w * 0.62f
            val sh = h * 0.62f

            val wave1 = Path().apply {
                moveTo(ox + sw * 0.08f, oy + sh * 0.56f)
                cubicTo(
                    ox + sw * 0.28f, oy + sh * 0.20f,
                    ox + sw * 0.52f, oy + sh * 0.88f,
                    ox + sw * 0.92f, oy + sh * 0.40f
                )
            }
            val wave2 = Path().apply {
                moveTo(ox + sw * 0.16f, oy + sh * 0.80f)
                cubicTo(
                    ox + sw * 0.36f, oy + sh * 0.50f,
                    ox + sw * 0.58f, oy + sh * 0.98f,
                    ox + sw * 0.90f, oy + sh * 0.66f
                )
            }
            drawPath(
                path = wave1,
                color = Color.White,
                style = Stroke(width = w * 0.072f, cap = StrokeCap.Round)
            )
            drawPath(
                path = wave2,
                color = Color.White.copy(alpha = 0.54f),
                style = Stroke(width = w * 0.056f, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Smooth single-pass collapsible Easter-egg banner:
 * Caches the last non-null greeting during exit animation and carries its own top padding
 * internally so collapsing never causes a two-stage jump of content below.
 */
@Composable
fun AquaEasterEggBanner(
    greeting: AquaGreeting?,
    modifier: Modifier = Modifier
) {
    var cachedGreeting by remember { mutableStateOf(greeting) }
    if (greeting != null) {
        cachedGreeting = greeting
    }

    AnimatedVisibility(
        visible = greeting != null,
        enter = expandVertically(animationSpec = tween(220)) + fadeIn(tween(200)),
        exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(tween(180)),
        modifier = modifier
    ) {
        val display = cachedGreeting ?: return@AnimatedVisibility
        val accentColor = Color(display.accentColorHex)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = display.tag,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        maxLines = 1
                    )
                    Text(
                        text = display.quote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
