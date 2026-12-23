package com.example.data

import android.content.Context
import com.example.engine.ReputationEngine
import com.example.model.FairPlayTag
import com.example.model.MatchFormat
import com.example.model.MatchRating
import com.example.model.MatchResultClaim
import com.example.model.MatchStatus
import com.example.model.Platform
import com.example.model.PlayerProfile
import com.example.model.Playstyle
import com.example.model.QuickChatMessage
import com.example.model.ScoreboardScanResult
import com.example.model.ScrimLobby
import com.example.model.ScrimMatch
import com.example.model.SubmitRatingOutcome
import com.example.model.WeeklyLeaderboardRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Clean backend abstraction mirroring Supabase/Firestore tables:
 * `profiles`, `lobbies`, `matches`, `match_ratings`, `weekly_leaderboard`.
 */
interface ScrimHubRepository {
    val profiles: Flow<List<PlayerProfile>>
    val openLobbies: Flow<List<ScrimLobby>>
    val matches: Flow<List<ScrimMatch>>
    val ratings: Flow<List<MatchRating>>
    val leaderboard: Flow<List<WeeklyLeaderboardRow>>

    suspend fun ensureSeeded()
    suspend fun resetDemoData()

    fun getCurrentUserId(): String?
    fun isOnboardingCompleted(): Boolean
    fun getActiveMatchId(): String?
    fun setActiveMatchId(matchId: String?)

    fun getPitchCoins(): Int
    fun setPitchCoins(coins: Int)
    fun getLastDailyBonusMillis(): Long
    fun setLastDailyBonusMillis(millis: Long)

    suspend fun completeOnboarding(
        username: String,
        platform: Platform,
        region: String,
        division: Int,
        playstyle: Playstyle,
        useDemoLogin: Boolean
    ): PlayerProfile

    suspend fun updateCurrentProfile(
        username: String,
        platform: Platform,
        region: String,
        division: Int,
        playstyle: Playstyle
    ): PlayerProfile?

    suspend fun hostLobby(
        hostId: String,
        roomCode: String,
        format: MatchFormat,
        isRankedLadder: Boolean,
        rules: List<String>,
        minCleanRating: Int
    ): ScrimMatch

    suspend fun joinLobby(lobbyId: String, guestId: String): ScrimMatch?
    suspend fun startRematch(currentUserId: String, opponentId: String, tournamentId: String? = null): ScrimMatch?

    suspend fun appendQuickChat(matchId: String, senderId: String, senderName: String, message: String)
    suspend fun simulateSixMinutesElapsed(matchId: String)
    suspend fun simulateFiveMinNoShow(matchId: String)
    suspend fun markOpponentCheckedIn(matchId: String)
    suspend fun autoKickNoShowOpponent(matchId: String): PlayerProfile?
    suspend fun leaveActiveMatch(matchId: String)

    suspend fun submitMatchRating(
        matchId: String,
        raterId: String,
        myClaim: MatchResultClaim,
        simulatedOpponentClaim: MatchResultClaim,
        connectionBars: Int,
        selectedTags: List<FairPlayTag>,
        screenshotUri: String?,
        scanResult: ScoreboardScanResult?
    ): SubmitRatingOutcome
}

class LocalScrimHubRepository(
    context: Context,
    private val dao: ScrimDao
) : ScrimHubRepository {

    private val prefs = context.getSharedPreferences("scrimhub_session", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_USER_ID = "current_user_id"
        private const val KEY_ONBOARDED = "onboarding_completed"
        private const val KEY_ACTIVE_MATCH_ID = "active_match_id"
        private const val KEY_PITCH_COINS = "virtual_pitch_coins"
        private const val KEY_LAST_DAILY_BONUS = "last_daily_coin_bonus_ms"
    }

    override val profiles: Flow<List<PlayerProfile>> =
        dao.observeProfiles().map { list -> list.map { it.toDomain() } }

    override val openLobbies: Flow<List<ScrimLobby>> =
        dao.observeOpenLobbies().map { list -> list.map { it.toDomain() } }

    override val matches: Flow<List<ScrimMatch>> =
        dao.observeMatches().map { list -> list.map { it.toDomain() } }

    override val ratings: Flow<List<MatchRating>> =
        dao.observeRatings().map { list -> list.map { it.toDomain() } }

    override val leaderboard: Flow<List<WeeklyLeaderboardRow>> =
        dao.observeLeaderboard().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureSeeded() {
        if (dao.getAllProfiles().isEmpty()) {
            seedAllTables()
        }
    }

    override suspend fun resetDemoData() {
        dao.clearProfiles()
        dao.clearLobbies()
        dao.clearMatches()
        dao.clearRatings()
        dao.clearLeaderboard()
        seedAllTables()
        prefs.edit()
            .putString(KEY_USER_ID, SeedData.DEMO_USER_ID)
            .putBoolean(KEY_ONBOARDED, true)
            .remove(KEY_ACTIVE_MATCH_ID)
            .apply()
    }

    private suspend fun seedAllTables() {
        val now = System.currentTimeMillis()
        dao.upsertProfiles(SeedData.seedProfiles(now).map { it.toEntity() })
        dao.upsertLobbies(SeedData.seedLobbies(now).map { it.toEntity() })
        dao.upsertMatches(SeedData.seedMatches(now).map { it.toEntity() })
        dao.upsertRatings(SeedData.seedRatings(now).map { it.toEntity() })
        dao.upsertLeaderboardRows(SeedData.seedLeaderboard(now).map { it.toEntity() })
    }

    override fun getCurrentUserId(): String? = prefs.getString(KEY_USER_ID, null)
    override fun isOnboardingCompleted(): Boolean = prefs.getBoolean(KEY_ONBOARDED, false)
    override fun getActiveMatchId(): String? = prefs.getString(KEY_ACTIVE_MATCH_ID, null)

    override fun setActiveMatchId(matchId: String?) {
        prefs.edit().apply {
            if (matchId == null) remove(KEY_ACTIVE_MATCH_ID) else putString(KEY_ACTIVE_MATCH_ID, matchId)
        }.apply()
    }

    override fun getPitchCoins(): Int =
        prefs.getInt(KEY_PITCH_COINS, com.example.model.STARTING_PITCH_COINS)

    override fun setPitchCoins(coins: Int) {
        prefs.edit().putInt(KEY_PITCH_COINS, coins.coerceAtLeast(0)).apply()
    }

    override fun getLastDailyBonusMillis(): Long =
        prefs.getLong(KEY_LAST_DAILY_BONUS, 0L)

    override fun setLastDailyBonusMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_DAILY_BONUS, millis).apply()
    }

    override suspend fun completeOnboarding(
        username: String,
        platform: Platform,
        region: String,
        division: Int,
        playstyle: Playstyle,
        useDemoLogin: Boolean
    ): PlayerProfile {
        ensureSeeded()
        val profile = if (useDemoLogin) {
            dao.getProfileById(SeedData.DEMO_USER_ID)?.toDomain() ?: SeedData.demoProfile()
        } else {
            val cleanName = username.trim().take(20).ifBlank { "PitchStarter" }
            val newId = "usr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val fresh = PlayerProfile(
                id = newId,
                username = cleanName,
                platform = platform,
                region = region,
                division = division.coerceIn(1, 10),
                playstyle = playstyle,
                cleanRating = 100,
                avgPingBars = 4.5,
                reliabilityScore = 100,
                noShowCount = 0,
                wins = 0,
                draws = 0,
                losses = 0,
                verifiedMatches = 0,
                raterTrustScore = 1.0,
                isOnline = true,
                createdAt = System.currentTimeMillis()
            )
            dao.upsertProfile(fresh.toEntity())
            fresh
        }
        prefs.edit()
            .putString(KEY_USER_ID, profile.id)
            .putBoolean(KEY_ONBOARDED, true)
            .apply()
        return profile
    }

    override suspend fun updateCurrentProfile(
        username: String,
        platform: Platform,
        region: String,
        division: Int,
        playstyle: Playstyle
    ): PlayerProfile? {
        val uid = getCurrentUserId() ?: return null
        val existing = dao.getProfileById(uid)?.toDomain() ?: return null
        val updated = existing.copy(
            username = username.trim().ifBlank { existing.username },
            platform = platform,
            region = region,
            division = division.coerceIn(1, 10),
            playstyle = playstyle
        )
        dao.upsertProfile(updated.toEntity())
        return updated
    }

    override suspend fun hostLobby(
        hostId: String,
        roomCode: String,
        format: MatchFormat,
        isRankedLadder: Boolean,
        rules: List<String>,
        minCleanRating: Int
    ): ScrimMatch {
        val now = System.currentTimeMillis()
        val lobbyId = "lob_${UUID.randomUUID().toString().take(8)}"
        val matchId = "mat_${UUID.randomUUID().toString().take(8)}"

        val allProfiles = dao.getAllProfiles().map { it.toDomain() }
        val opponent = allProfiles
            .filter { it.id != hostId && it.cleanRating >= minCleanRating }
            .maxByOrNull { it.cleanRating }
            ?: allProfiles.firstOrNull { it.id != hostId }
            ?: SeedData.seedProfiles(now).first { it.id != hostId }

        val normalizedCode = formatRoomCode(roomCode)
        val finalRules = rules.toMutableList().apply {
            if (format == MatchFormat.BO3 && !contains("Bo3")) add("Bo3")
            if (isRankedLadder && !contains("Ranked/Ladder")) add("Ranked/Ladder")
        }

        dao.upsertLobby(
            ScrimLobby(lobbyId, hostId, normalizedCode, format, isRankedLadder, finalRules, minCleanRating, "matched", now).toEntity()
        )

        val activeMatch = ScrimMatch(
            id = matchId,
            lobbyId = lobbyId,
            hostId = hostId,
            guestId = opponent.id,
            roomCode = normalizedCode,
            format = format,
            isRankedLadder = isRankedLadder,
            rules = finalRules,
            status = MatchStatus.ACTIVE,
            joinedAt = now,
            opponentCheckedIn = false,
            quickChatLog = listOf(
                QuickChatMessage(opponent.id, opponent.username, "Joined your scrim room!", now)
            )
        )
        dao.upsertMatch(activeMatch.toEntity())
        setActiveMatchId(matchId)
        return activeMatch
    }

    override suspend fun joinLobby(lobbyId: String, guestId: String): ScrimMatch? {
        val lobby = dao.getLobbyById(lobbyId)?.toDomain() ?: return null
        val now = System.currentTimeMillis()
        val matchId = "mat_${UUID.randomUUID().toString().take(8)}"
        dao.upsertLobby(lobby.copy(status = "matched").toEntity())
        val host = dao.getProfileById(lobby.hostId)?.toDomain()

        val match = ScrimMatch(
            id = matchId,
            lobbyId = lobby.id,
            hostId = lobby.hostId,
            guestId = guestId,
            roomCode = lobby.roomCode,
            format = lobby.format,
            isRankedLadder = lobby.isRankedLadder,
            rules = lobby.rules,
            status = MatchStatus.ACTIVE,
            joinedAt = now,
            opponentCheckedIn = false,
            quickChatLog = if (host != null) {
                listOf(QuickChatMessage(host.id, host.username, "Room is live — ready when you are.", now))
            } else emptyList()
        )
        dao.upsertMatch(match.toEntity())
        setActiveMatchId(matchId)
        return match
    }

    override suspend fun startRematch(currentUserId: String, opponentId: String, tournamentId: String?): ScrimMatch? {
        val opponent = dao.getProfileById(opponentId)?.toDomain() ?: return null
        val now = System.currentTimeMillis()
        val matchId = "mat_${UUID.randomUUID().toString().take(8)}"
        val code = "${(1000..9999).random()}-${(1000..9999).random()}"

        val rules = if (tournamentId != null) {
            listOf("No Smart Assist", "Standard Teams", "City Cup Tie")
        } else {
            listOf("No Smart Assist", "Standard Teams", "Rematch")
        }

        val match = ScrimMatch(
            id = matchId,
            lobbyId = "rematch_${UUID.randomUUID().toString().take(6)}",
            hostId = opponentId,
            guestId = currentUserId,
            roomCode = code,
            format = if (tournamentId != null) MatchFormat.BO3 else MatchFormat.SINGLE,
            isRankedLadder = true,
            rules = rules,
            status = MatchStatus.ACTIVE,
            joinedAt = now,
            opponentCheckedIn = false,
            tournamentId = tournamentId,
            quickChatLog = listOf(
                QuickChatMessage(opponent.id, opponent.username, if (tournamentId != null) "Cup match ready! GLHF." else "Rematch accepted! GLHF.", now)
            )
        )
        dao.upsertMatch(match.toEntity())
        setActiveMatchId(matchId)
        return match
    }

    override suspend fun appendQuickChat(matchId: String, senderId: String, senderName: String, message: String) {
        val match = dao.getMatchById(matchId)?.toDomain() ?: return
        val updatedLog = match.quickChatLog + QuickChatMessage(senderId, senderName, message, System.currentTimeMillis())
        dao.upsertMatch(match.copy(quickChatLog = updatedLog).toEntity())
    }

    override suspend fun simulateSixMinutesElapsed(matchId: String) {
        val match = dao.getMatchById(matchId)?.toDomain() ?: return
        dao.upsertMatch(match.copy(simulatedElapsedSeconds = match.simulatedElapsedSeconds + 390L, opponentCheckedIn = true).toEntity())
    }

    override suspend fun simulateFiveMinNoShow(matchId: String) {
        val match = dao.getMatchById(matchId)?.toDomain() ?: return
        dao.upsertMatch(match.copy(simulatedNoShowSeconds = match.simulatedNoShowSeconds + 305L, opponentCheckedIn = false).toEntity())
    }

    override suspend fun markOpponentCheckedIn(matchId: String) {
        val match = dao.getMatchById(matchId)?.toDomain() ?: return
        dao.upsertMatch(match.copy(opponentCheckedIn = true).toEntity())
    }

    override suspend fun autoKickNoShowOpponent(matchId: String): PlayerProfile? {
        val match = dao.getMatchById(matchId)?.toDomain() ?: return null
        val myId = getCurrentUserId()
        val oppId = if (match.hostId == myId) match.guestId else match.hostId
        val opp = dao.getProfileById(oppId)?.toDomain() ?: return null
        val newNoShows = opp.noShowCount + 1
        val newReliability = ReputationEngine.computeReliabilityScore(newNoShows, opp.verifiedMatches)
        val updatedOpp = opp.copy(noShowCount = newNoShows, reliabilityScore = newReliability)
        dao.upsertProfile(updatedOpp.toEntity())
        dao.upsertMatch(match.copy(status = MatchStatus.CANCELLED, completedAt = System.currentTimeMillis()).toEntity())
        setActiveMatchId(null)
        return updatedOpp
    }

    override suspend fun leaveActiveMatch(matchId: String) {
        val match = dao.getMatchById(matchId)?.toDomain()
        if (match != null) {
            dao.upsertMatch(match.copy(status = MatchStatus.CANCELLED, completedAt = System.currentTimeMillis()).toEntity())
            val lobby = dao.getLobbyById(match.lobbyId)?.toDomain()
            if (lobby != null && lobby.status == "matched") {
                dao.upsertLobby(lobby.copy(status = "open").toEntity())
            }
        }
        setActiveMatchId(null)
    }

    override suspend fun submitMatchRating(
        matchId: String,
        raterId: String,
        myClaim: MatchResultClaim,
        simulatedOpponentClaim: MatchResultClaim,
        connectionBars: Int,
        selectedTags: List<FairPlayTag>,
        screenshotUri: String?,
        scanResult: ScoreboardScanResult?
    ): SubmitRatingOutcome {
        val now = System.currentTimeMillis()
        val match = dao.getMatchById(matchId)?.toDomain()
            ?: return SubmitRatingOutcome(success = false, errorMessage = "Active match not found.")
        val existingRatings = dao.getRatingsForMatch(matchId).map { it.toDomain() }

        val gate = ReputationEngine.checkRatingGate(match, raterId, existingRatings, now)
        if (!gate.allowed) {
            return SubmitRatingOutcome(success = false, errorMessage = gate.reason)
        }

        val isHost = match.hostId == raterId
        val opponentId = if (isHost) match.guestId else match.hostId
        val me = dao.getProfileById(raterId)?.toDomain()
            ?: return SubmitRatingOutcome(success = false, errorMessage = "Profile not found.")
        val opponent = dao.getProfileById(opponentId)?.toDomain()
            ?: return SubmitRatingOutcome(success = false, errorMessage = "Opponent not found.")

        val finalStatus = ReputationEngine.resolveMatchStatus(myClaim, simulatedOpponentClaim)
        val pairRatings = dao.getRatingsBetweenPair(raterId, opponentId).map { it.toDomain() }
        val withinCooldown = ReputationEngine.isWithinSameOpponentCooldown(raterId, opponentId, pairRatings, now)

        dao.upsertRating(
            MatchRating(
                id = "rat_${UUID.randomUUID().toString().take(8)}",
                matchId = matchId, raterId = raterId, rateeId = opponentId,
                resultClaim = myClaim, connectionBars = connectionBars.coerceIn(1, 5),
                tags = selectedTags.take(2), raterTrustAtSubmission = me.raterTrustScore,
                countsTowardReputation = !withinCooldown, createdAt = now
            ).toEntity()
        )
        dao.upsertRating(
            MatchRating(
                id = "rat_${UUID.randomUUID().toString().take(8)}",
                matchId = matchId, raterId = opponentId, rateeId = raterId,
                resultClaim = simulatedOpponentClaim, connectionBars = 5,
                tags = if (finalStatus == MatchStatus.VERIFIED) listOf(FairPlayTag.CLEAN_GAME) else emptyList(),
                raterTrustAtSubmission = opponent.raterTrustScore,
                countsTowardReputation = !withinCooldown, createdAt = now
            ).toEntity()
        )

        val oppRatingsReceived = dao.getRatingsReceivedBy(opponentId).map { it.toDomain() }
        val oppVerifiedIds = dao.getMatchesForPlayer(opponentId).map { it.toDomain() }
            .filter { it.status == MatchStatus.VERIFIED }.sortedByDescending { it.completedAt ?: it.joinedAt }.map { it.id }
        val mySubmittedRatings = dao.getRatingsSubmittedBy(raterId).map { it.toDomain() }
        val myReceivedRatings = dao.getRatingsReceivedBy(raterId).map { it.toDomain() }
        val myVerifiedIds = dao.getMatchesForPlayer(raterId).map { it.toDomain() }
            .filter { it.status == MatchStatus.VERIFIED }.sortedByDescending { it.completedAt ?: it.joinedAt }.map { it.id }

        val evalForOpp = ReputationEngine.evaluateAfterSubmission(
            finalStatus, myClaim, opponent, match.isRankedLadder,
            oppRatingsReceived, oppVerifiedIds, mySubmittedRatings, withinCooldown
        )

        val myPointsDelta = ReputationEngine.computeVerifiedScrimPoints(finalStatus, myClaim, opponent, match.isRankedLadder)
        val oppPointsDelta = ReputationEngine.computeVerifiedScrimPoints(finalStatus, simulatedOpponentClaim, me, match.isRankedLadder)

        dao.upsertMatch(
            match.copy(
                status = finalStatus,
                completedAt = now,
                hostClaim = if (isHost) myClaim else simulatedOpponentClaim,
                guestClaim = if (isHost) simulatedOpponentClaim else myClaim,
                pointsAwardedHost = if (isHost) myPointsDelta else oppPointsDelta,
                pointsAwardedGuest = if (isHost) oppPointsDelta else myPointsDelta,
                screenshotUri = screenshotUri,
                aiHomeScore = scanResult?.homeScore,
                aiAwayScore = scanResult?.awayScore,
                aiSuggestedResult = scanResult?.suggestedResult,
                aiNotes = scanResult?.notesWithAuthenticity()
            ).toEntity()
        )

        val (myClean, _) = ReputationEngine.computeCleanRating(myReceivedRatings, listOf(matchId) + myVerifiedIds)
        val myPing = ReputationEngine.computeAvgPingBars(myReceivedRatings)
        val updatedMe = me.copy(
            cleanRating = myClean,
            avgPingBars = myPing,
            wins = me.wins + if (finalStatus == MatchStatus.VERIFIED && myClaim == MatchResultClaim.WIN) 1 else 0,
            draws = me.draws + if (finalStatus == MatchStatus.VERIFIED && myClaim == MatchResultClaim.DRAW) 1 else 0,
            losses = me.losses + if (finalStatus == MatchStatus.VERIFIED && myClaim == MatchResultClaim.LOSS) 1 else 0,
            verifiedMatches = me.verifiedMatches + if (finalStatus == MatchStatus.VERIFIED) 1 else 0,
            raterTrustScore = evalForOpp.newRaterTrustScore
        )
        dao.upsertProfile(updatedMe.toEntity())

        val updatedOpp = opponent.copy(
            cleanRating = evalForOpp.cleanRating,
            avgPingBars = evalForOpp.avgPingBars,
            wins = opponent.wins + if (finalStatus == MatchStatus.VERIFIED && simulatedOpponentClaim == MatchResultClaim.WIN) 1 else 0,
            draws = opponent.draws + if (finalStatus == MatchStatus.VERIFIED && simulatedOpponentClaim == MatchResultClaim.DRAW) 1 else 0,
            losses = opponent.losses + if (finalStatus == MatchStatus.VERIFIED && simulatedOpponentClaim == MatchResultClaim.LOSS) 1 else 0,
            verifiedMatches = evalForOpp.verifiedMatches
        )
        dao.upsertProfile(updatedOpp.toEntity())

        if (finalStatus == MatchStatus.VERIFIED) {
            val wk = SeedData.currentWeekKey(now)
            val myRow = dao.getLeaderboardRow(raterId)?.toDomain()
                ?: WeeklyLeaderboardRow(raterId, wk, 0, 0, 0, updatedMe.cleanRating, now)
            dao.upsertLeaderboardRow(
                myRow.copy(
                    weekKey = wk, points = myRow.points + myPointsDelta,
                    matchesPlayed = myRow.matchesPlayed + 1,
                    wins = myRow.wins + if (myClaim == MatchResultClaim.WIN) 1 else 0,
                    cleanRatingSnapshot = updatedMe.cleanRating, updatedAt = now
                ).toEntity()
            )
            val oppRow = dao.getLeaderboardRow(opponentId)?.toDomain()
                ?: WeeklyLeaderboardRow(opponentId, wk, 0, 0, 0, updatedOpp.cleanRating, now)
            dao.upsertLeaderboardRow(
                oppRow.copy(
                    weekKey = wk, points = oppRow.points + oppPointsDelta,
                    matchesPlayed = oppRow.matchesPlayed + 1,
                    wins = oppRow.wins + if (simulatedOpponentClaim == MatchResultClaim.WIN) 1 else 0,
                    cleanRatingSnapshot = updatedOpp.cleanRating, updatedAt = now
                ).toEntity()
            )
        }

        setActiveMatchId(null)

        val notice = when {
            finalStatus == MatchStatus.DISPUTED -> "Both claimed win — marked DISPUTED (0 pts). Logged in Dispute History."
            withinCooldown -> "Verified (+$myPointsDelta pts). 7-day pair cooldown: reputation unchanged."
            evalForOpp.singleReportIgnoredTags.isNotEmpty() -> {
                val tagNames = evalForOpp.singleReportIgnoredTags.joinToString { it.label }
                "Verified (+$myPointsDelta pts). 1st '$tagNames' report logged (no solo penalty)."
            }
            scanResult != null -> "AI-verified ${scanResult.scoreText}! +$myPointsDelta pts synced."
            else -> "Match Verified! +$myPointsDelta pts added to Weekly Leaderboard."
        }

        return SubmitRatingOutcome(
            success = true,
            status = finalStatus,
            pointsDelta = myPointsDelta,
            newCleanRating = updatedMe.cleanRating,
            newAvgPingBars = updatedMe.avgPingBars,
            notice = notice,
            matchId = matchId,
            opponentName = opponent.username,
            roomCode = match.roomCode,
            format = match.format
        )
    }

    private fun formatRoomCode(input: String): String {
        val digits = input.filter { it.isDigit() }
        return if (digits.length == 8) "${digits.substring(0, 4)}-${digits.substring(4, 8)}"
        else input.trim().ifBlank { "${(1000..9999).random()}-${(1000..9999).random()}" }
    }
}
