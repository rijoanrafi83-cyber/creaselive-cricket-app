package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OverSummary
import com.example.data.model.PartnershipRecord
import com.example.data.model.ShotRecord
import com.example.ui.localization.LocalAppStrings
import com.example.ui.theme.BoundaryCyan
import com.example.ui.theme.BroadcastGold
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SeamCrimson
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun LivePulseBadge(
    label: String = "LIVE",
    accentColor: Color = SeamCrimson,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Surface(
        color = accentColor.copy(alpha = 0.16f),
        shape = RoundedCornerShape(99.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(accentColor.copy(alpha = alpha), CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun BallPill(label: String, modifier: Modifier = Modifier) {
    val bg: Color
    val fg: Color
    when {
        label.contains("W") && label != "WD" && !label.endsWith("WD") -> {
            bg = SeamCrimson
            fg = Color.White
        }
        label == "6" || label == "6NB" || label == "7NB" || label == "NB+6" -> {
            bg = BroadcastGold
            fg = Color(0xFF1E1300)
        }
        label == "4" || label == "5NB" || label == "5WD" || label == "NB+4" -> {
            bg = BoundaryCyan
            fg = Color(0xFF042630)
        }
        label.contains("WD") || label.contains("NB") || label.contains("LB") || label.contains("B") || label.contains("P") -> {
            bg = MaterialTheme.colorScheme.secondaryContainer
            fg = MaterialTheme.colorScheme.onSecondaryContainer
        }
        label == "0" -> {
            bg = MaterialTheme.colorScheme.surfaceContainerHighest
            fg = MaterialTheme.colorScheme.onSurfaceVariant
        }
        else -> {
            bg = MaterialTheme.colorScheme.primaryContainer
            fg = MaterialTheme.colorScheme.onPrimaryContainer
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(34.dp)
            .width(
                when {
                    label.length >= 4 -> 52.dp
                    label.length == 3 -> 44.dp
                    else -> 34.dp
                }
            )
            .background(bg, CircleShape)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (label.length >= 3) 10.sp else 12.sp
            ),
            color = fg,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun CurrentOverStrip(
    overNumber: Int,
    labels: List<String>,
    overRuns: Int = 0,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val charts = strings.charts
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${strings.thisOver} • ${charts.overWord} ${overNumber + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val legalCount = labels.count { lbl ->
                !lbl.contains("WD") && !lbl.contains("NB") && !lbl.contains("P")
            }
            Text(
                text = "$overRuns ${strings.runsWord} • $legalCount ${if (legalCount == 1) charts.ballSingularWord else strings.ballsWord}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (labels.isEmpty()) {
                item {
                    Text(
                        text = strings.readyFirstBall,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(labels) { lbl -> BallPill(lbl) }
            }
        }
    }
}

@Composable
fun WinProbabilityBar(
    battingCode: String,
    bowlingCode: String,
    battingProbability: Float,
    battingColor: Color? = null,
    bowlingColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val batAccent = battingColor ?: PitchEmerald
    val bowlAccent = bowlingColor ?: BroadcastGold
    val animatedProb by animateFloatAsState(
        targetValue = battingProbability.coerceIn(0.03f, 0.97f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "win_prob"
    )
    val batPct = (battingProbability * 100f).roundToInt()
    val bowlPct = (100 - batPct).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$battingCode $batPct%",
                style = MaterialTheme.typography.labelMedium,
                color = batAccent,
                fontWeight = FontWeight.Bold
            )
            val strings = LocalAppStrings.current
            Text(
                text = strings.winProbability,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$bowlPct% $bowlingCode",
                style = MaterialTheme.typography.labelMedium,
                color = bowlAccent,
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(animatedProb.coerceAtLeast(0.01f))
                    .background(batAccent)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight((1f - animatedProb).coerceAtLeast(0.01f))
                    .background(bowlAccent)
            )
        }
    }
}

@Composable
fun WagonWheelChart(
    shots: List<ShotRecord>,
    modifier: Modifier = Modifier
) {
    val charts = LocalAppStrings.current.charts
    if (shots.isEmpty()) {
        EmptyChartHint(charts.wagonWheelEmpty)
        return
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension / 2f - 6f

                // Outfield emerald radial stadium oval
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF0E4D36), Color(0xFF082D20)),
                        center = Offset(cx, cy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
                // Boundary rope
                drawCircle(
                    color = Color(0xCCECF3F8),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3f)
                )
                // 30-yard dotted circle
                drawCircle(
                    color = Color(0x77FFFFFF),
                    radius = r * 0.48f,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                    )
                )
                // Pitch strip
                drawRoundRect(
                    color = Color(0xFFD5B98A),
                    topLeft = Offset(cx - 8f, cy - 26f),
                    size = Size(16f, 52f),
                    cornerRadius = CornerRadius(4f, 4f)
                )

                // Draw shot rays
                shots.forEachIndexed { idx, shot ->
                    val jitter = ((idx % 5) - 2) * 5.5f
                    val rad = ((shot.zone.angleDeg - 90f + jitter) * PI / 180.0)
                    val lenRatio = when {
                        shot.runs >= 6 -> 0.99f
                        shot.runs == 4 -> 0.92f
                        shot.runs == 3 -> 0.72f
                        shot.runs == 2 -> 0.56f
                        else -> 0.36f
                    }
                    val endX = cx + (r * lenRatio * cos(rad)).toFloat()
                    val endY = cy + (r * lenRatio * sin(rad)).toFloat()
                    val col = when {
                        shot.runs >= 6 -> BroadcastGold
                        shot.runs == 4 -> BoundaryCyan
                        else -> PitchEmerald.copy(alpha = 0.85f)
                    }
                    drawLine(
                        color = col,
                        start = Offset(cx, cy),
                        end = Offset(endX, endY),
                        strokeWidth = if (shot.runs >= 4) 5f else 3f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = col,
                        radius = if (shot.runs >= 4) 6f else 4f,
                        center = Offset(endX, endY)
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(BroadcastGold, "${charts.sixesLabel} (${shots.count { it.runs >= 6 }})")
            LegendDot(BoundaryCyan, "${charts.foursLabel} (${shots.count { it.runs == 4 }})")
            LegendDot(PitchEmerald, "${charts.onesToThreesLabel} (${shots.count { it.runs in 1..3 }})")
        }
    }
}

@Composable
fun PartnershipBarsChart(
    partnerships: List<PartnershipRecord>,
    currentRuns: Int,
    currentBalls: Int,
    currentBatters: String,
    modifier: Modifier = Modifier
) {
    val charts = LocalAppStrings.current.charts
    val items = buildList {
        addAll(partnerships)
        if (currentRuns > 0 || currentBalls > 0) {
            add(PartnershipRecord(partnerships.size + 1, currentBatters, "*", currentRuns, currentBalls))
        }
    }
    if (items.isEmpty()) {
        EmptyChartHint(charts.partnershipEmpty)
        return
    }
    val maxRuns = maxOf(items.maxOf { it.runs }, 10)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { ph ->
            val fraction = (ph.runs.toFloat() / maxRuns.toFloat()).coerceIn(0.06f, 1f)
            val isCurrent = ph.batter2 == "*"
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isCurrent) "${charts.activeLabel}: ${ph.batter1}" else "${charts.wktShortLabel} ${ph.wicketNumber}: ${ph.batter1} & ${ph.batter2}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCurrent) BroadcastGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "${ph.runs} (${ph.balls}b)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCurrent) BroadcastGold else MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .background(if (isCurrent) BroadcastGold else PitchEmerald)
                    )
                }
            }
        }
    }
}

@Composable
fun ManhattanBarChart(
    overs: List<OverSummary>,
    modifier: Modifier = Modifier
) {
    val charts = LocalAppStrings.current.charts
    if (overs.isEmpty()) {
        EmptyChartHint(charts.manhattanEmpty)
        return
    }
    val maxRuns = maxOf(overs.maxOf { it.runs }, 6)
    val barColor = PitchEmerald
    val wicketColor = SeamCrimson
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(vertical = 8.dp)
        ) {
            val topPad = 42f
            val h = (size.height - topPad - 20f).coerceAtLeast(24f)
            val w = size.width
            for (step in 0..3) {
                val y = topPad + h * (step / 3f)
                drawLine(color = gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1.5f)
            }
            val count = overs.size.coerceAtLeast(1)
            val slotW = w / count
            val barW = (slotW * 0.62f).coerceIn(8f, 36f)
            overs.forEachIndexed { idx, over ->
                val ratio = over.runs.toFloat() / maxRuns.toFloat()
                val barH = (ratio * h).coerceAtLeast(4f)
                val x = idx * slotW + (slotW - barW) / 2f
                val y = topPad + h - barH
                drawRoundRect(
                    color = if (over.runs >= 12) BroadcastGold else barColor,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                repeat(over.wickets.coerceAtMost(3)) { wi ->
                    drawCircle(
                        color = wicketColor,
                        radius = 5.5f,
                        center = Offset(x + barW / 2f, (y - 10f - wi * 13f).coerceAtLeast(6f))
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${charts.ovShortLabel} 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${charts.peakLabel}: $maxRuns ${charts.runsPerOverLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text("${charts.ovShortLabel} ${overs.last().overNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun WormLineChart(
    innings1Overs: List<OverSummary>,
    innings2Overs: List<OverSummary>?,
    team1Label: String,
    team2Label: String?,
    modifier: Modifier = Modifier
) {
    val charts = LocalAppStrings.current.charts
    if (innings1Overs.isEmpty() && innings2Overs.isNullOrEmpty()) {
        EmptyChartHint(charts.wormEmpty)
        return
    }
    val allMaxOvers = maxOf(
        innings1Overs.maxOfOrNull { it.overNumber } ?: 1,
        innings2Overs?.maxOfOrNull { it.overNumber } ?: 1,
        1
    )
    val maxScore = maxOf(
        innings1Overs.maxOfOrNull { it.cumulativeRuns } ?: 10,
        innings2Overs?.maxOfOrNull { it.cumulativeRuns } ?: 10,
        10
    )
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .padding(vertical = 8.dp)
        ) {
            val w = size.width
            val h = size.height - 16f
            for (step in 0..4) {
                val y = h * (step / 4f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
            }

            fun drawSeries(overs: List<OverSummary>, lineColor: Color) {
                if (overs.isEmpty()) return
                val path = Path()
                path.moveTo(0f, h)
                overs.forEach { ov ->
                    val x = (ov.overNumber.toFloat() / allMaxOvers.toFloat()) * w
                    val y = h - (ov.cumulativeRuns.toFloat() / maxScore.toFloat()) * h
                    path.lineTo(x, y)
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
                overs.forEach { ov ->
                    if (ov.wickets > 0) {
                        val x = (ov.overNumber.toFloat() / allMaxOvers.toFloat()) * w
                        val y = h - (ov.cumulativeRuns.toFloat() / maxScore.toFloat()) * h
                        drawCircle(SeamCrimson, radius = 7f, center = Offset(x, y))
                        drawCircle(Color.White, radius = 2.5f, center = Offset(x, y))
                    }
                }
            }

            drawSeries(innings1Overs, PitchEmerald)
            if (!innings2Overs.isNullOrEmpty()) {
                drawSeries(innings2Overs, BroadcastGold)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = PitchEmerald, text = team1Label)
            if (!team2Label.isNullOrBlank()) {
                LegendDot(color = BroadcastGold, text = team2Label)
            }
            LegendDot(color = SeamCrimson, text = charts.wktShortLabel)
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyChartHint(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainer,
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ),
                RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp)
        )
    }
}
