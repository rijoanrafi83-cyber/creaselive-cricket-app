package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalGuestRepository
import com.example.data.model.BatterStat
import com.example.data.model.CricketMatch
import com.example.data.model.DeliveryInput
import com.example.data.model.ExtraType
import com.example.data.model.HeadToHeadOutcome
import com.example.data.model.InningsState
import com.example.data.model.MatchFormat
import com.example.data.model.MatchSnapshot
import com.example.data.model.MatchSnapshotCodec
import com.example.data.model.MatchStatus
import com.example.data.model.TossDecision
import com.example.data.model.WicketType
import com.example.domain.CricketEngine
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.BengaliStrings
import com.example.ui.localization.EnglishStrings
import com.example.ui.localization.HindiStrings
import com.example.ui.localization.UrduStrings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches CreaseLive`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CreaseLive", context.getString(R.string.app_name))
    }

    @Test
    fun `localization strings list all supported voice languages and populated dialog labels`() {
        assertTrue(BengaliStrings.authFeatureStreamSub.contains("উর্দু"))
        assertTrue(UrduStrings.authFeatureStreamSub.contains("हिन्दी"))
        assertTrue(EnglishStrings.authFeatureStreamSub.contains("اردو"))
        assertTrue(HindiStrings.authFeatureStreamSub.contains("বাংলা"))

        listOf(EnglishStrings, BengaliStrings, HindiStrings, UrduStrings).forEach { s ->
            assertTrue(s.dialogs.startIntlMatchTitle.isNotBlank())
            assertTrue(s.dialogs.recordWicketTitle.isNotBlank())
            assertTrue(s.charts.wagonWheelEmpty.isNotBlank())
            assertTrue(s.charts.manhattanEmpty.isNotBlank())
        }
    }

    @Test
    fun `hat-trick is tracked per bowler across overs`() {
        var match = newT20Match()
        // Complete first 4 legal balls of over 1 cleanly
        repeat(4) {
            match = applyToMatch(match, DeliveryInput(runsBat = 0))
        }
        // Bowler A takes 2 wickets on balls 5 and 6 of over 1
        val w1 = CricketEngine.applyDelivery(match, "u", DeliveryInput(isWicket = true, wicketType = WicketType.BOWLED))
        match = updateMatch(match, w1)
        val w2 = CricketEngine.applyDelivery(match, "u", DeliveryInput(isWicket = true, wicketType = WicketType.BOWLED))
        match = updateMatch(match, w2)

        assertTrue(match.snapshot.needNewBowler)
        // Switch to Bowler B for over 2
        val switchedSnap = CricketEngine.selectBowler(match.snapshot, "P. Cummins")
        match = match.copy(snapshotJson = MatchSnapshotCodec.encode(switchedSnap))

        // Bowler B takes a wicket on first ball of over 2 -> must NOT be a hat-trick
        val w3 = CricketEngine.applyDelivery(match, "u", DeliveryInput(isWicket = true, wicketType = WicketType.LBW))
        assertTrue(w3.alerts.none { it.tag == "HAT-TRICK" })
        assertEquals(1, w3.updatedSnapshot.activeInnings.currentBowler.consecutiveWicketBalls)
    }

    @Test
    fun `no-ball and bye extras accounting and labels stay exact`() {
        var match = newT20Match()
        val nb = CricketEngine.applyDelivery(
            match,
            "u",
            DeliveryInput(runsBat = 2, extraType = ExtraType.NO_BALL, extraRuns = 1)
        )
        val innAfterNb = nb.updatedSnapshot.activeInnings
        assertEquals(2, innAfterNb.noBalls)
        assertEquals(4, innAfterNb.runs)
        assertEquals(innAfterNb.batters.sumOf { it.runs } + innAfterNb.extrasTotal, innAfterNb.runs)
        assertTrue(nb.ballEvent.commentary.contains("4 total"))

        match = updateMatch(match, nb)
        val bye = CricketEngine.applyDelivery(
            match,
            "u",
            DeliveryInput(extraType = ExtraType.BYE, extraRuns = 0)
        )
        assertEquals("1B", bye.ballEvent.displayLabel)
        assertTrue(bye.ballEvent.commentary.contains("1 bye"))
        assertFalse(bye.ballEvent.commentary.contains("0 bye"))
    }

    @Test
    fun `powerplay P1 ends immediately after 6th over completes`() {
        var match = newT20Match()
        var lastResultText = ""
        repeat(36) { idx ->
            val res = CricketEngine.applyDelivery(match, "u", DeliveryInput(runsBat = 1))
            lastResultText = res.resultText
            if (idx == 35) {
                assertFalse("After over 6 completes, Powerplay P1 must end", lastResultText.contains("Powerplay P1"))
            }
            match = updateMatch(match, res)
            if (match.snapshot.needNewBowler && idx < 35) {
                val nextBowler = if (((idx + 1) / 6) % 2 == 0) "M. Starc" else "P. Cummins"
                val switched = CricketEngine.selectBowler(match.snapshot, nextBowler)
                match = match.copy(snapshotJson = MatchSnapshotCodec.encode(switched))
            }
        }
    }

    @Test
    fun `short run cancelling single to zero never says dot ball across languages`() {
        val match = newT20Match()
        val input = DeliveryInput(runsBat = 1, shortRun = true)

        val en = CricketEngine.applyDelivery(match, "u", input, AppLanguage.ENGLISH)
        val bn = CricketEngine.applyDelivery(match, "u", input, AppLanguage.BENGALI)
        val hi = CricketEngine.applyDelivery(match, "u", input, AppLanguage.HINDI)
        val ur = CricketEngine.applyDelivery(match, "u", input, AppLanguage.URDU)

        assertTrue(en.ballEvent.commentary.contains("short run", ignoreCase = true))
        assertFalse(en.ballEvent.commentary.contains("Dot ball", ignoreCase = true))
        assertTrue(bn.ballEvent.commentary.contains("শর্ট রান"))
        assertFalse(bn.ballEvent.commentary.contains("ডট বল"))
        assertTrue(hi.ballEvent.commentary.contains("शॉर्ट रन"))
        assertFalse(hi.ballEvent.commentary.contains("डॉट बॉल"))
        assertTrue(ur.ballEvent.commentary.contains("شارٹ رن"))
        assertFalse(ur.ballEvent.commentary.contains("ڈاٹ بال"))
    }

    @Test
    fun `hindi and urdu have dedicated wicket on no-ball and wide commentary`() {
        val match = newT20Match()
        val nbW = DeliveryInput(extraType = ExtraType.NO_BALL, isWicket = true, wicketType = WicketType.RUN_OUT)
        val wdW = DeliveryInput(extraType = ExtraType.WIDE, isWicket = true, wicketType = WicketType.STUMPED)

        val hiNb = CricketEngine.applyDelivery(match, "u", nbW, AppLanguage.HINDI)
        val hiWd = CricketEngine.applyDelivery(match, "u", wdW, AppLanguage.HINDI)
        val urNb = CricketEngine.applyDelivery(match, "u", nbW, AppLanguage.URDU)
        val urWd = CricketEngine.applyDelivery(match, "u", wdW, AppLanguage.URDU)

        assertTrue(hiNb.ballEvent.commentary.contains("नो-बॉल पर विकेट"))
        assertTrue(hiWd.ballEvent.commentary.contains("वाइड गेंद पर विकेट"))
        assertTrue(urNb.ballEvent.commentary.contains("نو بال پر وکٹ"))
        assertTrue(urWd.ballEvent.commentary.contains("وائیڈ گیند پر وکٹ"))
    }

    @Test
    fun `MatchSnapshotCodec flags corrupted JSON and undo ignores corrupt frame`() {
        val decodedCorrupt = MatchSnapshotCodec.decode("{invalid json")
        assertTrue(decodedCorrupt.decodeFailed)
        assertNull(MatchSnapshotCodec.decodeOrNull("{invalid json"))

        val validSnap = CricketEngine.createInitialSnapshot(
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            tossWinner = "India",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.T20I,
            opener1 = "R. Sharma",
            opener2 = "V. Kohli",
            openingBowler = "M. Starc"
        )
        val roundTrip = MatchSnapshotCodec.decode(MatchSnapshotCodec.encode(validSnap))
        assertFalse(roundTrip.decodeFailed)
        assertEquals("India", roundTrip.innings1.battingTeam)

        val withCorruptUndo = validSnap.copy(previousSnapshotsJson = listOf("not-json"))
        assertNull(CricketEngine.undoLastBall(withCorruptUndo))
    }

    @Test
    fun `LocalGuestRepository persists match and delivery atomically across instances`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = LocalGuestRepository(context)
        repo1.awaitLoaded()

        val initialSnap = CricketEngine.createInitialSnapshot(
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            tossWinner = "India",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.T20I,
            opener1 = "R. Sharma",
            opener2 = "V. Kohli",
            openingBowler = "M. Starc"
        )
        val matchId = repo1.createMatch(
            title = "IND vs AUS",
            format = MatchFormat.T20I,
            venue = "MCG",
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            totalOvers = 20,
            maxOversPerBowler = 4,
            tossWinner = "India",
            tossDecision = TossDecision.BAT,
            initialSnapshot = initialSnap,
            streamUrl = ""
        ).getOrThrow()

        val match = repo1.observeMatches(LocalGuestRepository.GUEST_USER_ID).first().first { it.id == matchId }
        val result = CricketEngine.applyDelivery(match, LocalGuestRepository.GUEST_USER_ID, DeliveryInput(runsBat = 4))
        repo1.saveScoreAndBall(
            matchId = matchId,
            snapshot = result.updatedSnapshot,
            status = result.newStatus,
            target = result.target,
            resultText = result.resultText,
            ballEvent = result.ballEvent
        ).getOrThrow()

        val repo2 = LocalGuestRepository(context)
        repo2.awaitLoaded()
        val reloadedMatch = repo2.observeMatches(LocalGuestRepository.GUEST_USER_ID).first().firstOrNull { it.id == matchId }
        assertNotNull(reloadedMatch)
        assertEquals(4L, reloadedMatch!!.innings1Score)
        val reloadedBalls = repo2.observeBalls(LocalGuestRepository.GUEST_USER_ID, matchId).first()
        assertEquals(1, reloadedBalls.size)
        assertEquals("4", reloadedBalls.first().displayLabel)
    }

    @Test
    fun `super over enforces 2-wicket all out, persists flag, and reports exact wicket margin`() {
        val initialSnap = CricketEngine.createInitialSnapshot(
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            tossWinner = "Australia",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.CUSTOM,
            opener1 = "G. Maxwell",
            opener2 = "T. Head",
            openingBowler = "J. Bumrah",
            isSuperOver = true
        )
        val decoded = MatchSnapshotCodec.decode(MatchSnapshotCodec.encode(initialSnap))
        assertTrue(decoded.isSuperOver)
        assertEquals(2, decoded.maxWickets)

        var match = CricketMatch(
            id = "so1",
            userId = "u",
            title = "IND vs AUS • Super Over",
            format = MatchFormat.CUSTOM.name,
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            totalOvers = 1L,
            maxOversPerBowler = 1L,
            tossWinner = "Australia",
            tossDecision = TossDecision.BAT.name,
            status = "LIVE",
            currentInnings = 1L,
            snapshotJson = MatchSnapshotCodec.encode(decoded)
        )

        // Score 4, then lose 2 wickets -> Super Over 1st innings ends immediately at 4/2
        match = applyToMatch(match, DeliveryInput(runsBat = 4))
        match = applyToMatch(match, DeliveryInput(isWicket = true, wicketType = WicketType.BOWLED))
        val allOutRes = CricketEngine.applyDelivery(match, "u", DeliveryInput(isWicket = true, wicketType = WicketType.LBW))
        assertEquals(com.example.data.model.MatchStatus.INNINGS_BREAK, allOutRes.newStatus)
        assertEquals(5, allOutRes.target)
        assertEquals(2, allOutRes.updatedSnapshot.innings1.wickets)
        match = updateMatch(match, allOutRes)

        // Start 2nd innings -> isSuperOver must remain true
        val (inn2Snap, target) = CricketEngine.startSecondInnings(match, "R. Sharma", "S. Yadav", "M. Starc")
        assertTrue(inn2Snap.isSuperOver)
        assertEquals(5, target)
        match = match.copy(
            status = "LIVE",
            currentInnings = 2L,
            target = target.toLong(),
            snapshotJson = MatchSnapshotCodec.encode(inn2Snap)
        )

        // Lose 1 wicket, then hit a 6 -> India wins by 1 wicket (NOT 9 wickets)
        match = applyToMatch(match, DeliveryInput(isWicket = true, wicketType = WicketType.CAUGHT))
        val winRes = CricketEngine.applyDelivery(match, "u", DeliveryInput(runsBat = 6))
        assertEquals(com.example.data.model.MatchStatus.COMPLETED, winRes.newStatus)
        assertEquals("India won by 1 wicket", winRes.resultText)
    }

    @Test
    fun `optional empty squads auto-record new players and mid-match rename updates live stats`() {
        val initialSnap = CricketEngine.createInitialSnapshot(
            teamA = "Bangladesh",
            teamACode = "BAN",
            teamB = "India",
            teamBCode = "IND",
            tossWinner = "Bangladesh",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.T20I,
            opener1 = "Tamim",
            opener2 = "Litton",
            openingBowler = "Bumrah",
            teamASquad = emptyList(),
            teamBSquad = emptyList()
        )
        var match = CricketMatch(
            id = "sq1",
            userId = "u",
            title = "BAN vs IND",
            format = MatchFormat.T20I.name,
            teamA = "Bangladesh",
            teamACode = "BAN",
            teamB = "India",
            teamBCode = "IND",
            totalOvers = 20L,
            maxOversPerBowler = 4L,
            tossWinner = "Bangladesh",
            tossDecision = TossDecision.BAT.name,
            status = "LIVE",
            currentInnings = 1L,
            snapshotJson = MatchSnapshotCodec.encode(initialSnap)
        )

        // New batter on wicket is automatically added to batting squad
        val wRes = CricketEngine.applyDelivery(
            match,
            "u",
            DeliveryInput(isWicket = true, wicketType = WicketType.BOWLED, newBatterName = "Shakib Al Hasan")
        )
        assertTrue(wRes.updatedSnapshot.teamASquad.contains("Shakib Al Hasan"))
        match = updateMatch(match, wRes)

        // New bowler selected manually is automatically added to bowling squad
        val bwSnap = CricketEngine.selectBowler(match.snapshot, "Siraj", match.teamA)
        assertTrue(bwSnap.teamBSquad.contains("Siraj"))
        match = match.copy(snapshotJson = MatchSnapshotCodec.encode(bwSnap))

        // Mid-match rename updates both squad list and active innings stats
        val renamedSnap = CricketEngine.updateSquads(
            match = match,
            teamASquad = listOf("Tamim Iqbal", "Litton", "Shakib"),
            teamBSquad = listOf("Jasprit Bumrah", "Mohammed Siraj"),
            teamARenames = mapOf("Tamim" to "Tamim Iqbal", "Shakib Al Hasan" to "Shakib"),
            teamBRenames = mapOf("Bumrah" to "Jasprit Bumrah", "Siraj" to "Mohammed Siraj")
        )
        assertEquals("Shakib", renamedSnap.innings1.strikerName)
        assertEquals("Mohammed Siraj", renamedSnap.innings1.currentBowlerName)
        assertTrue(renamedSnap.innings1.batters.any { it.name == "Tamim Iqbal" && it.isOut })
        assertTrue(renamedSnap.innings1.bowlers.any { it.name == "Jasprit Bumrah" && it.wickets == 1 })
        assertTrue(renamedSnap.innings1.fallOfWickets.any { it.batterName == "Tamim Iqbal" && it.dismissalText.contains("Jasprit Bumrah") })
    }

    @Test
    fun `wicket commentary uses natural broadcast phrasing without scorecard abbreviations`() {
        val snap = CricketEngine.createInitialSnapshot(
            teamA = "Team A",
            teamACode = "TMA",
            teamB = "Team B",
            teamBCode = "TMB",
            tossWinner = "Team A",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.T20I,
            opener1 = "Shakib",
            opener2 = "Tamim",
            openingBowler = "Rafi"
        )
        val match = CricketMatch(
            id = "comm1",
            userId = "u",
            title = "TMA vs TMB",
            format = MatchFormat.T20I.name,
            teamA = "Team A",
            teamACode = "TMA",
            teamB = "Team B",
            teamBCode = "TMB",
            totalOvers = 20L,
            maxOversPerBowler = 4L,
            tossWinner = "Team A",
            tossDecision = TossDecision.BAT.name,
            status = "LIVE",
            currentInnings = 1L,
            snapshotJson = MatchSnapshotCodec.encode(snap)
        )

        val caughtInput = DeliveryInput(
            isWicket = true,
            wicketType = WicketType.CAUGHT,
            fielderName = "Rabbi"
        )
        val bnCaught = CricketEngine.applyDelivery(match, "u", caughtInput, AppLanguage.BENGALI)
        val enCaught = CricketEngine.applyDelivery(match, "u", caughtInput, AppLanguage.ENGLISH)
        val hiCaught = CricketEngine.applyDelivery(match, "u", caughtInput, AppLanguage.HINDI)
        val urCaught = CricketEngine.applyDelivery(match, "u", caughtInput, AppLanguage.URDU)

        // Bengali caught: natural phrasing, no "c Rabbi" or "b Rafi"
        assertTrue("BN caught should mention bowler: ${bnCaught.ballEvent.commentary}", bnCaught.ballEvent.commentary.contains("Rafi"))
        assertTrue("BN caught should mention fielder: ${bnCaught.ballEvent.commentary}", bnCaught.ballEvent.commentary.contains("Rabbi"))
        assertTrue("BN caught should mention ক্যাচ: ${bnCaught.ballEvent.commentary}", bnCaught.ballEvent.commentary.contains("ক্যাচ"))
        assertFalse(bnCaught.ballEvent.commentary.contains("c Rabbi"))
        assertFalse(bnCaught.ballEvent.commentary.contains("b Rafi"))

        // English caught: natural phrasing, no "c Rabbi" or "b Rafi"
        assertTrue(enCaught.ballEvent.commentary.contains("Rafi"))
        assertTrue(enCaught.ballEvent.commentary.contains("Rabbi"))
        assertFalse(enCaught.ballEvent.commentary.contains("c Rabbi"))
        assertFalse(enCaught.ballEvent.commentary.contains("b Rafi"))

        // Hindi & Urdu caught: no compact abbreviations
        assertFalse(hiCaught.ballEvent.commentary.contains("c Rabbi"))
        assertFalse(hiCaught.ballEvent.commentary.contains("b Rafi"))
        assertFalse(urCaught.ballEvent.commentary.contains("c Rabbi"))
        assertFalse(urCaught.ballEvent.commentary.contains("b Rafi"))

        // Scorecard Fall of Wickets preserves compact notation
        assertEquals("c Rabbi b Rafi", bnCaught.updatedSnapshot.innings1.fallOfWickets.first().dismissalText)

        // Bowled dismissal uses natural wording without "b Rafi"
        val bnBowled = CricketEngine.applyDelivery(
            match,
            "u",
            DeliveryInput(isWicket = true, wicketType = WicketType.BOWLED),
            AppLanguage.BENGALI
        )
        assertTrue("BN bowled should mention Rafi: ${bnBowled.ballEvent.commentary}", bnBowled.ballEvent.commentary.contains("Rafi"))
        assertTrue("BN bowled should mention বোল্ড: ${bnBowled.ballEvent.commentary}", bnBowled.ballEvent.commentary.contains("বোল্ড"))
        assertFalse(bnBowled.ballEvent.commentary.contains("b Rafi"))
    }

    private fun newT20Match(): CricketMatch {
        val snap = CricketEngine.createInitialSnapshot(
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            tossWinner = "India",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.T20I,
            opener1 = "R. Sharma",
            opener2 = "V. Kohli",
            openingBowler = "M. Starc"
        )
        return CricketMatch(
            id = "m1",
            userId = "u",
            title = "IND vs AUS",
            format = MatchFormat.T20I.name,
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            totalOvers = 20L,
            maxOversPerBowler = 4L,
            tossWinner = "India",
            tossDecision = TossDecision.BAT.name,
            status = "LIVE",
            currentInnings = 1L,
            snapshotJson = MatchSnapshotCodec.encode(snap)
        )
    }

    private fun applyToMatch(match: CricketMatch, input: DeliveryInput): CricketMatch =
        updateMatch(match, CricketEngine.applyDelivery(match, "u", input))

    private fun updateMatch(match: CricketMatch, res: com.example.data.model.ScoringResult): CricketMatch =
        match.copy(
            status = res.newStatus.name,
            target = res.target.toLong(),
            resultText = res.resultText,
            innings1Score = res.updatedSnapshot.innings1.runs.toLong(),
            innings1Wickets = res.updatedSnapshot.innings1.wickets.toLong(),
            innings1Balls = res.updatedSnapshot.innings1.legalBalls.toLong(),
            snapshotJson = MatchSnapshotCodec.encode(res.updatedSnapshot)
        )

    @Test
    fun `computeHeadToHead aggregates wins ties averages highs lows and format filter`() {
        fun makeMatch(
            id: String,
            format: MatchFormat,
            status: MatchStatus,
            teamA: String, codeA: String,
            teamB: String, codeB: String,
            i1Runs: Int, i1Wkts: Int, i1Balls: Int, i1F4: Int, i1F6: Int,
            i2Runs: Int, i2Wkts: Int, i2Balls: Int, i2F4: Int, i2F6: Int,
            resultText: String,
            includeI2: Boolean = true
        ): CricketMatch {
            val i1 = InningsState(
                inningsNumber = 1, battingTeam = teamA, bowlingTeam = teamB, battingCode = codeA, bowlingCode = codeB,
                runs = i1Runs, wickets = i1Wkts, legalBalls = i1Balls,
                batters = listOf(BatterStat("B1", runs = i1Runs, balls = i1Balls, fours = i1F4, sixes = i1F6)),
                isCompleted = status == MatchStatus.COMPLETED
            )
            val i2 = if (includeI2) InningsState(
                inningsNumber = 2, battingTeam = teamB, bowlingTeam = teamA, battingCode = codeB, bowlingCode = codeA,
                runs = i2Runs, wickets = i2Wkts, legalBalls = i2Balls,
                batters = listOf(BatterStat("B2", runs = i2Runs, balls = i2Balls, fours = i2F4, sixes = i2F6)),
                isCompleted = status == MatchStatus.COMPLETED
            ) else null
            val snap = MatchSnapshot(innings1 = i1, innings2 = i2, activeInningsNumber = if (i2 != null) 2 else 1)
            return CricketMatch(
                id = id, title = "$codeA vs $codeB", format = format.name, venue = "MCG",
                teamA = teamA, teamACode = codeA, teamB = teamB, teamBCode = codeB,
                totalOvers = if (format == MatchFormat.ODI) 50L else 20L,
                status = status.name, resultText = resultText,
                snapshotJson = MatchSnapshotCodec.encode(snap, includeUndoHistory = false)
            )
        }

        val matches = listOf(
            makeMatch("m1", MatchFormat.T20I, MatchStatus.COMPLETED, "India", "IND", "Australia", "AUS", 180, 5, 120, 14, 6, 165, 8, 120, 10, 5, "India won by 15 runs"),
            makeMatch("m2", MatchFormat.T20I, MatchStatus.COMPLETED, "Australia", "AUS", "India", "IND", 190, 4, 120, 16, 7, 170, 9, 120, 12, 4, "Australia won by 20 runs"),
            makeMatch("m3", MatchFormat.ODI, MatchStatus.COMPLETED, "India", "IND", "Australia", "AUS", 250, 8, 300, 20, 3, 250, 10, 300, 18, 4, "Match Tied!"),
            makeMatch("m4", MatchFormat.T20I, MatchStatus.LIVE, "India", "IND", "Australia", "AUS", 60, 2, 36, 5, 2, 0, 0, 0, 0, 0, "1st Innings", includeI2 = false),
            makeMatch("m5", MatchFormat.T20I, MatchStatus.COMPLETED, "India", "IND", "West Indies", "WI", 200, 3, 120, 18, 9, 150, 10, 110, 10, 3, "India won by 50 runs")
        )

        val allH2H = CricketEngine.computeHeadToHead(matches, "India", "IND", "Australia", "AUS", null)
        assertEquals(4, allH2H.totalMeetings)
        assertEquals(3, allH2H.completedMeetings)
        assertEquals(1, allH2H.liveMeetings)
        assertEquals(1, allH2H.teamA.wins)
        assertEquals(1, allH2H.teamB.wins)
        assertEquals(1, allH2H.ties)
        assertEquals(250, allH2H.teamA.highestTotal)
        assertEquals(170, allH2H.teamA.lowestTotal)
        assertEquals(165, allH2H.teamB.lowestTotal)
        assertEquals(14 + 12 + 20 + 5, allH2H.teamA.totalFours)
        assertEquals(6 + 4 + 3 + 2, allH2H.teamA.totalSixes)
        assertEquals(HeadToHeadOutcome.TEAM_A, allH2H.recentMeetings.first().outcome)

        val t20Only = CricketEngine.computeHeadToHead(matches, "India", "IND", "Australia", "AUS", MatchFormat.T20I)
        assertEquals(3, t20Only.totalMeetings)
        assertEquals(2, t20Only.completedMeetings)
        assertEquals(0, t20Only.ties)

        val empty = CricketEngine.computeHeadToHead(matches, "Pakistan", "PAK", "England", "ENG", null)
        assertEquals(0, empty.totalMeetings)
        assertNull(empty.teamA.highestTotal)
        assertNull(empty.teamA.averageScore)
    }

    @Test
    fun `snapshot encodes series team colors and DLS fields cleanly`() {
        val snap = CricketEngine.createInitialSnapshot(
            teamA = "Bangladesh",
            teamACode = "BAN",
            teamB = "India",
            teamBCode = "IND",
            tossWinner = "Bangladesh",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.T20I,
            opener1 = "Litton",
            opener2 = "Tanzid",
            openingBowler = "Bumrah",
            seriesName = "Asia Cup 2026",
            teamAColorHex = "#0f6e56",
            teamBColorHex = "#1d4ed8"
        ).copy(dlsAppliedTarget = 142, dlsRevisedOvers = 16)

        val decoded = MatchSnapshotCodec.decode(MatchSnapshotCodec.encode(snap))
        assertEquals("Asia Cup 2026", decoded.seriesName)
        assertEquals("#0F6E56", decoded.teamAColorHex)
        assertEquals("#1D4ED8", decoded.teamBColorHex)
        assertEquals(142, decoded.dlsAppliedTarget)
        assertEquals(16, decoded.dlsRevisedOvers)

        val match = CricketMatch(
            id = "c1", userId = "u", title = "BAN vs IND", format = MatchFormat.T20I.name,
            teamA = "Bangladesh", teamACode = "BAN", teamB = "India", teamBCode = "IND",
            totalOvers = 20L, status = MatchStatus.LIVE.name,
            snapshotJson = MatchSnapshotCodec.encode(decoded)
        )
        assertEquals(16, match.effectiveTotalOvers)
        assertEquals("#0F6E56", match.teamColorHexFor("Bangladesh"))
        assertEquals("#1D4ED8", match.teamColorHexFor("IND"))
    }

    @Test
    fun `DLS calculator computes exact baseline and rain-reduced targets`() {
        val same = com.example.domain.DlsAndSeries.computeDls(
            format = MatchFormat.T20I, initialOvers = 20, team1Score = 180, team2RevisedOvers = 20.0
        )
        assertEquals(180, same.parScore)
        assertEquals(181, same.revisedTarget)

        val reduced = com.example.domain.DlsAndSeries.computeDls(
            format = MatchFormat.T20I, initialOvers = 20, team1Score = 180, team2RevisedOvers = 10.0
        )
        assertTrue("Expected rain target in 95..115, got ${reduced.revisedTarget}", reduced.revisedTarget in 95..115)
    }

    @Test
    fun `series standings applies ICC all-out overs rule for NRR`() {
        val i1 = InningsState(
            inningsNumber = 1, battingTeam = "BAN", bowlingTeam = "IND", battingCode = "BAN", bowlingCode = "IND",
            runs = 160, wickets = 10, legalBalls = 114, isCompleted = true
        )
        val i2 = InningsState(
            inningsNumber = 2, battingTeam = "IND", bowlingTeam = "BAN", battingCode = "IND", bowlingCode = "BAN",
            runs = 161, wickets = 4, legalBalls = 96, isCompleted = true
        )
        val snap = MatchSnapshot(innings1 = i1, innings2 = i2, activeInningsNumber = 2, seriesName = "Tri-Series")
        val match = CricketMatch(
            id = "s1", userId = "u", title = "BAN vs IND", format = MatchFormat.T20I.name,
            teamA = "BAN", teamACode = "BAN", teamB = "IND", teamBCode = "IND",
            totalOvers = 20L, target = 161L, status = MatchStatus.COMPLETED.name,
            resultText = "IND won by 6 wickets",
            snapshotJson = MatchSnapshotCodec.encode(snap, includeUndoHistory = false)
        )
        assertEquals(listOf("Tri-Series"), com.example.domain.DlsAndSeries.availableSeriesNames(listOf(match)))
        val table = com.example.domain.DlsAndSeries.computeSeriesStandings(listOf(match), "Tri-Series")
        assertEquals("IND", table.rows.first().teamCode)
        assertEquals(2, table.rows.first().points)
        val expectedNrr = (161.0 / 16.0) - (160.0 / 20.0)
        assertEquals(expectedNrr, table.rows.first().netRunRate, 0.0001)
    }

    @Test
    fun `replayMatchAfterBallEdit updates past delivery and backup JSON round-trips`() {
        var match = newT20Match()
        val recorded = mutableListOf<com.example.data.model.BallEvent>()
        listOf(4, 1, 0).forEach { rb ->
            val res = CricketEngine.applyDelivery(match, "u", DeliveryInput(runsBat = rb))
            recorded.add(res.ballEvent)
            match = updateMatch(match, res)
        }
        assertEquals(5L, match.innings1Score)

        val replayed = com.example.domain.DlsAndSeries.replayMatchAfterBallEdit(
            match = match,
            userId = "u",
            allBallsAsc = recorded,
            editedBallSequence = recorded[1].sequence,
            editedInput = DeliveryInput(runsBat = 6),
            language = AppLanguage.ENGLISH
        )
        assertNotNull(replayed)
        assertEquals(10, replayed!!.updatedSnapshot.innings1.runs)
        assertEquals(6, replayed.updatedBalls[1].runsBat)
        assertEquals(10, replayed.updatedBalls[2].teamScoreAfter)

        val profile = com.example.data.model.UserProfile(
            userId = "u", displayName = "Rafi", careerRuns = 250, matchesPlayed = 5
        )
        val json = com.example.util.BackupManager.encodeBackup(
            profile = profile,
            matches = listOf(match),
            ballsByMatchId = mapOf(match.id to recorded)
        )
        val parsed = com.example.util.BackupManager.decodeBackup(json).getOrThrow()
        assertEquals(1, parsed.matches.size)
        assertEquals(3, parsed.ballsByMatchId[match.id]?.size)
        assertEquals("Rafi", parsed.profile?.displayName)
    }

    @Test
    fun `tournament codec round-trips fixtures and computes standings including zero-played teams`() {
        val teams = listOf(
            com.example.data.model.TournamentTeam(id = "t1", name = "Bangladesh", code = "BAN", colorHex = "#0F6E56", players = listOf("Litton", "Shakib")),
            com.example.data.model.TournamentTeam(id = "t2", name = "India", code = "IND", colorHex = "#1D4ED8", players = listOf("Rohit", "Bumrah")),
            com.example.data.model.TournamentTeam(id = "t3", name = "Pakistan", code = "PAK", colorHex = "#15803D", players = listOf("Babar", "Shaheen"))
        )
        val singleFixtures = com.example.data.model.TournamentCodec.generateRoundRobinFixtures(teams, doubleRoundRobin = false)
        assertEquals(3, singleFixtures.size)
        val doubleFixtures = com.example.data.model.TournamentCodec.generateRoundRobinFixtures(teams, doubleRoundRobin = true)
        assertEquals(6, doubleFixtures.size)

        val tn = com.example.data.model.CricketTournament(
            id = "tn_1",
            userId = "u",
            name = "Asia Cup 2026",
            format = MatchFormat.T20I.name,
            totalOvers = 20L,
            maxOversPerBowler = 4L,
            venue = "Mirpur",
            drsPerTeam = 2,
            doubleRoundRobin = false,
            teams = teams,
            fixtures = singleFixtures
        )
        val listJson = com.example.data.model.TournamentCodec.encodeTournamentList(listOf(tn))
        val decodedList = com.example.data.model.TournamentCodec.decodeTournamentList(listJson)
        assertEquals(1, decodedList.size)
        assertEquals("Asia Cup 2026", decodedList.first().name)
        assertEquals(3, decodedList.first().teams.size)
        assertEquals(listOf("Litton", "Shakib"), decodedList.first().teams.first().players)
        assertEquals(3, decodedList.first().fixtures.size)

        // One completed match: BAN all out for 120 in 18.0 ov, IND chase 121 in 15.0 ov -> BAN faces 20.0 ov under ICC all-out NRR
        val i1 = InningsState(
            inningsNumber = 1, battingTeam = "Bangladesh", bowlingTeam = "India", battingCode = "BAN", bowlingCode = "IND",
            runs = 120, wickets = 10, legalBalls = 108, isCompleted = true
        )
        val i2 = InningsState(
            inningsNumber = 2, battingTeam = "India", bowlingTeam = "Bangladesh", battingCode = "IND", bowlingCode = "BAN",
            runs = 121, wickets = 3, legalBalls = 90, isCompleted = true
        )
        val snap = MatchSnapshot(innings1 = i1, innings2 = i2, activeInningsNumber = 2, seriesName = "Asia Cup 2026")
        val m = CricketMatch(
            id = "m_tn_1", userId = "u", title = "BAN vs IND", format = MatchFormat.T20I.name,
            teamA = "Bangladesh", teamACode = "BAN", teamB = "India", teamBCode = "IND",
            totalOvers = 20L, target = 121L, status = MatchStatus.COMPLETED.name,
            resultText = "India won by 7 wickets",
            snapshotJson = MatchSnapshotCodec.encode(snap, includeUndoHistory = false)
        )
        val linkedTn = tn.copy(fixtures = tn.fixtures.mapIndexed { idx, fx -> if (idx == 0) fx.copy(matchId = m.id) else fx })
        val standings = com.example.data.model.TournamentCodec.computeStandings(linkedTn, listOf(m))
        assertEquals(3, standings.rows.size) // All 3 teams present including 0-played PAK
        assertEquals(1, standings.completedMatches)
        assertEquals(3, standings.totalMatches)
        assertEquals("IND", standings.rows[0].teamCode)
        assertEquals(2, standings.rows[0].points)
        val expectedIndNrr = (121.0 / 15.0) - (120.0 / 20.0)
        assertEquals(expectedIndNrr, standings.rows[0].netRunRate, 0.0001)
        assertTrue(standings.rows.any { it.teamCode == "PAK" && it.played == 0 && it.points == 0 })
    }
}
