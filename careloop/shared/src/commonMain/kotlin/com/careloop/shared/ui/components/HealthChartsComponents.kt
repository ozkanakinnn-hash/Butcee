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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Square
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

data class ChartDataPoint(
    val epochMs: Long,
    val primary: Double,
    val secondary: Double? = null,
    val label: String,
    val formattedValue: String,
    val isAlert: Boolean = false
)

@Composable
fun SoftCareLineChart(
    points: List<ChartDataPoint>,
    primaryLegend: String,
    secondaryLegend: String? = null,
    thresholdLine: Double? = null,
    emptyMessage: String,
    chartDescription: String,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = ext.warningAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val alertColor = MaterialTheme.colorScheme.error
    val dotCenterColor = MaterialTheme.colorScheme.surface

    if (points.isEmpty()) {
        CareLoopEmptyState(
            icon = Icons.Filled.ShowChart,
            message = emptyMessage,
            modifier = modifier
        )
        return
    }

    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val activePoint = selectedIndex?.let { idx -> points.getOrNull(idx) }

    val minVal = remember(points, thresholdLine) {
        val rawMin = points.minOf { minOf(it.primary, it.secondary ?: it.primary) }
        val withThreshold = thresholdLine?.let { minOf(rawMin, it) } ?: rawMin
        (withThreshold * 0.92).coerceAtLeast(0.0)
    }
    val maxVal = remember(points, thresholdLine) {
        val rawMax = points.maxOf { maxOf(it.primary, it.secondary ?: it.primary) }
        val withThreshold = thresholdLine?.let { maxOf(rawMax, it) } ?: rawMax
        if (abs(withThreshold - minVal) < 1e-3) rawMax + 10.0 else withThreshold * 1.08
    }
    val avgPrimary = remember(points) { points.map { it.primary }.average() }
    val rawMinPrimary = remember(points) { points.minOf { it.primary } }
    val rawMaxPrimary = remember(points) { points.maxOf { it.primary } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDescription },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Accessible Icon + Text Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(
                    Icons.Filled.Circle,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = primaryLegend,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!secondaryLegend.isNullOrBlank() && points.any { it.secondary != null }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(
                        Icons.Filled.Square,
                        contentDescription = null,
                        tint = secondaryColor,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = secondaryLegend,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Selected point inspection chip
        if (activePoint != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.mintContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activePoint.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = activePoint.formattedValue,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (activePoint.isAlert) alertColor else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            selectedIndex = resolveNearestPointIndex(offset.x, size.width.toFloat(), points.size)
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, _ ->
                                selectedIndex = resolveNearestPointIndex(
                                    change.position.x,
                                    size.width.toFloat(),
                                    points.size
                                )
                            }
                        )
                    }
            ) {
                val padLeft = 12.dp.toPx()
                val padRight = 12.dp.toPx()
                val padTop = 14.dp.toPx()
                val padBottom = 16.dp.toPx()
                val usableW = (size.width - padLeft - padRight).coerceAtLeast(10f)
                val usableH = (size.height - padTop - padBottom).coerceAtLeast(10f)
                val span = (maxVal - minVal).coerceAtLeast(1e-3)

                fun yFor(value: Double): Float {
                    val norm = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
                    return padTop + usableH * (1f - norm)
                }

                fun xFor(index: Int): Float {
                    return if (points.size <= 1) {
                        padLeft + usableW / 2f
                    } else {
                        padLeft + (index.toFloat() / (points.size - 1).toFloat()) * usableW
                    }
                }

                // Subtle horizontal reference grid
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = padTop + usableH * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(padLeft, y),
                        end = Offset(size.width - padRight, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Threshold dashed line
                thresholdLine?.let { limit ->
                    if (limit in minVal..maxVal) {
                        val y = yFor(limit)
                        drawLine(
                            color = alertColor.copy(alpha = 0.7f),
                            start = Offset(padLeft, y),
                            end = Offset(size.width - padRight, y),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }
                }

                // Primary area fill + curve
                val primaryPath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val y = yFor(pt.primary)
                    if (idx == 0) {
                        primaryPath.moveTo(x, y)
                        fillPath.moveTo(x, padTop + usableH)
                        fillPath.lineTo(x, y)
                    } else {
                        primaryPath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                if (points.size > 1) {
                    fillPath.lineTo(xFor(points.lastIndex), padTop + usableH)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.24f), Color.Transparent),
                            startY = padTop,
                            endY = padTop + usableH
                        )
                    )
                    drawPath(
                        path = primaryPath,
                        color = primaryColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Secondary series (e.g. Diastolic BP)
                val secIndices = points.mapIndexedNotNull { i, p -> p.secondary?.let { i to it } }
                if (secIndices.size > 1) {
                    val secPath = Path()
                    secIndices.forEachIndexed { pos, (idx, valY) ->
                        val x = xFor(idx)
                        val y = yFor(valY)
                        if (pos == 0) secPath.moveTo(x, y) else secPath.lineTo(x, y)
                    }
                    drawPath(
                        path = secPath,
                        color = secondaryColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Inspection vertical cursor line
                selectedIndex?.let { selIdx ->
                    if (selIdx in points.indices) {
                        val sx = xFor(selIdx)
                        drawLine(
                            color = primaryColor.copy(alpha = 0.4f),
                            start = Offset(sx, padTop),
                            end = Offset(sx, padTop + usableH),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }

                // Data points
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val y = yFor(pt.primary)
                    val isSel = selectedIndex == idx
                    val radius = if (isSel) 6.5.dp.toPx() else 4.dp.toPx()
                    drawCircle(
                        color = if (pt.isAlert) alertColor else primaryColor,
                        radius = radius,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = dotCenterColor,
                        radius = radius * 0.45f,
                        center = Offset(x, y)
                    )
                    pt.secondary?.let { sec ->
                        val sy = yFor(sec)
                        drawCircle(
                            color = secondaryColor,
                            radius = if (isSel) 5.dp.toPx() else 3.2.dp.toPx(),
                            center = Offset(x, sy)
                        )
                    }
                }
            }
        }

        // Min / Avg / Max summary row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${strings.get("chart_min")}: ${RegionalFormatter.formatNumber(rawMinPrimary, 1, strings.language)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${strings.get("chart_avg")}: ${RegionalFormatter.formatNumber(avgPrimary, 1, strings.language)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${strings.get("chart_max")}: ${RegionalFormatter.formatNumber(rawMaxPrimary, 1, strings.language)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

data class BarChartEntry(
    val label: String,
    val value: Float,
    val formattedValue: String,
    val highlight: Boolean = false
)

@Composable
fun SoftCareBarChart(
    entries: List<BarChartEntry>,
    targetValue: Float? = null,
    legendLabel: String,
    emptyMessage: String,
    modifier: Modifier = Modifier
) {
    val ext = CareLoopTheme.extended
    val barColor = MaterialTheme.colorScheme.primary
    val highlightColor = ext.taken
    val trackColor = ext.ringTrack.copy(alpha = 0.5f)
    val targetLineColor = ext.warningAccent

    if (entries.isEmpty()) {
        CareLoopEmptyState(
            icon = Icons.Filled.ShowChart,
            message = emptyMessage,
            modifier = modifier
        )
        return
    }

    var selectedIdx by remember(entries) { mutableStateOf<Int?>(null) }
    val selected = selectedIdx?.let { entries.getOrNull(it) }
    val maxVal = remember(entries, targetValue) {
        maxOf(
            entries.maxOf { it.value },
            targetValue ?: 0f,
            1f
        ) * 1.1f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = legendLabel },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Square, contentDescription = null, tint = barColor, modifier = Modifier.size(10.dp))
                Text(legendLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected != null) {
                Text(
                    text = "${selected.label}: ${selected.formattedValue}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(entries) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width.coerceAtLeast(1)) * entries.size)
                                .toInt()
                                .coerceIn(0, entries.lastIndex)
                            selectedIdx = idx
                        }
                    }
            ) {
                val count = entries.size
                val slotW = size.width / count.toFloat()
                val barW = (slotW * 0.56f).coerceIn(8.dp.toPx(), 32.dp.toPx())
                val padTop = 8.dp.toPx()
                val usableH = (size.height - padTop - 4.dp.toPx()).coerceAtLeast(8f)

                targetValue?.let { target ->
                    val ty = padTop + usableH * (1f - (target / maxVal).coerceIn(0f, 1f))
                    drawLine(
                        color = targetLineColor,
                        start = Offset(0f, ty),
                        end = Offset(size.width, ty),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                }

                entries.forEachIndexed { idx, item ->
                    val left = idx * slotW + (slotW - barW) / 2f
                    val frac = (item.value / maxVal).coerceIn(0f, 1f)
                    val barH = (usableH * frac).coerceAtLeast(if (item.value > 0f) 6.dp.toPx() else 2.dp.toPx())
                    val top = padTop + (usableH - barH)
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, padTop),
                        size = Size(barW, usableH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    drawRoundRect(
                        color = if (item.highlight) highlightColor else barColor,
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            entries.forEach { entry ->
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun resolveNearestPointIndex(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    val pad = 24f
    val usable = (width - pad * 2f).coerceAtLeast(1f)
    val frac = ((x - pad) / usable).coerceIn(0f, 1f)
    return (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
}
