package com.aira.delhi.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aira.delhi.core.theme.*
import com.aira.delhi.core.util.AqiUtils

@Composable
fun DataLabelBadge(
    label: String,
    isDemo: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background == CharcoalBg
    val bgColor = when {
        isDemo -> if (isDark) Color(0xFF423015) else Color(0xFFFFF3CD)
        label == "MEASURED" -> if (isDark) Color(0xFF1A3628) else Color(0xFFE6F6EE)
        label == "MODEL-PREDICTED" -> if (isDark) Color(0xFF1A2D42) else Color(0xFFE8F1FA)
        else -> if (isDark) CharcoalCard else Color(0xFFF0F4F8)
    }
    val textColor = when {
        isDemo -> WarmSand
        label == "MEASURED" -> if (isDark) EcoCabGreen else GreenAccent
        label == "MODEL-PREDICTED" -> if (isDark) Color(0xFF7DD3FC) else BlueAccent
        else -> if (isDark) CopperAmber else NavyPrimary
    }
    val text = if (isDemo) "$label · DEMO" else label
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, textColor.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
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
fun CategoryBannerBar(
    category: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val spacedText = category.uppercase().toCharArray().joinToString(" ")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(color)
            .padding(vertical = 5.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = spacedText,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun SegmentedPillTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(if (selected) Color.White else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) CharcoalBg else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

data class CloudNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun CloudWaveBottomBar(
    items: List<CloudNavItem>,
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(76.dp),
    ) {
        // White scalloped cloud-wave silhouette matching reference bottom dock
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseTop = 20.dp.toPx()

            drawRect(
                color = Color.White,
                topLeft = Offset(0f, baseTop),
                size = Size(w, h - baseTop),
            )

            // Scalloped cloud bumps across the top edge
            val bumps = listOf(
                Triple(0.08f, baseTop + 4.dp.toPx(), 40.dp.toPx()),
                Triple(0.24f, baseTop + 2.dp.toPx(), 34.dp.toPx()),
                Triple(0.42f, baseTop + 5.dp.toPx(), 38.dp.toPx()),
                Triple(0.60f, baseTop + 3.dp.toPx(), 36.dp.toPx()),
                Triple(0.78f, baseTop + 5.dp.toPx(), 34.dp.toPx()),
                Triple(0.93f, baseTop + 4.dp.toPx(), 38.dp.toPx()),
            )
            bumps.forEach { (xFrac, yCenter, radius) ->
                drawCircle(
                    color = Color.White,
                    radius = radius,
                    center = Offset(w * xFrac, yCenter),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = 6.dp, start = 12.dp, end = 12.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(item.route) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (selected) 42.dp else 36.dp)
                            .clip(CircleShape)
                            .background(if (selected) CharcoalBg else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) Color.White else CharcoalBg,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    if (!selected) {
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            color = CharcoalBg.copy(alpha = 0.78f),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CitySkylineIllustration(
    accentColor: Color,
    stationCode: String,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(150.dp)) {
        val w = size.width
        val h = size.height
        val backTone = accentColor.copy(alpha = 0.34f)
        val midTone = accentColor.copy(alpha = 0.62f)
        val frontTone = accentColor.copy(alpha = 0.90f)
        val highlight = Color.White.copy(alpha = 0.22f)

        // Back layer towers
        val backBuildings = listOf(
            Triple(0.03f, 0.08f, 0.48f),
            Triple(0.13f, 0.07f, 0.30f),
            Triple(0.24f, 0.09f, 0.54f),
            Triple(0.68f, 0.09f, 0.44f),
            Triple(0.80f, 0.07f, 0.28f),
            Triple(0.89f, 0.09f, 0.50f),
        )
        backBuildings.forEach { (xF, wF, topF) ->
            drawRect(
                color = backTone,
                topLeft = Offset(w * xF, h * topF),
                size = Size(w * wF, h * (1f - topF)),
            )
        }

        // Mid layer urban skyline
        drawRect(color = midTone, topLeft = Offset(w * 0.07f, h * 0.58f), size = Size(w * 0.14f, h * 0.42f))
        drawRect(color = midTone, topLeft = Offset(w * 0.74f, h * 0.54f), size = Size(w * 0.16f, h * 0.46f))

        val isCyberCity = stationCode.contains("GURUGRAM") || stationCode.contains("NOIDA")
        if (isCyberCity) {
            // Curved modern CyberHub tower silhouette (like top-left Gurugram reference!)
            val towerPath = Path().apply {
                moveTo(w * 0.34f, h)
                lineTo(w * 0.34f, h * 0.14f)
                quadraticTo(w * 0.48f, h * 0.24f, w * 0.59f, h * 0.18f)
                lineTo(w * 0.59f, h)
                close()
            }
            drawPath(towerPath, color = frontTone)
            // Glass vertical ribs
            for (i in 1..4) {
                val x = w * (0.37f + i * 0.045f)
                drawLine(highlight, Offset(x, h * 0.24f), Offset(x, h * 0.92f), strokeWidth = 2.dp.toPx())
            }
            // Spire
            drawLine(frontTone, Offset(w * 0.36f, h * 0.04f), Offset(w * 0.36f, h * 0.18f), strokeWidth = 3.dp.toPx())
        } else {
            // Iconic Delhi India Gate / Monumental Arch silhouette (like top-right reference!)
            val gateLeft = w * 0.30f
            val gateWidth = w * 0.40f
            val gateTop = h * 0.22f
            drawRoundRect(
                color = frontTone,
                topLeft = Offset(gateLeft, gateTop),
                size = Size(gateWidth, h - gateTop),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )
            // Stepped top cornice
            drawRect(
                color = midTone,
                topLeft = Offset(gateLeft - 8.dp.toPx(), gateTop - 8.dp.toPx()),
                size = Size(gateWidth + 16.dp.toPx(), 10.dp.toPx()),
            )
            drawRect(
                color = frontTone,
                topLeft = Offset(w * 0.38f, gateTop - 16.dp.toPx()),
                size = Size(w * 0.24f, 10.dp.toPx()),
            )
            // Central archway cutout
            val archW = gateWidth * 0.38f
            val archLeft = w * 0.50f - archW / 2f
            val archPath = Path().apply {
                moveTo(archLeft, h)
                lineTo(archLeft, h * 0.58f)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(archLeft, h * 0.46f, archLeft + archW, h * 0.70f),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false,
                )
                lineTo(archLeft + archW, h)
                close()
            }
            drawPath(archPath, color = CharcoalBg.copy(alpha = 0.78f))
            // Side pillars highlight
            drawRect(highlight, topLeft = Offset(gateLeft + 10.dp.toPx(), h * 0.34f), size = Size(6.dp.toPx(), h * 0.58f))
            drawRect(highlight, topLeft = Offset(gateLeft + gateWidth - 16.dp.toPx(), h * 0.34f), size = Size(6.dp.toPx(), h * 0.58f))
        }

        // Foreground street blocks
        drawRect(color = frontTone, topLeft = Offset(w * 0.16f, h * 0.68f), size = Size(w * 0.16f, h * 0.32f))
        drawRect(color = frontTone, topLeft = Offset(w * 0.66f, h * 0.66f), size = Size(w * 0.16f, h * 0.34f))
    }
}

@Composable
fun OfflineBanner(cacheAgeMinutes: Int, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF3A2910),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth().border(1.dp, CopperAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = WarmSand, modifier = Modifier.size(18.dp))
            Text(
                text = "Offline mode: showing cached snapshot (~${cacheAgeMinutes}m old).",
                style = MaterialTheme.typography.bodySmall,
                color = CreamText,
            )
        }
    }
}

@Composable
fun StaleDataBanner(ageMinutes: Int, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF3E1C1C),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth().border(1.dp, Color(0xFFF87171).copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
            Text(
                text = "Stale reading: last updated ${AqiUtils.formatDataAge(ageMinutes)}. Pull to refresh.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFEE2E2),
            )
        }
    }
}

@Composable
fun LoadingState(message: String = "Loading live Delhi-NCR air quality...", modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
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
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
    lineColor: Color = CopperAmber,
    comparisonColor: Color = EcoCabGreen,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val allValues = points.flatMap { listOfNotNull(it.value, it.low, it.high) } + comparisonPoints.map { it.value }
    val minVal = ((allValues.minOrNull() ?: 0f) - 20f).coerceAtLeast(0f)
    val maxVal = ((allValues.maxOrNull() ?: 300f) + 25f).coerceAtLeast(minVal + 50f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
            Canvas(modifier = Modifier.fillMaxSize().padding(start = 34.dp, end = 12.dp, top = 12.dp, bottom = 22.dp)) {
                val w = size.width
                val h = size.height
                val span = (maxVal - minVal).coerceAtLeast(1f)
                fun yFor(v: Float): Float = h - ((v - minVal) / span) * h
                fun xFor(i: Int, count: Int): Float = if (count <= 1) w / 2f else (i.toFloat() / (count - 1)) * w

                for (g in 0..3) {
                    val y = h * (g / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }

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
                    drawPath(bandPath, color = lineColor.copy(alpha = 0.20f))
                }

                if (comparisonPoints.size >= 2) {
                    val compPath = Path()
                    comparisonPoints.forEachIndexed { idx, pt ->
                        val x = xFor(idx, comparisonPoints.size)
                        val y = yFor(pt.value)
                        if (idx == 0) compPath.moveTo(x, y) else compPath.lineTo(x, y)
                    }
                    drawPath(compPath, color = comparisonColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                }

                if (points.size >= 2) {
                    val path = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = xFor(idx, points.size)
                        val y = yFor(pt.value)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                }

                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx, points.size)
                    val y = yFor(pt.value)
                    drawCircle(Color.White, radius = 4.5.dp.toPx(), center = Offset(x, y))
                    drawCircle(lineColor, radius = 3.dp.toPx(), center = Offset(x, y))
                }
            }

            Column(
                modifier = Modifier.fillMaxHeight().padding(top = 6.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("${maxVal.toInt()}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${((maxVal + minVal) / 2).toInt()}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${minVal.toInt()}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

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
