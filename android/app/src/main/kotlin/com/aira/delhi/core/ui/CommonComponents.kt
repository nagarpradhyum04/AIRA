package com.aira.delhi.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aira.delhi.core.theme.BlueAccent
import com.aira.delhi.core.theme.GreenAccent
import com.aira.delhi.core.theme.NavyPrimary
import com.aira.delhi.core.util.AqiUtils

@Composable
fun DataLabelBadge(
    label: String,
    isDemo: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isDemo -> Color(0xFFFFF3CD)
        label == "MEASURED" -> Color(0xFFE6F6EE)
        label == "MODEL-PREDICTED" -> Color(0xFFE8F1FA)
        else -> Color(0xFFF0F4F8)
    }
    val textColor = when {
        isDemo -> Color(0xFF7A4F01)
        label == "MEASURED" -> GreenAccent
        label == "MODEL-PREDICTED" -> BlueAccent
        else -> NavyPrimary
    }
    val text = if (isDemo) "$label · DEMO" else label
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun OfflineBanner(cacheAgeMinutes: Int, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFFFFF4E5),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = Color(0xFF9A5B00), modifier = Modifier.size(18.dp))
            Text(
                text = "Offline mode: showing cached snapshot (~${cacheAgeMinutes}m old).",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF7A4700),
            )
        }
    }
}

@Composable
fun StaleDataBanner(ageMinutes: Int, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFFFDECEC),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Color(0xFFB42318), modifier = Modifier.size(18.dp))
            Text(
                text = "Stale reading: last updated ${AqiUtils.formatDataAge(ageMinutes)}. Pull to refresh.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF912018),
            )
        }
    }
}

@Composable
fun LoadingState(message: String = "Loading live Delhi-NCR air quality...", modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = NavyPrimary)
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Info, contentDescription = null, tint = BlueAccent, modifier = Modifier.size(40.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(42.dp))
            Text(text = "Unable to load data", style = MaterialTheme.typography.titleMedium)
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

data class ChartPoint(
    val label: String,
    val value: Float,
    val low: Float? = null,
    val high: Float? = null,
)

@Composable
fun ForecastConfidenceChart(
    points: List<ChartPoint>,
    comparisonPoints: List<ChartPoint> = emptyList(),
    lineColor: Color = BlueAccent,
    comparisonColor: Color = GreenAccent,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val allValues = points.flatMap { listOfNotNull(it.value, it.low, it.high) } + comparisonPoints.map { it.value }
    val minVal = ((allValues.minOrNull() ?: 0f) - 20f).coerceAtLeast(0f)
    val maxVal = ((allValues.maxOrNull() ?: 300f) + 25f).coerceAtLeast(minVal + 50f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
            Canvas(modifier = Modifier.fillMaxSize().padding(start = 34.dp, end = 12.dp, top = 12.dp, bottom = 22.dp)) {
                val w = size.width
                val h = size.height
                val span = (maxVal - minVal).coerceAtLeast(1f)
                fun yFor(v: Float): Float = h - ((v - minVal) / span) * h
                fun xFor(i: Int, count: Int): Float = if (count <= 1) w / 2f else (i.toFloat() / (count - 1)) * w

                // Grid lines
                for (g in 0..3) {
                    val y = h * (g / 3f)
                    drawLine(Color(0xFFE2E8F0), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }

                // Confidence band polygon
                if (points.size >= 2 && points.all { it.low != null && it.high != null }) {
                    val bandPath = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = xFor(idx, points.size)
                        val yHigh = yFor(pt.high!!)
                        if (idx == 0) bandPath.moveTo(x, yHigh) else bandPath.lineTo(x, yHigh)
                    }
                    for (idx in points.indices.reversed()) {
                        val x = xFor(idx, points.size)
                        val yLow = yFor(points[idx].low!!)
                        bandPath.lineTo(x, yLow)
                    }
                    bandPath.close()
                    drawPath(bandPath, color = lineColor.copy(alpha = 0.16f))
                }

                // Comparison line (optional)
                if (comparisonPoints.size >= 2) {
                    val compPath = Path()
                    comparisonPoints.forEachIndexed { idx, pt ->
                        val x = xFor(idx, comparisonPoints.size)
                        val y = yFor(pt.value)
                        if (idx == 0) compPath.moveTo(x, y) else compPath.lineTo(x, y)
                    }
                    drawPath(compPath, color = comparisonColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                }

                // Primary line
                if (points.size >= 2) {
                    val path = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = xFor(idx, points.size)
                        val y = yFor(pt.value)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                }

                // Dots
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx, points.size)
                    val y = yFor(pt.value)
                    drawCircle(Color.White, radius = 5.dp.toPx(), center = Offset(x, y))
                    drawCircle(lineColor, radius = 3.5.dp.toPx(), center = Offset(x, y))
                }
            }

            // Y-axis max/mid/min labels
            Column(
                modifier = Modifier.fillMaxHeight().padding(top = 6.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("${maxVal.toInt()}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${((maxVal + minVal) / 2).toInt()}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${minVal.toInt()}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // X-axis labels
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 34.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val step = (points.size / 4).coerceAtLeast(1)
            points.forEachIndexed { idx, pt ->
                if (idx == 0 || idx == points.lastIndex || idx % step == 0) {
                    Text(pt.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
