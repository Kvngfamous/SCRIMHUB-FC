package com.example

import com.example.engine.ReputationEngine
import com.example.model.FairPlayTag
import com.example.model.MatchFormat
import com.example.model.MatchRating
import com.example.model.MatchResultClaim
import com.example.model.MatchStatus
import com.example.model.Platform
import com.example.model.PlayerProfile
import com.example.model.Playstyle
import com.example.model.ScrimMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReputationEngineTest {

    private fun sampleMatch(joinedAt: Long, simElapsed: Long = 0L) = ScrimMatch(
        id = "m1",
        lobbyId = "l1",
        hostId = "p1",
        guestId = "p2",
        roomCode = "1234-5678",
        format = MatchFormat.SINGLE,
        isRankedLadder = true,
        rules = emptyList(),
        status = MatchStatus.ACTIVE,
        joinedAt = joinedAt,
        simulatedElapsedSeconds = simElapsed
    )

    private fun samplePlayer(id: String, div: Int = 2, clean: Int = 96) = PlayerProfile(
        id = id,
        username = "Player$id",
        platform = Platform.MOBILE,
        region = "Abuja",
        division = div,
        playstyle = Playstyle.QUICK_COUNTER,
        cleanRating = clean
    )

    @Test
    fun verifiedMatchGate_enforces6MinFloorAnd2HourCeiling() {
        val now = 10_000_000L
        val tooEarly = sampleMatch(joinedAt = now - 5 * 60_000L)
        assertFalse(ReputationEngine.checkRatingGate(tooEarly, "p1", emptyList(), now).allowed)

        val valid = sampleMatch(joinedAt = now - 7 * 60_000L)
        assertTrue(ReputationEngine.checkRatingGate(valid, "p1", emptyList(), now).allowed)

        val tooLate = sampleMatch(joinedAt = now - 130 * 60_000L)
        assertFalse(ReputationEngine.checkRatingGate(tooLate, "p1", emptyList(), now).allowed)
    }

    @Test
    fun twoUniqueOpponentRule_singleReportHasZeroPenalty() {
        val now = 10_000_000L
        val ratings = listOf(
            MatchRating("r1", "m1", "oppA", "target", MatchResultClaim.WIN, 5, listOf(FairPlayTag.CLEAN_GAME), 1.0, true, now - 1000L),
            MatchRating("r2", "m2", "oppB", "target", MatchResultClaim.WIN, 5, listOf(FairPlayTag.BACK_PASSER), 1.0, true, now - 2000L)
        )
        val (scoreOneReport, ignored) = ReputationEngine.computeCleanRating(ratings, listOf("m1", "m2"))
        assertTrue(ignored.contains(FairPlayTag.BACK_PASSER))
        assertTrue(scoreOneReport >= 95)

        val corroborated = ratings + MatchRating(
            "r3", "m3", "oppC", "target", MatchResultClaim.LOSS, 4, listOf(FairPlayTag.BACK_PASSER), 1.0, true, now - 3000L
        )
        val (scoreTwoReports, ignoredAfter) = ReputationEngine.computeCleanRating(corroborated, listOf("m1", "m2", "m3"))
        assertFalse(ignoredAfter.contains(FairPlayTag.BACK_PASSER))
        assertTrue(scoreTwoReports < scoreOneReport)
    }

    @Test
    fun raterTrustScore_dampensWhenNegativeOnOver70PercentOfLosses() {
        val ratings = (1..4).map { i ->
            MatchRating(
                id = "r$i",
                matchId = "m$i",
                raterId = "angry",
                rateeId = "u$i",
                resultClaim = MatchResultClaim.LOSS,
                connectionBars = 3,
                tags = listOf(FairPlayTag.RAGE_QUIT),
                raterTrustAtSubmission = 1.0,
                createdAt = i * 1000L
            )
        }
        val trust = ReputationEngine.computeRaterTrustScore(ratings)
        assertTrue("Expected dampened trust < 0.3, got $trust", trust < 0.3)
    }

    @Test
    fun sameOpponentCooldown_blocksWithin7Days() {
        val now = 20_000_000_000L
        val recent = listOf(
            MatchRating("r1", "m1", "a", "b", MatchResultClaim.WIN, 5, listOf(FairPlayTag.CLEAN_GAME), 1.0, true, now - 3L * 86_400_000L)
        )
        assertTrue(ReputationEngine.isWithinSameOpponentCooldown("a", "b", recent, now))

        val old = listOf(
            MatchRating("r1", "m1", "a", "b", MatchResultClaim.WIN, 5, listOf(FairPlayTag.CLEAN_GAME), 1.0, true, now - 8L * 86_400_000L)
        )
        assertFalse(ReputationEngine.isWithinSameOpponentCooldown("a", "b", old, now))
    }

    @Test
    fun disputeHandling_bothClaimWinAwardsZeroPoints() {
        val status = ReputationEngine.resolveMatchStatus(MatchResultClaim.WIN, MatchResultClaim.WIN)
        assertEquals(MatchStatus.DISPUTED, status)
        val pts = ReputationEngine.computeVerifiedScrimPoints(status, MatchResultClaim.WIN, samplePlayer("p2", 1, 99), true)
        assertEquals(0, pts)
    }

    @Test
    fun separateMetrics_laggyTagDoesNotDropCleanRating() {
        val now = 10_000_000L
        val ratings = listOf(
            MatchRating("r1", "m1", "o1", "me", MatchResultClaim.LOSS, 2, listOf(FairPlayTag.LAGGY), 1.0, true, now - 1000L),
            MatchRating("r2", "m2", "o2", "me", MatchResultClaim.LOSS, 2, listOf(FairPlayTag.LAGGY), 1.0, true, now - 2000L)
        )
        val (clean, _) = ReputationEngine.computeCleanRating(ratings, listOf("m1", "m2"))
        val ping = ReputationEngine.computeAvgPingBars(ratings)
        assertEquals(2.0, ping, 0.01)
        assertTrue("Expected high clean rating despite laggy reports, got $clean", clean >= 90)
    }

    @Test
    fun reliabilityScore_penalizesNoShowsSeparatelyFromCleanRating() {
        assertEquals(100, ReputationEngine.computeReliabilityScore(noShowCount = 0, completedMatches = 20))
        val afterOne = ReputationEngine.computeReliabilityScore(noShowCount = 1, completedMatches = 20)
        val afterFour = ReputationEngine.computeReliabilityScore(noShowCount = 4, completedMatches = 20)
        assertTrue("Expected reliability drop after 1 no-show, got $afterOne", afterOne < 100)
        assertTrue("Expected steeper drop after 4 no-shows", afterFour < afterOne)
    }

    @Test
    fun checkInElapsedSeconds_includesSimulatedNoShowSeconds() {
        val now = 10_000_000L
        val match = sampleMatch(joinedAt = now - 60_000L).copy(simulatedNoShowSeconds = 300L)
        val elapsed = ReputationEngine.computeCheckInElapsedSeconds(match, now)
        assertEquals(360L, elapsed)
        assertTrue(elapsed >= ReputationEngine.NO_SHOW_TIMEOUT_SECONDS)
    }
}
