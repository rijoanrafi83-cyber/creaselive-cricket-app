package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BoundaryCyan
import com.example.ui.theme.BroadcastGold
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SeamCrimson
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ScoreFxKind { NONE, RUN, FOUR, SIX, WICKET }

class ScoreFxState(
    val kind: ScoreFxKind,
    val scoreScale: Float,
    val scoreShakeX: Float,
    val pulseProgress: Float,
    val tintAlpha: Float,
    val accentColor: Color,
    val badgeText: String?,
    val badgeVisible: Boolean
)

/**
 * Ultra-lightweight GPU-composited animation controller for the live score counter.
 * Triggers only when runs/wickets advance after initial mount so tab switches never
 * replay stale celebrations.
 */
@Composable
fun rememberScoreFxState(
    matchId: String,
    runs: Int,
    wickets: Int,
    sequence: Long,
    lastBallLabel: String
): ScoreFxState {
    var prevMatchId by remember { mutableStateOf(matchId) }
    var prevSeq by remember { mutableStateOf(sequence) }
    var prevRuns by remember { mutableIntStateOf(runs) }
    var prevWickets by remember { mutableIntStateOf(wickets) }
    var triggerId by remember { mutableIntStateOf(0) }
    var activeKind by remember { mutableStateOf(ScoreFxKind.NONE) }

    val scaleAnim = remember { Animatable(1f) }
    val shakeAnim = remember { Animatable(0f) }
    val pulseAnim = remember { Animatable(0f) }
    val tintAnim = remember { Animatable(0f) }
    var badgeVisible by remember { mutableStateOf(false) }

    LaunchedEffect(matchId, sequence, runs, wickets) {
        if (matchId != prevMatchId) {
            prevMatchId = matchId
            prevSeq = sequence
            prevRuns = runs
            prevWickets = wickets
            activeKind = ScoreFxKind.NONE
            badgeVisible = false
            scaleAnim.snapTo(1f)
            shakeAnim.snapTo(0f)
            pulseAnim.snapTo(0f)
            tintAnim.snapTo(0f)
            return@LaunchedEffect
        }
        val isForward = sequence > prevSeq
        val runDelta = runs - prevRuns
        val wktDelta = wickets - prevWickets
        prevSeq = sequence
        prevRuns = runs
        prevWickets = wickets

        if (!isForward) return@LaunchedEffect

        val labelUpper = lastBallLabel.uppercase()
        val nextKind = when {
            wktDelta > 0 -> ScoreFxKind.WICKET
            runDelta == 6 || labelUpper == "6" -> ScoreFxKind.SIX
            runDelta == 4 || labelUpper == "4" -> ScoreFxKind.FOUR
            runDelta > 0 -> ScoreFxKind.RUN
            else -> ScoreFxKind.NONE
        }
        if (nextKind == ScoreFxKind.NONE) return@LaunchedEffect

        activeKind = nextKind
        triggerId++
    }

    LaunchedEffect(triggerId) {
        if (triggerId == 0 || activeKind == ScoreFxKind.NONE) return@LaunchedEffect

        when (activeKind) {
            ScoreFxKind.RUN -> {
                launch {
                    scaleAnim.snapTo(1f)
                    scaleAnim.animateTo(1.045f, tween(95, easing = FastOutSlowInEasing))
                    scaleAnim.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow))
                }
                launch {
                    tintAnim.snapTo(0.45f)
                    tintAnim.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
                }
            }
            ScoreFxKind.FOUR -> {
                badgeVisible = true
                launch {
                    scaleAnim.snapTo(1f)
                    scaleAnim.animateTo(1.11f, tween(110, easing = FastOutSlowInEasing))
                    scaleAnim.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium))
                }
                launch {
                    pulseAnim.snapTo(0f)
                    pulseAnim.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
                }
                launch {
                    tintAnim.snapTo(1f)
                    tintAnim.animateTo(0f, tween(760, easing = FastOutSlowInEasing))
                }
                delay(1050)
                badgeVisible = false
            }
            ScoreFxKind.SIX -> {
                badgeVisible = true
                launch {
                    scaleAnim.snapTo(1f)
                    scaleAnim.animateTo(1.15f, tween(120, easing = FastOutSlowInEasing))
                    scaleAnim.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
                }
                launch {
                    pulseAnim.snapTo(0f)
                    pulseAnim.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
                }
                launch {
                    tintAnim.snapTo(1f)
                    tintAnim.animateTo(0f, tween(880, easing = FastOutSlowInEasing))
                }
                delay(1200)
                badgeVisible = false
            }
            ScoreFxKind.WICKET -> {
                badgeVisible = true
                launch {
                    shakeAnim.snapTo(0f)
                    shakeAnim.animateTo(
                        0f,
                        keyframes {
                            durationMillis = 280
                            -5f at 45
                            5f at 110
                            -3f at 175
                            2f at 230
                            0f at 280
                        }
                    )
                }
                launch {
                    pulseAnim.snapTo(0f)
                    pulseAnim.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                }
                launch {
                    tintAnim.snapTo(1f)
                    tintAnim.animateTo(0f, tween(720, easing = FastOutSlowInEasing))
                }
                delay(1100)
                badgeVisible = false
            }
            ScoreFxKind.NONE -> Unit
        }
    }

    val accent = when (activeKind) {
        ScoreFxKind.FOUR -> BoundaryCyan
        ScoreFxKind.SIX -> BroadcastGold
        ScoreFxKind.WICKET -> SeamCrimson
        ScoreFxKind.RUN -> PitchEmerald
        ScoreFxKind.NONE -> Color.Transparent
    }
    val badge = when (activeKind) {
        ScoreFxKind.FOUR -> "FOUR  •  +4"
        ScoreFxKind.SIX -> "SIX!  •  +6"
        ScoreFxKind.WICKET -> "WICKET"
        else -> null
    }

    return ScoreFxState(
        kind = activeKind,
        scoreScale = scaleAnim.value,
        scoreShakeX = shakeAnim.value,
        pulseProgress = pulseAnim.value,
        tintAlpha = tintAnim.value,
        accentColor = accent,
        badgeText = badge,
        badgeVisible = badgeVisible
    )
}

/**
 * Soft radial wash + subtle crisp border glow + minimal 6-spark burst for SIXes.
 * Draws purely on Canvas/layer without triggering layout passes or looping.
 */
@Composable
fun ScoreboardCelebrationOverlay(
    fx: ScoreFxState,
    modifier: Modifier = Modifier
) {
    if (fx.kind == ScoreFxKind.NONE || fx.kind == ScoreFxKind.RUN) return
    val p = fx.pulseProgress
    if (p <= 0f || p >= 1f) return

    val glowAlpha = (1f - p) * when (fx.kind) {
        ScoreFxKind.SIX -> 0.34f
        ScoreFxKind.FOUR -> 0.28f
        ScoreFxKind.WICKET -> 0.26f
        else -> 0f
    }
    val borderAlpha = (1f - p) * 0.65f

    Box(
        modifier = modifier.border(
            width = 1.5.dp,
            color = fx.accentColor.copy(alpha = borderAlpha),
            shape = RoundedCornerShape(22.dp)
        )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val origin = Offset(size.width * 0.22f, size.height * 0.48f)
            val radius = size.maxDimension * (0.28f + p * 0.72f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        fx.accentColor.copy(alpha = glowAlpha),
                        Color.Transparent
                    ),
                    center = origin,
                    radius = radius
                ),
                radius = radius,
                center = origin
            )

            // Crisp minimal 6-dot spark burst strictly for SIX boundaries
            if (fx.kind == ScoreFxKind.SIX) {
                val burstAlpha = (1f - p) * 0.85f
                val dist = (14.dp.toPx()) + p * (48.dp.toPx())
                val dotRadius = (3.dp.toPx()) * (1f - p * 0.55f)
                for (i in 0 until 6) {
                    val angle = (-135.0 + i * 48.0) * PI / 180.0
                    val cx = origin.x + (cos(angle) * dist).toFloat()
                    val cy = origin.y + (sin(angle) * dist).toFloat()
                    drawCircle(
                        color = BroadcastGold.copy(alpha = burstAlpha),
                        radius = dotRadius,
                        center = Offset(cx, cy)
                    )
                }
            }
        }
    }
}

@Composable
fun ScoreCelebrationBadge(
    fx: ScoreFxState,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = fx.badgeVisible && fx.badgeText != null,
        enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.86f, animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)),
        exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.92f, animationSpec = tween(220)),
        modifier = modifier
    ) {
        val fg = when (fx.kind) {
            ScoreFxKind.SIX -> Color(0xFF211400)
            ScoreFxKind.FOUR -> Color(0xFF042630)
            ScoreFxKind.WICKET -> Color.White
            else -> MaterialTheme.colorScheme.onPrimary
        }
        Surface(
            color = fx.accentColor,
            shape = RoundedCornerShape(99.dp),
            shadowElevation = 2.dp
        ) {
            Text(
                text = fx.badgeText.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

fun Modifier.scoreCounterMotion(fx: ScoreFxState): Modifier =
    this.graphicsLayer {
        scaleX = fx.scoreScale
        scaleY = fx.scoreScale
        translationX = fx.scoreShakeX
    }
