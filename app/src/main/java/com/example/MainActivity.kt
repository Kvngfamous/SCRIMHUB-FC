package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.ui.MainTab
import com.example.ui.ScrimHubViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.ScrimToastBanner
import com.example.ui.screens.ActiveMatchScreen
import com.example.ui.screens.DisputeHistorySheet
import com.example.ui.screens.EditProfileSheet
import com.example.ui.screens.HostScrimSheet
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LobbiesScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PitchCoinsScreen
import com.example.ui.screens.PostMatchChatSheet
import com.example.ui.screens.PostMatchRatingSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ShareScrimCardModal
import com.example.ui.screens.TournamentsScreen
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.ScrimHubTheme
import com.example.ui.theme.TextMuted
import com.example.util.ScrimNotificationHelper
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MUST install App Check before any Firebase SDK or ViewModel call.
        configureAppCheck(this, intent)
        lifecycleScope.launch(Dispatchers.IO) {
            ScrimNotificationHelper.ensureChannels(applicationContext)
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            ScrimHubTheme {
                ScrimHubAuthGate()
            }
        }
    }
}

@Composable
fun ScrimHubAuthGate() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        key(user.uid) {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }
            val vm: ScrimHubViewModel = viewModel(key = user.uid)
            ScrimHubApp(
                vm = vm,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
fun ScrimHubApp(
    vm: ScrimHubViewModel,
    onSignOut: () -> Unit
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.setAppForeground(true)
                Lifecycle.Event.ON_STOP -> vm.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        when {
            !state.isInitialized -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PitchGreen)
                }
            }

            !state.isOnboarded -> {
                OnboardingScreen(
                    onComplete = { username, platform, region, division, playstyle, useDemo ->
                        vm.completeOnboarding(username, platform, region, division, playstyle, useDemo)
                    }
                )
            }

            // Alt-Tab Persistence: resume straight into Active Match Room if a match is active
            state.activeMatch != null -> {
                val active = state.activeMatch!!
                val activeMyId = if (active.match.id.startsWith("m_") && !state.myAuthUid.isNullOrBlank()) {
                    state.myAuthUid!!
                } else {
                    state.currentUser?.id.orEmpty()
                }
                ActiveMatchScreen(
                    data = active,
                    myUserId = activeMyId,
                    onCopyCodeToast = {
                        vm.showToast("Code copied! Open eFootball → Friend Match")
                    },
                    chatMessages = state.activeChatMessages,
                    isOpponentBlocked = active.opponent.id in state.blockedOpponentIds,
                    onSendQuickChat = vm::sendQuickChat,
                    onSendChatMessage = vm::sendActiveMatchChatMessage,
                    onReportChatMessage = { msg -> vm.reportChatMessage(active.match.id, msg) },
                    onToggleBlockOpponent = { vm.toggleBlockOpponent(active.opponent.id, active.opponent.username) },
                    onSimulateSixMins = vm::simulateSixMinutesElapsed,
                    onSimulateFiveMinNoShow = vm::simulateFiveMinNoShow,
                    onMarkOpponentCheckedIn = vm::markOpponentCheckedIn,
                    onAutoKickNoShow = vm::autoKickNoShow,
                    onFinishAndRate = vm::openRateModalOrWarn,
                    onLeaveMatch = vm::leaveActiveMatch
                )
            }

            state.showTournaments -> {
                TournamentsScreen(
                    tournaments = state.tournaments,
                    myUsername = state.currentUser?.username ?: "KazeemFC",
                    onClose = { vm.setTournamentsVisible(false) },
                    onToggleRegistration = vm::toggleTournamentRegistration,
                    onLaunchCupMatch = vm::launchTournamentMatch,
                    onAdvanceRound = vm::advanceTournamentRound
                )
            }

            state.showCoinsArena -> {
                PitchCoinsScreen(
                    coinBalance = state.pitchCoins,
                    eloRating = state.eloRating,
                    walletAudit = state.walletAudit,
                    canClaimDailyBonus = state.canClaimDailyBonus,
                    floorTopUpAvailable = state.floorTopUpAvailable,
                    challenges = state.virtualChallenges,
                    transactions = state.walletTransactions,
                    ratingEvents = state.ratingEvents,
                    riskFlags = state.riskFlags,
                    potentialOpponents = state.allProfiles.filter { it.id != state.currentUser?.id },
                    onClose = { vm.setCoinsArenaVisible(false) },
                    onClaimDailyBonus = vm::claimDailyFreeCoins,
                    onClaimFloorTopUp = vm::claimDailyFloorTopUp,
                    onCreateChallenge = vm::createVirtualChallenge,
                    onAcceptChallenge = vm::acceptVirtualChallenge,
                    onCancelChallenge = vm::cancelVirtualChallenge,
                    onAttachHalfScreenshot = vm::attachHalfScreenshot,
                    onVerifyWithAi = vm::verifyWalletChallengeWithAi,
                    onSettleChallenge = vm::settleVirtualChallenge
                )
            }

            else -> {
                Scaffold(
                    containerColor = ObsidianBg,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        NavigationBar(
                            containerColor = CardSurface,
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .border(width = 1.dp, color = CrispBorder)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = state.currentTab == tab
                                val icon = when (tab) {
                                    MainTab.LOBBIES -> if (selected) Icons.Filled.SportsSoccer else Icons.Outlined.SportsSoccer
                                    MainTab.LEADERBOARD -> if (selected) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents
                                    MainTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = PitchGreen,
                                        selectedTextColor = PitchGreen,
                                        indicatorColor = PitchGreenGlow,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .statusBarsPadding(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 600.dp)
                        ) {
                            when (state.currentTab) {
                                MainTab.LOBBIES -> LobbiesScreen(
                                    currentUser = state.currentUser,
                                    lobbies = state.filteredLobbies,
                                    filters = state.filters,
                                    onlineCountInRegion = state.onlineCountInRegion,
                                    totalOnlineCount = state.totalOnlineCount,
                                    isCloudPresenceLive = state.isCloudPresenceLive,
                                    onUpdateFilters = vm::updateFilters,
                                    onClearFilters = vm::clearFilters,
                                    onJoinLobby = vm::joinLobby,
                                    onOpenHostSheet = { vm.setHostSheetVisible(true) },
                                    onOpenTournaments = { vm.setTournamentsVisible(true) },
                                    onOpenCoinsArena = { vm.setCoinsArenaVisible(true) },
                                    onOpenPlayerSearch = { vm.selectTab(MainTab.LEADERBOARD) },
                                    pitchCoins = state.pitchCoins,
                                    onTriggerPeakHourAlert = vm::triggerPeakHourNotification
                                )

                                MainTab.LEADERBOARD -> LeaderboardScreen(
                                    currentUser = state.currentUser,
                                    entries = state.leaderboardEntries,
                                    regionOnly = state.leaderboardRegionOnly,
                                    searchQuery = state.playerSearchQuery,
                                    searchResults = state.playerSearchResults,
                                    isSearchingPlayers = state.isSearchingPlayers,
                                    searchError = state.playerSearchError,
                                    onSearchQueryChange = vm::updatePlayerSearchQuery,
                                    onClearSearch = vm::clearPlayerSearch,
                                    onCopyCode = { code -> vm.showToast("Copied player code $code!") },
                                    onChatPlayer = vm::openChatWithPlayer,
                                    onChallengePlayer = vm::challengeDiscoveredPlayer,
                                    onToggleScope = vm::setLeaderboardScope,
                                    onOpenTournaments = { vm.setTournamentsVisible(true) }
                                )

                                MainTab.PROFILE -> ProfileScreen(
                                    player = state.currentUser,
                                    h2hRecords = state.h2hRecords,
                                    topRival = state.topRival,
                                    formBadges = state.formBadges,
                                    formStreakLabel = state.formStreakLabel,
                                    playstyleBreakdown = state.playstyleBreakdown,
                                    disputeCount = state.disputeRecords.size,
                                    cloudSyncStatus = state.cloudSyncStatus,
                                    onOpenShareCard = { vm.setShareCardVisible(true) },
                                    onOpenEditProfile = { vm.setEditProfileSheetVisible(true) },
                                    onOpenDisputeHistory = { vm.setDisputeHistoryVisible(true) },
                                    onSyncCloud = { vm.syncProfileToCloud(silent = false) },
                                    onOpenPostMatchChat = vm::openPostMatchChat,
                                    onRematch = vm::startRematch,
                                    onCopyPlayerCode = { code -> vm.showToast("Copied your player code $code!") },
                                    onResetDemo = vm::resetDemoData,
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }

        // Modals & Bottom Sheets
        if (state.showHostSheet) {
            HostScrimSheet(
                onDismiss = { vm.setHostSheetVisible(false) },
                onCreateLobby = vm::hostLobby
            )
        }

        if (state.showRateSheet && state.activeMatch != null) {
            val active = state.activeMatch!!
            PostMatchRatingSheet(
                opponentName = active.opponent.username,
                isRankedLadder = active.match.isRankedLadder,
                scanState = state.scanState,
                onScanScreenshot = vm::scanScoreboardScreenshot,
                onClearScan = vm::clearScanState,
                onDismiss = { vm.setRateSheetVisible(false) },
                onSubmit = vm::submitMatchRating
            )
        }

        if (state.showShareCard && state.currentUser != null) {
            ShareScrimCardModal(
                player = state.currentUser!!,
                formStreak = state.formStreakLabel,
                onDismiss = { vm.setShareCardVisible(false) },
                onNotice = { msg, isErr -> vm.showToast(msg, isError = isErr) }
            )
        }

        if (state.showEditProfileSheet && state.currentUser != null) {
            EditProfileSheet(
                player = state.currentUser!!,
                onDismiss = { vm.setEditProfileSheetVisible(false) },
                onSave = vm::updateProfile
            )
        }

        if (state.showDisputeHistory) {
            DisputeHistorySheet(
                disputes = state.disputeRecords,
                onDismiss = { vm.setDisputeHistoryVisible(false) }
            )
        }

        if (state.postMatchChatTarget != null) {
            val chatTarget = state.postMatchChatTarget!!
            val chatMyId = if (chatTarget.matchId.startsWith("dm_") && !state.myAuthUid.isNullOrBlank()) {
                state.myAuthUid!!
            } else {
                state.currentUser?.id.orEmpty()
            }
            PostMatchChatSheet(
                target = chatTarget,
                myUserId = chatMyId,
                messages = state.postMatchChatMessages,
                isBlocked = chatTarget.opponent.id in state.blockedOpponentIds,
                onDismiss = vm::closePostMatchChat,
                onSendPreset = { preset -> vm.sendPostMatchChatMessage(preset, isPreset = true) },
                onSendMessage = { text -> vm.sendPostMatchChatMessage(text, isPreset = false) },
                onReportMessage = { msg -> vm.reportChatMessage(chatTarget.matchId, msg) },
                onToggleBlock = { vm.toggleBlockOpponent(chatTarget.opponent.id, chatTarget.opponent.username) }
            )
        }

        // Floating Toast Overlay
        ScrimToastBanner(
            message = state.toast?.message,
            isError = state.toast?.isError == true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .widthIn(max = 560.dp)
        )
    }
}
