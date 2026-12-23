package com.example.engine

import com.example.model.FairPlayTag
import com.example.model.GateCheckResult
import com.example.model.MatchRating
import com.example.model.MatchResultClaim
import com.example.model.MatchStatus
import com.example.model.PlayerProfile
import com.example.model.ReputationEvaluation
import com.example.model.ScrimMatch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure, deterministic anti-abuse reputation engine for ScrimHub FC.
 *
 * Implements all 7 anti-abuse rules:
 * 1. Verified Match Gate: >= 6 mins elapsed, <= 2 hours elapsed, both joined, 1 rating/player/match.
 * 2. Separate Metrics: clean_rating (0-100%, conduct tags only) != avg_ping_bars (1.0-5.0, connection only).
 * 3. 2-Unique-Opponent Rule: single negative tag causes ZERO penalty; >= 2 unique opponents
 *    within last 10 verified matches triggers drop.
 * 4. Rater Credibility Weighting: hidden rater_trust_score (0.1..1.0); dampens if negative tags >70% of losses.
 * 5. Same-Opponent Cooldown: two players affect each other's reputation at most once every 7 days.
 * 6. Rolling Window: clean_rating over last 20 verified matches; avg_ping_bars over last 10 verified matches.
 * 7. Dispute Handling: both players claiming 'win' -> status = DISPUTED, 0 leaderboard points.
 */
object ReputationEngine {

    const val MIN_MATCH_ELAPSED_SECONDS = 6L * 60L          // 6 minutes
    const val MAX_MATCH_ELAPSED_SECONDS = 2L * 60L * 60L    // 2 hours
    const val NO_SHOW_TIMEOUT_SECONDS = 5L * 60L            // 5-minute join check-in gate
    const val SAME_OPPONENT_COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L // 7 days
    const val CLEAN_RATING_WINDOW = 20
    const val PING_BARS_WINDOW = 10
    const val CORROBORATION_WINDOW = 10
    const val MIN_TRUST_SCORE = 0.1
    const val MAX_TRUST_SCORE = 1.0
    const val NEGATIVE_LOSS_THRESHOLD = 0.70

    fun computeCheckInElapsedSeconds(match: ScrimMatch, nowMillis: Long = System.currentTimeMillis()): Long {
        val realElapsed = max(0L, (nowMillis - match.joinedAt) / 1000L)
        return realElapsed + match.simulatedNoShowSeconds
    }

    /** Separate Reliability metric (0..100%) tracking ghosting/no-shows independently from Clean %. */
    fun computeReliabilityScore(noShowCount: Int, completedMatches: Int): Int {
        val totalAttempts = max(1, completedMatches + noShowCount)
        val penaltyRatio = noShowCount.toDouble() / totalAttempts.toDouble()
        return (100.0 - (penaltyRatio * 100.0) - (noShowCount * 2.0)).roundToInt().coerceIn(0, 100)
    }

    fun computeElapsedSeconds(match: ScrimMatch, nowMillis: Long = System.currentTimeMillis()): Long {
        val realElapsed = max(0L, (nowMillis - match.joinedAt) / 1000L)
        return realElapsed + match.simulatedElapsedSeconds
    }

    /** Rule 1: Verified Match Gate */
    fun checkRatingGate(
        match: ScrimMatch,
        raterId: String,
        existingRatingsForMatch: List<MatchRating>,
        nowMillis: Long = System.currentTimeMillis()
    ): GateCheckResult {
        val elapsed = computeElapsedSeconds(match, nowMillis)
        if (match.hostId.isBlank() || match.guestId.isBlank() || match.hostId == match.guestId) {
            return GateCheckResult(
                allowed = false,
                reason = "Both players must join before rating.",
                elapsedSeconds = elapsed
            )
        }
        if (existingRatingsForMatch.any { it.raterId == raterId }) {
            return GateCheckResult(
                allowed = false,
                reason = "You have already rated this match.",
                elapsedSeconds = elapsed
            )
        }
        if (elapsed < MIN_MATCH_ELAPSED_SECONDS) {
            val remaining = MIN_MATCH_ELAPSED_SECONDS - elapsed
            val mins = remaining / 60
            val secs = remaining % 60
            return GateCheckResult(
                allowed = false,
                reason = "Wait %d:%02d more to unlock rating (6-min anti-abuse gate).".format(mins, secs),
                elapsedSeconds = elapsed
            )
        }
        if (elapsed > MAX_MATCH_ELAPSED_SECONDS) {
            return GateCheckResult(
                allowed = false,
                reason = "Rating window expired (locked after 2 hours).",
                elapsedSeconds = elapsed
            )
        }
        return GateCheckResult(allowed = true, elapsedSeconds = elapsed)
    }

    /** Rule 7: Dispute Handling */
    fun resolveMatchStatus(
        firstClaim: MatchResultClaim,
        secondClaim: MatchResultClaim
    ): MatchStatus {
        return if (firstClaim == MatchResultClaim.WIN && secondClaim == MatchResultClaim.WIN) {
            MatchStatus.DISPUTED
        } else {
            MatchStatus.VERIFIED
        }
    }

    /**
     * Rule 5: Same-Opponent Cooldown (7 days).
     * Returns true if this rating should affect the ratee's reputation metrics.
     */
    fun isWithinSameOpponentCooldown(
        raterId: String,
        rateeId: String,
        previousRatingsBetweenPair: List<MatchRating>,
        nowMillis: Long
    ): Boolean {
        return previousRatingsBetweenPair.any { rating ->
            rating.raterId == raterId &&
                rating.rateeId == rateeId &&
                rating.countsTowardReputation &&
                (nowMillis - rating.createdAt) < SAME_OPPONENT_COOLDOWN_MS
        }
    }

    /**
     * Rule 4: Rater Credibility Weighting (hidden 0.1..1.0).
     * If a player submits negative sportsmanship tags on >70% of their losses,
     * dampen their voting weight smoothly.
     */
    fun computeRaterTrustScore(ratingsSubmittedByRater: List<MatchRating>): Double {
        val losses = ratingsSubmittedByRater.filter { it.resultClaim == MatchResultClaim.LOSS }
        if (losses.size < 3) return MAX_TRUST_SCORE

        val negativeOnLosses = losses.count { rating ->
            rating.tags.any { it.isNegativeConduct }
        }
        val ratio = negativeOnLosses.toDouble() / losses.size.toDouble()
        return if (ratio > NEGATIVE_LOSS_THRESHOLD) {
            // Smoothly dampen from 0.60 down to 0.10 as negative-on-loss ratio approaches 1.0
            val excess = (ratio - NEGATIVE_LOSS_THRESHOLD) / (1.0 - NEGATIVE_LOSS_THRESHOLD)
            val dampened = 0.60 - (excess * 0.50)
            dampened.coerceIn(MIN_TRUST_SCORE, MAX_TRUST_SCORE)
        } else {
            // Small boost back toward 1.0 for balanced raters
            MAX_TRUST_SCORE
        }
    }

    /**
     * Rules 2, 3, 4, 5, 6: Compute clean_rating (rolling 20 verified matches)
     * completely separate from avg_ping_bars (rolling 10 verified matches).
     *
     * Negative conduct tags ONLY apply a penalty when >= 2 unique opponents
     * report the SAME negative tag inside the player's last 10 verified matches.
     */
    fun computeCleanRating(
        ratingsReceived: List<MatchRating>,
        verifiedMatchIdsOrderedNewestFirst: List<String>
    ): Pair<Int, List<FairPlayTag>> {
        val eligible = ratingsReceived
            .filter { it.countsTowardReputation }
            .sortedByDescending { it.createdAt }

        val last20MatchIds = verifiedMatchIdsOrderedNewestFirst.take(CLEAN_RATING_WINDOW).toSet()
        val window20Ratings = if (last20MatchIds.isEmpty()) {
            eligible.take(CLEAN_RATING_WINDOW)
        } else {
            eligible.filter { it.matchId in last20MatchIds }.ifEmpty { eligible.take(CLEAN_RATING_WINDOW) }
        }

        val last10MatchIds = verifiedMatchIdsOrderedNewestFirst.take(CORROBORATION_WINDOW).toSet()
        val window10Ratings = if (last10MatchIds.isEmpty()) {
            eligible.take(CORROBORATION_WINDOW)
        } else {
            eligible.filter { it.matchId in last10MatchIds }.ifEmpty { eligible.take(CORROBORATION_WINDOW) }
        }

        if (window20Ratings.isEmpty()) return 96 to emptyList()

        // Find which negative conduct tags are corroborated by >= 2 UNIQUE opponents in last 10 matches
        val negativeTags = FairPlayTag.entries.filter { it.isNegativeConduct }
        val uniqueReportersByTag: Map<FairPlayTag, Set<String>> = negativeTags.associateWith { tag ->
            window10Ratings
                .filter { tag in it.tags }
                .map { it.raterId }
                .toSet()
        }

        val corroboratedTags = uniqueReportersByTag.filterValues { it.size >= 2 }.keys
        val singleReportIgnored = uniqueReportersByTag.filterValues { it.size == 1 }.keys.toList()

        // Baseline starts high for good standing and reacts to corroborated negative tags + positive tags
        var positiveWeight = 0.0
        var totalPositivePossible = 0.0
        for (rating in window20Ratings) {
            val weight = rating.raterTrustAtSubmission.coerceIn(MIN_TRUST_SCORE, MAX_TRUST_SCORE)
            totalPositivePossible += weight
            val hasPositive = rating.tags.any { !it.isNegativeConduct && !it.isConnectionOnly }
            if (hasPositive) positiveWeight += weight
        }

        // Neutral base score 92, +8 bonus from corroborated positive tags
        val positiveBonus = if (totalPositivePossible > 0.0) {
            ((positiveWeight / totalPositivePossible) * 8.0)
        } else 4.0

        var penalty = 0.0
        for (tag in corroboratedTags) {
            val tagReports = window10Ratings.filter { tag in it.tags }
            val uniqueWeightedReports = tagReports
                .groupBy { it.raterId }
                .values
                .sumOf { list -> list.maxOf { it.raterTrustAtSubmission.coerceIn(MIN_TRUST_SCORE, MAX_TRUST_SCORE) } }

            val basePenaltyPerTag = when (tag) {
                FairPlayTag.RAGE_QUIT -> 9.0
                FairPlayTag.BACK_PASSER -> 5.5
                else -> 0.0
            }
            // Scaled by trust weights of unique reporters (so dampened raters carry less weight)
            penalty += basePenaltyPerTag * max(0.35, min(2.5, uniqueWeightedReports * 0.75))
        }

        val finalScore = (92.0 + positiveBonus - penalty).roundToInt().coerceIn(0, 100)
        return finalScore to singleReportIgnored
    }

    /** Rule 2 & 6: Separate connection quality metric over last 10 verified matches. */
    fun computeAvgPingBars(ratingsReceived: List<MatchRating>): Double {
        val eligible = ratingsReceived
            .sortedByDescending { it.createdAt }
            .take(PING_BARS_WINDOW)
        if (eligible.isEmpty()) return 4.5
        val weightedSum = eligible.sumOf { it.connectionBars.coerceIn(1, 5).toDouble() }
        val avg = weightedSum / eligible.size.toDouble()
        return ((avg * 10.0).roundToInt() / 10.0).coerceIn(1.0, 5.0)
    }

    /**
     * Weighted Verified Scrim Points:
     * - Disputed match -> 0 points
     * - Base: Win 30, Draw 12, Loss 6
     * - Opponent Division multiplier (Div 1 gives highest boost)
     * - Opponent Clean % multiplier (Clean lobbies reward more)
     */
    fun computeVerifiedScrimPoints(
        status: MatchStatus,
        playerClaim: MatchResultClaim,
        opponent: PlayerProfile,
        isRankedLadder: Boolean
    ): Int {
        if (status == MatchStatus.DISPUTED || status == MatchStatus.CANCELLED) return 0
        val base = when (playerClaim) {
            MatchResultClaim.WIN -> 30
            MatchResultClaim.DRAW -> 12
            MatchResultClaim.LOSS -> 6
        }
        val divisionMultiplier = 1.0 + ((11 - opponent.division.coerceIn(1, 10)) * 0.05) // 1.05..1.50
        val cleanMultiplier = if (opponent.cleanRating >= 95) 1.15 else if (opponent.cleanRating >= 90) 1.05 else 0.95
        val ladderBonus = if (isRankedLadder) 1.25 else 1.0
        return (base * divisionMultiplier * cleanMultiplier * ladderBonus).roundToInt()
    }

    fun evaluateAfterSubmission(
        matchStatus: MatchStatus,
        myClaim: MatchResultClaim,
        opponent: PlayerProfile,
        isRankedLadder: Boolean,
        allRatingsReceivedByOpponent: List<MatchRating>,
        opponentVerifiedMatchIdsNewestFirst: List<String>,
        allRatingsSubmittedByMe: List<MatchRating>,
        cooldownSkipped: Boolean
    ): ReputationEvaluation {
        val (cleanRating, ignoredSingleTags) = computeCleanRating(
            ratingsReceived = allRatingsReceivedByOpponent,
            verifiedMatchIdsOrderedNewestFirst = opponentVerifiedMatchIdsNewestFirst
        )
        val avgPing = computeAvgPingBars(allRatingsReceivedByOpponent)
        val newTrust = computeRaterTrustScore(allRatingsSubmittedByMe)
        val pointsDelta = computeVerifiedScrimPoints(
            status = matchStatus,
            playerClaim = myClaim,
            opponent = opponent,
            isRankedLadder = isRankedLadder
        )
        return ReputationEvaluation(
            cleanRating = cleanRating,
            avgPingBars = avgPing,
            verifiedMatches = opponent.verifiedMatches + if (matchStatus == MatchStatus.VERIFIED) 1 else 0,
            newRaterTrustScore = newTrust,
            singleReportIgnoredTags = ignoredSingleTags,
            cooldownSkipped = cooldownSkipped,
            pointsDelta = pointsDelta,
            finalStatus = matchStatus
        )
    }
}
