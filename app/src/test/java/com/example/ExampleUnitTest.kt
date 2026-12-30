package com.example

import com.example.data.model.ExtraType
import com.example.data.model.MatchFormat
import com.example.data.model.PlayerRole
import com.example.data.model.TossDecision
import com.example.data.model.UserProfile
import com.example.data.model.WicketType
import com.example.domain.CricketEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Pure JVM unit tests for CreaseLive scoring helpers and domain models.
 */
class ExampleUnitTest {

    @Test
    fun `tossWinner trimming and case insensitivity selects correct batting team`() {
        val snap = CricketEngine.createInitialSnapshot(
            teamA = " India ",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            tossWinner = "  india  ",
            tossDecision = TossDecision.BAT,
            format = MatchFormat.T20I,
            opener1 = "R. Sharma",
            opener2 = "V. Kohli",
            openingBowler = "M. Starc"
        )
        assertEquals("India", snap.innings1.battingTeam)
        assertEquals("Australia", snap.innings1.bowlingTeam)

        val bowlFirstSnap = CricketEngine.createInitialSnapshot(
            teamA = "India",
            teamACode = "IND",
            teamB = "Australia",
            teamBCode = "AUS",
            tossWinner = "  AUSTRALIA ",
            tossDecision = TossDecision.BOWL,
            format = MatchFormat.T20I,
            opener1 = "R. Sharma",
            opener2 = "V. Kohli",
            openingBowler = "M. Starc"
        )
        assertEquals("India", bowlFirstSnap.innings1.battingTeam)
    }

    @Test
    fun `powerplayPhase transitions accurately after over boundaries`() {
        assertEquals("Powerplay P1", CricketEngine.powerplayPhase(MatchFormat.T20I, 6))
        assertEquals("", CricketEngine.powerplayPhase(MatchFormat.T20I, 7))
        assertEquals("Powerplay P1", CricketEngine.powerplayPhase(MatchFormat.ODI, 10))
        assertEquals("Powerplay P2", CricketEngine.powerplayPhase(MatchFormat.ODI, 11))
        assertEquals("Powerplay P3", CricketEngine.powerplayPhase(MatchFormat.ODI, 41))
        assertEquals("New Ball Available", CricketEngine.powerplayPhase(MatchFormat.TEST, 81))
    }

    @Test
    fun `battingAverage is null when careerOuts is zero and computed otherwise`() {
        val unbeaten = UserProfile(careerRuns = 120, careerOuts = 0)
        assertNull(unbeaten.battingAverage)

        val dismissed = UserProfile(careerRuns = 150, careerOuts = 3)
        val avg = dismissed.battingAverage
        assertNotNull(avg)
        assertEquals(50.0, avg!!, 0.001)
    }

    @Test
    fun `formatPlayerShareCard always uses Locale US decimal separators`() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val profile = UserProfile(
                displayName = "Test Batter",
                playerRole = PlayerRole.ALL_ROUNDER.name,
                matchesPlayed = 5,
                careerRuns = 100,
                careerBallsFaced = 80,
                careerOuts = 3,
                careerWickets = 4,
                careerBallsBowled = 72,
                careerRunsConceded = 85
            )
            val card = CricketEngine.formatPlayerShareCard(profile)
            assertTrue("Expected dot decimal in batting avg", card.contains("Avg 33.3"))
            assertTrue("Expected dot decimal in SR", card.contains("SR 125.0"))
            assertTrue("Expected dot decimal in Econ", card.contains("Econ 7.08"))
            assertFalse("Must not use comma decimal in Avg", card.contains("33,3"))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun `free hit restricts dismissal types to MCC allowed modes`() {
        val freeHitModes = CricketEngine.allowedWicketTypes(ExtraType.NONE, isFreeHit = true)
        assertTrue(WicketType.RUN_OUT in freeHitModes)
        assertTrue(WicketType.OBSTRUCTING_FIELD in freeHitModes)
        assertTrue(WicketType.HIT_BALL_TWICE in freeHitModes)
        assertFalse(WicketType.BOWLED in freeHitModes)
        assertFalse(WicketType.CAUGHT in freeHitModes)
        assertTrue(CricketEngine.allowedWicketTypes(ExtraType.PENALTY, isFreeHit = false).isEmpty())
    }

    @Test
    fun `buildSuperOverTitle appends and increments cleanly within length limit`() {
        assertEquals("IND vs AUS • T20I • Super Over", CricketEngine.buildSuperOverTitle("IND vs AUS • T20I"))
        assertEquals("IND vs AUS • T20I • Super Over 2", CricketEngine.buildSuperOverTitle("IND vs AUS • T20I • Super Over"))
        assertEquals("IND vs AUS • T20I • Super Over 3", CricketEngine.buildSuperOverTitle("IND vs AUS • T20I • Super Over 2"))
        val veryLong = "A".repeat(130)
        assertTrue(CricketEngine.buildSuperOverTitle(veryLong).length <= 120)
    }
}
