package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.FairPlayTag
import com.example.model.MatchFormat
import com.example.model.MatchRating
import com.example.model.MatchResultClaim
import com.example.model.MatchStatus
import com.example.model.Platform
import com.example.model.PlayerProfile
import com.example.model.Playstyle
import com.example.model.QuickChatMessage
import com.example.model.ScrimLobby
import com.example.model.ScrimMatch
import com.example.model.WeeklyLeaderboardRow

private const val LIST_DELIM = "||"
private const val CHAT_ROW_DELIM = ";;;"
private const val CHAT_FIELD_DELIM = ":::"

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val platform: String,
    val region: String,
    val division: Int,
    val playstyle: String,
    val cleanRating: Int,
    val avgPingBars: Double,
    val reliabilityScore: Int,
    val noShowCount: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val verifiedMatches: Int,
    val raterTrustScore: Double,
    val isOnline: Boolean,
    val createdAt: Long
)

@Entity(tableName = "lobbies")
data class LobbyEntity(
    @PrimaryKey val id: String,
    val hostId: String,
    val roomCode: String,
    val format: String,
    val isRankedLadder: Boolean,
    val rulesSerialized: String,
    val minCleanRating: Int,
    val status: String,
    val createdAt: Long
)

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val lobbyId: String,
    val hostId: String,
    val guestId: String,
    val roomCode: String,
    val format: String,
    val isRankedLadder: Boolean,
    val rulesSerialized: String,
    val status: String,
    val joinedAt: Long,
    val simulatedElapsedSeconds: Long,
    val opponentCheckedIn: Boolean,
    val simulatedNoShowSeconds: Long,
    val completedAt: Long?,
    val hostClaim: String?,
    val guestClaim: String?,
    val pointsAwardedHost: Int,
    val pointsAwardedGuest: Int,
    val screenshotUri: String?,
    val aiHomeScore: Int?,
    val aiAwayScore: Int?,
    val aiSuggestedResult: String?,
    val aiNotes: String?,
    val tournamentId: String?,
    val quickChatSerialized: String
)

@Entity(tableName = "match_ratings")
data class MatchRatingEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val raterId: String,
    val rateeId: String,
    val resultClaim: String,
    val connectionBars: Int,
    val tagsSerialized: String,
    val raterTrustAtSubmission: Double,
    val countsTowardReputation: Boolean,
    val createdAt: Long
)

@Entity(tableName = "weekly_leaderboard")
data class WeeklyLeaderboardEntity(
    @PrimaryKey val playerId: String,
    val weekKey: String,
    val points: Int,
    val matchesPlayed: Int,
    val wins: Int,
    val cleanRatingSnapshot: Int,
    val updatedAt: Long
)

// Mappers
fun ProfileEntity.toDomain(): PlayerProfile = PlayerProfile(
    id = id,
    username = username,
    platform = Platform.fromDb(platform),
    region = region,
    division = division,
    playstyle = Playstyle.fromLabel(playstyle),
    cleanRating = cleanRating,
    avgPingBars = avgPingBars,
    reliabilityScore = reliabilityScore,
    noShowCount = noShowCount,
    wins = wins,
    draws = draws,
    losses = losses,
    verifiedMatches = verifiedMatches,
    raterTrustScore = raterTrustScore,
    isOnline = isOnline,
    createdAt = createdAt
)

fun PlayerProfile.toEntity(): ProfileEntity = ProfileEntity(
    id = id,
    username = username,
    platform = platform.dbValue,
    region = region,
    division = division,
    playstyle = playstyle.label,
    cleanRating = cleanRating,
    avgPingBars = avgPingBars,
    reliabilityScore = reliabilityScore,
    noShowCount = noShowCount,
    wins = wins,
    draws = draws,
    losses = losses,
    verifiedMatches = verifiedMatches,
    raterTrustScore = raterTrustScore,
    isOnline = isOnline,
    createdAt = createdAt
)

fun LobbyEntity.toDomain(): ScrimLobby = ScrimLobby(
    id = id,
    hostId = hostId,
    roomCode = roomCode,
    format = MatchFormat.fromDb(format),
    isRankedLadder = isRankedLadder,
    rules = if (rulesSerialized.isBlank()) emptyList() else rulesSerialized.split(LIST_DELIM),
    minCleanRating = minCleanRating,
    status = status,
    createdAt = createdAt
)

fun ScrimLobby.toEntity(): LobbyEntity = LobbyEntity(
    id = id,
    hostId = hostId,
    roomCode = roomCode,
    format = format.dbValue,
    isRankedLadder = isRankedLadder,
    rulesSerialized = rules.joinToString(LIST_DELIM),
    minCleanRating = minCleanRating,
    status = status,
    createdAt = createdAt
)

private fun decodeChatLog(raw: String): List<QuickChatMessage> {
    if (raw.isBlank()) return emptyList()
    return raw.split(CHAT_ROW_DELIM).mapNotNull { row ->
        val parts = row.split(CHAT_FIELD_DELIM)
        if (parts.size == 4) {
            QuickChatMessage(
                senderId = parts[0],
                senderName = parts[1],
                message = parts[2],
                timestampMillis = parts[3].toLongOrNull() ?: 0L
            )
        } else null
    }
}

private fun encodeChatLog(messages: List<QuickChatMessage>): String {
    return messages.joinToString(CHAT_ROW_DELIM) { msg ->
        val safeMsg = msg.message.replace(CHAT_ROW_DELIM, " ").replace(CHAT_FIELD_DELIM, " ")
        val safeName = msg.senderName.replace(CHAT_ROW_DELIM, " ").replace(CHAT_FIELD_DELIM, " ")
        "${msg.senderId}$CHAT_FIELD_DELIM$safeName$CHAT_FIELD_DELIM$safeMsg$CHAT_FIELD_DELIM${msg.timestampMillis}"
    }
}

fun MatchEntity.toDomain(): ScrimMatch = ScrimMatch(
    id = id,
    lobbyId = lobbyId,
    hostId = hostId,
    guestId = guestId,
    roomCode = roomCode,
    format = MatchFormat.fromDb(format),
    isRankedLadder = isRankedLadder,
    rules = if (rulesSerialized.isBlank()) emptyList() else rulesSerialized.split(LIST_DELIM),
    status = MatchStatus.fromDb(status),
    joinedAt = joinedAt,
    simulatedElapsedSeconds = simulatedElapsedSeconds,
    opponentCheckedIn = opponentCheckedIn,
    simulatedNoShowSeconds = simulatedNoShowSeconds,
    completedAt = completedAt,
    hostClaim = hostClaim?.let { MatchResultClaim.fromDb(it) },
    guestClaim = guestClaim?.let { MatchResultClaim.fromDb(it) },
    pointsAwardedHost = pointsAwardedHost,
    pointsAwardedGuest = pointsAwardedGuest,
    screenshotUri = screenshotUri,
    aiHomeScore = aiHomeScore,
    aiAwayScore = aiAwayScore,
    aiSuggestedResult = aiSuggestedResult?.let { MatchResultClaim.fromDb(it) },
    aiNotes = aiNotes,
    tournamentId = tournamentId,
    quickChatLog = decodeChatLog(quickChatSerialized)
)

fun ScrimMatch.toEntity(): MatchEntity = MatchEntity(
    id = id,
    lobbyId = lobbyId,
    hostId = hostId,
    guestId = guestId,
    roomCode = roomCode,
    format = format.dbValue,
    isRankedLadder = isRankedLadder,
    rulesSerialized = rules.joinToString(LIST_DELIM),
    status = status.dbValue,
    joinedAt = joinedAt,
    simulatedElapsedSeconds = simulatedElapsedSeconds,
    opponentCheckedIn = opponentCheckedIn,
    simulatedNoShowSeconds = simulatedNoShowSeconds,
    completedAt = completedAt,
    hostClaim = hostClaim?.dbValue,
    guestClaim = guestClaim?.dbValue,
    pointsAwardedHost = pointsAwardedHost,
    pointsAwardedGuest = pointsAwardedGuest,
    screenshotUri = screenshotUri,
    aiHomeScore = aiHomeScore,
    aiAwayScore = aiAwayScore,
    aiSuggestedResult = aiSuggestedResult?.dbValue,
    aiNotes = aiNotes,
    tournamentId = tournamentId,
    quickChatSerialized = encodeChatLog(quickChatLog)
)

fun MatchRatingEntity.toDomain(): MatchRating = MatchRating(
    id = id,
    matchId = matchId,
    raterId = raterId,
    rateeId = rateeId,
    resultClaim = MatchResultClaim.fromDb(resultClaim),
    connectionBars = connectionBars,
    tags = if (tagsSerialized.isBlank()) emptyList() else tagsSerialized.split(LIST_DELIM).mapNotNull { FairPlayTag.fromLabel(it) },
    raterTrustAtSubmission = raterTrustAtSubmission,
    countsTowardReputation = countsTowardReputation,
    createdAt = createdAt
)

fun MatchRating.toEntity(): MatchRatingEntity = MatchRatingEntity(
    id = id,
    matchId = matchId,
    raterId = raterId,
    rateeId = rateeId,
    resultClaim = resultClaim.dbValue,
    connectionBars = connectionBars,
    tagsSerialized = tags.joinToString(LIST_DELIM) { it.label },
    raterTrustAtSubmission = raterTrustAtSubmission,
    countsTowardReputation = countsTowardReputation,
    createdAt = createdAt
)

fun WeeklyLeaderboardEntity.toDomain(): WeeklyLeaderboardRow = WeeklyLeaderboardRow(
    playerId = playerId,
    weekKey = weekKey,
    points = points,
    matchesPlayed = matchesPlayed,
    wins = wins,
    cleanRatingSnapshot = cleanRatingSnapshot,
    updatedAt = updatedAt
)

fun WeeklyLeaderboardRow.toEntity(): WeeklyLeaderboardEntity = WeeklyLeaderboardEntity(
    playerId = playerId,
    weekKey = weekKey,
    points = points,
    matchesPlayed = matchesPlayed,
    wins = wins,
    cleanRatingSnapshot = cleanRatingSnapshot,
    updatedAt = updatedAt
)
