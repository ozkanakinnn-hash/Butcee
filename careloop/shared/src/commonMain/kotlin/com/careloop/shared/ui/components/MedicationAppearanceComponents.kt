package com.careloop.shared.ui.components

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object MedicationAppearanceCatalog {
    val medTypes = listOf(
        "tablet",
        "capsule",
        "syrup",
        "drop",
        "injection",
        "cream",
        "spray",
        "other"
    )

    val shapeTypes = listOf(
        "pill_oval",
        "pill_round",
        "capsule",
        "liquid_bottle",
        "dropper",
        "syringe",
        "inhaler_spray",
        "tube"
    )

    val colorTokens = listOf(
        "teal",
        "mint",
        "amber",
        "coral",
        "indigo",
        "slate"
    )

    fun defaultShapeForType(medType: String): String = when (medType) {
        "tablet" -> "pill_oval"
        "capsule" -> "capsule"
        "syrup" -> "liquid_bottle"
        "drop" -> "dropper"
        "injection" -> "syringe"
        "cream" -> "tube"
        "spray" -> "inhaler_spray"
        else -> "pill_round"
    }

    fun resolveColor(colorToken: String): Color = when (colorToken) {
        "mint" -> Color(0xFF289D88)
        "amber" -> Color(0xFFD9822B)
        "coral" -> Color(0xFFD9534F)
        "indigo" -> Color(0xFF3E64B5)
        "slate" -> Color(0xFF526A6E)
        else -> SoftCarePrimary
    }

    fun resolveContainerColor(colorToken: String): Color = when (colorToken) {
        "mint" -> SoftCareMint.copy(alpha = 0.55f)
        "amber" -> SoftCareWarning.copy(alpha = 0.28f)
        "coral" -> Color(0xFFFDEBEB)
        "indigo" -> Color(0xFFE7EEFC)
        "slate" -> Color(0xFFE7EFF0)
        else -> Color(0xFFE0F4F1)
    }
}

@Composable
fun MedicationAppearanceBadge(
    shapeType: String,
    colorToken: String,
    photoUri: String = "",
    contentDescriptionText: String = "",
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val accent = MedicationAppearanceCatalog.resolveColor(colorToken)
    val bg = MedicationAppearanceCatalog.resolveContainerColor(colorToken)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
            .size(size)
            .then(
                if (contentDescriptionText.isNotBlank()) {
                    Modifier.semantics { contentDescription = contentDescriptionText }
                } else {
                    Modifier
                }
            )
    ) {
        if (photoUri.isNotBlank()) {
            AsyncImage(
                model = photoUri,
                contentDescription = contentDescriptionText.ifBlank { null },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * 0.08f).coerceAtLeast(2f)
                    when (shapeType) {
                        "pill_round" -> {
                            val r = w * 0.38f
                            drawCircle(color = accent, radius = r)
                            drawLine(
                                color = Color.White.copy(alpha = 0.85f),
                                start = Offset(center.x - r * 0.55f, center.y - r * 0.25f),
                                end = Offset(center.x + r * 0.55f, center.y + r * 0.25f),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }
                        "capsule" -> {
                            rotate(degrees = -28f) {
                                val cw = w * 0.78f
                                val ch = h * 0.36f
                                val topLeft = Offset((w - cw) / 2f, (h - ch) / 2f)
                                drawRoundRect(
                                    color = accent,
                                    topLeft = topLeft,
                                    size = Size(cw, ch),
                                    cornerRadius = CornerRadius(ch / 2f, ch / 2f)
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.88f),
                                    topLeft = Offset(topLeft.x + cw * 0.48f, topLeft.y),
                                    size = Size(cw * 0.52f, ch),
                                    cornerRadius = CornerRadius(ch / 2f, ch / 2f)
                                )
                                drawRoundRect(
                                    color = accent,
                                    topLeft = topLeft,
                                    size = Size(cw, ch),
                                    cornerRadius = CornerRadius(ch / 2f, ch / 2f),
                                    style = Stroke(width = strokeW * 0.85f)
                                )
                            }
                        }
                        "liquid_bottle" -> {
                            // Cap + neck + bottle body
                            drawRoundRect(
                                color = SoftCareDarkPetrol,
                                topLeft = Offset(w * 0.36f, h * 0.1f),
                                size = Size(w * 0.28f, h * 0.14f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(w * 0.24f, h * 0.28f),
                                size = Size(w * 0.52f, h * 0.62f),
                                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(w * 0.3f, h * 0.44f),
                                size = Size(w * 0.4f, h * 0.28f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                        "dropper" -> {
                            val dropPath = Path().apply {
                                moveTo(w * 0.5f, h * 0.14f)
                                cubicTo(w * 0.82f, h * 0.52f, w * 0.8f, h * 0.86f, w * 0.5f, h * 0.86f)
                                cubicTo(w * 0.2f, h * 0.86f, w * 0.18f, h * 0.52f, w * 0.5f, h * 0.14f)
                                close()
                            }
                            drawPath(dropPath, color = accent)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.7f),
                                radius = w * 0.08f,
                                center = Offset(w * 0.41f, h * 0.6f)
                            )
                        }
                        "syringe" -> {
                            rotate(degrees = -35f) {
                                drawLine(
                                    color = SoftCareDarkPetrol,
                                    start = Offset(w * 0.1f, h * 0.5f),
                                    end = Offset(w * 0.28f, h * 0.5f),
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round
                                )
                                drawRoundRect(
                                    color = accent,
                                    topLeft = Offset(w * 0.28f, h * 0.34f),
                                    size = Size(w * 0.48f, h * 0.32f),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                drawLine(
                                    color = SoftCareDarkPetrol,
                                    start = Offset(w * 0.76f, h * 0.5f),
                                    end = Offset(w * 0.9f, h * 0.5f),
                                    strokeWidth = strokeW * 1.1f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        "inhaler_spray" -> {
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(w * 0.32f, h * 0.16f),
                                size = Size(w * 0.36f, h * 0.52f),
                                cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
                            )
                            drawRoundRect(
                                color = SoftCareDarkPetrol,
                                topLeft = Offset(w * 0.32f, h * 0.56f),
                                size = Size(w * 0.54f, h * 0.26f),
                                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                            )
                        }
                        "tube" -> {
                            rotate(degrees = -25f) {
                                drawRoundRect(
                                    color = accent,
                                    topLeft = Offset(w * 0.16f, h * 0.34f),
                                    size = Size(w * 0.56f, h * 0.32f),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                                drawRoundRect(
                                    color = SoftCareDarkPetrol,
                                    topLeft = Offset(w * 0.72f, h * 0.4f),
                                    size = Size(w * 0.14f, h * 0.2f),
                                    cornerRadius = CornerRadius(3f, 3f)
                                )
                            }
                        }
                        else -> {
                            // pill_oval
                            rotate(degrees = -22f) {
                                val pw = w * 0.76f
                                val ph = h * 0.42f
                                val topLeft = Offset((w - pw) / 2f, (h - ph) / 2f)
                                drawRoundRect(
                                    color = accent,
                                    topLeft = topLeft,
                                    size = Size(pw, ph),
                                    cornerRadius = CornerRadius(ph / 2f, ph / 2f)
                                )
                                drawLine(
                                    color = Color.White.copy(alpha = 0.85f),
                                    start = Offset(center.x, topLeft.y + ph * 0.16f),
                                    end = Offset(center.x, topLeft.y + ph * 0.84f),
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
