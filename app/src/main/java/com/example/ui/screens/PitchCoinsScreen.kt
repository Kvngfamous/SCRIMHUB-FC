package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CoinChallengeStatus
import com.example.model.DAILY_FLOOR_COINS
import com.example.model.DAILY_FREE_COINS_BONUS
import com.example.model.DEFAULT_RAKE_PERCENT
import com.example.model.MatchFormat
import com.example.model.MatchResultClaim
import com.example.model.PlayerProfile
import com.example.model.RatingEvent
import com.example.model.RiskFlag
import com.example.model.ScreenshotHalf
import com.example.model.VIRTUAL_STAKE_OPTIONS
import com.example.model.VirtualChallenge
import com.example.model.WalletAuditResult
import com.example.model.WalletTransaction
import com.example.ui.components.DivisionBadge
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Compliant non-monetary ScrimHub Reward & Escrow Wallet.
 * Implements the rules of the PostgreSQL virtual coins ledger schema:
 * - Append-only coin_ledger with live wallet_audit check
 * - Fixed stake tiers (100, 250, 500) with 10% burned rake on win
 * - Dual-half screenshot upload with SHA-256 duplicate blocking
 * - Elo rating history with repeat-pair dampening
 * - Zero real-money purchases, withdrawals, or bank details
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PitchCoinsScreen(
    coinBalance: Int,
    eloRating: Int,
    walletAudit: WalletAuditResult,
    canClaimDailyBonus: Boolean,
    floorTopUpAvailable: Int,
    challenges: List<VirtualChallenge>,
    transactions: List<WalletTransaction>,
    ratingEvents: List<RatingEvent>,
    riskFlags: List<RiskFlag>,
    potentialOpponents: List<PlayerProfile>,
    onClose: () -> Unit,
    onClaimDailyBonus: () -> Unit,
    onClaimFloorTopUp: () -> Unit,
    onCreateChallenge: (opponent: PlayerProfile?, stakeCoins: Int, format: MatchFormat) -> Unit,
    onAcceptChallenge: (String) -> Unit,
    onCancelChallenge: (String) -> Unit,
    onAttachHalfScreenshot: (challengeId: String, half: ScreenshotHalf, uri: Uri) -> Unit,
    onVerifyWithAi: (String) -> Unit,
    onSettleChallenge: (challengeId: String, outcome: MatchResultClaim, disputed: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    var selectedStake by remember { mutableIntStateOf(100) }
    var selectedFormat by remember { mutableStateOf(MatchFormat.SINGLE) }
    var selectedOpponentId by remember { mutableStateOf(potentialOpponents.firstOrNull()?.id) }
    var pendingShotTarget by remember { mutableStateOf<Pair<String, ScreenshotHalf>?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = pendingShotTarget
        pendingShotTarget = null
        if (uri != null && target != null) {
            onAttachHalfScreenshot(target.first, target.second, uri)
        }
    }

    val openChallenges = remember(challenges) { challenges.filter { it.status == CoinChallengeStatus.OPEN } }
    val activeChallenges = remember(challenges) {
        challenges.filter {
            it.status == CoinChallengeStatus.IN_ESCROW ||
                it.status == CoinChallengeStatus.AWAITING_CONFIRMATION
        }
    }
    val escrowTotal = remember(activeChallenges) { activeChallenges.sumOf { it.stakeCoins } }
    val previewPool = selectedStake * 2
    val previewRake = (previewPool * DEFAULT_RAKE_PERCENT) / 100
    val previewNetWin = previewPool - previewRake
    val timeFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_coins_arena_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ScrimHub Wallet",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Append-only ledger • Elo • Dual-half proof",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (walletAudit.isHealthy) PitchGreenGlow else CrimsonDispute.copy(alpha = 0.2f),
                    border = BorderStroke(
                        1.dp,
                        if (walletAudit.isHealthy) PitchGreen.copy(alpha = 0.55f) else CrimsonDispute
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (walletAudit.isHealthy) Icons.Filled.Verified else Icons.Filled.Shield,
                            contentDescription = "Wallet audit status",
                            tint = if (walletAudit.isHealthy) PitchGreen else CrimsonDispute,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (walletAudit.isHealthy) "AUDIT OK" else "CHECK SUM",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (walletAudit.isHealthy) PitchGreen else CrimsonDispute,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Wallet Summary Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = CardSurface,
                        border = BorderStroke(1.5.dp, PitchGreen.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        listOf(PitchGreenGlow.copy(alpha = 0.55f), CardSurface)
                                    )
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "VIRTUAL CREDIT BALANCE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PitchGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "%,d".format(coinBalance),
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 38.sp,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "CR",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = PitchGreen,
                                            modifier = Modifier.padding(bottom = 7.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = PitchGreenGlow,
                                    border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.5f)),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.AccountBalanceWallet,
                                            contentDescription = "ScrimHub Wallet balance",
                                            tint = PitchGreen,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            // 4-Metric Ledger Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianBg.copy(alpha = 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MiniMetric("ELO", "$eloRating", CyanInfo)
                                MiniMetric("ESCROW", "$escrowTotal", AmberWarning)
                                MiniMetric("BURNED", "${walletAudit.totalRakeBurned}", CrimsonDispute)
                                MiniMetric("LEDGER", "${walletAudit.entryCount}", PitchGreen)
                            }

                            Button(
                                onClick = onClaimDailyBonus,
                                enabled = canClaimDailyBonus,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PitchGreen,
                                    contentColor = OnPitchGreen,
                                    disabledContainerColor = ElevatedSurface,
                                    disabledContentColor = TextMuted
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("claim_daily_coins_button")
                            ) {
                                Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (canClaimDailyBonus) {
                                        "Claim Daily Login +$DAILY_FREE_COINS_BONUS CR"
                                    } else {
                                        "Daily Login Claimed (Resets in 24h)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (floorTopUpAvailable > 0) {
                                OutlinedButton(
                                    onClick = onClaimFloorTopUp,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CyanInfo.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("claim_floor_topup_button")
                                ) {
                                    Text(
                                        text = "Daily Floor Top-Up (+$floorTopUpAvailable CR → $DAILY_FLOOR_COINS floor)",
                                        color = CyanInfo,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = "Free virtual credits only — no purchases, withdrawals, or cash value. Balance always equals sum(coin_ledger).",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }

                // Create Escrow Challenge (Fixed Tiers: 100 / 250 / 500)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, CrispBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AddCircle, contentDescription = null, tint = PitchGreen, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "New Escrow Match (Fixed Tiers)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VIRTUAL_STAKE_OPTIONS.forEach { stake ->
                                    val selected = selectedStake == stake
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clickable { selectedStake = stake }
                                            .testTag("stake_option_$stake"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) AmberGlow else ElevatedSurface,
                                        border = BorderStroke(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) AmberWarning else CrispBorder
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 11.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$stake CR",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (selected) AmberWarning else TextSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            // Pool / Rake Burn / Net Payout Preview
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ObsidianBg.copy(alpha = 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pool: $previewPool CR",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = CrimsonDispute,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "$DEFAULT_RAKE_PERCENT% rake: $previewRake",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = CrimsonDispute
                                    )
                                }
                                Text(
                                    text = "Win: $previewNetWin CR",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = PitchGreen
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MatchFormat.entries.forEach { fmt ->
                                    val selected = selectedFormat == fmt
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clickable { selectedFormat = fmt },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) PitchGreenGlow else ElevatedSurface,
                                        border = BorderStroke(1.dp, if (selected) PitchGreen else CrispBorder)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = fmt.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) PitchGreen else TextSecondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (potentialOpponents.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    potentialOpponents.take(5).forEach { opp ->
                                        SelectableChip(
                                            label = opp.username,
                                            selected = selectedOpponentId == opp.id,
                                            onClick = { selectedOpponentId = opp.id }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val opp = potentialOpponents.firstOrNull { it.id == selectedOpponentId }
                                    onCreateChallenge(opp, selectedStake, selectedFormat)
                                },
                                enabled = coinBalance >= selectedStake,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PitchGreen,
                                    contentColor = OnPitchGreen
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("lock_coin_challenge_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (coinBalance >= selectedStake) {
                                        "Lock $selectedStake CR (stake_lock)"
                                    } else {
                                        "Insufficient Balance"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Active In-Progress / Awaiting Confirmation Matches
                if (activeChallenges.isNotEmpty()) {
                    item {
                        Text(
                            text = "ACTIVE MATCHES (${activeChallenges.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                    }
                    items(activeChallenges, key = { it.id }) { ch ->
                        EscrowChallengeCard(
                            challenge = ch,
                            onPickHalfScreenshot = { half ->
                                pendingShotTarget = ch.id to half
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onVerifyWithAi = { onVerifyWithAi(ch.id) },
                            onCancel = { onCancelChallenge(ch.id) },
                            onSettle = { result, disputed -> onSettleChallenge(ch.id, result, disputed) }
                        )
                    }
                }

                // Pending Open Challenges
                item {
                    Text(
                        text = "PENDING MATCHES (${openChallenges.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                if (openChallenges.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, CrispBorder)
                        ) {
                            Text(
                                text = "All open matches accepted. Create a new escrow match above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(openChallenges, key = { it.id }) { ch ->
                        OpenChallengeCard(
                            challenge = ch,
                            canAfford = coinBalance >= ch.stakeCoins,
                            onAccept = { onAcceptChallenge(ch.id) }
                        )
                    }
                }

                // Risk Flags (only if triggered)
                if (riskFlags.isNotEmpty()) {
                    item {
                        Text(
                            text = "RISK FLAGS (${riskFlags.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonDispute
                        )
                    }
                    items(riskFlags.take(5), key = { it.id }) { flag ->
                        RiskFlagRow(flag = flag)
                    }
                }

                // Elo Rating History
                if (ratingEvents.isNotEmpty()) {
                    item {
                        Text(
                            text = "ELO RATING EVENTS (${ratingEvents.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanInfo
                        )
                    }
                    items(ratingEvents.take(6), key = { it.id }) { event ->
                        RatingEventRow(event = event)
                    }
                }

                // Append-Only Coin Ledger
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                        Text(
                            text = "COIN_LEDGER • APPEND-ONLY (${transactions.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                items(transactions.take(15), key = { it.id }) { tx ->
                    WalletTransactionRow(tx = tx, formattedTime = timeFmt.format(Date(tx.timestampMillis)))
                }
            }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, fontSize = 9.sp)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = color
        )
    }
}

@Composable
private fun OpenChallengeCard(
    challenge: VirtualChallenge,
    canAfford: Boolean,
    onAccept: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CrispBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = challenge.opponentName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    DivisionBadge(division = challenge.opponentDivision)
                }
                Text(
                    text = "${challenge.opponentRegion} • ${challenge.format.label} • Win ${challenge.estimatedWinPayout} CR",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${challenge.stakeCoins} CR",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = AmberWarning
                )
                Button(
                    onClick = onAccept,
                    enabled = canAfford,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PitchGreen,
                        contentColor = OnPitchGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("accept_challenge_${challenge.id}")
                ) {
                    Text("Accept", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
