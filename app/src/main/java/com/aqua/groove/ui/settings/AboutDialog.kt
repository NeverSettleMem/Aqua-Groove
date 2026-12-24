package com.aqua.groove.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aqua.groove.BuildConfig
import com.aqua.groove.core.util.AquaEasterEgg
import com.aqua.groove.ui.components.AquaAppIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clean, open-source-ready About dialog for Aqua Groove:
 * - App dual-wave launcher icon
 * - Two-line theme-tinted poetic tagline
 * - Formal Open-Source Licensing card with dedicated MIT License & Apache License 2.0 icons
 */
@Composable
fun AboutDialog(
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var easterNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(easterNote) {
        if (easterNote != null) {
            delay(2200L)
            easterNote = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AquaAppIcon(
                    size = 84.dp,
                    onClick = {
                        easterNote = "海风与旋律同频 🌊✨"
                        scope.launch { AquaEasterEgg.playSparkleChime(isFinale = true) }
                    }
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Aqua Groove",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = easterNote ?: "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Two-line tagline rendered in active theme primary color
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Text(
                        text = "诞生于沼津海风与旋律交织的午后",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "纯粹、安静、轻盈",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                // Formal Open-Source Licensing Card with MIT & Apache 2.0 Icons
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "开源许可协议 · Open Source Licenses",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        LicenseItemRow(
                            icon = { MitLicenseIcon() },
                            title = "MIT License",
                            description = "Copyright © 2026 Aqua Groove Contributors. 本项目源代码遵循 MIT 开源协议发布，允许在保留版权与许可声明的前提下自由使用、复制、修改与分发。"
                        )

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )

                        LicenseItemRow(
                            icon = { ApacheLicenseIcon() },
                            title = "Apache License 2.0 及第三方声明",
                            description = "主要第三方依赖组件（Jetpack Compose、AndroidX Media3、Room、Coil、OkHttp、ZXing 等）遵循 Apache License 2.0；OkHttp 内嵌的 Public Suffix List 遵循 MPL-2.0。"
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@Composable
private fun LicenseItemRow(
    icon: @Composable () -> Unit,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.padding(top = 2.dp)) { icon() }
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}

/**
 * Clean geometric MIT License shield badge icon.
 */
@Composable
private fun MitLicenseIcon() {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color(0xFF1A73E8).copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color(0xFF1A73E8).copy(alpha = 0.55f)),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "MIT",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
                color = Color(0xFF1A73E8)
            )
        }
    }
}

/**
 * Stylized Apache Software Foundation feather emblem icon for Apache License 2.0.
 */
@Composable
private fun ApacheLicenseIcon() {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color(0xFFD22128).copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color(0xFFD22128).copy(alpha = 0.50f)),
        modifier = Modifier.size(34.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(34.dp)
                .padding(6.dp)
        ) {
            val w = size.width
            val h = size.height
            // Diagonal quill feather silhouette with iconic Apache red-magenta-gold gradient
            val feather = Path().apply {
                moveTo(w * 0.86f, h * 0.08f)
                cubicTo(w * 0.56f, h * 0.10f, w * 0.28f, h * 0.36f, w * 0.20f, h * 0.72f)
                lineTo(w * 0.34f, h * 0.74f)
                cubicTo(w * 0.64f, h * 0.64f, w * 0.86f, h * 0.38f, w * 0.86f, h * 0.08f)
                close()
            }
            drawPath(
                path = feather,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFF69923), Color(0xFFD22128), Color(0xFF7B1FA2)),
                    start = Offset(w * 0.86f, h * 0.08f),
                    end = Offset(w * 0.14f, h * 0.92f)
                )
            )
            // Crisp central quill spine
            drawLine(
                color = Color.White.copy(alpha = 0.88f),
                start = Offset(w * 0.12f, h * 0.92f),
                end = Offset(w * 0.74f, h * 0.22f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Subtle feather notch lines
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(w * 0.42f, h * 0.46f),
                end = Offset(w * 0.56f, h * 0.46f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
