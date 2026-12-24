package com.aqua.groove.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aqua.groove.domain.model.AudioQuality

/**
 * Four distinct custom icons representing each online AudioQuality tier
 * (标准 SD / 极高 HQ / 无损 SQ / Hi-Res HR), shared across Settings & Now Playing.
 */
@Composable
fun AudioQualityIcon(
    quality: AudioQuality,
    tint: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val label = when (quality) {
        AudioQuality.STANDARD -> "SD"
        AudioQuality.EXHIGH -> "HQ"
        AudioQuality.LOSSLESS -> "SQ"
        AudioQuality.HIRES -> "HR"
    }

    val shape = when (quality) {
        AudioQuality.STANDARD -> RoundedCornerShape(4.dp)
        AudioQuality.EXHIGH -> RoundedCornerShape(6.dp)
        AudioQuality.LOSSLESS -> CutCornerShape(4.dp)
        AudioQuality.HIRES -> CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp)
    }

    val containerColor = when (quality) {
        AudioQuality.STANDARD -> Color.Transparent
        AudioQuality.EXHIGH -> tint.copy(alpha = 0.14f)
        AudioQuality.LOSSLESS -> tint.copy(alpha = 0.22f)
        AudioQuality.HIRES -> Color(0xFFF5B82E).copy(alpha = 0.24f)
    }

    val borderColor = when (quality) {
        AudioQuality.STANDARD -> tint.copy(alpha = 0.72f)
        AudioQuality.EXHIGH -> tint
        AudioQuality.LOSSLESS -> tint
        AudioQuality.HIRES -> Color(0xFFF5B82E)
    }

    val textColor = when (quality) {
        AudioQuality.HIRES -> Color(0xFFF5B82E)
        else -> tint
    }

    val borderWidth: Dp = when (quality) {
        AudioQuality.STANDARD -> 1.1.dp
        AudioQuality.EXHIGH -> 1.3.dp
        AudioQuality.LOSSLESS -> 1.5.dp
        AudioQuality.HIRES -> 1.5.dp
    }

    Surface(
        modifier = modifier.sizeIn(
            minWidth = if (compact) 21.dp else 24.dp,
            minHeight = if (compact) 16.dp else 18.dp
        ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(
                horizontal = if (compact) 3.dp else 4.dp,
                vertical = if (compact) 1.dp else 1.5.dp
            )
        ) {
            Text(
                text = label,
                fontSize = if (compact) 8.5.sp else 9.5.sp,
                lineHeight = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
                color = textColor,
                maxLines = 1
            )
        }
    }
}
