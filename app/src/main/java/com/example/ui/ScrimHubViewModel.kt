package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudLobbyRecord
import com.example.data.CloudMultiplayerRepository
import com.example.data.CloudPresencePlayer
import com.example.data.FirestoreSyncRepository
import com.example.data.LocalScrimHubRepository
import com.example.data.ScoreboardScannerRepository
import com.example.data.ScrimDatabase
import com.example.data.ScrimHubRepository
import com.example.data.SeedData
import com.example.domain.ChatModerationEngine
import com.example.domain.VirtualLedgerEngine
import com.example.engine.ReputationEngine
import com.example.model.ActiveMatchUiData
import com.example.model.BracketMatch
import com.example.model.CoinChallengeStatus
import com.example.model.DAILY_FLOOR_COINS
import com.example.model.DAILY_FREE_COINS_BONUS
import com.example.model.DisputeRecord
import com.example.model.FairPlayTag
import com.example.model.H2HRecord
import com.example.model.HalfScreenshot
import com.example.model.LeaderboardEntry
import com.example.model.LobbyWithHost
import com.example.model.MatchChatMessage
import com.example.model.MatchFormat
import com.example.model.MatchResultClaim
import com.example.model.MatchStatus
import com.example.model.Platform
import com.example.model.PlayerProfile
import com.example.model.PlayerSearchResult
import com.example.model.Playstyle
import com.example.model.PlaystyleBreakdown
import com.example.model.PostMatchChatTarget
import com.example.model.RatingEvent
import com.example.model.RiskFlag
import com.example.model.STARTING_ELO_RATING
import com.example.model.STARTING_PITCH_COINS
import com.example.model.ScoreboardScanResult
import com.example.model.ScreenshotHalf
import com.example.model.ScrimLobby
import com.example.model.ScrimMatch
import com.example.model.Tournament
import com.example.model.VirtualChallenge
import com.example.model.WalletAuditResult
import com.example.model.WalletTransaction
import com.example.model.WalletTxType
import com.example.model.generatePlayerCode
import com.example.model.normalizePlayerCodeQuery
import com.example.model.WeeklyLeaderboardRow
import com.example.util.ScrimNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    LOBBIES("Lobbies"),
    LEADERBOARD("Leaderboard"),
    PROFILE("Profile")
}

sealed interface ScoreboardScanUiState {
    data object Idle : ScoreboardScanUiState
    data object Scanning : ScoreboardScanUiState
    data class Success(val result: ScoreboardScanResult) : ScoreboardScanUiState
    data class Error(val message: String) : ScoreboardScanUiState
}

data class LobbyFilters(
    val region: String = "All",
    val divisionBand: String = "All", // All, Div 1-2, Div 3-5, Div 6-10
    val rule: String = "All",         // All, No Smart Assist, Standard Teams, Bo3, Squad Presets
    val minCleanRating: Int = 0       // 0, 90, 95
)

data class ToastState(
    val message: String,
    val isError: Boolean = false
)

data class ScrimHubUiState(
    val isInitialized: Boolean = false,
    val isOnboarded: Boolean = false,
    val currentTab: MainTab = MainTab.LOBBIES,
    val currentUser: PlayerProfile? = null,
    val allProfiles: List<PlayerProfile> = emptyList(),
    val lobbies: List<LobbyWithHost> = emptyList(),
    val filteredLobbies: List<LobbyWithHost> = emptyList(),
    val filters: LobbyFilters = LobbyFilters(),
    val onlineCountInRegion: Int = 0,
    val totalOnlineCount: Int = 0,
    val isCloudPresenceLive: Boolean = false,
    val myAuthUid: String? = null,
    val activeMatch: ActiveMatchUiData? = null,
    val h2hRecords: List<H2HRecord> = emptyList(),
    val topRival: H2HRecord? = null,
    val formBadges: List<String> = emptyList(),
    val formStreakLabel: String = "No Streak",
    val playstyleBreakdown: List<PlaystyleBreakdown> = emptyList(),
    val disputeRecords: List<DisputeRecord> = emptyList(),
    val tournaments: List<Tournament> = emptyList(),
    val leaderboardRegionOnly: Boolean = true,
    val leaderboardEntries: List<LeaderboardEntry> = emptyList(),
    val showHostSheet: Boolean = false,
    val showRateSheet: Boolean = false,
    val showShareCard: Boolean = false,
    val showEditProfileSheet: Boolean = false,
    val showTournaments: Boolean = false,
    val showDisputeHistory: Boolean = false,
    val showCoinsArena: Boolean = false,
    val pitchCoins: Int = STARTING_PITCH_COINS,
    val eloRating: Int = STARTING_ELO_RATING,
    val totalRakeBurned: Int = 0,
    val canClaimDailyBonus: Boolean = true,
    val floorTopUpAvailable: Int = 0,
    val virtualChallenges: List<VirtualChallenge> = emptyList(),
    val walletTransactions: List<WalletTransaction> = emptyList(),
    val ratingEvents: List<RatingEvent> = emptyList(),
    val riskFlags: List<RiskFlag> = emptyList(),
    val walletAudit: WalletAuditResult = WalletAuditResult(STARTING_PITCH_COINS, STARTING_PITCH_COINS, 0, 1),
    val activeChatMessages: List<MatchChatMessage> = emptyList(),
    val postMatchChatTarget: PostMatchChatTarget? = null,
    val postMatchChatMessages: List<MatchChatMessage> = emptyList(),
    val blockedOpponentIds: Set<String> = emptySet(),
    val playerSearchQuery: String = "",
    val playerSearchResults: List<PlayerSearchResult> = emptyList(),
    val isSearchingPlayers: Boolean = false,
    val playerSearchError: String? = null,
    val scanState: ScoreboardScanUiState = ScoreboardScanUiState.Idle,
    val cloudSyncStatus: String = "Local",
    val toast: ToastState? = null
)

class ScrimHubViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ScrimHubRepository = LocalScrimHubRepository(
        context = application,
        dao = ScrimDatabase.getInstance(application).scrimDao()
    )
    private val firestoreSync by lazy { FirestoreSyncRepository(application) }
    private val cloudMultiplayer by lazy { CloudMultiplayerRepository(application) }
    private val scoreboardScanner by lazy { ScoreboardScannerRepository() }

    private val _sessionState = MutableStateFlow(SessionLocalState())
    private var toastJob: Job? = null
    private var playerSearchJob: Job? = null
    private var heartbeatJob: Job? = null
    private var presenceJob: Job? = null
    private var cloudLobbiesJob: Job? = null
    private val sharedChatJobs = mutableMapOf<String, Job>()
    private val notifiedMatchedLobbyIds = mutableSetOf<String>()
    private var initialCloudLobbySnapshotSeen = false
    private var isAppInForeground = true
    private var lastHeartbeatSentMillis = 0L
    private var confirmedActiveCloudLobbyId: String? = null

    private companion object {
        const val HEARTBEAT_INTERVAL_MS = 180_000L // 3 minutes (3x fewer writes)
        const val HEARTBEAT_MIN_GAP_MS = 150_000L  // Prevent alt-tab write spam
    }

    private data class SessionLocalState(
        val initialized: Boolean = false,
        val onboarded: Boolean = false,
        val currentUserId: String? = null,
        val activeMatchId: String? = null,
        val activeCloudMatch: ActiveMatchUiData? = null,
        val activeCloudOpponentUid: String? = null,
        val cloudPresencePlayers: List<CloudPresencePlayer> = emptyList(),
        val cloudLobbies: List<CloudLobbyRecord> = emptyList(),
        val currentTab: MainTab = MainTab.LOBBIES,
        val filters: LobbyFilters = LobbyFilters(),
        val leaderboardRegionOnly: Boolean = true,
        val showHostSheet: Boolean = false,
        val showRateSheet: Boolean = false,
        val showShareCard: Boolean = false,
        val showEditProfileSheet: Boolean = false,
        val showTournaments: Boolean = false,
        val showDisputeHistory: Boolean = false,
        val showCoinsArena: Boolean = false,
        val pitchCoins: Int = STARTING_PITCH_COINS,
        val eloRating: Int = STARTING_ELO_RATING,
        val totalRakeBurned: Int = 0,
        val lastDailyBonusMillis: Long = 0L,
        val virtualChallenges: List<VirtualChallenge> = SeedData.seedVirtualChallenges(),
        val walletTransactions: List<WalletTransaction> = VirtualLedgerEngine.starterLedger(),
        val ratingEvents: List<RatingEvent> = emptyList(),
        val riskFlags: List<RiskFlag> = emptyList(),
        val usedScreenshotHashes: Set<String> = emptySet(),
        val pairMatchCounts7d: Map<String, Int> = emptyMap(),
        val chatMessagesByMatch: Map<String, List<MatchChatMessage>> = emptyMap(),
        val postMatchChatTarget: PostMatchChatTarget? = null,
        val blockedOpponentIds: Set<String> = emptySet(),
        val lastChatSentAtMillis: Long = 0L,
        val playerSearchQuery: String = "",
        val cloudSearchResults: List<PlayerProfile> = emptyList(),
        val isSearchingPlayers: Boolean = false,
        val playerSearchError: String? = null,
        val tournaments: List<Tournament> = SeedData.seedTournaments(),
        val scanState: ScoreboardScanUiState = ScoreboardScanUiState.Idle,
        val cloudSyncStatus: String = "Local",
        val toast: ToastState? = null
    )

    private data class DbSnapshot(
        val profiles: List<PlayerProfile>,
        val lobbies: List<ScrimLobby>,
        val matches: List<ScrimMatch>,
        val leaderboard: List<WeeklyLeaderboardRow>
    )

    private val dbSnapshotFlow = combine(
        repository.profiles,
        repository.openLobbies,
        repository.matches,
        repository.leaderboard
    ) { profiles, lobbies, matches, leaderboard ->
        DbSnapshot(profiles, lobbies, matches, leaderboard)
    }

    val uiState: StateFlow<ScrimHubUiState> = combine(
        dbSnapshotFlow,
        _sessionState
    ) { db, session ->
        val profileMap = db.profiles.associateBy { it.id }
        val rawMe = session.currentUserId?.let { profileMap[it] } ?: db.profiles.firstOrNull()
        val authUid = Firebase.auth.currentUser?.uid
        val me = if (rawMe != null && !authUid.isNullOrBlank()) {
            rawMe.copy(playerCodeOverride = generatePlayerCode(authUid))
        } else {
            rawMe
        }

        val searchTrimmed = session.playerSearchQuery.trim()
        val searchResults: List<PlayerSearchResult> = if (searchTrimmed.length < 2) {
            emptyList()
        } else {
            val lowerQuery = searchTrimmed.lowercase()
            val normalizedCode = normalizePlayerCodeQuery(searchTrimmed)
            val compactQuery = searchTrimmed.uppercase().replace("-", "").replace(" ", "")
            val byId = linkedMapOf<String, PlayerSearchResult>()

            session.cloudSearchResults.forEach { cloudProfile ->
                if (cloudProfile.id != authUid && cloudProfile.id != me?.id) {
                    byId[cloudProfile.id] = PlayerSearchResult(cloudProfile, fromCloud = true)
                }
            }
            db.profiles.forEach { localProfile ->
                if (localProfile.id == me?.id) return@forEach
                val compactCode = localProfile.playerCode.uppercase().replace("-", "")
                val nameMatch = localProfile.username.lowercase().contains(lowerQuery)
                val regionMatch = localProfile.region.lowercase().contains(lowerQuery)
                val codeMatch = localProfile.playerCode.equals(normalizedCode, ignoreCase = true) ||
                    compactCode.contains(compactQuery)
                if ((nameMatch || regionMatch || codeMatch) && !byId.containsKey(localProfile.id)) {
                    byId[localProfile.id] = PlayerSearchResult(localProfile, fromCloud = false)
                }
            }
            byId.values.toList()
        }

        val cloudLobbyItems = session.cloudLobbies
            .filter { it.status == "open" }
            .map { record ->
                LobbyWithHost(
                    lobby = ScrimLobby(
                        id = record.id,
                        hostId = record.hostId,
                        roomCode = record.roomCode,
                        format = record.format,
                        isRankedLadder = record.isRankedLadder,
                        rules = record.rules,
                        minCleanRating = record.minCleanRating,
                        status = record.status,
                        createdAt = record.createdAtMillis
                    ),
                    host = record.hostProfile,
                    isCloud = true,
                    isHostedByMe = (!authUid.isNullOrBlank() && record.hostId == authUid)
                )
            }

        val localLobbyItems = db.lobbies.mapNotNull { lobby ->
            val host = profileMap[lobby.hostId] ?: return@mapNotNull null
            LobbyWithHost(lobby, host, isCloud = false, isHostedByMe = false)
        }

        val lobbyItems = cloudLobbyItems + localLobbyItems

        val filtered = lobbyItems.filter { item ->
            val regionOk = session.filters.region == "All" ||
                item.host.region.equals(session.filters.region, ignoreCase = true)
            val divOk = when (session.filters.divisionBand) {
                "Div 1–2" -> item.host.division in 1..2
                "Div 3–5" -> item.host.division in 3..5
                "Div 6–10" -> item.host.division in 6..10
                else -> true
            }
            val ruleOk = when (session.filters.rule) {
                "All" -> true
                "Bo3" -> item.lobby.format == MatchFormat.BO3 || item.lobby.rules.any { it.contains("Bo3", true) }
                else -> item.lobby.rules.any { it.equals(session.filters.rule, ignoreCase = true) }
            }
            val cleanOk = item.host.cleanRating >= session.filters.minCleanRating
            regionOk && divOk && ruleOk && cleanOk
        }

        val activeMatchObj = session.activeMatchId?.let { id ->
            db.matches.firstOrNull { it.id == id && it.status == MatchStatus.ACTIVE }
        }
        val activeMatchUi = session.activeCloudMatch ?: if (activeMatchObj != null && me != null) {
            val isHost = activeMatchObj.hostId == me.id
            val oppId = if (isHost) activeMatchObj.guestId else activeMatchObj.hostId
            val opponent = profileMap[oppId]
            if (opponent != null) {
                val h2h = computeH2HForOpponent(me.id, opponent, db.matches)
                ActiveMatchUiData(activeMatchObj, opponent, isHost, h2h)
            } else null
        } else null

        val h2hList = if (me != null) {
            computeAllH2HRecords(me.id, profileMap, db.matches)
        } else emptyList()

        val topRival = h2hList.maxByOrNull { it.totalMeetings }

        val (formBadges, formStreak) = if (me != null) {
            computeForm(me.id, db.matches)
        } else emptyList<String>() to "No Streak"

        val playstyleStats = if (me != null) {
            computePlaystyleBreakdown(me.id, profileMap, db.matches)
        } else emptyList()

        val disputes = if (me != null) {
            computeDisputeRecords(me.id, profileMap, db.matches)
        } else emptyList()

        val boardRows = db.leaderboard
            .mapNotNull { row ->
                val p = profileMap[row.playerId] ?: return@mapNotNull null
                row to p
            }
            .filter { (_, player) ->
                if (session.leaderboardRegionOnly && me != null) {
                    player.region.equals(me.region, ignoreCase = true)
                } else true
            }
            .sortedByDescending { it.first.points }
            .mapIndexed { idx, (row, player) ->
                LeaderboardEntry(
                    rank = idx + 1,
                    player = player,
                    points = row.points,
                    matchesPlayed = row.matchesPlayed,
                    wins = row.wins,
                    cleanRating = player.cleanRating
                )
            }

        val myRegion = me?.region ?: "Abuja"
        val nowMillis = System.currentTimeMillis()
        val hasCloudPresence = !authUid.isNullOrBlank() && session.cloudPresencePlayers.isNotEmpty()
        val activeCloudPlayers = if (hasCloudPresence) {
            session.cloudPresencePlayers.filter { it.isActiveNow(nowMillis) }
        } else emptyList()
        val computedTotalOnline = if (hasCloudPresence) {
            activeCloudPlayers.size.coerceAtLeast(if (session.onboarded) 1 else 0)
        } else {
            db.profiles.count { it.isOnline }.coerceAtLeast(1)
        }
        val computedRegionOnline = if (hasCloudPresence) {
            activeCloudPlayers.count { it.profile.region.equals(myRegion, ignoreCase = true) }
                .coerceAtLeast(if (session.onboarded && me != null) 1 else 0)
        } else {
            db.profiles.count { it.isOnline && it.region.equals(myRegion, ignoreCase = true) }
                .coerceAtLeast(1)
        }

        val userName = me?.username ?: "Player"
        val resolvedTournaments = session.tournaments.map { cup ->
            if (cup.id == "cup_abuja_fri" && cup.matches.firstOrNull()?.playerA == "KazeemFC" && userName != "KazeemFC") {
                cup.copy(
                    matches = cup.matches.map { bm ->
                        bm.copy(
                            playerA = if (bm.playerA == "KazeemFC") userName else bm.playerA,
                            playerB = if (bm.playerB == "KazeemFC") userName else bm.playerB,
                            winner = if (bm.winner == "KazeemFC") userName else bm.winner
                        )
                    },
                    championName = if (cup.championName == "KazeemFC") userName else cup.championName
                )
            } else cup
        }

        ScrimHubUiState(
            isInitialized = session.initialized,
            isOnboarded = session.onboarded,
            currentTab = session.currentTab,
            currentUser = me,
            allProfiles = db.profiles,
            lobbies = lobbyItems,
            filteredLobbies = filtered,
            filters = session.filters,
            onlineCountInRegion = computedRegionOnline,
            totalOnlineCount = computedTotalOnline,
            isCloudPresenceLive = hasCloudPresence,
            myAuthUid = authUid,
            activeMatch = activeMatchUi,
            h2hRecords = h2hList,
            topRival = topRival,
            formBadges = formBadges,
            formStreakLabel = formStreak,
            playstyleBreakdown = playstyleStats,
            disputeRecords = disputes,
            tournaments = resolvedTournaments,
            leaderboardRegionOnly = session.leaderboardRegionOnly,
            leaderboardEntries = boardRows,
            showHostSheet = session.showHostSheet,
            showRateSheet = session.showRateSheet,
            showShareCard = session.showShareCard,
            showEditProfileSheet = session.showEditProfileSheet,
            showTournaments = session.showTournaments,
            showDisputeHistory = session.showDisputeHistory,
            showCoinsArena = session.showCoinsArena,
            pitchCoins = session.pitchCoins,
            eloRating = session.eloRating,
            totalRakeBurned = session.totalRakeBurned,
            canClaimDailyBonus = (System.currentTimeMillis() - session.lastDailyBonusMillis) >= 24L * 60L * 60L * 1000L,
            floorTopUpAvailable = VirtualLedgerEngine.calculateFloorTopUpAmount(session.pitchCoins, DAILY_FLOOR_COINS),
            virtualChallenges = session.virtualChallenges,
            walletTransactions = session.walletTransactions,
            ratingEvents = session.ratingEvents,
            riskFlags = session.riskFlags,
            walletAudit = VirtualLedgerEngine.auditWallet(
                walletBalance = session.pitchCoins,
                ledger = session.walletTransactions,
                totalRakeBurned = session.totalRakeBurned
            ),
            activeChatMessages = activeMatchUi?.let { session.chatMessagesByMatch[it.match.id].orEmpty() }.orEmpty(),
            postMatchChatTarget = session.postMatchChatTarget,
            postMatchChatMessages = session.postMatchChatTarget?.let { session.chatMessagesByMatch[it.matchId].orEmpty() }.orEmpty(),
            blockedOpponentIds = session.blockedOpponentIds,
            playerSearchQuery = session.playerSearchQuery,
            playerSearchResults = searchResults,
            isSearchingPlayers = session.isSearchingPlayers,
            playerSearchError = session.playerSearchError,
            scanState = session.scanState,
            cloudSyncStatus = session.cloudSyncStatus,
            toast = session.toast
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ScrimHubUiState()
        )

    init {
        viewModelScope.launch {
            val initSnapshot = withContext(Dispatchers.IO) {
                repository.ensureSeeded()
                val onboarded = repository.isOnboardingCompleted()
                val userId = repository.getCurrentUserId()
                val activeId = repository.getActiveMatchId()
                val isAuthed = Firebase.auth.currentUser != null
                val savedCoins = repository.getPitchCoins()
                val lastBonus = repository.getLastDailyBonusMillis()
                val initialLedger = if (savedCoins == STARTING_PITCH_COINS) {
                    VirtualLedgerEngine.starterLedger()
                } else {
                    val base = VirtualLedgerEngine.starterLedger()
                    val diff = savedCoins - STARTING_PITCH_COINS
                    if (diff != 0) {
                        val posted = VirtualLedgerEngine.postLedger(
                            currentBalance = STARTING_PITCH_COINS,
                            currentLedger = base,
                            amount = diff,
                            kind = WalletTxType.SEASON_RESET,
                            title = "Synced Opening Balance",
                            note = "opening balance sync"
                        )
                        if (posted is VirtualLedgerEngine.PostResult.Success) posted.updatedLedger else base
                    } else {
                        base
                    }
                }
                Triple(
                    Triple(onboarded, userId, activeId),
                    Triple(isAuthed, savedCoins, lastBonus),
                    initialLedger
                )
            }
            val (onboarded, userId, activeId) = initSnapshot.first
            val (isAuthed, savedCoins, lastBonus) = initSnapshot.second
            val initialLedger = initSnapshot.third
            _sessionState.update {
                it.copy(
                    initialized = true,
                    onboarded = onboarded,
                    currentUserId = userId,
                    activeMatchId = activeId,
                    pitchCoins = savedCoins,
                    walletTransactions = initialLedger,
                    lastDailyBonusMillis = lastBonus,
                    cloudSyncStatus = if (isAuthed) "Cloud Ready" else "Local"
                )
            }
            if (isAuthed) {
                if (onboarded) {
                    syncProfileToCloud(silent = true)
                }
                startCloudMultiplayerStreams()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopCloudMultiplayerStreams()
    }

    fun setAppForeground(inForeground: Boolean) {
        if (isAppInForeground == inForeground) return
        isAppInForeground = inForeground
        if (inForeground) {
            if (_sessionState.value.initialized && Firebase.auth.currentUser != null) {
                startCloudMultiplayerStreams()
                // Re-attach chat listener for active cloud match or open direct chat
                _sessionState.value.activeCloudMatch?.let { observeSharedChatFor(it.match.id) }
                _sessionState.value.postMatchChatTarget?.let { target ->
                    if (target.matchId.startsWith("dm_") || target.matchId.startsWith("m_")) {
                        observeSharedChatFor(target.matchId)
                    }
                }
            }
        } else {
            stopCloudMultiplayerStreams()
        }
    }

    private fun stopCloudMultiplayerStreams() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        presenceJob?.cancel()
        presenceJob = null
        cloudLobbiesJob?.cancel()
        cloudLobbiesJob = null
        sharedChatJobs.values.forEach { it.cancel() }
        sharedChatJobs.clear()
    }

    private fun startCloudMultiplayerStreams() {
        if (!isAppInForeground || Firebase.auth.currentUser == null) return
        if (presenceJob == null || presenceJob?.isActive != true) {
            presenceJob = viewModelScope.launch {
                cloudMultiplayer.observeOnlinePlayers().collect { players ->
                    _sessionState.update { it.copy(cloudPresencePlayers = players) }
                }
            }
        }
        if (cloudLobbiesJob == null || cloudLobbiesJob?.isActive != true) {
            cloudLobbiesJob = viewModelScope.launch {
                cloudMultiplayer.observeCloudLobbies().collect { lobbies ->
                    val myUid = cloudMultiplayer.currentAuthUid()
                    val prevOpenIds = _sessionState.value.cloudLobbies
                        .filter { it.status == "open" }
                        .map { it.id }
                        .toSet()

                    _sessionState.update { state ->
                        val activeCloud = state.activeCloudMatch
                        val activeLobbyId = activeCloud?.match?.lobbyId
                        val stillPresent = activeLobbyId != null && lobbies.any { it.id == activeLobbyId }
                        if (stillPresent) {
                            confirmedActiveCloudLobbyId = activeLobbyId
                        }
                        val shouldCloseActive = activeCloud != null &&
                            confirmedActiveCloudLobbyId == activeLobbyId &&
                            !stillPresent
                        if (shouldCloseActive) {
                            confirmedActiveCloudLobbyId = null
                            stopSharedChatFor(activeCloud.match.id)
                        }
                        state.copy(
                            cloudLobbies = lobbies,
                            activeCloudMatch = if (shouldCloseActive) null else activeCloud,
                            activeCloudOpponentUid = if (shouldCloseActive) null else state.activeCloudOpponentUid
                        )
                    }

                    if (!myUid.isNullOrBlank()) {
                        if (!initialCloudLobbySnapshotSeen) {
                            initialCloudLobbySnapshotSeen = true
                            lobbies.filter { it.hostId == myUid && it.status == "matched" }
                                .forEach { notifiedMatchedLobbyIds.add(it.id) }
                        } else {
                            val newlyMatched = lobbies.firstOrNull { lobby ->
                                lobby.hostId == myUid &&
                                    lobby.status == "matched" &&
                                    !lobby.guestId.isNullOrBlank() &&
                                    lobby.id !in notifiedMatchedLobbyIds &&
                                    (lobby.id in prevOpenIds || _sessionState.value.activeCloudMatch == null)
                            }
                            if (newlyMatched != null) {
                                notifiedMatchedLobbyIds.add(newlyMatched.id)
                                openHostCloudMatch(newlyMatched, myUid)
                            }
                        }
                    }
                }
            }
        }
        if (heartbeatJob == null || heartbeatJob?.isActive != true) {
            heartbeatJob = viewModelScope.launch {
                while (isAppInForeground && Firebase.auth.currentUser != null) {
                    val now = System.currentTimeMillis()
                    if (_sessionState.value.onboarded && (now - lastHeartbeatSentMillis) >= HEARTBEAT_MIN_GAP_MS) {
                        val res = cloudMultiplayer.sendPresenceHeartbeat()
                        if (res.isSuccess) {
                            lastHeartbeatSentMillis = now
                        } else {
                            // If public_profiles doc doesn't exist yet, create it silently.
                            syncProfileToCloud(silent = true)
                            lastHeartbeatSentMillis = now
                        }
                    }
                    val remainingWait = (HEARTBEAT_INTERVAL_MS - (System.currentTimeMillis() - lastHeartbeatSentMillis))
                        .coerceIn(15_000L, HEARTBEAT_INTERVAL_MS)
                    delay(remainingWait)
                }
            }
        }
    }

    private fun stopSharedChatFor(chatId: String) {
        sharedChatJobs.remove(chatId)?.cancel()
    }

    private fun openHostCloudMatch(lobby: CloudLobbyRecord, myUid: String) {
        val guestUid = lobby.guestId ?: return
        val guestName = lobby.guestName ?: "Challenger"
        val guestProfile = _sessionState.value.cloudPresencePlayers
            .firstOrNull { it.profile.id == guestUid }?.profile
            ?: PlayerProfile(
                id = guestUid,
                username = guestName,
                platform = lobby.hostProfile.platform,
                region = lobby.hostProfile.region,
                division = 5,
                playstyle = Playstyle.QUICK_COUNTER,
                isOnline = true
            )
        val chatId = CloudMultiplayerRepository.matchChatId(lobby.id)
        val scrimMatch = ScrimMatch(
            id = chatId,
            lobbyId = lobby.id,
            hostId = myUid,
            guestId = guestUid,
            roomCode = lobby.roomCode,
            format = lobby.format,
            isRankedLadder = lobby.isRankedLadder,
            rules = lobby.rules,
            status = MatchStatus.ACTIVE,
            joinedAt = System.currentTimeMillis(),
            opponentCheckedIn = true
        )
        _sessionState.update {
            it.copy(
                activeCloudMatch = ActiveMatchUiData(
                    match = scrimMatch,
                    opponent = guestProfile,
                    isHost = true,
                    h2h = null
                ),
                activeCloudOpponentUid = guestUid
            )
        }
        observeSharedChatFor(chatId)
        ScrimNotificationHelper.notifyPlayerJoinedRoom(getApplication(), guestProfile.username, lobby.roomCode)
        showToast("${guestProfile.username} joined your room! Code ${lobby.roomCode} unlocked.")
    }

    private fun openGuestCloudMatch(lobby: CloudLobbyRecord, myUid: String) {
        val chatId = CloudMultiplayerRepository.matchChatId(lobby.id)
        val scrimMatch = ScrimMatch(
            id = chatId,
            lobbyId = lobby.id,
            hostId = lobby.hostId,
            guestId = myUid,
            roomCode = lobby.roomCode,
            format = lobby.format,
            isRankedLadder = lobby.isRankedLadder,
            rules = lobby.rules,
            status = MatchStatus.ACTIVE,
            joinedAt = System.currentTimeMillis(),
            opponentCheckedIn = true
        )
        _sessionState.update {
            it.copy(
                activeCloudMatch = ActiveMatchUiData(
                    match = scrimMatch,
                    opponent = lobby.hostProfile,
                    isHost = false,
                    h2h = null
                ),
                activeCloudOpponentUid = lobby.hostId
            )
        }
        observeSharedChatFor(chatId)
        ScrimNotificationHelper.notifyPlayerJoinedRoom(getApplication(), lobby.hostProfile.username, lobby.roomCode)
        showToast("Joined ${lobby.hostProfile.username}'s live room! Copy code and play.")
    }

    private fun observeSharedChatFor(chatId: String) {
        if (Firebase.auth.currentUser == null) return
        if (sharedChatJobs[chatId]?.isActive == true) return
        sharedChatJobs[chatId] = viewModelScope.launch {
            cloudMultiplayer.observeSharedChat(chatId).collect { cloudMessages ->
                _sessionState.update { s ->
                    val local = s.chatMessagesByMatch[chatId].orEmpty()
                    val merged = (local + cloudMessages)
                        .distinctBy { it.id }
                        .sortedBy { it.timestampMillis }
                    s.copy(chatMessagesByMatch = s.chatMessagesByMatch + (chatId to merged))
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _sessionState.update { it.copy(currentTab = tab) }
    }

    fun updateFilters(transform: (LobbyFilters) -> LobbyFilters) {
        _sessionState.update { it.copy(filters = transform(it.filters)) }
    }

    fun clearFilters() {
        _sessionState.update { it.copy(filters = LobbyFilters()) }
    }

    fun setLeaderboardScope(regionOnly: Boolean) {
        _sessionState.update { it.copy(leaderboardRegionOnly = regionOnly) }
    }

    fun setHostSheetVisible(visible: Boolean) {
        _sessionState.update { it.copy(showHostSheet = visible) }
    }

    fun setRateSheetVisible(visible: Boolean) {
        _sessionState.update {
            it.copy(
                showRateSheet = visible,
                scanState = if (visible) it.scanState else ScoreboardScanUiState.Idle
            )
        }
    }

    fun setShareCardVisible(visible: Boolean) {
        _sessionState.update { it.copy(showShareCard = visible) }
    }

    fun setEditProfileSheetVisible(visible: Boolean) {
        _sessionState.update { it.copy(showEditProfileSheet = visible) }
    }

    fun setTournamentsVisible(visible: Boolean) {
        _sessionState.update { it.copy(showTournaments = visible) }
    }

    fun setDisputeHistoryVisible(visible: Boolean) {
        _sessionState.update { it.copy(showDisputeHistory = visible) }
    }

    fun setCoinsArenaVisible(visible: Boolean) {
        _sessionState.update { it.copy(showCoinsArena = visible) }
    }

    fun claimDailyFreeCoins() {
        val now = System.currentTimeMillis()
        val state = _sessionState.value
        if ((now - state.lastDailyBonusMillis) < 24L * 60L * 60L * 1000L) {
            showToast("Daily login reward already claimed today!", isError = true)
            return
        }
        when (
            val posted = VirtualLedgerEngine.postLedger(
                currentBalance = state.pitchCoins,
                currentLedger = state.walletTransactions,
                amount = DAILY_FREE_COINS_BONUS,
                kind = WalletTxType.DAILY_LOGIN,
                title = "Daily Login Bonus",
                note = "daily login",
                nowMillis = now
            )
        ) {
            is VirtualLedgerEngine.PostResult.Success -> {
                repository.setPitchCoins(posted.newBalance)
                repository.setLastDailyBonusMillis(now)
                _sessionState.update {
                    it.copy(
                        pitchCoins = posted.newBalance,
                        lastDailyBonusMillis = now,
                        walletTransactions = posted.updatedLedger
                    )
                }
                showToast("+$DAILY_FREE_COINS_BONUS CR credited (daily_login).")
            }
            is VirtualLedgerEngine.PostResult.Error -> showToast(posted.message, isError = true)
        }
    }

    fun claimDailyFloorTopUp() {
        val state = _sessionState.value
        val topUp = VirtualLedgerEngine.calculateFloorTopUpAmount(state.pitchCoins, DAILY_FLOOR_COINS)
        if (topUp <= 0) {
            showToast("Your balance is already at or above the $DAILY_FLOOR_COINS CR floor.")
            return
        }
        when (
            val posted = VirtualLedgerEngine.postLedger(
                currentBalance = state.pitchCoins,
                currentLedger = state.walletTransactions,
                amount = topUp,
                kind = WalletTxType.DAILY_FLOOR_TOPUP,
                title = "Daily Floor Top-Up",
                note = "topped up to $DAILY_FLOOR_COINS CR floor"
            )
        ) {
            is VirtualLedgerEngine.PostResult.Success -> {
                repository.setPitchCoins(posted.newBalance)
                _sessionState.update {
                    it.copy(
                        pitchCoins = posted.newBalance,
                        walletTransactions = posted.updatedLedger
                    )
                }
                showToast("+$topUp CR floor top-up applied! Balance restored to $DAILY_FLOOR_COINS CR.")
            }
            is VirtualLedgerEngine.PostResult.Error -> showToast(posted.message, isError = true)
        }
    }

    fun createVirtualChallenge(opponent: PlayerProfile?, stakeCoins: Int, format: MatchFormat) {
        if (!VirtualLedgerEngine.isValidStakeTier(stakeCoins)) {
            showToast("Stake must be one of the fixed tiers: 100, 250, or 500 CR.", isError = true)
            return
        }
        val state = _sessionState.value
        val now = System.currentTimeMillis()
        val matchId = "vc_$now"
        val oppName = opponent?.username ?: "Open Rival"
        when (
            val posted = VirtualLedgerEngine.postLedger(
                currentBalance = state.pitchCoins,
                currentLedger = state.walletTransactions,
                amount = -stakeCoins,
                kind = WalletTxType.STAKE_LOCK,
                title = "Stake Locked vs $oppName",
                matchId = matchId,
                note = format.label,
                nowMillis = now
            )
        ) {
            is VirtualLedgerEngine.PostResult.Success -> {
                repository.setPitchCoins(posted.newBalance)
                val oppElo = 1000 + ((5 - (opponent?.division ?: 2)) * 28)
                val challenge = VirtualChallenge(
                    id = matchId,
                    opponentName = oppName,
                    opponentDivision = opponent?.division ?: 2,
                    opponentRegion = opponent?.region ?: (uiState.value.currentUser?.region ?: "Abuja"),
                    stakeCoins = stakeCoins,
                    format = format,
                    rulesLabel = "No Smart Assist",
                    status = CoinChallengeStatus.IN_ESCROW,
                    isUserCreated = true,
                    opponentElo = oppElo,
                    createdAt = now
                )
                _sessionState.update {
                    it.copy(
                        pitchCoins = posted.newBalance,
                        virtualChallenges = listOf(challenge) + it.virtualChallenges,
                        walletTransactions = posted.updatedLedger
                    )
                }
                showToast("$stakeCoins CR locked in escrow vs $oppName (10% win rake).")
            }
            is VirtualLedgerEngine.PostResult.Error -> showToast(posted.message, isError = true)
        }
    }

    fun acceptVirtualChallenge(challengeId: String) {
        val state = _sessionState.value
        val target = state.virtualChallenges.firstOrNull {
            it.id == challengeId && it.status == CoinChallengeStatus.OPEN
        } ?: return
        val now = System.currentTimeMillis()
        when (
            val posted = VirtualLedgerEngine.postLedger(
                currentBalance = state.pitchCoins,
                currentLedger = state.walletTransactions,
                amount = -target.stakeCoins,
                kind = WalletTxType.STAKE_LOCK,
                title = "Stake Locked vs ${target.opponentName}",
                matchId = target.id,
                note = target.format.label,
                nowMillis = now
            )
        ) {
            is VirtualLedgerEngine.PostResult.Success -> {
                repository.setPitchCoins(posted.newBalance)
                _sessionState.update { s ->
                    s.copy(
                        pitchCoins = posted.newBalance,
                        virtualChallenges = s.virtualChallenges.map {
                            if (it.id == challengeId) it.copy(status = CoinChallengeStatus.IN_ESCROW) else it
                        },
                        walletTransactions = posted.updatedLedger
                    )
                }
                showToast("In progress! ${target.stakeCoins} CR locked vs ${target.opponentName}.")
            }
            is VirtualLedgerEngine.PostResult.Error -> {
                showToast("Not enough CR! Claim daily login or floor top-up.", isError = true)
            }
        }
    }

    fun cancelVirtualChallenge(challengeId: String) {
        val state = _sessionState.value
        val target = state.virtualChallenges.firstOrNull {
            it.id == challengeId &&
                (it.status == CoinChallengeStatus.IN_ESCROW || it.status == CoinChallengeStatus.OPEN)
        } ?: return
        val now = System.currentTimeMillis()
        if (target.status == CoinChallengeStatus.OPEN) {
            _sessionState.update { s ->
                s.copy(
                    virtualChallenges = s.virtualChallenges.map {
                        if (it.id == challengeId) it.copy(status = CoinChallengeStatus.CANCELLED) else it
                    }
                )
            }
            showToast("Pending challenge cancelled.")
            return
        }
        when (
            val posted = VirtualLedgerEngine.postLedger(
                currentBalance = state.pitchCoins,
                currentLedger = state.walletTransactions,
                amount = target.stakeCoins,
                kind = WalletTxType.STAKE_REFUND,
                title = "Cancelled Match Refund (${target.opponentName})",
                matchId = target.id,
                note = "cancel_match refund",
                nowMillis = now
            )
        ) {
            is VirtualLedgerEngine.PostResult.Success -> {
                repository.setPitchCoins(posted.newBalance)
                _sessionState.update { s ->
                    s.copy(
                        pitchCoins = posted.newBalance,
                        virtualChallenges = s.virtualChallenges.map {
                            if (it.id == challengeId) it.copy(status = CoinChallengeStatus.CANCELLED) else it
                        },
                        walletTransactions = posted.updatedLedger
                    )
                }
                showToast("Match cancelled. ${target.stakeCoins} CR refunded.")
            }
            is VirtualLedgerEngine.PostResult.Error -> showToast(posted.message, isError = true)
        }
    }

    fun attachHalfScreenshot(challengeId: String, half: ScreenshotHalf, uri: Uri) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
            if (bytes == null || bytes.isEmpty()) {
                showToast("Could not read image bytes for ${half.label}.", isError = true)
                return@launch
            }
            val sha = VirtualLedgerEngine.sha256Hex(bytes)
            val state = _sessionState.value
            if (sha in state.usedScreenshotHashes) {
                val flag = RiskFlag(
                    id = "rf_${System.currentTimeMillis()}",
                    flag = "duplicate_screenshot",
                    detail = "Blocked reused ${half.label} screenshot (${sha.take(10)}…) on match $challengeId",
                    matchId = challengeId
                )
                _sessionState.update { it.copy(riskFlags = listOf(flag) + it.riskFlags) }
                showToast("Duplicate screenshot blocked! SHA-256 already used.", isError = true)
                return@launch
            }
            val shot = HalfScreenshot(
                half = half,
                sha256 = sha,
                displayLabel = uri.lastPathSegment?.takeLast(18) ?: "${half.label}.jpg",
                uriString = uri.toString()
            )
            _sessionState.update { s ->
                val updatedList = s.virtualChallenges.map { ch ->
                    if (ch.id != challengeId) {
                        ch
                    } else {
                        val updated = if (half == ScreenshotHalf.FIRST) {
                            ch.copy(firstHalfScreenshot = shot, aiVerification = null)
                        } else {
                            ch.copy(secondHalfScreenshot = shot, aiVerification = null)
                        }
                        if (updated.hasBothHalves && updated.status == CoinChallengeStatus.IN_ESCROW) {
                            updated.copy(status = CoinChallengeStatus.AWAITING_CONFIRMATION)
                        } else {
                            updated
                        }
                    }
                }
                s.copy(
                    virtualChallenges = updatedList,
                    usedScreenshotHashes = s.usedScreenshotHashes + sha
                )
            }
            showToast("${half.label} verified (SHA-256 ${sha.take(8)}…).")
        }
    }

    fun verifyWalletChallengeWithAi(challengeId: String) {
        val target = _sessionState.value.virtualChallenges.firstOrNull { it.id == challengeId } ?: return
        val firstUri = target.firstHalfScreenshot?.uriString?.let(Uri::parse)
        val secondUri = target.secondHalfScreenshot?.uriString?.let(Uri::parse)
        if (firstUri == null || secondUri == null) {
            showToast("Attach BOTH 1st-half and 2nd-half screenshots first.", isError = true)
            return
        }
        viewModelScope.launch {
            _sessionState.update { s ->
                s.copy(
                    virtualChallenges = s.virtualChallenges.map {
                        if (it.id == challengeId) it.copy(aiVerifying = true) else it
                    }
                )
            }
            val result = scoreboardScanner.verifyTwoHalfEvidence(
                context = getApplication(),
                firstHalfUri = firstUri,
                secondHalfUri = secondUri,
                expectedOpponentName = target.opponentName
            )
            result.onSuccess { check ->
                val now = System.currentTimeMillis()
                val newFlag = if (check.isFlagged) {
                    val flagType = when (check.verdict) {
                        "SCORE_REGRESSION" -> "score_regression"
                        "NAME_MISMATCH" -> "name_mismatch"
                        "LIKELY_AI_GENERATED", "SUSPICIOUS_EDITED" -> "ai_tamper_detected"
                        else -> "invalid_evidence"
                    }
                    RiskFlag(
                        id = "rf_ai_$now",
                        flag = flagType,
                        detail = "${check.verdict} (${check.tamperRiskScore}% risk): ${check.summary}",
                        matchId = challengeId,
                        timestampMillis = now
                    )
                } else {
                    null
                }
                _sessionState.update { s ->
                    s.copy(
                        virtualChallenges = s.virtualChallenges.map {
                            if (it.id == challengeId) it.copy(aiVerifying = false, aiVerification = check) else it
                        },
                        riskFlags = if (newFlag != null) listOf(newFlag) + s.riskFlags else s.riskFlags
                    )
                }
                showToast(
                    message = if (check.isFlagged) {
                        "AI Flagged: ${check.verdict.replace('_', ' ')} (${check.tamperRiskScore}% risk)"
                    } else {
                        "AI Verified Consistent! (${check.firstHalfScore} → ${check.secondHalfScore})"
                    },
                    isError = check.isFlagged
                )
            }.onFailure { err ->
                _sessionState.update { s ->
                    s.copy(
                        virtualChallenges = s.virtualChallenges.map {
                            if (it.id == challengeId) it.copy(aiVerifying = false) else it
                        }
                    )
                }
                showToast(err.localizedMessage ?: "AI integrity check failed.", isError = true)
            }
        }
    }

    fun settleVirtualChallenge(challengeId: String, outcome: MatchResultClaim, disputed: Boolean) {
        val state = _sessionState.value
        val target = state.virtualChallenges.firstOrNull {
            it.id == challengeId &&
                (it.status == CoinChallengeStatus.IN_ESCROW ||
                    it.status == CoinChallengeStatus.AWAITING_CONFIRMATION)
        } ?: return

        if (!disputed && !target.hasBothHalves) {
            showToast("Upload BOTH 1st-half & 2nd-half screenshots before settling.", isError = true)
            return
        }

        val now = System.currentTimeMillis()
        if (disputed) {
            val flag = RiskFlag(
                id = "rf_$now",
                flag = "dispute_opened",
                detail = "Scores/screenshots disputed vs ${target.opponentName} (${target.poolCoins} CR frozen)",
                matchId = target.id,
                timestampMillis = now
            )
            _sessionState.update { s ->
                s.copy(
                    virtualChallenges = s.virtualChallenges.map {
                        if (it.id == challengeId) it.copy(status = CoinChallengeStatus.DISPUTED) else it
                    },
                    riskFlags = listOf(flag) + s.riskFlags
                )
            }
            showToast("Dispute opened! ${target.poolCoins} CR frozen for admin review.", isError = true)
            return
        }

        val breakdown = VirtualLedgerEngine.calculateSettlement(
            stakeCoins = target.stakeCoins,
            outcome = outcome,
            rakePercent = target.rakePercent
        )
        val newStatus = when (outcome) {
            MatchResultClaim.WIN -> CoinChallengeStatus.WON
            MatchResultClaim.DRAW -> CoinChallengeStatus.DRAW
            MatchResultClaim.LOSS -> CoinChallengeStatus.LOST
        }

        var nextBalance = state.pitchCoins
        var nextLedger = state.walletTransactions
        var nextRakeBurned = state.totalRakeBurned

        if (breakdown.payoutToUser > 0) {
            val kind = if (outcome == MatchResultClaim.DRAW) WalletTxType.STAKE_REFUND else WalletTxType.WIN_PAYOUT
            val title = if (outcome == MatchResultClaim.DRAW) {
                "Draw Refund vs ${target.opponentName}"
            } else {
                "Win Payout vs ${target.opponentName} (-${breakdown.rakeBurned} rake)"
            }
            val posted = VirtualLedgerEngine.postLedger(
                currentBalance = state.pitchCoins,
                currentLedger = state.walletTransactions,
                amount = breakdown.payoutToUser,
                kind = kind,
                title = title,
                matchId = target.id,
                note = "pool=${breakdown.pool}, rake=${breakdown.rakeBurned}",
                nowMillis = now
            )
            if (posted is VirtualLedgerEngine.PostResult.Success) {
                nextBalance = posted.newBalance
                nextLedger = posted.updatedLedger
            } else if (posted is VirtualLedgerEngine.PostResult.Error) {
                showToast(posted.message, isError = true)
                return
            }
        }
        nextRakeBurned += breakdown.rakeBurned

        // Elo update inside the same logical transaction
        val prevMatches7d = state.pairMatchCounts7d[target.opponentName] ?: 0
        val eloUpdate = VirtualLedgerEngine.calculateElo(
            currentRating = state.eloRating,
            opponentRating = target.opponentElo,
            outcome = outcome,
            matchesVsOpponentLast7d = prevMatches7d
        )
        val ratingEvent = RatingEvent(
            id = "re_$now",
            matchId = target.id,
            opponentName = target.opponentName,
            before = eloUpdate.before,
            after = eloUpdate.after,
            kFactor = eloUpdate.kFactor,
            repeatPairReduced = eloUpdate.repeatPairReduced,
            timestampMillis = now
        )
        val newFlags = if (eloUpdate.repeatPairReduced) {
            listOf(
                RiskFlag(
                    id = "rf_pair_$now",
                    flag = "repeat_pair",
                    detail = "Repeat opponent ${target.opponentName} (${prevMatches7d + 1}x in 7d) — K reduced to ${eloUpdate.kFactor}",
                    matchId = target.id,
                    timestampMillis = now
                )
            ) + state.riskFlags
        } else {
            state.riskFlags
        }

        repository.setPitchCoins(nextBalance)
        _sessionState.update { s ->
            s.copy(
                pitchCoins = nextBalance,
                eloRating = eloUpdate.after,
                totalRakeBurned = nextRakeBurned,
                virtualChallenges = s.virtualChallenges.map {
                    if (it.id == challengeId) {
                        it.copy(
                            status = newStatus,
                            rakeAmountBurned = breakdown.rakeBurned,
                            settledAt = now
                        )
                    } else {
                        it
                    }
                },
                walletTransactions = nextLedger,
                ratingEvents = listOf(ratingEvent) + s.ratingEvents,
                riskFlags = newFlags,
                pairMatchCounts7d = s.pairMatchCounts7d + (target.opponentName to (prevMatches7d + 1))
            )
        }

        val eloDelta = eloUpdate.after - eloUpdate.before
        val eloText = if (eloDelta >= 0) "+$eloDelta Elo" else "$eloDelta Elo"
        val message = when (outcome) {
            MatchResultClaim.WIN -> "Won! +${breakdown.payoutToUser} CR (${breakdown.rakeBurned} rake burned) • $eloText"
            MatchResultClaim.DRAW -> "Draw! ${target.stakeCoins} CR refunded (0 rake) • $eloText"
            MatchResultClaim.LOSS -> "Lost vs ${target.opponentName} • $eloText"
        }
        showToast(message)
    }

    fun clearScanState() {
        _sessionState.update { it.copy(scanState = ScoreboardScanUiState.Idle) }
    }

    fun showToast(message: String, isError: Boolean = false) {
        toastJob?.cancel()
        _sessionState.update { it.copy(toast = ToastState(message, isError)) }
        toastJob = viewModelScope.launch {
            delay(3400)
            _sessionState.update { it.copy(toast = null) }
        }
    }

    fun syncProfileToCloud(silent: Boolean = false) {
        if (Firebase.auth.currentUser == null) return
        val profile = uiState.value.currentUser ?: return
        viewModelScope.launch {
            _sessionState.update { it.copy(cloudSyncStatus = "Syncing…") }
            val result = firestoreSync.syncUserProfile(profile)
            result.onSuccess {
                _sessionState.update { it.copy(cloudSyncStatus = "Cloud Synced") }
                if (!silent) showToast("Profile synced to Firestore cloud!")
            }.onFailure { err ->
                _sessionState.update { it.copy(cloudSyncStatus = "Sync Pending") }
                if (!silent) showToast(err.message ?: "Cloud sync queued locally.", isError = true)
            }
        }
    }

    fun completeOnboarding(
        username: String,
        platform: Platform,
        region: String,
        division: Int,
        playstyle: Playstyle,
        useDemoLogin: Boolean
    ) {
        viewModelScope.launch {
            val profile = repository.completeOnboarding(
                username = username,
                platform = platform,
                region = region,
                division = division,
                playstyle = playstyle,
                useDemoLogin = useDemoLogin
            )
            _sessionState.update {
                it.copy(
                    onboarded = true,
                    currentUserId = profile.id,
                    currentTab = MainTab.LOBBIES
                )
            }
            if (Firebase.auth.currentUser != null) {
                firestoreSync.syncUserProfile(profile).onSuccess {
                    _sessionState.update { it.copy(cloudSyncStatus = "Cloud Synced") }
                }.onFailure {
                    _sessionState.update { it.copy(cloudSyncStatus = "Sync Pending") }
                }
                startCloudMultiplayerStreams()
            }
            showToast(
                if (useDemoLogin) "Demo login ready! Welcome back, ${profile.username}."
                else "Welcome to ScrimHub FC, ${profile.username}!"
            )
        }
    }

    fun updateProfile(
        username: String,
        platform: Platform,
        region: String,
        division: Int,
        playstyle: Playstyle
    ) {
        viewModelScope.launch {
            val updated = repository.updateCurrentProfile(username, platform, region, division, playstyle)
            _sessionState.update { it.copy(showEditProfileSheet = false) }
            if (updated != null) {
                if (Firebase.auth.currentUser != null) {
                    firestoreSync.syncUserProfile(updated).onSuccess {
                        _sessionState.update { it.copy(cloudSyncStatus = "Cloud Synced") }
                    }
                }
                showToast("Profile updated (${updated.region} • ${updated.divisionLabel}).")
            }
        }
    }

    fun hostLobby(
        roomCode: String,
        format: MatchFormat,
        isRankedLadder: Boolean,
        rules: List<String>,
        minCleanRating: Int
    ) {
        val me = uiState.value.currentUser ?: return
        val uid = _sessionState.value.currentUserId ?: return
        viewModelScope.launch {
            if (Firebase.auth.currentUser != null) {
                _sessionState.update { it.copy(showHostSheet = false) }
                cloudMultiplayer.publishCloudLobby(
                    hostProfile = me,
                    roomCode = roomCode,
                    format = format,
                    isRankedLadder = isRankedLadder,
                    rules = rules,
                    minCleanRating = minCleanRating
                ).onSuccess {
                    showToast("Live lobby posted! All active testers can join now.")
                }.onFailure { err ->
                    showToast(err.localizedMessage ?: "Could not publish live lobby.", isError = true)
                }
            } else {
                val match = repository.hostLobby(
                    hostId = uid,
                    roomCode = roomCode,
                    format = format,
                    isRankedLadder = isRankedLadder,
                    rules = rules,
                    minCleanRating = minCleanRating
                )
                _sessionState.update {
                    it.copy(
                        showHostSheet = false,
                        activeMatchId = match.id
                    )
                }
                val opponentName = uiState.value.allProfiles.firstOrNull { it.id == match.guestId }?.username ?: "Opponent"
                ScrimNotificationHelper.notifyPlayerJoinedRoom(getApplication(), opponentName, match.roomCode)
                showToast("Lobby live & matched! Room ${match.roomCode} unlocked.")
            }
        }
    }

    fun joinLobby(lobbyId: String) {
        val me = uiState.value.currentUser ?: return
        val uid = _sessionState.value.currentUserId ?: return
        val cloudRecord = _sessionState.value.cloudLobbies.firstOrNull { it.id == lobbyId }
        val authUid = Firebase.auth.currentUser?.uid
        viewModelScope.launch {
            if (cloudRecord != null && !authUid.isNullOrBlank()) {
                if (cloudRecord.hostId == authUid) {
                    closeHostedCloudLobby(lobbyId)
                    return@launch
                }
                cloudMultiplayer.joinCloudLobby(lobbyId, me.username)
                    .onSuccess { joined ->
                        openGuestCloudMatch(joined, authUid)
                    }
                    .onFailure { err ->
                        showToast(err.localizedMessage ?: "Lobby is no longer available.", isError = true)
                    }
            } else {
                val match = repository.joinLobby(lobbyId, uid)
                if (match != null) {
                    _sessionState.update { it.copy(activeMatchId = match.id) }
                    val hostName = uiState.value.allProfiles.firstOrNull { it.id == match.hostId }?.username ?: "Host"
                    ScrimNotificationHelper.notifyPlayerJoinedRoom(getApplication(), hostName, match.roomCode)
                    showToast("Joined room! Copy code and launch eFootball.")
                } else {
                    showToast("Lobby is no longer available.", isError = true)
                }
            }
        }
    }

    fun closeHostedCloudLobby(lobbyId: String) {
        viewModelScope.launch {
            cloudMultiplayer.closeCloudLobby(lobbyId)
                .onSuccess {
                    showToast("Your live lobby was closed.")
                }
                .onFailure { err ->
                    showToast(err.localizedMessage ?: "Could not close lobby.", isError = true)
                }
        }
    }

    fun startRematch(opponentId: String) {
        val uid = _sessionState.value.currentUserId ?: return
        viewModelScope.launch {
            val match = repository.startRematch(uid, opponentId)
            if (match != null) {
                _sessionState.update { it.copy(activeMatchId = match.id) }
                val oppName = uiState.value.allProfiles.firstOrNull { it.id == opponentId }?.username ?: "Rival"
                ScrimNotificationHelper.notifyPlayerJoinedRoom(getApplication(), oppName, match.roomCode)
                showToast("Rematch room created! Code unlocked.")
            }
        }
    }

    fun toggleTournamentRegistration(tournamentId: String) {
        viewModelScope.launch {
            var updatedCup: Tournament? = null
            _sessionState.update { state ->
                val list = state.tournaments.map { cup ->
                    if (cup.id == tournamentId) {
                        val nextReg = !cup.userRegistered
                        val delta = if (nextReg) 1 else -1
                        val next = cup.copy(
                            userRegistered = nextReg,
                            registeredCount = (cup.registeredCount + delta).coerceIn(0, cup.capacity)
                        )
                        updatedCup = next
                        next
                    } else cup
                }
                state.copy(tournaments = list)
            }
            updatedCup?.let { cup ->
                if (Firebase.auth.currentUser != null) {
                    firestoreSync.syncTournamentEntry(
                        tournamentId = cup.id,
                        cupName = cup.name,
                        roundReached = if (cup.championName != null) "Champion" else if (cup.userRegistered) "Registered" else "Withdrawn",
                        registered = cup.userRegistered
                    )
                }
                showToast(
                    if (cup.userRegistered) "Entered ${cup.name}! Bracket alerts active."
                    else "Left ${cup.name}."
                )
            }
        }
    }

    fun launchTournamentMatch(tournamentId: String, opponentName: String) {
        val uid = _sessionState.value.currentUserId ?: return
        val opp = uiState.value.allProfiles.firstOrNull {
            it.username.equals(opponentName, ignoreCase = true)
        } ?: uiState.value.allProfiles.firstOrNull { it.id != uid } ?: return

        val cupName = uiState.value.tournaments.firstOrNull { it.id == tournamentId }?.name ?: "City Cup"
        viewModelScope.launch {
            val match = repository.startRematch(uid, opp.id, tournamentId = tournamentId)
            if (match != null) {
                _sessionState.update {
                    it.copy(
                        showTournaments = false,
                        activeMatchId = match.id
                    )
                }
                ScrimNotificationHelper.notifyTournamentMatchReady(getApplication(), cupName, opp.username, "Active Tie")
                showToast("$cupName tie live vs ${opp.username}!")
            }
        }
    }

    fun advanceTournamentRound(tournamentId: String) {
        val myName = uiState.value.currentUser?.username ?: "KazeemFC"
        viewModelScope.launch {
            var roundReached = "Quarterfinals"
            var cupName = "City Cup"
            var wonTitle = false

            _sessionState.update { state ->
                val updatedList = state.tournaments.map { cup ->
                    if (cup.id != tournamentId) return@map cup
                    cupName = cup.name
                    val matches = cup.matches.toMutableList()
                    val qfIdx = matches.indexOfFirst { it.round == "QF" && it.isUserMatch && it.winner == null }
                    val sfIdx = matches.indexOfFirst { it.round == "SF" && (it.playerA == myName || it.playerB == myName) && it.winner == null }
                    val finIdx = matches.indexOfFirst { it.round == "FINAL" && (it.playerA == myName || it.playerB == myName) && it.winner == null }

                    when {
                        qfIdx >= 0 -> {
                            matches[qfIdx] = matches[qfIdx].copy(winner = myName, scoreText = "3-1")
                            val sf1Idx = matches.indexOfFirst { it.id == "sf1" }
                            if (sf1Idx >= 0) {
                                matches[sf1Idx] = matches[sf1Idx].copy(playerA = myName, isUserMatch = true)
                            }
                            roundReached = "Semifinals"
                            cup.copy(matches = matches, startsLabel = "LIVE NOW • Semifinals")
                        }
                        sfIdx >= 0 -> {
                            matches[sfIdx] = matches[sfIdx].copy(winner = myName, scoreText = "2-1")
                            val sf2Idx = matches.indexOfFirst { it.id == "sf2" }
                            val otherFinalist = if (sf2Idx >= 0) {
                                val sf2 = matches[sf2Idx]
                                if (sf2.winner == null) {
                                    matches[sf2Idx] = sf2.copy(winner = sf2.playerA, scoreText = "3-2")
                                }
                                matches[sf2Idx].winner ?: sf2.playerA
                            } else "GarkiBlaze"
                            val finalSlot = matches.indexOfFirst { it.id == "fin" }
                            if (finalSlot >= 0) {
                                matches[finalSlot] = matches[finalSlot].copy(
                                    playerA = myName,
                                    playerB = otherFinalist,
                                    isUserMatch = true
                                )
                            }
                            roundReached = "Final"
                            cup.copy(matches = matches, startsLabel = "LIVE NOW • Grand Final")
                        }
                        finIdx >= 0 -> {
                            matches[finIdx] = matches[finIdx].copy(winner = myName, scoreText = "3-2")
                            roundReached = "Champion"
                            wonTitle = true
                            cup.copy(matches = matches, championName = myName, startsLabel = "COMPLETED • Champion: $myName")
                        }
                        else -> cup
                    }
                }
                state.copy(tournaments = updatedList)
            }

            if (Firebase.auth.currentUser != null) {
                firestoreSync.syncTournamentEntry(
                    tournamentId = tournamentId,
                    cupName = cupName,
                    roundReached = roundReached,
                    registered = true
                )
            }
            if (wonTitle) {
                showToast("Champion! You won the $cupName!")
            } else {
                ScrimNotificationHelper.notifyTournamentMatchReady(getApplication(), cupName, "Next Seed", roundReached)
                showToast("Advanced to $roundReached in $cupName!")
            }
        }
    }

    fun triggerPeakHourNotification() {
        val me = uiState.value.currentUser
        val region = me?.region ?: "Abuja"
        val online = uiState.value.onlineCountInRegion
        ScrimNotificationHelper.notifyPeakHourLive(getApplication(), region, online)
        showToast("Local alert sent: $region Peak Hour Live ($online online).")
    }

    fun sendQuickChat(message: String) {
        val active = uiState.value.activeMatch ?: return
        sendChatMessageInternal(
            matchId = active.match.id,
            rawText = message,
            isPreset = true,
            opponentId = active.opponent.id
        )
    }

    fun sendActiveMatchChatMessage(rawText: String): String? {
        val active = uiState.value.activeMatch ?: return "No active match found."
        return sendChatMessageInternal(
            matchId = active.match.id,
            rawText = rawText,
            isPreset = false,
            opponentId = active.opponent.id
        )
    }

    fun openPostMatchChat(h2h: com.example.model.H2HRecord) {
        val matchId = "pm_${h2h.opponent.id}"
        val target = PostMatchChatTarget(
            matchId = matchId,
            opponent = h2h.opponent,
            lastMatchAt = h2h.lastMatchAt,
            summaryText = "H2H ${h2h.summaryText} • Last: ${h2h.lastOutcomeLabel}"
        )
        _sessionState.update { it.copy(postMatchChatTarget = target) }
        syncChatFromCloudIfSignedIn(matchId)
    }

    fun openChatWithPlayer(player: PlayerProfile) {
        val authUid = Firebase.auth.currentUser?.uid
        val isSharedCloudPlayer = !authUid.isNullOrBlank() &&
            player.id != authUid &&
            !player.id.startsWith("usr_")
        val matchId = if (isSharedCloudPlayer) {
            CloudMultiplayerRepository.directChatId(authUid!!, player.id)
        } else {
            "pm_${player.id}"
        }
        val target = PostMatchChatTarget(
            matchId = matchId,
            opponent = player,
            lastMatchAt = System.currentTimeMillis(),
            summaryText = "${player.divisionLabel} • ${player.region} • Code ${player.playerCode}"
        )
        _sessionState.update { it.copy(postMatchChatTarget = target) }
        if (isSharedCloudPlayer) {
            observeSharedChatFor(matchId)
        } else {
            syncChatFromCloudIfSignedIn(matchId)
        }
    }

    fun updatePlayerSearchQuery(query: String) {
        val cleaned = query.take(30)
        _sessionState.update {
            it.copy(
                playerSearchQuery = cleaned,
                playerSearchError = null,
                cloudSearchResults = if (cleaned.trim().length < 2) emptyList() else it.cloudSearchResults,
                isSearchingPlayers = cleaned.trim().length >= 2 && Firebase.auth.currentUser != null
            )
        }
        playerSearchJob?.cancel()
        val trimmed = cleaned.trim()
        if (trimmed.length < 2 || Firebase.auth.currentUser == null) {
            return
        }
        playerSearchJob = viewModelScope.launch {
            delay(300L)
            firestoreSync.searchPublicPlayers(trimmed)
                .onSuccess { results ->
                    _sessionState.update {
                        it.copy(
                            cloudSearchResults = results,
                            isSearchingPlayers = false,
                            playerSearchError = null
                        )
                    }
                }
                .onFailure {
                    _sessionState.update {
                        it.copy(
                            isSearchingPlayers = false,
                            playerSearchError = "Showing local players (cloud directory unavailable)."
                        )
                    }
                }
        }
    }

    fun clearPlayerSearch() {
        playerSearchJob?.cancel()
        _sessionState.update {
            it.copy(
                playerSearchQuery = "",
                cloudSearchResults = emptyList(),
                isSearchingPlayers = false,
                playerSearchError = null
            )
        }
    }

    fun challengeDiscoveredPlayer(player: PlayerProfile) {
        val uid = _sessionState.value.currentUserId ?: return
        val authUid = Firebase.auth.currentUser?.uid
        if (!authUid.isNullOrBlank() && player.id != authUid && !player.id.startsWith("usr_")) {
            openChatWithPlayer(player)
            showToast("Opened live chat with ${player.username} to share a room code!")
            return
        }
        viewModelScope.launch {
            val match = repository.startRematch(uid, player.id)
            if (match != null) {
                _sessionState.update { it.copy(activeMatchId = match.id) }
                ScrimNotificationHelper.notifyPlayerJoinedRoom(getApplication(), player.username, match.roomCode)
                showToast("Scrim room created vs ${player.username}!")
            } else {
                // Cloud-only player not in local Room seed: open direct chat to share room code
                openChatWithPlayer(player)
                showToast("Opened chat with ${player.username} to share a room code!")
            }
        }
    }

    fun closePostMatchChat() {
        _sessionState.value.postMatchChatTarget?.let { stopSharedChatFor(it.matchId) }
        _sessionState.update { it.copy(postMatchChatTarget = null) }
    }

    fun sendPostMatchChatMessage(rawText: String, isPreset: Boolean = false): String? {
        val target = _sessionState.value.postMatchChatTarget ?: return "Chat closed."
        if (!ChatModerationEngine.isWithinPostMatchWindow(target.lastMatchAt)) {
            return "24h post-match window closed (read-only)."
        }
        return sendChatMessageInternal(
            matchId = target.matchId,
            rawText = rawText,
            isPreset = isPreset,
            opponentId = target.opponent.id
        )
    }

    private fun sendChatMessageInternal(
        matchId: String,
        rawText: String,
        isPreset: Boolean,
        opponentId: String
    ): String? {
        val me = uiState.value.currentUser ?: return "Sign in to chat."
        val state = _sessionState.value
        if (opponentId in state.blockedOpponentIds) {
            return "You muted/blocked this player. Unblock to send messages."
        }
        val now = System.currentTimeMillis()
        val cleanText = if (isPreset) {
            rawText.trim()
        } else {
            when (val res = ChatModerationEngine.validateAndSanitize(rawText, state.lastChatSentAtMillis, now)) {
                is ChatModerationEngine.ValidationResult.Blocked -> return res.reason
                is ChatModerationEngine.ValidationResult.Allowed -> {
                    if (res.wasCensored) {
                        showToast("Profanity filtered in your message.")
                    }
                    res.cleanText
                }
            }
        }
        val isSharedChat = matchId.startsWith("m_") || matchId.startsWith("dm_")
        val authUid = Firebase.auth.currentUser?.uid
        val msgId = "msg_${now}_${(100..999).random()}"
        val msg = MatchChatMessage(
            id = msgId,
            matchId = matchId,
            senderId = if (isSharedChat && !authUid.isNullOrBlank()) authUid else me.id,
            senderName = me.username,
            text = cleanText,
            isPreset = isPreset,
            reported = false,
            timestampMillis = now
        )
        _sessionState.update { s ->
            val currentList = s.chatMessagesByMatch[matchId].orEmpty()
            s.copy(
                chatMessagesByMatch = s.chatMessagesByMatch + (matchId to (currentList + msg)),
                lastChatSentAtMillis = now
            )
        }
        if (isSharedChat && !authUid.isNullOrBlank()) {
            viewModelScope.launch {
                cloudMultiplayer.sendSharedChatMessage(
                    chatId = matchId,
                    opponentUid = opponentId,
                    senderName = me.username,
                    text = cleanText,
                    isPreset = isPreset,
                    messageId = msgId
                ).onFailure { err ->
                    showToast(err.localizedMessage ?: "Failed to deliver live chat message.", isError = true)
                }
            }
        } else {
            if (isPreset && uiState.value.activeMatch?.match?.id == matchId) {
                viewModelScope.launch {
                    repository.appendQuickChat(matchId, me.id, me.username, cleanText)
                }
            }
            if (authUid != null) {
                viewModelScope.launch {
                    firestoreSync.sendMatchChatMessage(
                        matchId = matchId,
                        messageId = msgId,
                        senderId = me.id,
                        senderName = me.username,
                        text = cleanText,
                        isPreset = isPreset
                    )
                }
            }
        }
        return null
    }

    fun reportChatMessage(matchId: String, message: MatchChatMessage) {
        val now = System.currentTimeMillis()
        val flag = RiskFlag(
            id = "rf_chat_$now",
            flag = "chat_report",
            detail = "Reported message from ${message.senderName}: \"${message.text.take(80)}\"",
            matchId = matchId,
            timestampMillis = now
        )
        _sessionState.update { s ->
            val updated = s.chatMessagesByMatch[matchId].orEmpty().map {
                if (it.id == message.id) it.copy(reported = true) else it
            }
            s.copy(
                chatMessagesByMatch = s.chatMessagesByMatch + (matchId to updated),
                riskFlags = listOf(flag) + s.riskFlags
            )
        }
        if (Firebase.auth.currentUser != null) {
            viewModelScope.launch {
                if (matchId.startsWith("m_") || matchId.startsWith("dm_")) {
                    cloudMultiplayer.reportSharedChatMessage(matchId, message.id)
                } else {
                    firestoreSync.reportMatchChatMessage(matchId, message.id)
                }
            }
        }
        showToast("Message reported for moderation review.")
    }

    fun toggleBlockOpponent(opponentId: String, opponentName: String) {
        val currentlyBlocked = opponentId in _sessionState.value.blockedOpponentIds
        _sessionState.update { s ->
            val next = if (currentlyBlocked) s.blockedOpponentIds - opponentId else s.blockedOpponentIds + opponentId
            s.copy(blockedOpponentIds = next)
        }
        showToast(
            if (currentlyBlocked) "Unblocked $opponentName." else "Blocked & muted $opponentName for safety.",
            isError = !currentlyBlocked
        )
    }

    private fun syncChatFromCloudIfSignedIn(matchId: String) {
        if (Firebase.auth.currentUser == null) return
        viewModelScope.launch {
            firestoreSync.observeMatchChat(matchId).collect { cloudMessages ->
                if (cloudMessages.isNotEmpty()) {
                    _sessionState.update { s ->
                        val local = s.chatMessagesByMatch[matchId].orEmpty()
                        val merged = (local + cloudMessages)
                            .distinctBy { it.id }
                            .sortedBy { it.timestampMillis }
                        s.copy(chatMessagesByMatch = s.chatMessagesByMatch + (matchId to merged))
                    }
                }
            }
        }
    }

    fun simulateSixMinutesElapsed() {
        val active = uiState.value.activeMatch ?: return
        viewModelScope.launch {
            repository.simulateSixMinutesElapsed(active.match.id)
            showToast("Dev timer: +6m 30s simulated. Rating gate unlocked!")
        }
    }

    fun simulateFiveMinNoShow() {
        val active = uiState.value.activeMatch ?: return
        viewModelScope.launch {
            repository.simulateFiveMinNoShow(active.match.id)
            showToast("Dev timer: 5:05 no-show elapsed. Auto-kick unlocked.", isError = true)
        }
    }

    fun markOpponentCheckedIn() {
        val active = uiState.value.activeMatch ?: return
        viewModelScope.launch {
            repository.markOpponentCheckedIn(active.match.id)
            showToast("${active.opponent.username} checked in! Ghosting timer cleared.")
        }
    }

    fun autoKickNoShow() {
        val active = uiState.value.activeMatch ?: return
        viewModelScope.launch {
            val updatedOpp = repository.autoKickNoShowOpponent(active.match.id)
            _sessionState.update { it.copy(activeMatchId = null, showRateSheet = false) }
            if (updatedOpp != null) {
                ScrimNotificationHelper.notifyNoShowAutoKick(getApplication(), updatedOpp.username)
                showToast(
                    "${updatedOpp.username} removed (No-Show). Reliability dropped to ${updatedOpp.reliabilityScore}%.",
                    isError = true
                )
            } else {
                showToast("No-show opponent removed.")
            }
        }
    }

    fun leaveActiveMatch() {
        val cloudActive = _sessionState.value.activeCloudMatch
        if (cloudActive != null) {
            stopSharedChatFor(cloudActive.match.id)
            confirmedActiveCloudLobbyId = null
            viewModelScope.launch {
                cloudMultiplayer.closeCloudLobby(cloudActive.match.lobbyId)
                _sessionState.update {
                    it.copy(
                        activeCloudMatch = null,
                        activeCloudOpponentUid = null,
                        showRateSheet = false
                    )
                }
                showToast("Left live match room.")
            }
            return
        }
        val active = uiState.value.activeMatch ?: return
        viewModelScope.launch {
            repository.leaveActiveMatch(active.match.id)
            _sessionState.update { it.copy(activeMatchId = null, showRateSheet = false) }
            showToast("Left match room.")
        }
    }

    fun openRateModalOrWarn() {
        val active = uiState.value.activeMatch ?: return
        val elapsed = ReputationEngine.computeElapsedSeconds(active.match)
        if (elapsed < ReputationEngine.MIN_MATCH_ELAPSED_SECONDS) {
            val remaining = ReputationEngine.MIN_MATCH_ELAPSED_SECONDS - elapsed
            val mins = remaining / 60
            val secs = remaining % 60
            showToast("Anti-abuse gate: wait %d:%02d before rating.".format(mins, secs), isError = true)
        } else {
            _sessionState.update { it.copy(showRateSheet = true, scanState = ScoreboardScanUiState.Idle) }
        }
    }

    fun scanScoreboardScreenshot(uri: Uri) {
        val expectedOpponent = uiState.value.activeMatch?.opponent?.username
        viewModelScope.launch {
            _sessionState.update { it.copy(scanState = ScoreboardScanUiState.Scanning) }
            val result = scoreboardScanner.scanScoreboard(
                context = getApplication(),
                imageUri = uri,
                expectedOpponentName = expectedOpponent
            )
            result.onSuccess { scan ->
                _sessionState.update { it.copy(scanState = ScoreboardScanUiState.Success(scan)) }
                val toastText = if (scan.isFlagged) {
                    "AI Flagged: ${scan.verdictLabel} (${scan.tamperRiskScore}% risk)"
                } else {
                    "Authentic: ${scan.homeTeam} ${scan.scoreText} ${scan.awayTeam} (${scan.confidence})."
                }
                showToast(toastText, isError = scan.isFlagged)
            }.onFailure { err ->
                val message = err.localizedMessage ?: "Could not analyze screenshot."
                _sessionState.update { it.copy(scanState = ScoreboardScanUiState.Error(message)) }
                showToast(message, isError = true)
            }
        }
    }

    fun submitMatchRating(
        myClaim: MatchResultClaim,
        simulatedOpponentClaim: MatchResultClaim,
        connectionBars: Int,
        tags: List<FairPlayTag>,
        screenshotUri: String?,
        scanResult: ScoreboardScanResult?
    ) {
        val cloudActive = _sessionState.value.activeCloudMatch
        if (cloudActive != null) {
            stopSharedChatFor(cloudActive.match.id)
            confirmedActiveCloudLobbyId = null
            viewModelScope.launch {
                cloudMultiplayer.closeCloudLobby(cloudActive.match.lobbyId)
                val status = if (myClaim.inverse() == simulatedOpponentClaim) MatchStatus.VERIFIED else MatchStatus.DISPUTED
                val pointsDelta = when {
                    status == MatchStatus.DISPUTED -> 0
                    myClaim == MatchResultClaim.WIN -> 3
                    myClaim == MatchResultClaim.DRAW -> 1
                    else -> 0
                }
                if (Firebase.auth.currentUser != null) {
                    firestoreSync.syncMatchRecord(
                        matchId = cloudActive.match.lobbyId,
                        opponentName = cloudActive.opponent.username,
                        roomCode = cloudActive.match.roomCode,
                        format = cloudActive.match.format,
                        status = status,
                        myClaim = myClaim,
                        opponentClaim = simulatedOpponentClaim,
                        pointsDelta = pointsDelta,
                        scanResult = scanResult
                    ).onSuccess {
                        _sessionState.update { it.copy(cloudSyncStatus = "Cloud Synced") }
                    }
                    syncProfileToCloud(silent = true)
                }
                _sessionState.update {
                    it.copy(
                        showRateSheet = false,
                        scanState = ScoreboardScanUiState.Idle,
                        activeCloudMatch = null,
                        activeCloudOpponentUid = null,
                        currentTab = MainTab.LEADERBOARD
                    )
                }
                showToast("Live match result recorded & synced!")
            }
            return
        }
        val active = uiState.value.activeMatch ?: return
        val me = uiState.value.currentUser ?: return
        viewModelScope.launch {
            val outcome = repository.submitMatchRating(
                matchId = active.match.id,
                raterId = me.id,
                myClaim = myClaim,
                simulatedOpponentClaim = simulatedOpponentClaim,
                connectionBars = connectionBars,
                selectedTags = tags,
                screenshotUri = screenshotUri,
                scanResult = scanResult
            )
            if (outcome.success) {
                val tournamentId = active.match.tournamentId
                _sessionState.update {
                    it.copy(
                        showRateSheet = false,
                        scanState = ScoreboardScanUiState.Idle,
                        activeMatchId = null,
                        currentTab = if (tournamentId != null) MainTab.LOBBIES else MainTab.LEADERBOARD
                    )
                }

                if (Firebase.auth.currentUser != null) {
                    firestoreSync.syncMatchRecord(
                        matchId = outcome.matchId,
                        opponentName = outcome.opponentName,
                        roomCode = outcome.roomCode,
                        format = outcome.format,
                        status = outcome.status,
                        myClaim = myClaim,
                        opponentClaim = simulatedOpponentClaim,
                        pointsDelta = outcome.pointsDelta,
                        scanResult = scanResult
                    ).onSuccess {
                        _sessionState.update { it.copy(cloudSyncStatus = "Cloud Synced") }
                    }.onFailure {
                        _sessionState.update { it.copy(cloudSyncStatus = "Sync Pending") }
                    }
                    syncProfileToCloud(silent = true)
                }

                if (tournamentId != null && outcome.status == MatchStatus.VERIFIED && myClaim == MatchResultClaim.WIN) {
                    advanceTournamentRound(tournamentId)
                }

                showToast(
                    message = outcome.notice,
                    isError = outcome.status == MatchStatus.DISPUTED
                )
            } else {
                showToast(outcome.errorMessage ?: "Could not submit rating.", isError = true)
            }
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            repository.resetDemoData()
            _sessionState.update {
                it.copy(
                    onboarded = true,
                    currentUserId = repository.getCurrentUserId(),
                    activeMatchId = null,
                    currentTab = MainTab.LOBBIES,
                    pitchCoins = STARTING_PITCH_COINS,
                    eloRating = STARTING_ELO_RATING,
                    totalRakeBurned = 0,
                    lastDailyBonusMillis = 0L,
                    virtualChallenges = SeedData.seedVirtualChallenges(),
                    walletTransactions = VirtualLedgerEngine.starterLedger(),
                    ratingEvents = emptyList(),
                    riskFlags = emptyList(),
                    usedScreenshotHashes = emptySet(),
                    pairMatchCounts7d = emptyMap(),
                    tournaments = SeedData.seedTournaments()
                )
            }
            repository.setPitchCoins(STARTING_PITCH_COINS)
            repository.setLastDailyBonusMillis(0L)
            showToast("Demo database reset with fresh lobbies, brackets & Wallet ledger.")
        }
    }

    private fun computeH2HForOpponent(
        myId: String,
        opponent: PlayerProfile,
        allMatches: List<ScrimMatch>
    ): H2HRecord? {
        val relevant = allMatches
            .filter {
                (it.status == MatchStatus.VERIFIED || it.status == MatchStatus.DISPUTED) &&
                    ((it.hostId == myId && it.guestId == opponent.id) ||
                        (it.guestId == myId && it.hostId == opponent.id))
            }
            .sortedByDescending { it.completedAt ?: it.joinedAt }
        if (relevant.isEmpty()) return null

        var wins = 0
        var draws = 0
        var losses = 0
        var disputed = 0

        for (m in relevant) {
            if (m.status == MatchStatus.DISPUTED) {
                disputed++
            } else {
                val myClaim = if (m.hostId == myId) m.hostClaim else m.guestClaim
                when (myClaim) {
                    MatchResultClaim.WIN -> wins++
                    MatchResultClaim.DRAW -> draws++
                    MatchResultClaim.LOSS -> losses++
                    null -> Unit
                }
            }
        }

        val last = relevant.first()
        val lastOutcome = if (last.status == MatchStatus.DISPUTED) {
            "Disputed"
        } else {
            val myClaim = if (last.hostId == myId) last.hostClaim else last.guestClaim
            when (myClaim) {
                MatchResultClaim.WIN -> "Won"
                MatchResultClaim.DRAW -> "Draw"
                MatchResultClaim.LOSS -> "Lost"
                null -> "Verified"
            }
        }

        return H2HRecord(
            opponent = opponent,
            myWins = wins,
            draws = draws,
            opponentWins = losses,
            disputedCount = disputed,
            lastMatchAt = last.completedAt ?: last.joinedAt,
            lastStatus = last.status,
            lastOutcomeLabel = lastOutcome
        )
    }

    private fun computeAllH2HRecords(
        myId: String,
        profileMap: Map<String, PlayerProfile>,
        allMatches: List<ScrimMatch>
    ): List<H2HRecord> {
        val opponentIds = allMatches
            .filter {
                (it.status == MatchStatus.VERIFIED || it.status == MatchStatus.DISPUTED) &&
                    (it.hostId == myId || it.guestId == myId)
            }
            .map { if (it.hostId == myId) it.guestId else it.hostId }
            .distinct()

        return opponentIds.mapNotNull { oppId ->
            val opp = profileMap[oppId] ?: return@mapNotNull null
            computeH2HForOpponent(myId, opp, allMatches)
        }.sortedByDescending { it.lastMatchAt }
    }

    private fun computeForm(myId: String, allMatches: List<ScrimMatch>): Pair<List<String>, String> {
        val verified = allMatches
            .filter { it.status == MatchStatus.VERIFIED && (it.hostId == myId || it.guestId == myId) }
            .sortedByDescending { it.completedAt ?: it.joinedAt }
        if (verified.isEmpty()) return emptyList<String>() to "No Streak"

        val results = verified.mapNotNull { m ->
            when (if (m.hostId == myId) m.hostClaim else m.guestClaim) {
                MatchResultClaim.WIN -> "W"
                MatchResultClaim.DRAW -> "D"
                MatchResultClaim.LOSS -> "L"
                null -> null
            }
        }
        val last5 = results.take(5).reversed()
        val first = results.firstOrNull() ?: return last5 to "No Streak"
        var streakCount = 0
        for (r in results) {
            if (r == first) streakCount++ else break
        }
        val label = when (first) {
            "W" -> "W$streakCount Streak"
            "D" -> "D$streakCount Run"
            else -> "L$streakCount Form"
        }
        return last5 to label
    }

    private fun computePlaystyleBreakdown(
        myId: String,
        profileMap: Map<String, PlayerProfile>,
        allMatches: List<ScrimMatch>
    ): List<PlaystyleBreakdown> {
        val stats = mutableMapOf<Playstyle, Triple<Int, Int, Int>>()
        allMatches
            .filter { it.status == MatchStatus.VERIFIED && (it.hostId == myId || it.guestId == myId) }
            .forEach { m ->
                val oppId = if (m.hostId == myId) m.guestId else m.hostId
                val style = profileMap[oppId]?.playstyle ?: return@forEach
                val myClaim = (if (m.hostId == myId) m.hostClaim else m.guestClaim) ?: return@forEach
                val (w, d, l) = stats[style] ?: Triple(0, 0, 0)
                stats[style] = when (myClaim) {
                    MatchResultClaim.WIN -> Triple(w + 1, d, l)
                    MatchResultClaim.DRAW -> Triple(w, d + 1, l)
                    MatchResultClaim.LOSS -> Triple(w, d, l + 1)
                }
            }
        return stats.entries.map { (style, t) ->
            PlaystyleBreakdown(style, t.first, t.second, t.third)
        }.sortedByDescending { it.total }
    }

    private fun computeDisputeRecords(
        myId: String,
        profileMap: Map<String, PlayerProfile>,
        allMatches: List<ScrimMatch>
    ): List<DisputeRecord> {
        return allMatches
            .filter { it.status == MatchStatus.DISPUTED && (it.hostId == myId || it.guestId == myId) }
            .sortedByDescending { it.completedAt ?: it.joinedAt }
            .map { m ->
                val isHost = m.hostId == myId
                val oppId = if (isHost) m.guestId else m.hostId
                val oppName = profileMap[oppId]?.username ?: "Opponent"
                val myClaim = (if (isHost) m.hostClaim else m.guestClaim) ?: MatchResultClaim.WIN
                val oppClaim = (if (isHost) m.guestClaim else m.hostClaim) ?: MatchResultClaim.WIN
                val scoreText = if (m.aiHomeScore != null && m.aiAwayScore != null) {
                    "${m.aiHomeScore} - ${m.aiAwayScore}"
                } else null
                DisputeRecord(
                    matchId = m.id,
                    opponentName = oppName,
                    roomCode = m.roomCode,
                    myClaim = myClaim,
                    opponentClaim = oppClaim,
                    aiScoreText = scoreText,
                    aiNotes = m.aiNotes,
                    timestampMillis = m.completedAt ?: m.joinedAt,
                    statusLabel = if (scoreText != null) "AI Evidence Attached" else "Under Review"
                )
            }
    }
}
