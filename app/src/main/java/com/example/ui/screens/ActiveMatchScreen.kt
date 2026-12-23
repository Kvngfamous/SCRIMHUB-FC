package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ReputationEngine
import com.example.model.ActiveMatchUiData
import com.example.model.MatchChatMessage
import com.example.model.QUICK_CHAT_PRESETS
import com.example.ui.components.CleanRatingBadge
import com.example.ui.components.DivisionBadge
import com.example.ui.components.MatchChatPanel
import com.example.ui.components.PlayerInitialAvatar
import com.example.ui.components.RuleTagChip
import com.example.ui.components.SignalBarsIndicator
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveMatchScreen(
    data: ActiveMatchUiData,
    myUserId: String,
    onCopyCodeToast: () -> Unit,
    chatMessages: List<MatchChatMessage>,
    isOpponentBlocked: Boolean,
    onSendQuickChat: (String) -> Unit,
    onSendChatMessage: (String) -> String?,
    onReportChatMessage: (MatchChatMessage) -> Unit,
    onToggleBlockOpponent: () -> Unit,
    onSimulateSixMins: () -> Unit,
    onSimulateFiveMinNoShow: () -> Unit,
    onMarkOpponentCheckedIn: () -> Unit,
    onAutoKickNoShow: () -> Unit,
    onFinishAndRate: () -> Unit,
    onLeaveMatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Allow hardware back to leave match room safely
    BackHandler { onLeaveMatch() }

    val clipboard = LocalClipboardManager.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(data.match.id) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val elapsedSeconds = ReputationEngine.computeElapsedSeconds(data.match, nowMillis)
    val gateUnlocked = elapsedSeconds >= ReputationEngine.MIN_MATCH_ELAPSED_SECONDS
    val timeText = "%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)

    val checkInElapsed = ReputationEngine.computeCheckInElapsedSeconds(data.match, nowMillis)
    val noShowTimedOut = !data.match.opponentCheckedIn && checkInElapsed >= ReputationEngine.NO_SHOW_TIMEOUT_SECONDS
    val checkInRemaining = (ReputationEngine.NO_SHOW_TIMEOUT_SECONDS - checkInElapsed).coerceAtLeast(0L)
    val checkInCountdownText = "%02d:%02d".format(checkInRemaining / 60, checkInRemaining % 60)

    val opp = data.opponent
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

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
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(PitchGreen)
                    )
                    Column {
                        Text(
                            text = "Active Match Room",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Auto-saved • Alt-tab safe",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
                IconButton(
                    onClick = onLeaveMatch,
                    modifier = Modifier.testTag("leave_match_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Leave match room",
                        tint = TextSecondary
                    )
                }
            }

            // Scrollable Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Opponent Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CrispBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PlayerInitialAvatar(username = opp.username, division = opp.division, size = 54.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = opp.username,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary
                                    )
                                    DivisionBadge(division = opp.division)
                                }
                                Text(
                                    text = "${opp.region} • ${opp.platform.label} • ${opp.playstyle.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ElevatedSurface)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniStatColumn("WIN RATE", "${opp.winRatePercent}%")
                            MiniStatColumn("CLEAN", "${opp.cleanRating}%", color = PitchGreen)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("PING", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(3.dp))
                                SignalBarsIndicator(bars = opp.avgPingBars, showNumeric = true)
                            }
                            MiniStatColumn(
                                "H2H",
                                data.h2h?.summaryText ?: "0-0-0",
                                color = AmberWarning
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RuleTagChip(label = data.match.format.label, highlighted = true)
                            data.match.rules.forEach { rule ->
                                RuleTagChip(label = rule)
                            }
                        }
                    }
                }

                // Giant Copy Room Code Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            clipboard.setText(AnnotatedString(data.match.roomCode))
                            onCopyCodeToast()
                        }
                        .testTag("copy_room_code_button"),
                    shape = RoundedCornerShape(20.dp),
                    color = PitchGreenGlow,
                    border = BorderStroke(1.5.dp, PitchGreen.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LockOpen,
                                contentDescription = null,
                                tint = PitchGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "EFOOTBALL FRIEND MATCH CODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = PitchGreen,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }

                        Text(
                            text = data.match.roomCode,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            letterSpacing = 2.sp,
                            color = TextPrimary
                        )

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = PitchGreen
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy room code",
                                    tint = OnPitchGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tap to Copy Room Code",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = OnPitchGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 5-Minute Join Check-In / Ghosting Guard
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (noShowTimedOut) CrimsonGlow else CardSurface,
                    border = BorderStroke(
                        1.dp,
                        when {
                            data.match.opponentCheckedIn -> PitchGreen.copy(alpha = 0.45f)
                            noShowTimedOut -> CrimsonDispute.copy(alpha = 0.7f)
                            else -> AmberWarning.copy(alpha = 0.4f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        data.match.opponentCheckedIn -> "Opponent Checked In"
                                        noShowTimedOut -> "No-Show Detected (5:00+)"
                                        else -> "5-Min Join Check-In Guard"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = when {
                                        data.match.opponentCheckedIn -> PitchGreen
                                        noShowTimedOut -> CrimsonDispute
                                        else -> AmberWarning
                                    }
                                )
                                Text(
                                    text = when {
                                        data.match.opponentCheckedIn -> "${opp.username} confirmed ready • Reliability ${opp.reliabilityScore}%"
                                        noShowTimedOut -> "Auto-kick removes ${opp.username} & logs a reliability penalty."
                                        else -> "Unchecked no-shows drop reliability score separately."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = if (data.match.opponentCheckedIn) "OK" else checkInCountdownText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = when {
                                    data.match.opponentCheckedIn -> PitchGreen
                                    noShowTimedOut -> CrimsonDispute
                                    else -> AmberWarning
                                }
                            )
                        }

                        if (!data.match.opponentCheckedIn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onMarkOpponentCheckedIn,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("check_in_opponent_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PitchGreen, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Checked In", color = PitchGreen, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                if (!noShowTimedOut) {
                                    OutlinedButton(
                                        onClick = onSimulateFiveMinNoShow,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("simulate_noshow_button")
                                    ) {
                                        Text("Sim 5m No-Show", color = AmberWarning, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }
                        }

                        if (noShowTimedOut) {
                            Button(
                                onClick = onAutoKickNoShow,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonDispute,
                                    contentColor = TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("auto_kick_noshow_button")
                            ) {
                                Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Auto-Kick No-Show Opponent", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Match Timer + 6-min Anti-Abuse Gate
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(
                        1.dp,
                        if (gateUnlocked) PitchGreen.copy(alpha = 0.5f) else AmberWarning.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (gateUnlocked) Icons.Filled.Verified else Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = if (gateUnlocked) PitchGreen else AmberWarning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = if (gateUnlocked) "Rating Gate Unlocked" else "6-Min Anti-Abuse Gate",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (gateUnlocked) PitchGreen else AmberWarning
                                    )
                                    Text(
                                        text = if (gateUnlocked) "Verified match ready to rate" else "Wait until 06:00 elapsed before rating",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Text(
                                text = timeText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = if (gateUnlocked) PitchGreen else TextPrimary
                            )
                        }

                        if (!gateUnlocked) {
                            OutlinedButton(
                                onClick = onSimulateSixMins,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("simulate_6min_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FastForward,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Demo: Simulate 6+ mins elapsed",
                                    color = AmberWarning,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                // Live 1-on-1 Match Chat (Moderated & Cloud-Synced)
                MatchChatPanel(
                    title = "Live 1-on-1 Match Chat",
                    subtitle = "Pre-game ready • Links & scams blocked",
                    myUserId = myUserId,
                    opponentName = opp.username,
                    isBlocked = isOpponentBlocked,
                    presets = QUICK_CHAT_PRESETS,
                    messages = chatMessages,
                    onSendPreset = onSendQuickChat,
                    onSendMessage = onSendChatMessage,
                    onReportMessage = onReportChatMessage,
                    onToggleBlock = onToggleBlockOpponent
                )

                // Compliant Native Alert Note (No external notification sniffing)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Alerts trigger from ScrimHub FC room & bracket events (does not read eFootball notifications).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Bottom Action Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CardSurface,
                border = BorderStroke(1.dp, CrispBorder)
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    Button(
                        onClick = onFinishAndRate,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gateUnlocked) PitchGreen else ElevatedSurface,
                            contentColor = if (gateUnlocked) OnPitchGreen else TextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("finish_and_rate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RateReview,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (gateUnlocked) "Finish & Rate Match" else "Finish & Rate (Gate: 06:00)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatColumn(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            fontSize = 10.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = color
        )
    }
}
