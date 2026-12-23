package com.example.data

import com.example.model.BracketMatch
import com.example.model.FairPlayTag
import com.example.model.MatchFormat
import com.example.model.MatchRating
import com.example.model.MatchResultClaim
import com.example.model.MatchStatus
import com.example.model.Platform
import com.example.model.PlayerProfile
import com.example.model.Playstyle
import com.example.model.ScrimLobby
import com.example.model.ScrimMatch
import com.example.model.ScrimRule
import com.example.model.Tournament
import com.example.model.WeeklyLeaderboardRow
import java.util.Calendar

/**
 * Rich realistic seed dataset for ScrimHub FC across Abuja, Lagos, Port Harcourt, and London.
 */
object SeedData {
    const val DEMO_USER_ID = "usr_demo_001"

    fun currentWeekKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return "${cal.get(Calendar.YEAR)}-W${cal.get(Calendar.WEEK_OF_YEAR).toString().padStart(2, '0')}"
    }

    fun demoProfile(now: Long = System.currentTimeMillis()): PlayerProfile = PlayerProfile(
        id = DEMO_USER_ID,
        username = "KazeemFC",
        platform = Platform.MOBILE,
        region = "Abuja",
        division = 2,
        playstyle = Playstyle.QUICK_COUNTER,
        cleanRating = 97,
        avgPingBars = 4.6,
        reliabilityScore = 98,
        noShowCount = 0,
        wins = 18,
        draws = 4,
        losses = 7,
        verifiedMatches = 29,
        raterTrustScore = 1.0,
        isOnline = true,
        createdAt = now - 30L * 86_400_000L
    )

    fun seedProfiles(now: Long = System.currentTimeMillis()): List<PlayerProfile> = listOf(
        demoProfile(now),
        PlayerProfile("usr_002", "WuseViper", Platform.MOBILE, "Abuja", 1, Playstyle.QUICK_COUNTER, 98, 4.8, 100, 0, 34, 5, 6, 45, 1.0, true, now - 40L * 86_400_000L),
        PlayerProfile("usr_003", "TundePress", Platform.MOBILE, "Abuja", 2, Playstyle.POSSESSION, 95, 4.5, 96, 1, 22, 6, 9, 37, 0.95, true, now - 35L * 86_400_000L),
        PlayerProfile("usr_004", "GarkiBlaze", Platform.CONSOLE, "Abuja", 1, Playstyle.LONG_BALL_COUNTER, 96, 4.9, 98, 0, 28, 3, 8, 39, 1.0, true, now - 50L * 86_400_000L),
        PlayerProfile("usr_005", "LekkiStriker", Platform.MOBILE, "Lagos", 1, Playstyle.OUT_WIDE, 99, 4.4, 99, 0, 41, 4, 7, 52, 1.0, true, now - 60L * 86_400_000L),
        PlayerProfile("usr_006", "IkejaTempo", Platform.PC, "Lagos", 2, Playstyle.POSSESSION, 92, 4.1, 89, 2, 19, 5, 11, 35, 0.90, true, now - 25L * 86_400_000L),
        PlayerProfile("usr_007", "YabaMeta99", Platform.MOBILE, "Lagos", 3, Playstyle.QUICK_COUNTER, 88, 3.8, 79, 4, 15, 3, 10, 28, 0.72, true, now - 20L * 86_400_000L),
        PlayerProfile("usr_008", "PH_Maestro", Platform.MOBILE, "Port Harcourt", 1, Playstyle.LONG_BALL_COUNTER, 97, 4.3, 97, 1, 30, 7, 8, 45, 1.0, true, now - 45L * 86_400_000L),
        PlayerProfile("usr_009", "GardenCityX", Platform.CONSOLE, "Port Harcourt", 3, Playstyle.OUT_WIDE, 94, 4.0, 93, 1, 14, 4, 9, 27, 0.92, true, now - 22L * 86_400_000L),
        PlayerProfile("usr_010", "CamdenClutch", Platform.CONSOLE, "London", 1, Playstyle.QUICK_COUNTER, 99, 5.0, 100, 0, 38, 6, 5, 49, 1.0, true, now - 55L * 86_400_000L),
        PlayerProfile("usr_011", "PeckhamTiki", Platform.PC, "London", 2, Playstyle.POSSESSION, 96, 4.8, 97, 1, 25, 5, 7, 37, 1.0, true, now - 42L * 86_400_000L),
        PlayerProfile("usr_012", "MaitamaKid", Platform.MOBILE, "Abuja", 4, Playstyle.LONG_BALL, 93, 4.2, 95, 0, 2, 1, 1, 4, 1.0, true, now - 5L * 86_400_000L)
    )

    fun seedLobbies(now: Long = System.currentTimeMillis()): List<ScrimLobby> = listOf(
        ScrimLobby(
            id = "lob_001", hostId = "usr_002", roomCode = "0481-9924",
            format = MatchFormat.BO3, isRankedLadder = true,
            rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.DREAM_TEAM_3000.label, ScrimRule.LADDER.label),
            minCleanRating = 95, status = "open", createdAt = now - 3 * 60_000L
        ),
        ScrimLobby(
            id = "lob_002", hostId = "usr_003", roomCode = "7712-3049",
            format = MatchFormat.SINGLE, isRankedLadder = false,
            rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.AUTHENTIC_CLUB.label),
            minCleanRating = 90, status = "open", createdAt = now - 6 * 60_000L
        ),
        ScrimLobby(
            id = "lob_003", hostId = "usr_004", roomCode = "5520-8114",
            format = MatchFormat.BO3, isRankedLadder = true,
            rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.BO3.label, ScrimRule.LADDER.label),
            minCleanRating = 95, status = "open", createdAt = now - 9 * 60_000L
        ),
        ScrimLobby(
            id = "lob_004", hostId = "usr_005", roomCode = "3190-6428",
            format = MatchFormat.SINGLE, isRankedLadder = false,
            rules = listOf(ScrimRule.U23_ONLY.label, ScrimRule.NO_LEGEND_BOOST.label),
            minCleanRating = 90, status = "open", createdAt = now - 11 * 60_000L
        ),
        ScrimLobby(
            id = "lob_005", hostId = "usr_008", roomCode = "8845-1207",
            format = MatchFormat.BO3, isRankedLadder = true,
            rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.STANDARD_TEAMS.label, ScrimRule.LADDER.label),
            minCleanRating = 92, status = "open", createdAt = now - 14 * 60_000L
        ),
        ScrimLobby(
            id = "lob_006", hostId = "usr_010", roomCode = "9063-4481",
            format = MatchFormat.SINGLE, isRankedLadder = false,
            rules = listOf(ScrimRule.DREAM_TEAM_3000.label, ScrimRule.STANDARD_TEAMS.label),
            minCleanRating = 95, status = "open", createdAt = now - 18 * 60_000L
        ),
        ScrimLobby(
            id = "lob_007", hostId = "usr_006", roomCode = "2249-7830",
            format = MatchFormat.SINGLE, isRankedLadder = false,
            rules = listOf(ScrimRule.AUTHENTIC_CLUB.label, ScrimRule.EXTRA_TIME.label),
            minCleanRating = 85, status = "open", createdAt = now - 21 * 60_000L
        ),
        ScrimLobby(
            id = "lob_008", hostId = "usr_012", roomCode = "6154-2093",
            format = MatchFormat.SINGLE, isRankedLadder = false,
            rules = listOf(ScrimRule.U23_ONLY.label, ScrimRule.NO_SMART_ASSIST.label),
            minCleanRating = 80, status = "open", createdAt = now - 24 * 60_000L
        )
    )

    fun seedMatches(now: Long = System.currentTimeMillis()): List<ScrimMatch> {
        val day = 86_400_000L
        return listOf(
            ScrimMatch(
                id = "mat_001", lobbyId = "old_1", hostId = DEMO_USER_ID, guestId = "usr_002",
                roomCode = "1120-9084", format = MatchFormat.BO3, isRankedLadder = true,
                rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.LADDER.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 1 * day, completedAt = now - 1 * day + 900_000L,
                hostClaim = MatchResultClaim.WIN, guestClaim = MatchResultClaim.LOSS,
                pointsAwardedHost = 65, pointsAwardedGuest = 12
            ),
            ScrimMatch(
                id = "mat_001b", lobbyId = "old_1b", hostId = DEMO_USER_ID, guestId = "usr_002",
                roomCode = "1198-4021", format = MatchFormat.SINGLE, isRankedLadder = false,
                rules = listOf(ScrimRule.DREAM_TEAM_3000.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 2 * day + 3_600_000L, completedAt = now - 2 * day + 4_300_000L,
                hostClaim = MatchResultClaim.WIN, guestClaim = MatchResultClaim.LOSS,
                pointsAwardedHost = 48, pointsAwardedGuest = 10
            ),
            ScrimMatch(
                id = "mat_002", lobbyId = "old_2", hostId = "usr_003", guestId = DEMO_USER_ID,
                roomCode = "4402-5190", format = MatchFormat.SINGLE, isRankedLadder = false,
                rules = listOf(ScrimRule.AUTHENTIC_CLUB.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 2 * day, completedAt = now - 2 * day + 720_000L,
                hostClaim = MatchResultClaim.DRAW, guestClaim = MatchResultClaim.DRAW,
                pointsAwardedHost = 20, pointsAwardedGuest = 20
            ),
            ScrimMatch(
                id = "mat_003", lobbyId = "old_3", hostId = DEMO_USER_ID, guestId = "usr_005",
                roomCode = "7783-2140", format = MatchFormat.BO3, isRankedLadder = true,
                rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.LADDER.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 3 * day, completedAt = now - 3 * day + 1_100_000L,
                hostClaim = MatchResultClaim.LOSS, guestClaim = MatchResultClaim.WIN,
                pointsAwardedHost = 13, pointsAwardedGuest = 62
            ),
            ScrimMatch(
                id = "mat_004", lobbyId = "old_4", hostId = "usr_004", guestId = DEMO_USER_ID,
                roomCode = "9931-6002", format = MatchFormat.SINGLE, isRankedLadder = false,
                rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.EXTRA_TIME.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 4 * day, completedAt = now - 4 * day + 650_000L,
                hostClaim = MatchResultClaim.LOSS, guestClaim = MatchResultClaim.WIN,
                pointsAwardedHost = 10, pointsAwardedGuest = 51
            ),
            ScrimMatch(
                id = "mat_005", lobbyId = "old_5", hostId = DEMO_USER_ID, guestId = "usr_007",
                roomCode = "3314-7821", format = MatchFormat.SINGLE, isRankedLadder = true,
                rules = listOf(ScrimRule.STANDARD_TEAMS.label, ScrimRule.LADDER.label),
                status = MatchStatus.DISPUTED, joinedAt = now - 5 * day, completedAt = now - 5 * day + 540_000L,
                hostClaim = MatchResultClaim.WIN, guestClaim = MatchResultClaim.WIN,
                pointsAwardedHost = 0, pointsAwardedGuest = 0,
                aiHomeScore = 2, aiAwayScore = 1, aiSuggestedResult = MatchResultClaim.WIN,
                aiNotes = "Flagged for admin check — both players submitted 'I Won'."
            ),
            ScrimMatch(
                id = "mat_006", lobbyId = "old_6", hostId = "usr_008", guestId = DEMO_USER_ID,
                roomCode = "5208-3411", format = MatchFormat.BO3, isRankedLadder = true,
                rules = listOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.LADDER.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 6 * day, completedAt = now - 6 * day + 980_000L,
                hostClaim = MatchResultClaim.LOSS, guestClaim = MatchResultClaim.WIN,
                pointsAwardedHost = 12, pointsAwardedGuest = 64
            ),
            ScrimMatch(
                id = "mat_007", lobbyId = "old_7", hostId = DEMO_USER_ID, guestId = "usr_010",
                roomCode = "6640-1922", format = MatchFormat.SINGLE, isRankedLadder = false,
                rules = listOf(ScrimRule.U23_ONLY.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 9 * day, completedAt = now - 9 * day + 600_000L,
                hostClaim = MatchResultClaim.LOSS, guestClaim = MatchResultClaim.WIN,
                pointsAwardedHost = 10, pointsAwardedGuest = 51
            ),
            ScrimMatch(
                id = "mat_008", lobbyId = "old_8", hostId = "usr_006", guestId = DEMO_USER_ID,
                roomCode = "8412-5590", format = MatchFormat.SINGLE, isRankedLadder = false,
                rules = listOf(ScrimRule.EXTRA_TIME.label),
                status = MatchStatus.VERIFIED, joinedAt = now - 10 * day, completedAt = now - 10 * day + 620_000L,
                hostClaim = MatchResultClaim.LOSS, guestClaim = MatchResultClaim.WIN,
                pointsAwardedHost = 9, pointsAwardedGuest = 46
            )
        )
    }

    fun seedRatings(now: Long = System.currentTimeMillis()): List<MatchRating> {
        val day = 86_400_000L
        return listOf(
            MatchRating("rat_001", "mat_001", "usr_002", DEMO_USER_ID, MatchResultClaim.LOSS, 5, listOf(FairPlayTag.CLEAN_GAME, FairPlayTag.GOOD_SPORTSMANSHIP), 1.0, true, now - 1 * day),
            MatchRating("rat_002", "mat_002", "usr_003", DEMO_USER_ID, MatchResultClaim.DRAW, 4, listOf(FairPlayTag.CLEAN_GAME), 0.95, true, now - 2 * day),
            MatchRating("rat_003", "mat_003", "usr_005", DEMO_USER_ID, MatchResultClaim.WIN, 5, listOf(FairPlayTag.CLEAN_GAME, FairPlayTag.GOOD_SPORTSMANSHIP), 1.0, true, now - 3 * day),
            MatchRating("rat_004", "mat_004", "usr_004", DEMO_USER_ID, MatchResultClaim.LOSS, 5, listOf(FairPlayTag.CLEAN_GAME), 1.0, true, now - 4 * day),
            MatchRating("rat_005", "mat_006", "usr_008", DEMO_USER_ID, MatchResultClaim.LOSS, 4, listOf(FairPlayTag.GOOD_SPORTSMANSHIP), 1.0, true, now - 6 * day),
            MatchRating("rat_006", "mat_007", "usr_010", DEMO_USER_ID, MatchResultClaim.WIN, 5, listOf(FairPlayTag.CLEAN_GAME), 1.0, true, now - 9 * day),
            MatchRating("rat_007", "mat_005", "usr_007", DEMO_USER_ID, MatchResultClaim.WIN, 3, listOf(FairPlayTag.BACK_PASSER), 0.72, true, now - 5 * day),
            MatchRating("rat_008", "mat_008", "usr_006", DEMO_USER_ID, MatchResultClaim.LOSS, 4, listOf(FairPlayTag.CLEAN_GAME), 0.90, true, now - 10 * day)
        )
    }

    fun seedLeaderboard(now: Long = System.currentTimeMillis()): List<WeeklyLeaderboardRow> {
        val wk = currentWeekKey(now)
        return listOf(
            WeeklyLeaderboardRow("usr_005", wk, 468, 12, 10, 99, now),
            WeeklyLeaderboardRow("usr_010", wk, 442, 11, 9, 99, now),
            WeeklyLeaderboardRow("usr_002", wk, 415, 10, 8, 98, now),
            WeeklyLeaderboardRow("usr_008", wk, 384, 9, 7, 97, now),
            WeeklyLeaderboardRow("usr_004", wk, 351, 9, 7, 96, now),
            WeeklyLeaderboardRow(DEMO_USER_ID, wk, 289, 8, 5, 97, now),
            WeeklyLeaderboardRow("usr_011", wk, 266, 7, 5, 96, now),
            WeeklyLeaderboardRow("usr_003", wk, 244, 7, 4, 95, now),
            WeeklyLeaderboardRow("usr_006", wk, 198, 6, 3, 92, now),
            WeeklyLeaderboardRow("usr_009", wk, 172, 5, 3, 94, now),
            WeeklyLeaderboardRow("usr_007", wk, 121, 5, 2, 88, now),
            WeeklyLeaderboardRow("usr_012", wk, 84, 3, 2, 93, now)
        )
    }

    fun seedTournaments(userName: String = "KazeemFC"): List<Tournament> = listOf(
        Tournament(
            id = "cup_abuja_fri",
            name = "Abuja Friday Night Cup",
            region = "Abuja",
            capacity = 8,
            registeredCount = 8,
            prizeLabel = "₦50,000 + Verified Crown",
            sponsorLabel = "Sponsored by PitchPlug Gear",
            startsLabel = "LIVE NOW • Quarterfinals",
            userRegistered = true,
            matches = listOf(
                BracketMatch("qf1", "QF", userName, "TundePress", isUserMatch = true),
                BracketMatch("qf2", "QF", "WuseViper", "MaitamaKid", winner = "WuseViper", scoreText = "3-1"),
                BracketMatch("qf3", "QF", "GarkiBlaze", "PH_Maestro", winner = "GarkiBlaze", scoreText = "2-0"),
                BracketMatch("qf4", "QF", "LekkiStriker", "IkejaTempo", winner = "LekkiStriker", scoreText = "4-2"),
                BracketMatch("sf1", "SF", "Winner QF1", "WuseViper"),
                BracketMatch("sf2", "SF", "GarkiBlaze", "LekkiStriker"),
                BracketMatch("fin", "FINAL", "TBD", "TBD")
            )
        ),
        Tournament(
            id = "cup_lagos_wknd",
            name = "Lagos Weekend Pro Cup",
            region = "Lagos",
            capacity = 16,
            registeredCount = 13,
            prizeLabel = "₦100,000 Pool • Dream Team ≤ 3000",
            sponsorLabel = "Partner Slot Open",
            startsLabel = "Sat 8:00 PM WAT • 3 spots left",
            userRegistered = false,
            matches = listOf(
                BracketMatch("lqf1", "QF", "LekkiStriker", "YabaMeta99"),
                BracketMatch("lqf2", "QF", "CamdenClutch", "PeckhamTiki"),
                BracketMatch("lqf3", "QF", "IkejaTempo", "GardenCityX"),
                BracketMatch("lqf4", "QF", "TBD", "TBD")
            )
        )
    )

    fun seedVirtualChallenges(now: Long = System.currentTimeMillis()): List<com.example.model.VirtualChallenge> = listOf(
        com.example.model.VirtualChallenge(
            id = "vc_001",
            opponentName = "WuseViper",
            opponentDivision = 1,
            opponentRegion = "Abuja",
            stakeCoins = 250,
            format = MatchFormat.BO3,
            rulesLabel = "No Smart Assist",
            status = com.example.model.CoinChallengeStatus.OPEN,
            isUserCreated = false,
            createdAt = now - 5 * 60_000L
        ),
        com.example.model.VirtualChallenge(
            id = "vc_002",
            opponentName = "GarkiBlaze",
            opponentDivision = 1,
            opponentRegion = "Abuja",
            stakeCoins = 100,
            format = MatchFormat.SINGLE,
            rulesLabel = "Standard Teams",
            status = com.example.model.CoinChallengeStatus.OPEN,
            isUserCreated = false,
            createdAt = now - 12 * 60_000L
        ),
        com.example.model.VirtualChallenge(
            id = "vc_003",
            opponentName = "LekkiStriker",
            opponentDivision = 1,
            opponentRegion = "Lagos",
            stakeCoins = 500,
            format = MatchFormat.BO3,
            rulesLabel = "Strength ≤ 3000",
            status = com.example.model.CoinChallengeStatus.OPEN,
            isUserCreated = false,
            createdAt = now - 20 * 60_000L
        ),
        com.example.model.VirtualChallenge(
            id = "vc_004",
            opponentName = "TundePress",
            opponentDivision = 2,
            opponentRegion = "Abuja",
            stakeCoins = 100,
            format = MatchFormat.SINGLE,
            rulesLabel = "Authentic Club",
            status = com.example.model.CoinChallengeStatus.OPEN,
            isUserCreated = false,
            createdAt = now - 35 * 60_000L
        )
    )
}
