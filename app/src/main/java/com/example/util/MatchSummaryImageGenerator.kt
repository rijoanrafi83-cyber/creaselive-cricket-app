package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CricketMatch
import com.example.data.model.InningsState
import com.example.data.model.MatchStatus
import com.example.data.model.MvpPlayer
import com.example.domain.CricketEngine
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * Generates an ICC/broadcast-grade PNG match summary poster image using Android Canvas
 * and shares it via FileProvider (zero storage permissions required).
 */
object MatchSummaryImageGenerator {

    private const val WIDTH = 1080
    private const val PAD = 48f

    fun generateBitmap(context: Context, match: CricketMatch): Bitmap {
        val snap = match.snapshot
        val inn1 = snap.innings1
        val inn2 = snap.innings2
        val mvp = CricketEngine.computeMvpLeaderboard(match).firstOrNull()

        val displayFont = runCatching { ResourcesCompat.getFont(context, R.font.barlow_condensed) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val bodyFont = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
            ?: Typeface.SANS_SERIF
        val monoFont = runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull()
            ?: Typeface.MONOSPACE

        val displayBold = Typeface.create(displayFont, Typeface.BOLD)
        val bodyRegular = Typeface.create(bodyFont, Typeface.NORMAL)
        val bodyBold = Typeface.create(bodyFont, Typeface.BOLD)
        val monoBold = Typeface.create(monoFont, Typeface.BOLD)

        // Compute dynamic height cleanly so both innings & MVP fit with generous breathing room
        val inn1Rows = max(inn1.batters.take(4).size, inn1.bowlers.take(3).size).coerceAtLeast(1)
        val inn1Height = 112 + inn1Rows * 46 + 44
        val inn2Height = if (inn2 != null) {
            val inn2Rows = max(inn2.batters.take(4).size, inn2.bowlers.take(3).size).coerceAtLeast(1)
            112 + inn2Rows * 46 + 44
        } else 0
        val mvpHeight = if (mvp != null) 168 else 0
        val totalHeight = (468 + 126 + (if (mvpHeight > 0) mvpHeight + 24 else 0) +
            inn1Height + 22 + (if (inn2Height > 0) inn2Height + 22 else 0) + 124 + 92)
            .coerceIn(1120, 2100)

        val bitmap = Bitmap.createBitmap(WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1) Deep Stadium Night Background with subtle radial floodlight glow & field arcs
        drawStadiumBackdrop(canvas, totalHeight.toFloat())

        // 2) Top Brand & Match Status Header
        var y = 44f
        drawTopBar(canvas, match, y, displayBold, bodyBold)
        y += 58f

        // 3) Match Title, Venue & Toss Info
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F8FB")
            typeface = displayBold
            textSize = 52f
        }
        val titleText = ellipsize(match.title.uppercase(Locale.getDefault()), titlePaint, WIDTH - PAD * 2)
        canvas.drawText(titleText, PAD, y + 44f, titlePaint)
        y += 58f

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9EB5C7")
            typeface = bodyRegular
            textSize = 24f
        }
        val tossDecisionLabel = match.tossDecision.lowercase(Locale.getDefault()).ifBlank { "bat" }
        val metaLine = buildString {
            append(match.venue.ifBlank { "International Ground" })
            if (match.tossWinner.isNotBlank()) {
                append("  •  Toss: ${match.tossWinner} chose to $tossDecisionLabel")
            }
        }
        canvas.drawText(ellipsize(metaLine, metaPaint, WIDTH - PAD * 2), PAD, y + 22f, metaPaint)
        y += 50f

        // 4) Side-by-Side VS Hero Scoreboard Cards
        val winningTeam = detectWinningTeam(match)
        drawTeamScoreHero(
            canvas = canvas,
            y = y,
            inn1 = inn1,
            inn2 = inn2,
            teamA = match.teamA,
            teamACode = match.teamACode,
            teamB = match.teamB,
            teamBCode = match.teamBCode,
            winningTeam = winningTeam,
            displayBold = displayBold,
            bodyBold = bodyBold,
            bodyRegular = bodyRegular,
            monoBold = monoBold
        )
        y += 238f

        // 5) Prominent Match Result Ribbon Banner
        drawResultBanner(canvas, y, match, displayBold, bodyBold)
        y += 108f

        // 6) Player of the Match (Man of the Match) Showcase Card
        if (mvp != null) {
            val isCompleted = match.statusEnum == MatchStatus.COMPLETED
            drawMvpCard(
                canvas = canvas,
                y = y,
                mvp = mvp,
                label = if (isCompleted) "PLAYER OF THE MATCH" else "CURRENT MVP • IMPACT LEADER",
                displayBold = displayBold,
                bodyBold = bodyBold,
                bodyRegular = bodyRegular,
                monoBold = monoBold
            )
            y += mvpHeight + 24f
        }

        // 7) Detailed Innings 1 Card
        val inn1Accent = com.example.domain.DlsAndSeries
            .parseColorHexOrNull(match.teamColorHexFor(inn1.battingTeam))?.toInt()
            ?: Color.parseColor("#10B981")
        drawInningsCard(
            canvas = canvas,
            y = y,
            height = inn1Height.toFloat(),
            inningsTitle = "1ST INNINGS",
            inn = inn1,
            accentColor = inn1Accent,
            displayBold = displayBold,
            bodyBold = bodyBold,
            bodyRegular = bodyRegular,
            monoBold = monoBold
        )
        y += inn1Height + 22f

        // 8) Detailed Innings 2 Card (if started)
        if (inn2 != null) {
            val inn2Accent = com.example.domain.DlsAndSeries
                .parseColorHexOrNull(match.teamColorHexFor(inn2.battingTeam))?.toInt()
                ?: Color.parseColor("#22D3EE")
            drawInningsCard(
                canvas = canvas,
                y = y,
                height = inn2Height.toFloat(),
                inningsTitle = "2ND INNINGS",
                inn = inn2,
                accentColor = inn2Accent,
                displayBold = displayBold,
                bodyBold = bodyBold,
                bodyRegular = bodyRegular,
                monoBold = monoBold
            )
            y += inn2Height + 22f
        }

        // 9) Match Summary Stats Strip (Total Boundaries, Wickets, Extras, Pitch/Umpires)
        drawStatsStrip(canvas, y, match, inn1, inn2, displayBold, bodyBold, bodyRegular)
        y += 120f

        // 10) Branded Footer Bar
        drawFooter(canvas, totalHeight.toFloat(), match, bodyBold, bodyRegular)

        return bitmap
    }

    private fun drawStadiumBackdrop(canvas: Canvas, h: Float) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, WIDTH.toFloat(), h,
                intArrayOf(
                    Color.parseColor("#050D14"),
                    Color.parseColor("#0C1C29"),
                    Color.parseColor("#091620"),
                    Color.parseColor("#050B11")
                ),
                floatArrayOf(0f, 0.32f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), h, bgPaint)

        // Subtle emerald floodlight glow top-left
        val leftGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                140f, 120f, 520f,
                Color.parseColor("#2A10B981"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(140f, 120f, 520f, leftGlow)

        // Subtle gold floodlight glow top-right
        val rightGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH - 120f, 200f, 460f,
                Color.parseColor("#26F59E0B"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(WIDTH - 120f, 200f, 460f, rightGlow)

        // Subtle bottom cyan ambient glow
        val bottomGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH / 2f, h - 180f, 520f,
                Color.parseColor("#1822D3EE"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(WIDTH / 2f, h - 180f, 520f, bottomGlow)

        // Faint geometric stadium oval arcs for broadcast texture
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#14FFFFFF")
        }
        canvas.drawCircle(WIDTH / 2f, 440f, 560f, arcPaint)
        canvas.drawCircle(WIDTH / 2f, 440f, 380f, arcPaint)

        // Subtle outer border frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#2A10B981")
        }
        canvas.drawRoundRect(RectF(18f, 18f, WIDTH - 18f, h - 18f), 34f, 34f, framePaint)
    }

    private fun drawTopBar(
        canvas: Canvas,
        match: CricketMatch,
        y: Float,
        displayBold: Typeface,
        bodyBold: Typeface
    ) {
        // Brand pill
        val brandRect = RectF(PAD, y, PAD + 250f, y + 46f)
        canvas.drawRoundRect(brandRect, 23f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F10B981")
        })
        canvas.drawRoundRect(brandRect, 23f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#8810B981")
        })
        canvas.drawCircle(PAD + 28f, y + 23f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
        })
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6EE7B7")
            typeface = displayBold
            textSize = 28f
            letterSpacing = 0.08f
        }
        canvas.drawText("CREASELIVE", PAD + 48f, y + 32f, brandPaint)

        // Right side: Format & Status pills
        val statusText = when (match.statusEnum) {
            MatchStatus.COMPLETED -> "FINAL RESULT"
            MatchStatus.INNINGS_BREAK -> "INNINGS BREAK"
            MatchStatus.LIVE -> "LIVE SCORE"
        }
        val statusColor = when (match.statusEnum) {
            MatchStatus.COMPLETED -> Color.parseColor("#F59E0B")
            MatchStatus.INNINGS_BREAK -> Color.parseColor("#22D3EE")
            MatchStatus.LIVE -> Color.parseColor("#EF4444")
        }

        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = statusColor
            typeface = bodyBold
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        val statusWidth = pillTextPaint.measureText(statusText) + 38f
        val statusRect = RectF(WIDTH - PAD - statusWidth, y + 2f, WIDTH - PAD, y + 44f)
        canvas.drawRoundRect(statusRect, 21f, 21f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, Color.red(statusColor), Color.green(statusColor), Color.blue(statusColor))
        })
        canvas.drawRoundRect(statusRect, 21f, 21f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(140, Color.red(statusColor), Color.green(statusColor), Color.blue(statusColor))
        })
        canvas.drawText(statusText, statusRect.centerX(), statusRect.centerY() + 7f, pillTextPaint)

        val fmtText = match.formatEnum.label
        val fmtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2ECF4")
            typeface = bodyBold
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        val fmtWidth = fmtPaint.measureText(fmtText) + 34f
        val fmtRect = RectF(statusRect.left - 14f - fmtWidth, y + 2f, statusRect.left - 14f, y + 44f)
        canvas.drawRoundRect(fmtRect, 21f, 21f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1FFFFFFF")
        })
        canvas.drawText(fmtText, fmtRect.centerX(), fmtRect.centerY() + 7f, fmtPaint)
    }

    private fun drawTeamScoreHero(
        canvas: Canvas,
        y: Float,
        inn1: InningsState,
        inn2: InningsState?,
        teamA: String,
        teamACode: String,
        teamB: String,
        teamBCode: String,
        winningTeam: String?,
        displayBold: Typeface,
        bodyBold: Typeface,
        bodyRegular: Typeface,
        monoBold: Typeface
    ) {
        val gap = 22f
        val cardW = (WIDTH - PAD * 2 - gap) / 2f
        val cardH = 216f

        val leftName = inn1.battingTeam
        val leftCode = inn1.battingCode
        val leftScore = "${inn1.runs}/${inn1.wickets}"
        val leftOvers = "(${inn1.oversText} ov)"
        val leftCrr = "RR ${"%.2f".format(inn1.currentRunRate)}"
        val leftWon = winningTeam != null && winningTeam.equals(leftName, ignoreCase = true)

        val rightName = inn2?.battingTeam ?: if (inn1.battingTeam == teamA) teamB else teamA
        val rightCode = inn2?.battingCode ?: if (inn1.battingCode == teamACode) teamBCode else teamACode
        val rightScore = if (inn2 != null) "${inn2.runs}/${inn2.wickets}" else "—"
        val rightOvers = if (inn2 != null) "(${inn2.oversText} ov)" else "Yet to bat"
        val rightCrr = if (inn2 != null) "RR ${"%.2f".format(inn2.currentRunRate)}" else ""
        val rightWon = winningTeam != null && winningTeam.equals(rightName, ignoreCase = true)

        drawSingleHeroCard(
            canvas = canvas,
            rect = RectF(PAD, y, PAD + cardW, y + cardH),
            teamCode = leftCode,
            teamName = leftName,
            score = leftScore,
            overs = leftOvers,
            runRate = leftCrr,
            isWinner = leftWon,
            badgeColor = Color.parseColor("#10B981"),
            displayBold = displayBold,
            bodyBold = bodyBold,
            bodyRegular = bodyRegular,
            monoBold = monoBold
        )
        drawSingleHeroCard(
            canvas = canvas,
            rect = RectF(PAD + cardW + gap, y, WIDTH - PAD, y + cardH),
            teamCode = rightCode,
            teamName = rightName,
            score = rightScore,
            overs = rightOvers,
            runRate = rightCrr,
            isWinner = rightWon,
            badgeColor = Color.parseColor("#22D3EE"),
            displayBold = displayBold,
            bodyBold = bodyBold,
            bodyRegular = bodyRegular,
            monoBold = monoBold
        )

        // Floating center "VS" emblem
        val vsX = WIDTH / 2f
        val vsY = y + cardH / 2f
        canvas.drawCircle(vsX, vsY, 27f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B1824")
        })
        canvas.drawCircle(vsX, vsY, 27f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#F59E0B")
        })
        canvas.drawText("VS", vsX, vsY + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCD34D")
            typeface = displayBold
            textSize = 24f
            textAlign = Paint.Align.CENTER
        })
    }

    private fun drawSingleHeroCard(
        canvas: Canvas,
        rect: RectF,
        teamCode: String,
        teamName: String,
        score: String,
        overs: String,
        runRate: String,
        isWinner: Boolean,
        badgeColor: Int,
        displayBold: Typeface,
        bodyBold: Typeface,
        bodyRegular: Typeface,
        monoBold: Typeface
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                if (isWinner) Color.parseColor("#28F59E0B") else Color.parseColor("#FF102230"),
                if (isWinner) Color.parseColor("#FF152734") else Color.parseColor("#FF0B1822"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 26f, 26f, bgPaint)
        canvas.drawRoundRect(rect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (isWinner) 3.5f else 1.8f
            color = if (isWinner) Color.parseColor("#F59E0B") else Color.parseColor("#29FFFFFF")
        })

        // Team monogram badge circle
        val cx = rect.left + 50f
        val cy = rect.top + 50f
        canvas.drawCircle(cx, cy, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor))
        })
        canvas.drawCircle(cx, cy, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = badgeColor
        })
        canvas.drawText(teamCode.take(3).uppercase(Locale.getDefault()), cx, cy + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = displayBold
            textSize = 26f
            textAlign = Paint.Align.CENTER
        })

        // Winner crown tag
        if (isWinner) {
            val winRect = RectF(rect.right - 122f, rect.top + 18f, rect.right - 18f, rect.top + 48f)
            canvas.drawRoundRect(winRect, 15f, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F59E0B")
            })
            canvas.drawText("★ WINNER", winRect.centerX(), winRect.centerY() + 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1B1100")
                typeface = bodyBold
                textSize = 15f
                textAlign = Paint.Align.CENTER
            })
        }

        // Team full name (reserves space for the winner badge when shown)
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8F1F7")
            typeface = bodyBold
            textSize = 24f
        }
        val reservedRight = if (isWinner) 136f else 22f
        val maxNameWidth = (rect.width() - 92f - reservedRight).coerceAtLeast(40f)
        canvas.drawText(
            ellipsize(teamName.uppercase(Locale.getDefault()), namePaint, maxNameWidth),
            rect.left + 92f,
            cy + 9f,
            namePaint
        )

        // Big broadcast score (shrinks if wide so it never overflows card)
        val scorePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWinner) Color.parseColor("#FDE68A") else Color.WHITE
            typeface = displayBold
            textSize = 72f
        }
        val maxScoreWidth = rect.width() - 52f
        while (scorePaint.textSize > 42f && scorePaint.measureText(score) > maxScoreWidth) {
            scorePaint.textSize -= 4f
        }
        canvas.drawText(ellipsize(score, scorePaint, maxScoreWidth), rect.left + 26f, rect.top + 158f, scorePaint)

        // Overs & CRR footer line
        val rrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeColor
            typeface = monoBold
            textSize = 20f
            textAlign = Paint.Align.RIGHT
        }
        val rrWidth = if (runRate.isNotBlank()) rrPaint.measureText(runRate) + 14f else 0f
        val oversPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9EB5C7")
            typeface = bodyRegular
            textSize = 22f
        }
        canvas.drawText(
            ellipsize(overs, oversPaint, (rect.width() - 52f - rrWidth).coerceAtLeast(60f)),
            rect.left + 26f,
            rect.top + 194f,
            oversPaint
        )
        if (runRate.isNotBlank()) {
            canvas.drawText(runRate, rect.right - 26f, rect.top + 194f, rrPaint)
        }
    }

    private fun drawResultBanner(
        canvas: Canvas,
        y: Float,
        match: CricketMatch,
        displayBold: Typeface,
        bodyBold: Typeface
    ) {
        val rect = RectF(PAD, y, WIDTH - PAD, y + 86f)
        val isCompleted = match.statusEnum == MatchStatus.COMPLETED
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                if (isCompleted) Color.parseColor("#FF059669") else Color.parseColor("#FF0E7490"),
                if (isCompleted) Color.parseColor("#FFB45309") else Color.parseColor("#FF047857"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 22f, 22f, bannerPaint)
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#55FFFFFF")
        })

        val resPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = displayBold
            textSize = 38f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
        }
        val text = match.resultText.ifBlank { match.statusEnum.label }.uppercase(Locale.getDefault())
        val finalStr = if (isCompleted) "🏆  $text" else text
        canvas.drawText(ellipsize(finalStr, resPaint, rect.width() - 48f), rect.centerX(), rect.centerY() + 13f, resPaint)

        // Subtle label if needed is already baked inside banner
        @Suppress("UNUSED_VARIABLE")
        val unused = bodyBold
    }

    private fun drawMvpCard(
        canvas: Canvas,
        y: Float,
        mvp: MvpPlayer,
        label: String,
        displayBold: Typeface,
        bodyBold: Typeface,
        bodyRegular: Typeface,
        monoBold: Typeface
    ) {
        val rect = RectF(PAD, y, WIDTH - PAD, y + 160f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.parseColor("#33F59E0B"),
                Color.parseColor("#FF14222D"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 24f, 24f, bg)
        canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#B3F59E0B")
        })

        // Gold trophy circle on left
        val cx = rect.left + 72f
        val cy = rect.centerY()
        canvas.drawCircle(cx, cy, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2EF59E0B")
        })
        canvas.drawCircle(cx, cy, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#F59E0B")
        })
        drawTrophyIcon(canvas, cx, cy, Color.parseColor("#FCD34D"))

        // Labels
        canvas.drawText(label, rect.left + 142f, rect.top + 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCD34D")
            typeface = bodyBold
            textSize = 19f
            letterSpacing = 0.08f
        })

        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = displayBold
            textSize = 48f
        }
        canvas.drawText(
            ellipsize("${mvp.name} (${mvp.teamCode})", namePaint, rect.width() - 340f),
            rect.left + 142f,
            rect.top + 100f,
            namePaint
        )

        val summaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CFE0EC")
            typeface = bodyRegular
            textSize = 23f
        }
        canvas.drawText(
            ellipsize(mvp.summary, summaryPaint, rect.width() - 340f),
            rect.left + 142f,
            rect.top + 136f,
            summaryPaint
        )

        // Right-aligned Impact Points badge
        val ptsRect = RectF(rect.right - 166f, rect.top + 42f, rect.right - 28f, rect.top + 118f)
        canvas.drawRoundRect(ptsRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#26F59E0B")
        })
        canvas.drawText("${"%.0f".format(mvp.points)}", ptsRect.centerX(), ptsRect.top + 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE68A")
            typeface = monoBold
            textSize = 34f
            textAlign = Paint.Align.CENTER
        })
        canvas.drawText("IMPACT PTS", ptsRect.centerX(), ptsRect.top + 66f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCD34D")
            typeface = bodyBold
            textSize = 13f
            textAlign = Paint.Align.CENTER
        })
    }

    private fun drawTrophyIcon(canvas: Canvas, cx: Float, cy: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        // Cup bowl
        val cup = Path().apply {
            moveTo(cx - 18f, cy - 18f)
            lineTo(cx + 18f, cy - 18f)
            lineTo(cx + 13f, cy + 2f)
            quadTo(cx, cy + 12f, cx - 13f, cy + 2f)
            close()
        }
        canvas.drawPath(cup, p)
        // Stem & base
        canvas.drawRect(cx - 4f, cy + 6f, cx + 4f, cy + 16f, p)
        canvas.drawRoundRect(RectF(cx - 14f, cy + 16f, cx + 14f, cy + 23f), 3f, 3f, p)
        // Handles
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        }
        canvas.drawArc(RectF(cx - 28f, cy - 14f, cx - 12f, cy + 2f), 90f, 180f, false, stroke)
        canvas.drawArc(RectF(cx + 12f, cy - 14f, cx + 28f, cy + 2f), -90f, 180f, false, stroke)
    }

    private fun drawInningsCard(
        canvas: Canvas,
        y: Float,
        height: Float,
        inningsTitle: String,
        inn: InningsState,
        accentColor: Int,
        displayBold: Typeface,
        bodyBold: Typeface,
        bodyRegular: Typeface,
        monoBold: Typeface
    ) {
        val rect = RectF(PAD, y, WIDTH - PAD, y + height)
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF0F1F2C")
        })
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = Color.parseColor("#24FFFFFF")
        })

        // Colored left accent stripe
        canvas.drawRoundRect(RectF(rect.left + 12f, rect.top + 18f, rect.left + 20f, rect.top + 64f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
        })

        // Header line (measure right score first to ellipsize left title without overlap)
        val rightScoreText = "${inn.runs}/${inn.wickets}  (${inn.oversText} ov)"
        val rightScorePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            typeface = displayBold
            textSize = 35f
            textAlign = Paint.Align.RIGHT
        }
        val rightScoreWidth = rightScorePaint.measureText(rightScoreText)
        val leftHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = displayBold
            textSize = 33f
        }
        val maxTitleWidth = (rect.width() - 60f - rightScoreWidth - 24f).coerceAtLeast(80f)
        canvas.drawText(
            ellipsize("$inningsTitle  •  ${inn.battingTeam.uppercase(Locale.getDefault())}", leftHeaderPaint, maxTitleWidth),
            rect.left + 34f,
            rect.top + 48f,
            leftHeaderPaint
        )
        canvas.drawText(rightScoreText, rect.right - 26f, rect.top + 48f, rightScorePaint)

        // Divider
        canvas.drawLine(rect.left + 26f, rect.top + 70f, rect.right - 26f, rect.top + 70f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22FFFFFF")
            strokeWidth = 1.5f
        })

        val midX = rect.centerX() + 18f
        val leftStart = rect.left + 28f
        val leftRight = midX - 28f
        val rightStart = midX + 20f
        val rightRight = rect.right - 28f

        // Vertical column divider
        canvas.drawLine(midX, rect.top + 84f, midX, rect.bottom - 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18FFFFFF")
            strokeWidth = 1.5f
        })

        // Column headers
        val colHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7D9BB0")
            typeface = bodyBold
            textSize = 17f
            letterSpacing = 0.06f
        }
        canvas.drawText("TOP BATTERS", leftStart, rect.top + 96f, colHeader)
        canvas.drawText("R (B)", leftRight, rect.top + 96f, Paint(colHeader).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("TOP BOWLERS", rightStart, rect.top + 96f, colHeader)
        canvas.drawText("W-R (OV)", rightRight, rect.top + 96f, Paint(colHeader).apply { textAlign = Paint.Align.RIGHT })

        val topBatters = inn.batters
            .sortedWith(compareByDescending<com.example.data.model.BatterStat> { it.runs }.thenBy { it.balls })
            .take(4)
        val topBowlers = inn.bowlers
            .sortedWith(compareByDescending<com.example.data.model.BowlerStat> { it.wickets }.thenBy { it.runsConceded })
            .take(3)

        val playerNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6F0F7")
            typeface = bodyRegular
            textSize = 22f
        }
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = monoBold
            textSize = 21f
            textAlign = Paint.Align.RIGHT
        }
        val statSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8FA9BC")
            typeface = bodyRegular
            textSize = 16f
        }

        var rowY = rect.top + 132f
        if (topBatters.isEmpty()) {
            canvas.drawText("No batters logged", leftStart, rowY, statSubPaint)
        } else {
            topBatters.forEach { b ->
                val star = if (!b.isOut && (b.name == inn.strikerName || b.name == inn.nonStrikerName)) "*" else ""
                canvas.drawText(ellipsize("${b.name}$star", playerNamePaint, (leftRight - leftStart) - 116f), leftStart, rowY, playerNamePaint)
                canvas.drawText("${b.runs} (${b.balls})", leftRight, rowY, statValPaint)
                canvas.drawText("${b.fours}×4  ${b.sixes}×6  SR ${"%.0f".format(b.strikeRate)}", leftStart, rowY + 18f, statSubPaint)
                rowY += 46f
            }
        }

        var bwY = rect.top + 132f
        if (topBowlers.isEmpty()) {
            canvas.drawText("No bowlers logged", rightStart, bwY, statSubPaint)
        } else {
            topBowlers.forEach { bw ->
                canvas.drawText(ellipsize(bw.name, playerNamePaint, (rightRight - rightStart) - 146f), rightStart, bwY, playerNamePaint)
                canvas.drawText("${bw.wickets}-${bw.runsConceded} (${bw.oversText})", rightRight, bwY, Paint(statValPaint).apply {
                    color = if (bw.wickets > 0) Color.parseColor("#FCA5A5") else Color.WHITE
                })
                canvas.drawText("Econ ${"%.1f".format(bw.economy)}  •  M ${bw.maidens}", rightStart, bwY + 18f, statSubPaint)
                bwY += 46f
            }
        }

        // Bottom Extras & FOW line inside innings card
        canvas.drawLine(rect.left + 26f, rect.bottom - 40f, rect.right - 26f, rect.bottom - 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18FFFFFF")
            strokeWidth = 1.2f
        })
        val extrasLine = "Extras: ${inn.extrasTotal}  (wd ${inn.wides}, nb ${inn.noBalls}, b ${inn.byes}, lb ${inn.legByes}, pen ${inn.penalties})   •   CRR ${"%.2f".format(inn.currentRunRate)}"
        canvas.drawText(extrasLine, rect.left + 28f, rect.bottom - 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9EB5C7")
            typeface = bodyRegular
            textSize = 18f
        })
    }

    private fun drawStatsStrip(
        canvas: Canvas,
        y: Float,
        match: CricketMatch,
        inn1: InningsState,
        inn2: InningsState?,
        displayBold: Typeface,
        bodyBold: Typeface,
        bodyRegular: Typeface
    ) {
        val allBatters = inn1.batters + (inn2?.batters ?: emptyList())
        val totalFours = allBatters.sumOf { it.fours }
        val totalSixes = allBatters.sumOf { it.sixes }
        val totalWickets = inn1.wickets + (inn2?.wickets ?: 0)
        val totalExtras = inn1.extrasTotal + (inn2?.extrasTotal ?: 0)
        val totalRuns = inn1.runs + (inn2?.runs ?: 0)

        val stats = listOf(
            "TOTAL RUNS" to "$totalRuns",
            "WICKETS" to "$totalWickets",
            "FOURS" to "$totalFours",
            "SIXES" to "$totalSixes",
            "EXTRAS" to "$totalExtras"
        )
        val gap = 14f
        val tileW = (WIDTH - PAD * 2 - gap * (stats.size - 1)) / stats.size
        val tileH = 98f

        stats.forEachIndexed { idx, (label, value) ->
            val left = PAD + idx * (tileW + gap)
            val r = RectF(left, y, left + tileW, y + tileH)
            canvas.drawRoundRect(r, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF0F1F2C")
            })
            canvas.drawRoundRect(r, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                color = Color.parseColor("#24FFFFFF")
            })
            canvas.drawText(value, r.centerX(), r.top + 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when (label) {
                    "SIXES" -> Color.parseColor("#FCD34D")
                    "FOURS" -> Color.parseColor("#22D3EE")
                    "WICKETS" -> Color.parseColor("#FCA5A5")
                    else -> Color.parseColor("#6EE7B7")
                }
                typeface = displayBold
                textSize = 40f
                textAlign = Paint.Align.CENTER
            })
            canvas.drawText(label, r.centerX(), r.top + 80f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8FA9BC")
                typeface = bodyBold
                textSize = 14f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.05f
            })
        }

        @Suppress("UNUSED_VARIABLE")
        val unused = Pair(match, bodyRegular)
    }

    private fun drawFooter(
        canvas: Canvas,
        totalHeight: Float,
        match: CricketMatch,
        bodyBold: Typeface,
        bodyRegular: Typeface
    ) {
        val fy = totalHeight - 54f
        canvas.drawLine(PAD, fy - 24f, WIDTH - PAD, fy - 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1FFFFFFF")
            strokeWidth = 1.5f
        })
        val contentWidth = WIDTH - PAD * 2
        val dateStr = SimpleDateFormat("dd MMM yyyy  •  hh:mm a", Locale.getDefault()).format(Date())
        val umpiresNote = match.snapshot.umpires.takeIf { it.isNotBlank() }?.let { "Umpires: $it  •  " }.orEmpty()
        val rightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B879B")
            typeface = bodyRegular
            textSize = 18f
            textAlign = Paint.Align.RIGHT
        }
        val rightText = ellipsize("$umpiresNote$dateStr", rightPaint, contentWidth * 0.54f)
        val rightWidth = rightPaint.measureText(rightText)

        val leftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8FA9BC")
            typeface = bodyBold
            textSize = 19f
        }
        val leftMaxW = (contentWidth - rightWidth - 24f).coerceAtLeast(120f)
        canvas.drawText(
            ellipsize("Scored live with CreaseLive  •  MCC International Rules", leftPaint, leftMaxW),
            PAD,
            fy + 6f,
            leftPaint
        )
        canvas.drawText(rightText, WIDTH - PAD, fy + 6f, rightPaint)
    }

    private fun detectWinningTeam(match: CricketMatch): String? {
        if (match.statusEnum != MatchStatus.COMPLETED) return null
        val result = match.resultText
        if (result.contains("Tied", ignoreCase = true) || result.contains("No Result", ignoreCase = true)) return null
        val snap = match.snapshot
        val inn1 = snap.innings1
        val inn2 = snap.innings2 ?: return null
        val target = match.target.toInt()
        return when {
            target > 0 && inn2.runs >= target -> inn2.battingTeam
            target > 0 && inn2.runs < target - 1 -> inn1.battingTeam
            result.startsWith(match.teamA, ignoreCase = true) -> match.teamA
            result.startsWith(match.teamB, ignoreCase = true) -> match.teamB
            else -> null
        }
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    fun prepareShareIntent(context: Context, match: CricketMatch, bitmap: Bitmap): Intent? {
        return try {
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val safeName = match.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "match" }
            val file = File(dir, "creaselive_${safeName}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, match.title)
                putExtra(Intent.EXTRA_TEXT, CricketEngine.formatShareSummary(match))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun shareImage(context: Context, match: CricketMatch, bitmap: Bitmap): Boolean {
        val intent = prepareShareIntent(context, match, bitmap) ?: return false
        return try {
            context.startActivity(Intent.createChooser(intent, "Share Match Summary Image"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveImageToGallery(context: Context, match: CricketMatch, bitmap: Bitmap): Boolean {
        return try {
            val safeName = match.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "match" }
            val fileName = "CreaseLive_${safeName}_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CreaseLive")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                try {
                    val wrote = resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: false
                    if (!wrote) {
                        resolver.delete(uri, null, null)
                        return false
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                } catch (_: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    false
                }
            } else {
                @Suppress("DEPRECATION")
                val picturesDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "CreaseLive"
                ).apply { mkdirs() }
                val file = File(picturesDir, fileName)
                val wrote = FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (wrote) {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(file.absolutePath),
                        arrayOf("image/png"),
                        null
                    )
                }
                wrote
            }
        } catch (_: Exception) {
            false
        }
    }
}
