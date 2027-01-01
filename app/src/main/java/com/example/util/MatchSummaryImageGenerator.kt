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
import com.example.domain.DlsAndSeries
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class PosterTheme(val label: String) {
    BROADCAST_DARK("Broadcast Dark"),
    EDITORIAL_LIGHT("Editorial Light"),
    TEAM_DUEL("Team Duel"),
    ROYAL_GOLD("Royal Gold")
}

enum class PosterRatio(val label: String) {
    PORTRAIT("4:5 Full"),
    SQUARE("1:1 Square")
}

data class SharePosterOptions(
    val theme: PosterTheme = PosterTheme.BROADCAST_DARK,
    val ratio: PosterRatio = PosterRatio.PORTRAIT,
    val showVenueAndToss: Boolean = true,
    val showMvp: Boolean = true,
    val showTopBatters: Boolean = true,
    val showTopBowlers: Boolean = true,
    val showStatsStrip: Boolean = true,
    val customTagline: String = ""
)

private data class PosterPalette(
    val bgTop: Int,
    val bgMid: Int,
    val bgBot: Int,
    val glowLeft: Int,
    val glowRight: Int,
    val frame: Int,
    val cardBg: Int,
    val cardStroke: Int,
    val divider: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val accentA: Int,
    val accentB: Int,
    val brandPillBg: Int,
    val brandPillStroke: Int,
    val brandText: Int,
    val gold: Int,
    val goldSoft: Int,
    val goldText: Int,
    val bannerStart: Int,
    val bannerEnd: Int,
    val bannerText: Int,
    val isLight: Boolean
)

/**
 * Generates customizable, broadcast-grade PNG match summary poster images using Android Canvas
 * and shares them via FileProvider (zero storage permissions required).
 */
object MatchSummaryImageGenerator {

    private const val WIDTH = 1080
    private const val PAD = 48f

    private fun resolvePalette(match: CricketMatch, options: SharePosterOptions): PosterPalette {
        val inn1 = match.snapshot.innings1
        val inn2 = match.snapshot.innings2
        val rawColorA = DlsAndSeries.parseColorHexOrNull(match.teamColorHexFor(inn1.battingTeam))?.toInt()
            ?: Color.parseColor("#10B981")
        val teamBName = inn2?.battingTeam ?: if (inn1.battingTeam == match.teamA) match.teamB else match.teamA
        val rawColorB = DlsAndSeries.parseColorHexOrNull(match.teamColorHexFor(teamBName))?.toInt()
            ?: Color.parseColor("#22D3EE")

        return when (options.theme) {
            PosterTheme.BROADCAST_DARK -> PosterPalette(
                bgTop = Color.parseColor("#050D14"),
                bgMid = Color.parseColor("#0C1C29"),
                bgBot = Color.parseColor("#050B11"),
                glowLeft = Color.parseColor("#2E10B981"),
                glowRight = Color.parseColor("#26F59E0B"),
                frame = Color.parseColor("#3310B981"),
                cardBg = Color.parseColor("#F00F1F2C"),
                cardStroke = Color.parseColor("#28FFFFFF"),
                divider = Color.parseColor("#22FFFFFF"),
                textPrimary = Color.parseColor("#F4F8FB"),
                textSecondary = Color.parseColor("#CFE0EC"),
                textMuted = Color.parseColor("#8FA9BC"),
                accentA = rawColorA,
                accentB = rawColorB,
                brandPillBg = Color.parseColor("#2010B981"),
                brandPillStroke = Color.parseColor("#8810B981"),
                brandText = Color.parseColor("#6EE7B7"),
                gold = Color.parseColor("#F59E0B"),
                goldSoft = Color.parseColor("#2BF59E0B"),
                goldText = Color.parseColor("#FCD34D"),
                bannerStart = Color.parseColor("#FF059669"),
                bannerEnd = Color.parseColor("#FFB45309"),
                bannerText = Color.WHITE,
                isLight = false
            )

            PosterTheme.EDITORIAL_LIGHT -> PosterPalette(
                bgTop = Color.parseColor("#F7F9F8"),
                bgMid = Color.parseColor("#EFF4F2"),
                bgBot = Color.parseColor("#E6ECE9"),
                glowLeft = Color.parseColor("#180F6E56"),
                glowRight = Color.parseColor("#18D97706"),
                frame = Color.parseColor("#440F6E56"),
                cardBg = Color.parseColor("#FFFFFFFF"),
                cardStroke = Color.parseColor("#1E0F172A"),
                divider = Color.parseColor("#180F172A"),
                textPrimary = Color.parseColor("#0F1B24"),
                textSecondary = Color.parseColor("#334155"),
                textMuted = Color.parseColor("#64748B"),
                accentA = Color.parseColor("#0F6E56"),
                accentB = Color.parseColor("#0369A1"),
                brandPillBg = Color.parseColor("#180F6E56"),
                brandPillStroke = Color.parseColor("#800F6E56"),
                brandText = Color.parseColor("#0F6E56"),
                gold = Color.parseColor("#D97706"),
                goldSoft = Color.parseColor("#1AD97706"),
                goldText = Color.parseColor("#B45309"),
                bannerStart = Color.parseColor("#FF0F6E56"),
                bannerEnd = Color.parseColor("#FF0D9488"),
                bannerText = Color.WHITE,
                isLight = true
            )

            PosterTheme.TEAM_DUEL -> PosterPalette(
                bgTop = blendColor(Color.parseColor("#081018"), rawColorA, 0.42f),
                bgMid = Color.parseColor("#0B1622"),
                bgBot = blendColor(Color.parseColor("#081018"), rawColorB, 0.42f),
                glowLeft = withAlpha(rawColorA, 82),
                glowRight = withAlpha(rawColorB, 82),
                frame = withAlpha(rawColorA, 120),
                cardBg = Color.parseColor("#DC0B1722"),
                cardStroke = Color.parseColor("#36FFFFFF"),
                divider = Color.parseColor("#2AFFFFFF"),
                textPrimary = Color.WHITE,
                textSecondary = Color.parseColor("#E2EDF6"),
                textMuted = Color.parseColor("#A9C0D1"),
                accentA = rawColorA,
                accentB = rawColorB,
                brandPillBg = withAlpha(Color.WHITE, 28),
                brandPillStroke = withAlpha(Color.WHITE, 110),
                brandText = Color.WHITE,
                gold = Color.parseColor("#FBBF24"),
                goldSoft = Color.parseColor("#2EFBBF24"),
                goldText = Color.parseColor("#FDE68A"),
                bannerStart = withAlpha(rawColorA, 255),
                bannerEnd = withAlpha(rawColorB, 255),
                bannerText = Color.WHITE,
                isLight = false
            )

            PosterTheme.ROYAL_GOLD -> PosterPalette(
                bgTop = Color.parseColor("#0E0C08"),
                bgMid = Color.parseColor("#1B160C"),
                bgBot = Color.parseColor("#0A0906"),
                glowLeft = Color.parseColor("#34D97706"),
                glowRight = Color.parseColor("#2CFBBF24"),
                frame = Color.parseColor("#88F59E0B"),
                cardBg = Color.parseColor("#EC18140E"),
                cardStroke = Color.parseColor("#4DF59E0B"),
                divider = Color.parseColor("#33F59E0B"),
                textPrimary = Color.parseColor("#FEF3C7"),
                textSecondary = Color.parseColor("#EDE0C4"),
                textMuted = Color.parseColor("#BBA77C"),
                accentA = Color.parseColor("#FBBF24"),
                accentB = Color.parseColor("#D97706"),
                brandPillBg = Color.parseColor("#2BF59E0B"),
                brandPillStroke = Color.parseColor("#AAFBBF24"),
                brandText = Color.parseColor("#FDE68A"),
                gold = Color.parseColor("#FBBF24"),
                goldSoft = Color.parseColor("#33FBBF24"),
                goldText = Color.parseColor("#FDE68A"),
                bannerStart = Color.parseColor("#FFB45309"),
                bannerEnd = Color.parseColor("#FFD97706"),
                bannerText = Color.parseColor("#180F00"),
                isLight = false
            )
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun blendColor(a: Int, b: Int, ratio: Float): Int {
        val inv = 1f - ratio
        return Color.rgb(
            (Color.red(a) * inv + Color.red(b) * ratio).toInt().coerceIn(0, 255),
            (Color.green(a) * inv + Color.green(b) * ratio).toInt().coerceIn(0, 255),
            (Color.blue(a) * inv + Color.blue(b) * ratio).toInt().coerceIn(0, 255)
        )
    }

    fun generateBitmap(
        context: Context,
        match: CricketMatch,
        options: SharePosterOptions = SharePosterOptions()
    ): Bitmap {
        val snap = match.snapshot
        val inn1 = snap.innings1
        val inn2 = snap.innings2
        val mvp = if (options.showMvp) CricketEngine.computeMvpLeaderboard(match).firstOrNull() else null
        val palette = resolvePalette(match, options)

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

        val showInningsDetails = options.showTopBatters || options.showTopBowlers
        val isSquare = options.ratio == PosterRatio.SQUARE
        val maxBat = if (isSquare) 2 else 4
        val maxBowl = if (isSquare) 2 else 3

        val tagline = options.customTagline.trim()
        val taglineHeight = if (tagline.isNotBlank()) 44 else 0
        val metaHeight = if (options.showVenueAndToss) 46 else 14
        val mvpHeight = if (mvp != null) (if (isSquare) 136 else 156) else 0

        val inn1Rows = if (showInningsDetails) {
            val b = if (options.showTopBatters) inn1.batters.take(maxBat).size else 0
            val w = if (options.showTopBowlers) inn1.bowlers.take(maxBowl).size else 0
            max(b, w).coerceAtLeast(1)
        } else 0
        val inn1Height = if (showInningsDetails) 110 + inn1Rows * 46 + 42 else 0

        val inn2Height = if (inn2 != null && showInningsDetails) {
            val b = if (options.showTopBatters) inn2.batters.take(maxBat).size else 0
            val w = if (options.showTopBowlers) inn2.bowlers.take(maxBowl).size else 0
            110 + max(b, w).coerceAtLeast(1) * 46 + 42
        } else 0

        val statsHeight = if (options.showStatsStrip) 118 else 0

        val neededHeight = 44 + 56 + taglineHeight + 56 + metaHeight + 236 + 108 +
            (if (mvpHeight > 0) mvpHeight + 22 else 0) +
            (if (inn1Height > 0) inn1Height + 20 else 0) +
            (if (inn2Height > 0) inn2Height + 20 else 0) +
            statsHeight + 86

        val totalHeight = if (isSquare) {
            max(WIDTH, neededHeight).coerceIn(1080, 1480)
        } else {
            neededHeight.coerceIn(1240, 2200)
        }

        val bitmap = Bitmap.createBitmap(WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1) Theme backdrop with geometric stadium arcs & border frame
        drawBackdrop(canvas, totalHeight.toFloat(), palette, options.theme)

        var y = 44f
        drawTopBar(canvas, match, y, palette, displayBold, bodyBold)
        y += 56f

        if (tagline.isNotBlank()) {
            val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.goldText
                typeface = bodyBold
                textSize = 22f
                letterSpacing = 0.08f
            }
            canvas.drawText(
                ellipsize("★ ${tagline.uppercase(Locale.getDefault())}", tagPaint, WIDTH - PAD * 2),
                PAD, y + 26f, tagPaint
            )
            y += taglineHeight.toFloat()
        }

        // Title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = displayBold
            textSize = 54f
        }
        canvas.drawText(
            ellipsize(match.title.uppercase(Locale.getDefault()), titlePaint, WIDTH - PAD * 2),
            PAD, y + 46f, titlePaint
        )
        y += 56f

        if (options.showVenueAndToss) {
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textMuted
                typeface = bodyRegular
                textSize = 23f
            }
            val tossDecisionLabel = match.tossDecision.lowercase(Locale.getDefault()).ifBlank { "bat" }
            val metaLine = buildString {
                append(match.venue.ifBlank { "International Ground" })
                if (match.tossWinner.isNotBlank()) {
                    append("  •  Toss: ${match.tossWinner} chose to $tossDecisionLabel")
                }
            }
            canvas.drawText(ellipsize(metaLine, metaPaint, WIDTH - PAD * 2), PAD, y + 22f, metaPaint)
            y += 46f
        } else {
            y += 14f
        }

        // VS Hero Cards
        val winningTeam = detectWinningTeam(match)
        drawTeamScoreHero(
            canvas, y, inn1, inn2,
            match.teamA, match.teamACode, match.teamB, match.teamBCode,
            winningTeam, palette, displayBold, bodyBold, bodyRegular, monoBold
        )
        y += 236f

        // Result Banner
        drawResultBanner(canvas, y, match, palette, displayBold)
        y += 108f

        // MVP Showcase
        if (mvp != null) {
            val isCompleted = match.statusEnum == MatchStatus.COMPLETED
            drawMvpCard(
                canvas, y, mvpHeight.toFloat(), mvp,
                if (isCompleted) "PLAYER OF THE MATCH" else "CURRENT MVP • IMPACT LEADER",
                palette, displayBold, bodyBold, bodyRegular, monoBold
            )
            y += mvpHeight + 22f
        }

        // Innings breakdown cards
        if (showInningsDetails) {
            drawInningsCard(
                canvas, y, inn1Height.toFloat(), "1ST INNINGS", inn1, palette.accentA,
                palette, options.showTopBatters, options.showTopBowlers, maxBat, maxBowl,
                displayBold, bodyBold, bodyRegular, monoBold
            )
            y += inn1Height + 20f

            if (inn2 != null) {
                drawInningsCard(
                    canvas, y, inn2Height.toFloat(), "2ND INNINGS", inn2, palette.accentB,
                    palette, options.showTopBatters, options.showTopBowlers, maxBat, maxBowl,
                    displayBold, bodyBold, bodyRegular, monoBold
                )
                y += inn2Height + 20f
            }
        }

        // Stats Strip
        if (options.showStatsStrip) {
            drawStatsStrip(canvas, y, inn1, inn2, palette, displayBold, bodyBold)
        }

        // Footer
        drawFooter(canvas, totalHeight.toFloat(), match, palette, bodyBold, bodyRegular)

        return bitmap
    }

    private fun drawBackdrop(canvas: Canvas, h: Float, p: PosterPalette, theme: PosterTheme) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (theme == PosterTheme.TEAM_DUEL) {
                LinearGradient(0f, 0f, WIDTH.toFloat(), h, intArrayOf(p.bgTop, p.bgMid, p.bgBot), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            } else {
                LinearGradient(0f, 0f, WIDTH.toFloat(), h, intArrayOf(p.bgTop, p.bgMid, p.bgBot), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            }
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), h, bgPaint)

        // Dual ambient glows
        canvas.drawCircle(140f, 130f, 520f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(140f, 130f, 520f, p.glowLeft, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        canvas.drawCircle(WIDTH - 120f, 220f, 480f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(WIDTH - 120f, 220f, 480f, p.glowRight, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Faint stadium pitch arcs
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = if (p.isLight) Color.parseColor("#0D0F172A") else Color.parseColor("#14FFFFFF")
        }
        canvas.drawCircle(WIDTH / 2f, 440f, 560f, arcPaint)
        canvas.drawCircle(WIDTH / 2f, 440f, 360f, arcPaint)

        // Outer frame (double-line prestige frame for Royal Gold)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (theme == PosterTheme.ROYAL_GOLD) 3.5f else 2.5f
            color = p.frame
        }
        canvas.drawRoundRect(RectF(18f, 18f, WIDTH - 18f, h - 18f), 32f, 32f, framePaint)
        if (theme == PosterTheme.ROYAL_GOLD) {
            canvas.drawRoundRect(
                RectF(28f, 28f, WIDTH - 28f, h - 28f), 26f, 26f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                    color = withAlpha(p.gold, 95)
                }
            )
        }
    }

    private fun drawTopBar(
        canvas: Canvas,
        match: CricketMatch,
        y: Float,
        p: PosterPalette,
        displayBold: Typeface,
        bodyBold: Typeface
    ) {
        val brandRect = RectF(PAD, y, PAD + 250f, y + 46f)
        canvas.drawRoundRect(brandRect, 23f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.brandPillBg })
        canvas.drawRoundRect(brandRect, 23f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = p.brandPillStroke
        })
        canvas.drawCircle(PAD + 28f, y + 23f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.brandText })
        canvas.drawText("CREASELIVE", PAD + 48f, y + 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.brandText
            typeface = displayBold
            textSize = 28f
            letterSpacing = 0.08f
        })

        val statusText = when (match.statusEnum) {
            MatchStatus.COMPLETED -> "FINAL RESULT"
            MatchStatus.INNINGS_BREAK -> "INNINGS BREAK"
            MatchStatus.LIVE -> "LIVE SCORE"
        }
        val statusColor = when (match.statusEnum) {
            MatchStatus.COMPLETED -> p.gold
            MatchStatus.INNINGS_BREAK -> p.accentB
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
        canvas.drawRoundRect(statusRect, 21f, 21f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(statusColor, 36) })
        canvas.drawRoundRect(statusRect, 21f, 21f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = withAlpha(statusColor, 145)
        })
        canvas.drawText(statusText, statusRect.centerX(), statusRect.centerY() + 7f, pillTextPaint)

        val fmtText = if (match.snapshot.isSuperOver) "${match.formatEnum.label} • SO" else match.formatEnum.label
        val fmtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary
            typeface = bodyBold
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        val fmtWidth = fmtPaint.measureText(fmtText) + 34f
        val fmtRect = RectF(statusRect.left - 14f - fmtWidth, y + 2f, statusRect.left - 14f, y + 44f)
        canvas.drawRoundRect(fmtRect, 21f, 21f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.cardBg })
        canvas.drawRoundRect(fmtRect, 21f, 21f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f; color = p.cardStroke
        })
        canvas.drawText(fmtText, fmtRect.centerX(), fmtRect.centerY() + 7f, fmtPaint)
    }

    private fun drawTeamScoreHero(
        canvas: Canvas, y: Float, inn1: InningsState, inn2: InningsState?,
        teamA: String, teamACode: String, teamB: String, teamBCode: String,
        winningTeam: String?, p: PosterPalette,
        displayBold: Typeface, bodyBold: Typeface, bodyRegular: Typeface, monoBold: Typeface
    ) {
        val gap = 22f
        val cardW = (WIDTH - PAD * 2 - gap) / 2f
        val cardH = 214f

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

        drawSingleHeroCard(canvas, RectF(PAD, y, PAD + cardW, y + cardH), leftCode, leftName, leftScore, leftOvers, leftCrr, leftWon, p.accentA, p, displayBold, bodyBold, bodyRegular, monoBold)
        drawSingleHeroCard(canvas, RectF(PAD + cardW + gap, y, WIDTH - PAD, y + cardH), rightCode, rightName, rightScore, rightOvers, rightCrr, rightWon, p.accentB, p, displayBold, bodyBold, bodyRegular, monoBold)

        val vsX = WIDTH / 2f
        val vsY = y + cardH / 2f
        canvas.drawCircle(vsX, vsY, 27f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.bgMid })
        canvas.drawCircle(vsX, vsY, 27f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 3f; color = p.gold
        })
        canvas.drawText("VS", vsX, vsY + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.goldText; typeface = displayBold; textSize = 24f; textAlign = Paint.Align.CENTER
        })
    }

    private fun drawSingleHeroCard(
        canvas: Canvas, rect: RectF, teamCode: String, teamName: String,
        score: String, overs: String, runRate: String, isWinner: Boolean,
        badgeColor: Int, p: PosterPalette,
        displayBold: Typeface, bodyBold: Typeface, bodyRegular: Typeface, monoBold: Typeface
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                if (isWinner) blendColor(p.cardBg, p.gold, 0.2f) else p.cardBg,
                p.cardBg,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 26f, 26f, bgPaint)
        canvas.drawRoundRect(rect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (isWinner) 3.5f else 2f
            color = if (isWinner) p.gold else p.cardStroke
        })

        val cx = rect.left + 50f
        val cy = rect.top + 50f
        canvas.drawCircle(cx, cy, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(badgeColor, 46) })
        canvas.drawCircle(cx, cy, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.5f; color = badgeColor
        })
        canvas.drawText(teamCode.take(3).uppercase(Locale.getDefault()), cx, cy + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary; typeface = displayBold; textSize = 26f; textAlign = Paint.Align.CENTER
        })

        if (isWinner) {
            val winRect = RectF(rect.right - 122f, rect.top + 18f, rect.right - 18f, rect.top + 48f)
            canvas.drawRoundRect(winRect, 15f, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.gold })
            canvas.drawText("★ WINNER", winRect.centerX(), winRect.centerY() + 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A1100"); typeface = bodyBold; textSize = 15f; textAlign = Paint.Align.CENTER
            })
        }

        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textSecondary; typeface = bodyBold; textSize = 23f
        }
        val reservedRight = if (isWinner) 136f else 22f
        val maxNameWidth = (rect.width() - 92f - reservedRight).coerceAtLeast(40f)
        canvas.drawText(ellipsize(teamName.uppercase(Locale.getDefault()), namePaint, maxNameWidth), rect.left + 92f, cy + 9f, namePaint)

        val scorePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWinner && !p.isLight) Color.parseColor("#FDE68A") else p.textPrimary
            typeface = displayBold
            textSize = 72f
        }
        val maxScoreWidth = rect.width() - 52f
        while (scorePaint.textSize > 42f && scorePaint.measureText(score) > maxScoreWidth) {
            scorePaint.textSize -= 4f
        }
        canvas.drawText(ellipsize(score, scorePaint, maxScoreWidth), rect.left + 26f, rect.top + 156f, scorePaint)

        val rrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeColor; typeface = monoBold; textSize = 20f; textAlign = Paint.Align.RIGHT
        }
        val rrWidth = if (runRate.isNotBlank()) rrPaint.measureText(runRate) + 14f else 0f
        val oversPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted; typeface = bodyRegular; textSize = 22f
        }
        canvas.drawText(ellipsize(overs, oversPaint, (rect.width() - 52f - rrWidth).coerceAtLeast(60f)), rect.left + 26f, rect.top + 192f, oversPaint)
        if (runRate.isNotBlank()) canvas.drawText(runRate, rect.right - 26f, rect.top + 192f, rrPaint)
    }

    private fun drawResultBanner(canvas: Canvas, y: Float, match: CricketMatch, p: PosterPalette, displayBold: Typeface) {
        val rect = RectF(PAD, y, WIDTH - PAD, y + 86f)
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, p.bannerStart, p.bannerEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, 22f, 22f, bannerPaint)
        val resPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.bannerText; typeface = displayBold; textSize = 37f; textAlign = Paint.Align.CENTER; letterSpacing = 0.04f
        }
        val text = match.resultText.ifBlank { match.statusEnum.label }.uppercase(Locale.getDefault())
        val finalStr = if (match.statusEnum == MatchStatus.COMPLETED) "🏆  $text" else text
        canvas.drawText(ellipsize(finalStr, resPaint, rect.width() - 48f), rect.centerX(), rect.centerY() + 13f, resPaint)
    }

    private fun drawMvpCard(
        canvas: Canvas, y: Float, height: Float, mvp: MvpPlayer, label: String,
        p: PosterPalette, displayBold: Typeface, bodyBold: Typeface, bodyRegular: Typeface, monoBold: Typeface
    ) {
        val rect = RectF(PAD, y, WIDTH - PAD, y + height)
        canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.cardBg })
        canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.5f; color = withAlpha(p.gold, 170)
        })

        val cx = rect.left + 68f
        val cy = rect.centerY()
        canvas.drawCircle(cx, cy, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.goldSoft })
        canvas.drawCircle(cx, cy, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 3f; color = p.gold
        })
        drawTrophyIcon(canvas, cx, cy, p.goldText)

        canvas.drawText(label, rect.left + 134f, rect.top + 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.goldText; typeface = bodyBold; textSize = 18f; letterSpacing = 0.08f
        })
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary; typeface = displayBold; textSize = 46f
        }
        canvas.drawText(ellipsize("${mvp.name} (${mvp.teamCode})", namePaint, rect.width() - 320f), rect.left + 134f, rect.top + 90f, namePaint)

        val summaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textSecondary; typeface = bodyRegular; textSize = 22f
        }
        canvas.drawText(ellipsize(mvp.summary, summaryPaint, rect.width() - 320f), rect.left + 134f, rect.top + 122f, summaryPaint)

        val ptsRect = RectF(rect.right - 162f, rect.centerY() - 36f, rect.right - 26f, rect.centerY() + 36f)
        canvas.drawRoundRect(ptsRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.goldSoft })
        canvas.drawText("${"%.0f".format(mvp.points)}", ptsRect.centerX(), ptsRect.top + 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.goldText; typeface = monoBold; textSize = 33f; textAlign = Paint.Align.CENTER
        })
        canvas.drawText("IMPACT PTS", ptsRect.centerX(), ptsRect.top + 62f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.goldText; typeface = bodyBold; textSize = 12f; textAlign = Paint.Align.CENTER
        })
    }

    private fun drawTrophyIcon(canvas: Canvas, cx: Float, cy: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
        val cup = Path().apply {
            moveTo(cx - 16f, cy - 16f); lineTo(cx + 16f, cy - 16f)
            lineTo(cx + 11f, cy + 2f); quadTo(cx, cy + 11f, cx - 11f, cy + 2f); close()
        }
        canvas.drawPath(cup, p)
        canvas.drawRect(cx - 3.5f, cy + 5f, cx + 3.5f, cy + 14f, p)
        canvas.drawRoundRect(RectF(cx - 12f, cy + 14f, cx + 12f, cy + 20f), 3f, 3f, p)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 3f }
        canvas.drawArc(RectF(cx - 25f, cy - 13f, cx - 11f, cy + 2f), 90f, 180f, false, stroke)
        canvas.drawArc(RectF(cx + 11f, cy - 13f, cx + 25f, cy + 2f), -90f, 180f, false, stroke)
    }

    private fun drawInningsCard(
        canvas: Canvas, y: Float, height: Float, inningsTitle: String, inn: InningsState,
        accentColor: Int, p: PosterPalette, showBatters: Boolean, showBowlers: Boolean,
        maxBat: Int, maxBowl: Int,
        displayBold: Typeface, bodyBold: Typeface, bodyRegular: Typeface, monoBold: Typeface
    ) {
        val rect = RectF(PAD, y, WIDTH - PAD, y + height)
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.cardBg })
        canvas.drawRoundRect(rect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f; color = p.cardStroke
        })
        canvas.drawRoundRect(RectF(rect.left + 12f, rect.top + 18f, rect.left + 20f, rect.top + 60f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })

        val rightScoreText = "${inn.runs}/${inn.wickets}  (${inn.oversText} ov)"
        val rightScorePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor; typeface = displayBold; textSize = 34f; textAlign = Paint.Align.RIGHT
        }
        val rightW = rightScorePaint.measureText(rightScoreText)
        val leftHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary; typeface = displayBold; textSize = 32f
        }
        canvas.drawText(
            ellipsize("$inningsTitle  •  ${inn.battingTeam.uppercase(Locale.getDefault())}", leftHeaderPaint, (rect.width() - 84f - rightW).coerceAtLeast(80f)),
            rect.left + 34f, rect.top + 48f, leftHeaderPaint
        )
        canvas.drawText(rightScoreText, rect.right - 26f, rect.top + 48f, rightScorePaint)

        canvas.drawLine(rect.left + 26f, rect.top + 68f, rect.right - 26f, rect.top + 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.divider; strokeWidth = 1.5f
        })

        val colHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted; typeface = bodyBold; textSize = 16f; letterSpacing = 0.06f
        }
        val playerNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary; typeface = bodyRegular; textSize = 21f
        }
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary; typeface = monoBold; textSize = 20f; textAlign = Paint.Align.RIGHT
        }
        val statSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted; typeface = bodyRegular; textSize = 15f
        }

        val both = showBatters && showBowlers
        val midX = rect.centerX() + 14f
        if (both) {
            canvas.drawLine(midX, rect.top + 82f, midX, rect.bottom - 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.divider; strokeWidth = 1.3f
            })
        }

        if (showBatters) {
            val lStart = rect.left + 28f
            val lRight = if (both) midX - 24f else rect.right - 28f
            canvas.drawText("TOP BATTERS", lStart, rect.top + 94f, colHeader)
            canvas.drawText("R (B)", lRight, rect.top + 94f, Paint(colHeader).apply { textAlign = Paint.Align.RIGHT })
            val topBatters = inn.batters.sortedWith(compareByDescending<com.example.data.model.BatterStat> { it.runs }.thenBy { it.balls }).take(maxBat)
            var ry = rect.top + 128f
            if (topBatters.isEmpty()) canvas.drawText("No batters logged", lStart, ry, statSubPaint)
            topBatters.forEach { b ->
                val star = if (!b.isOut && (b.name == inn.strikerName || b.name == inn.nonStrikerName)) "*" else ""
                canvas.drawText(ellipsize("${b.name}$star", playerNamePaint, (lRight - lStart) - 110f), lStart, ry, playerNamePaint)
                canvas.drawText("${b.runs} (${b.balls})", lRight, ry, statValPaint)
                canvas.drawText("${b.fours}×4  ${b.sixes}×6  SR ${"%.0f".format(b.strikeRate)}", lStart, ry + 18f, statSubPaint)
                ry += 46f
            }
        }

        if (showBowlers) {
            val rStart = if (both) midX + 20f else rect.left + 28f
            val rRight = rect.right - 28f
            canvas.drawText("TOP BOWLERS", rStart, rect.top + 94f, colHeader)
            canvas.drawText("W-R (OV)", rRight, rect.top + 94f, Paint(colHeader).apply { textAlign = Paint.Align.RIGHT })
            val topBowlers = inn.bowlers.sortedWith(compareByDescending<com.example.data.model.BowlerStat> { it.wickets }.thenBy { it.runsConceded }).take(maxBowl)
            var by = rect.top + 128f
            if (topBowlers.isEmpty()) canvas.drawText("No bowlers logged", rStart, by, statSubPaint)
            topBowlers.forEach { bw ->
                canvas.drawText(ellipsize(bw.name, playerNamePaint, (rRight - rStart) - 140f), rStart, by, playerNamePaint)
                canvas.drawText("${bw.wickets}-${bw.runsConceded} (${bw.oversText})", rRight, by, Paint(statValPaint).apply {
                    color = if (bw.wickets > 0) (if (p.isLight) Color.parseColor("#B91C1C") else Color.parseColor("#FCA5A5")) else p.textPrimary
                })
                canvas.drawText("Econ ${"%.1f".format(bw.economy)}  •  M ${bw.maidens}", rStart, by + 18f, statSubPaint)
                by += 46f
            }
        }

        canvas.drawLine(rect.left + 26f, rect.bottom - 38f, rect.right - 26f, rect.bottom - 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.divider; strokeWidth = 1.2f
        })
        val extrasLine = "Extras: ${inn.extrasTotal}  (wd ${inn.wides}, nb ${inn.noBalls}, b ${inn.byes}, lb ${inn.legByes}, pen ${inn.penalties})   •   CRR ${"%.2f".format(inn.currentRunRate)}"
        canvas.drawText(extrasLine, rect.left + 28f, rect.bottom - 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted; typeface = bodyRegular; textSize = 17f
        })
    }

    private fun drawStatsStrip(
        canvas: Canvas, y: Float, inn1: InningsState, inn2: InningsState?,
        p: PosterPalette, displayBold: Typeface, bodyBold: Typeface
    ) {
        val allBatters = inn1.batters + (inn2?.batters ?: emptyList())
        val stats = listOf(
            "TOTAL RUNS" to "${inn1.runs + (inn2?.runs ?: 0)}",
            "WICKETS" to "${inn1.wickets + (inn2?.wickets ?: 0)}",
            "FOURS" to "${allBatters.sumOf { it.fours }}",
            "SIXES" to "${allBatters.sumOf { it.sixes }}",
            "EXTRAS" to "${inn1.extrasTotal + (inn2?.extrasTotal ?: 0)}"
        )
        val gap = 14f
        val tileW = (WIDTH - PAD * 2 - gap * (stats.size - 1)) / stats.size
        val tileH = 96f

        stats.forEachIndexed { idx, (label, value) ->
            val left = PAD + idx * (tileW + gap)
            val r = RectF(left, y, left + tileW, y + tileH)
            canvas.drawRoundRect(r, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.cardBg })
            canvas.drawRoundRect(r, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.4f; color = p.cardStroke
            })
            val numColor = when (label) {
                "SIXES" -> p.goldText
                "FOURS" -> p.accentB
                "WICKETS" -> if (p.isLight) Color.parseColor("#B91C1C") else Color.parseColor("#FCA5A5")
                else -> p.accentA
            }
            canvas.drawText(value, r.centerX(), r.top + 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = numColor; typeface = displayBold; textSize = 40f; textAlign = Paint.Align.CENTER
            })
            canvas.drawText(label, r.centerX(), r.top + 78f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.textMuted; typeface = bodyBold; textSize = 13f; textAlign = Paint.Align.CENTER; letterSpacing = 0.05f
            })
        }
    }

    private fun drawFooter(
        canvas: Canvas, totalHeight: Float, match: CricketMatch,
        p: PosterPalette, bodyBold: Typeface, bodyRegular: Typeface
    ) {
        val fy = totalHeight - 50f
        canvas.drawLine(PAD, fy - 24f, WIDTH - PAD, fy - 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.divider; strokeWidth = 1.5f
        })
        val contentWidth = WIDTH - PAD * 2
        val dateStr = SimpleDateFormat("dd MMM yyyy  •  hh:mm a", Locale.getDefault()).format(Date())
        val umpiresNote = match.snapshot.umpires.takeIf { it.isNotBlank() }?.let { "Umpires: $it  •  " }.orEmpty()
        val rightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted; typeface = bodyRegular; textSize = 17f; textAlign = Paint.Align.RIGHT
        }
        val rightText = ellipsize("$umpiresNote$dateStr", rightPaint, contentWidth * 0.54f)
        val rightWidth = rightPaint.measureText(rightText)
        val leftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textSecondary; typeface = bodyBold; textSize = 18f
        }
        canvas.drawText(
            ellipsize("Scored live with CreaseLive  •  MCC International Rules", leftPaint, (contentWidth - rightWidth - 24f).coerceAtLeast(120f)),
            PAD, fy + 6f, leftPaint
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
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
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
                    if (!wrote) { resolver.delete(uri, null, null); return false }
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
                val wrote = FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                if (wrote) {
                    MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                }
                wrote
            }
        } catch (_: Exception) {
            false
        }
    }
}
