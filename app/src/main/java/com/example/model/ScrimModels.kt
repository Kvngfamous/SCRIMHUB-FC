package com.example.model

import kotlin.math.roundToInt

/**
 * Domain models structured 1-to-1 to mirror a Supabase/Firestore backend schema:
 * - profiles / users
 * - lobbies
 * - matches / synced_matches
 * - match_ratings
 * - weekly_leaderboard
 * - tournaments
 */

enum class Platform(val label: String, val dbValue: String) {
    MOBILE("Mobile", "mobile"),
    CONSOLE("Console", "console"),
    PC("PC", "pc");

    companion object {
        fun fromDb(value: String): Platform =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: MOBILE
    }
}

enum class Playstyle(val label: String) {
    QUICK_COUNTER("Quick Counter"),
    POSSESSION("Possession"),
    LONG_BALL_COUNTER("Long Ball Counter"),
    OUT_WIDE("Out Wide"),
    LONG_BALL("Long Ball");

    companion object {
        fun fromLabel(label: String): Playstyle =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: QUICK_COUNTER
    }
}

enum class MatchFormat(val label: String, val dbValue: String) {
    SINGLE("1 Match", "1_match"),
    BO3("Bo3", "bo3");

    companion object {
        fun fromDb(value: String): MatchFormat =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: SINGLE
    }
}

enum class ScrimRule(val label: String, val isSquadPreset: Boolean = false) {
    NO_SMART_ASSIST("No Smart Assist"),
    STANDARD_TEAMS("Standard Teams"),
    BO3("Bo3"),
    NO_LEGEND_BOOST("No Boosters"),
    EXTRA_TIME("Extra Time"),
    LADDER("Ranked/Ladder"),
    DREAM_TEAM_3000("Strength ≤ 3000", isSquadPreset = true),
    U23_ONLY("U-23 Only", isSquadPreset = true),
    AUTHENTIC_CLUB("Authentic Club", isSquadPreset = true)
}

enum class MatchResultClaim(val label: String, val dbValue: String) {
    WIN("I Won", "win"),
    DRAW("Draw", "draw"),
    LOSS("I Lost", "loss");

    fun inverse(): MatchResultClaim = when (this) {
        WIN -> LOSS
        DRAW -> DRAW
        LOSS -> WIN
    }

    companion object {
        fun fromDb(value: String): MatchResultClaim =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: DRAW
    }
}

enum class MatchStatus(val label: String, val dbValue: String) {
    WAITING("Waiting", "waiting"),
    ACTIVE("Active", "active"),
    VERIFIED("Verified", "verified"),
    DISPUTED("Disputed", "disputed"),
    CANCELLED("Cancelled", "cancelled");

    companion object {
        fun fromDb(value: String): MatchStatus =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: ACTIVE
    }
}

enum class FairPlayTag(
    val label: String,
    val isNegativeConduct: Boolean,
    val isConnectionOnly: Boolean
) {
    CLEAN_GAME("Clean Game", isNegativeConduct = false, isConnectionOnly = false),
    GOOD_SPORTSMANSHIP("Good Sportsmanship", isNegativeConduct = false, isConnectionOnly = false),
    BACK_PASSER("Back-passer", isNegativeConduct = true, isConnectionOnly = false),
    RAGE_QUIT("Rage Quit", isNegativeConduct = true, isConnectionOnly = false),
    LAGGY("Laggy", isNegativeConduct = false, isConnectionOnly = true);

    companion object {
        fun fromLabel(label: String): FairPlayTag? =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) }
    }
}

/** Supabase/Firestore table: `profiles` / `users` */
data class PlayerProfile(
    val id: String,
    val username: String,
    val platform: Platform,
    val region: String,
    val division: Int, // 1..10 (1 = highest)
    val playstyle: Playstyle,
    val cleanRating: Int = 96, // 0..100 (sportsmanship only)
    val avgPingBars: Double = 4.5, // 1.0..5.0 (connection quality only)
    /** Separate Reliability metric (0..100%) tracking 5-min join check-in vs no-shows. */
    val reliabilityScore: Int = 98,
    val noShowCount: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val verifiedMatches: Int = 0,
    /** Hidden credibility weight (0.1..1.0). Dampened if negative tags on >70% of losses. */
    val raterTrustScore: Double = 1.0,
    val isOnline: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val playerCodeOverride: String? = null
) {
    val totalDecidedMatches: Int get() = wins + draws + losses
    val winRatePercent: Int
        get() = if (totalDecidedMatches == 0) 0 else ((wins.toDouble() / totalDecidedMatches) * 100.0).roundToInt()
    val isNewPlayer: Boolean get() = verifiedMatches < 5
    val divisionLabel: String get() = "Div $division"
    /** Deterministic shareable player lookup code (e.g., SHF-4K9M2A). */
    val playerCode: String
        get() = playerCodeOverride?.takeIf { it.isNotBlank() } ?: generatePlayerCode(id)
}

private const val PLAYER_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

fun generatePlayerCode(seedId: String): String {
    val input = seedId.ifBlank { "scrimhub" }
    var hash = 0x811C9DC5L
    for (ch in input) {
        hash = hash xor ch.code.toLong()
        hash = (hash * 0x01000193L) and 0xFFFFFFFFL
    }
    val chars = CharArray(6) { idx ->
        hash = ((hash * 1664525L) + 1013904223L + idx) and 0xFFFFFFFFL
        val pos = ((hash ushr 8) % PLAYER_CODE_ALPHABET.length).toInt()
        PLAYER_CODE_ALPHABET[pos]
    }
    return "SHF-${String(chars)}"
}

fun normalizePlayerCodeQuery(raw: String): String {
    val cleaned = raw.trim().uppercase().replace(" ", "").replace("-", "")
    return when {
        cleaned.startsWith("SHF") && cleaned.length == 9 -> "SHF-${cleaned.substring(3)}"
        cleaned.length == 6 && cleaned.all { it.isLetterOrDigit() } && cleaned.any { it.isDigit() } -> "SHF-$cleaned"
        else -> raw.trim().uppercase()
    }
}

data class PlayerSearchResult(
    val profile: PlayerProfile,
    val fromCloud: Boolean = false
)

/** Supabase table: `lobbies` */
data class ScrimLobby(
    val id: String,
    val hostId: String,
    val roomCode: String, // Masked until someone joins
    val format: MatchFormat,
    val isRankedLadder: Boolean,
    val rules: List<String>,
    val minCleanRating: Int,
    val status: String, // "open", "matched", "closed"
    val createdAt: Long = System.currentTimeMillis()
)

/** Supabase table: `matches` */
data class ScrimMatch(
    val id: String,
    val lobbyId: String,
    val hostId: String,
    val guestId: String,
    val roomCode: String,
    val format: MatchFormat,
    val isRankedLadder: Boolean,
    val rules: List<String>,
    val status: MatchStatus,
    val joinedAt: Long,
    val simulatedElapsedSeconds: Long = 0L,
    val opponentCheckedIn: Boolean = false,
    val simulatedNoShowSeconds: Long = 0L,
    val completedAt: Long? = null,
    val hostClaim: MatchResultClaim? = null,
    val guestClaim: MatchResultClaim? = null,
    val pointsAwardedHost: Int = 0,
    val pointsAwardedGuest: Int = 0,
    val screenshotUri: String? = null,
    val aiHomeScore: Int? = null,
    val aiAwayScore: Int? = null,
    val aiSuggestedResult: MatchResultClaim? = null,
    val aiNotes: String? = null,
    val tournamentId: String? = null,
    val quickChatLog: List<QuickChatMessage> = emptyList()
)

/** Supabase table: `match_ratings` */
data class MatchRating(
    val id: String,
    val matchId: String,
    val raterId: String,
    val rateeId: String,
    val resultClaim: MatchResultClaim,
    val connectionBars: Int, // 1..5
    val tags: List<FairPlayTag>,
    val raterTrustAtSubmission: Double,
    val countsTowardReputation: Boolean = true,
    val createdAt: Long
)

/** Supabase table: `weekly_leaderboard` */
data class WeeklyLeaderboardRow(
    val playerId: String,
    val weekKey: String,
    val points: Int,
    val matchesPlayed: Int,
    val wins: Int,
    val cleanRatingSnapshot: Int,
    val updatedAt: Long
)

data class ScoreboardScanResult(
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: Int,
    val awayScore: Int,
    val suggestedResult: MatchResultClaim,
    val confidence: String,
    val notes: String,
    val authenticityVerdict: String = "LIKELY_AUTHENTIC", // LIKELY_AUTHENTIC | SUSPICIOUS_EDITED | LIKELY_AI_GENERATED | NOT_A_SCOREBOARD
    val tamperRiskScore: Int = 0, // 0..100
    val tamperSignals: List<String> = emptyList(),
    val isGenuineScoreboard: Boolean = true,
    val namesMatchExpected: Boolean = true
) {
    val scoreText: String get() = "$homeScore - $awayScore"
    val isFlagged: Boolean
        get() = authenticityVerdict != "LIKELY_AUTHENTIC" || tamperRiskScore >= 40 || !isGenuineScoreboard

    val verdictLabel: String
        get() = when (authenticityVerdict) {
            "LIKELY_AUTHENTIC" -> "Authentic"
            "SUSPICIOUS_EDITED" -> "Suspicious / Edited"
            "LIKELY_AI_GENERATED" -> "Likely AI-Generated"
            "NOT_A_SCOREBOARD" -> "Not a Scoreboard"
            else -> authenticityVerdict.replace('_', ' ')
        }

    fun notesWithAuthenticity(): String {
        val flagPrefix = if (isFlagged) "[$verdictLabel • ${tamperRiskScore}% risk] " else "[Authentic • ${tamperRiskScore}% risk] "
        val signalsPart = if (tamperSignals.isNotEmpty()) " Signals: ${tamperSignals.joinToString("; ")}." else ""
        return (flagPrefix + notes + signalsPart).take(300)
    }
}

data class QuickChatMessage(
    val senderId: String,
    val senderName: String,
    val message: String,
    val timestampMillis: Long
)

data class LobbyWithHost(
    val lobby: ScrimLobby,
    val host: PlayerProfile,
    val isCloud: Boolean = false,
    val isHostedByMe: Boolean = false
)

data class LeaderboardEntry(
    val rank: Int,
    val player: PlayerProfile,
    val points: Int,
    val matchesPlayed: Int,
    val wins: Int,
    val cleanRating: Int
)

data class H2HRecord(
    val opponent: PlayerProfile,
    val myWins: Int,
    val draws: Int,
    val opponentWins: Int,
    val disputedCount: Int,
    val lastMatchAt: Long,
    val lastStatus: MatchStatus,
    val lastOutcomeLabel: String
) {
    val totalMeetings: Int get() = myWins + draws + opponentWins + disputedCount
    val summaryText: String get() = "$myWins-$draws-$opponentWins"
}

data class PlaystyleBreakdown(
    val playstyle: Playstyle,
    val wins: Int,
    val draws: Int,
    val losses: Int
) {
    val total: Int get() = wins + draws + losses
    val winRatePercent: Int
        get() = if (total == 0) 0 else ((wins.toDouble() / total) * 100.0).roundToInt()
}

data class DisputeRecord(
    val matchId: String,
    val opponentName: String,
    val roomCode: String,
    val myClaim: MatchResultClaim,
    val opponentClaim: MatchResultClaim,
    val aiScoreText: String?,
    val aiNotes: String?,
    val timestampMillis: Long,
    val statusLabel: String
)

data class BracketMatch(
    val id: String,
    val round: String, // "QF", "SF", "FINAL"
    val playerA: String,
    val playerB: String,
    val winner: String? = null,
    val scoreText: String? = null,
    val isUserMatch: Boolean = false
)

data class Tournament(
    val id: String,
    val name: String,
    val region: String,
    val capacity: Int,
    val registeredCount: Int,
    val prizeLabel: String,
    val sponsorLabel: String,
    val startsLabel: String,
    val userRegistered: Boolean,
    val matches: List<BracketMatch>,
    val championName: String? = null
)

data class ActiveMatchUiData(
    val match: ScrimMatch,
    val opponent: PlayerProfile,
    val isHost: Boolean,
    val h2h: H2HRecord?
)

data class GateCheckResult(
    val allowed: Boolean,
    val reason: String? = null,
    val elapsedSeconds: Long = 0L
)

data class ReputationEvaluation(
    val cleanRating: Int,
    val avgPingBars: Double,
    val verifiedMatches: Int,
    val newRaterTrustScore: Double,
    val singleReportIgnoredTags: List<FairPlayTag>,
    val cooldownSkipped: Boolean,
    val pointsDelta: Int,
    val finalStatus: MatchStatus
)

data class SubmitRatingOutcome(
    val success: Boolean,
    val errorMessage: String? = null,
    val status: MatchStatus = MatchStatus.VERIFIED,
    val pointsDelta: Int = 0,
    val newCleanRating: Int = 0,
    val newAvgPingBars: Double = 0.0,
    val notice: String = "",
    val matchId: String = "",
    val opponentName: String = "",
    val roomCode: String = "",
    val format: MatchFormat = MatchFormat.SINGLE
)

val SUPPORTED_REGIONS = listOf(
    "Abuja",
    "Lagos",
    "Port Harcourt",
    "South-South",
    "East (NG)",
    "Ghana",
    "London",
    "Other"
)

val QUICK_CHAT_PRESETS = listOf(
    "I'm in the room",
    "Give me 2 mins",
    "Ready to start",
    "Send code again"
)

val POST_MATCH_CHAT_PRESETS = listOf(
    "GGs!",
    "Close game",
    "Rematch?",
    "Check final score"
)

data class MatchChatMessage(
    val id: String,
    val matchId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val isPreset: Boolean = false,
    val reported: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class PostMatchChatTarget(
    val matchId: String,
    val opponent: PlayerProfile,
    val lastMatchAt: Long,
    val summaryText: String
)

enum class CoinChallengeStatus(val label: String, val dbValue: String) {
    OPEN("Pending", "pending"),
    IN_ESCROW("In Progress", "in_progress"),
    AWAITING_CONFIRMATION("Awaiting Confirm", "awaiting_confirmation"),
    WON("Settled (Win)", "settled"),
    LOST("Settled (Loss)", "settled"),
    DRAW("Settled (Draw)", "settled"),
    DISPUTED("Disputed", "disputed"),
    CANCELLED("Cancelled", "cancelled")
}

enum class ScreenshotHalf(val label: String, val dbValue: String) {
    FIRST("1st Half", "first"),
    SECOND("2nd Half", "second")
}

data class HalfScreenshot(
    val half: ScreenshotHalf,
    val sha256: String,
    val displayLabel: String,
    val uriString: String? = null,
    val uploadedAt: Long = System.currentTimeMillis()
) {
    val shortHash: String get() = sha256.take(10)
}

data class TwoHalfVerificationResult(
    val verdict: String, // VERIFIED_CONSISTENT | SUSPICIOUS_EDITED | LIKELY_AI_GENERATED | SCORE_REGRESSION | NAME_MISMATCH | NOT_A_SCOREBOARD
    val tamperRiskScore: Int, // 0..100
    val firstHalfScore: String,
    val secondHalfScore: String,
    val progressionValid: Boolean,
    val teamsConsistent: Boolean,
    val recommendedWinner: String, // HOME | AWAY | DRAW | REVIEW
    val signals: List<String>,
    val summary: String
) {
    val isFlagged: Boolean
        get() = verdict != "VERIFIED_CONSISTENT" || !progressionValid || !teamsConsistent || tamperRiskScore >= 40
}

/**
 * Free, earnable-only virtual coin challenge (matches PostgreSQL `matches` table).
 * Fixed stake tiers (100, 250, 500), 10% burned rake on win, dual-half screenshots required.
 */
data class VirtualChallenge(
    val id: String,
    val opponentName: String,
    val opponentDivision: Int,
    val opponentRegion: String,
    val stakeCoins: Int,
    val format: MatchFormat,
    val rulesLabel: String,
    val status: CoinChallengeStatus,
    val isUserCreated: Boolean,
    val rakePercent: Int = DEFAULT_RAKE_PERCENT,
    val opponentElo: Int = 1000,
    val firstHalfScreenshot: HalfScreenshot? = null,
    val secondHalfScreenshot: HalfScreenshot? = null,
    val aiVerification: TwoHalfVerificationResult? = null,
    val aiVerifying: Boolean = false,
    val rakeAmountBurned: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val settledAt: Long? = null
) {
    val hasBothHalves: Boolean get() = firstHalfScreenshot != null && secondHalfScreenshot != null
    val poolCoins: Int get() = stakeCoins * 2
    val estimatedWinRake: Int get() = (poolCoins * rakePercent) / 100
    val estimatedWinPayout: Int get() = poolCoins - estimatedWinRake
}

val VIRTUAL_STAKE_OPTIONS = listOf(100, 250, 500)
const val STARTING_PITCH_COINS = 1000
const val DAILY_FREE_COINS_BONUS = 250
const val DAILY_FLOOR_COINS = 200
const val DEFAULT_RAKE_PERCENT = 10
const val STARTING_ELO_RATING = 1000

/**
 * Mirrors PostgreSQL `coin_kind` enum strictly — zero purchase or withdrawal kinds.
 */
enum class WalletTxType(val label: String, val dbValue: String, val signRule: Int) {
    SIGNUP_BONUS("Signup Bonus", "signup_bonus", 1),
    DAILY_LOGIN("Daily Login", "daily_login", 1),
    WEEKLY_BONUS("Weekly Bonus", "weekly_bonus", 1),
    DAILY_FLOOR_TOPUP("Floor Top-Up", "daily_floor_topup", 1),
    SPONSOR_EVENT("Sponsor Event", "sponsor_event", 1),
    ADMIN_GIFT("Admin Gift", "admin_gift", 1),
    STAKE_LOCK("Stake Lock", "stake_lock", -1),
    STAKE_REFUND("Stake Refund", "stake_refund", 1),
    WIN_PAYOUT("Win Payout", "win_payout", 1),
    TOURNAMENT_ENTRY("Tournament Entry", "tournament_entry", -1),
    COSMETIC_UNLOCK("Cosmetic Unlock", "cosmetic_unlock", -1),
    SEASON_RESET("Season Reset", "season_reset", 0)
}

/**
 * Append-only ledger entry mirroring PostgreSQL `coin_ledger`.
 */
data class WalletTransaction(
    val id: String,
    val type: WalletTxType,
    val title: String,
    val amountDelta: Int,
    val balanceAfter: Int = 0,
    val matchId: String? = null,
    val note: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class RatingEvent(
    val id: String,
    val matchId: String,
    val opponentName: String,
    val before: Int,
    val after: Int,
    val kFactor: Int,
    val repeatPairReduced: Boolean,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val delta: Int get() = after - before
}

data class RiskFlag(
    val id: String,
    val flag: String, // "duplicate_screenshot", "repeat_pair", "score_regression", "rapid_losses"
    val detail: String,
    val matchId: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class WalletAuditResult(
    val walletBalance: Int,
    val ledgerSum: Int,
    val totalRakeBurned: Int,
    val entryCount: Int
) {
    val isHealthy: Boolean get() = walletBalance == ledgerSum && walletBalance >= 0
}
