package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.H2HRecord
import com.example.model.MatchStatus
import com.example.model.PlayerProfile
import com.example.model.PlaystyleBreakdown
import com.example.ui.components.CleanRatingBadge
import com.example.ui.components.DivisionBadge
import com.example.ui.components.PlayerInitialAvatar
import com.example.ui.components.SignalBarsIndicator
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ProfileScreen(
    player: PlayerProfile?,
    h2hRecords: List<H2HRecord>,
    topRival: H2HRecord?,
    formBadges: List<String>,
    formStreakLabel: String,
    playstyleBreakdown: List<PlaystyleBreakdown>,
    disputeCount: Int,
    cloudSyncStatus: String,
    onOpenShareCard: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenDisputeHistory: () -> Unit,
    onSyncCloud: () -> Unit,
    onOpenPostMatchChat: (H2HRecord) -> Unit,
    onRematch: (String) -> Unit,
    onCopyPlayerCode: (String) -> Unit,
    onResetDemo: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (player == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading profile…", color = TextSecondary)
        }
        return
    }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CrispBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PlayerInitialAvatar(username = player.username, division = player.division, size = 60.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = player.username,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                DivisionBadge(division = player.division)
                            }
                            Text(
                                text = "${player.region} • ${player.platform.label} • ${player.playstyle.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Surface(
                                onClick = {
                                    clipboard.setText(AnnotatedString(player.playerCode))
                                    onCopyPlayerCode(player.playerCode)
                                },
                                shape = RoundedCornerShape(7.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, CrispBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_player_code_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "ID: ${player.playerCode}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = PitchGreen
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy player code",
                                        tint = PitchGreen,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            if (player.isNewPlayer) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(AmberGlow)
                                        .border(1.dp, AmberWarning.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NewReleases,
                                        contentDescription = null,
                                        tint = AmberWarning,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "New Player (<5 Verified)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberWarning,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onOpenEditProfile,
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit profile",
                                tint = TextSecondary
                            )
                        }
                    }

                    // Cloud Sync Badge + Share Scrim Card Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onOpenShareCard,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PitchGreen,
                                contentColor = OnPitchGreen
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_scrim_card_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share PNG Card",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onSyncCloud,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("cloud_sync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = "Cloud sync status",
                                tint = PitchGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = cloudSyncStatus,
                                color = PitchGreen,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Stats Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileStatTile(
                        label = "WIN RATE",
                        value = "${player.winRatePercent}%",
                        subtitle = "${player.wins}W • ${player.draws}D • ${player.losses}L",
                        accent = CyanInfo,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatTile(
                        label = "CLEAN RATING",
                        value = "${player.cleanRating}%",
                        subtitle = "Last 20 verified",
                        accent = PitchGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, CrispBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "AVG. PING BARS",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                            SignalBarsIndicator(bars = player.avgPingBars, showNumeric = true, maxHeight = 22.dp, barWidth = 5.dp)
                            Text(
                                text = "Last 10 verified",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    ProfileStatTile(
                        label = "VERIFIED MATCHES",
                        value = "${player.verifiedMatches}",
                        subtitle = if (player.isNewPlayer) "New Player badge" else "Trusted veteran",
                        accent = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Reliability & Ghosting Guard Metric Card (Separate from Clean %)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = "Reliability score",
                                tint = AmberWarning,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Check-In Reliability",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${player.noShowCount} no-shows • Tracked separately from Clean %",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Text(
                            text = "${player.reliabilityScore}%",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = AmberWarning
                        )
                    }
                }
            }
        }

        // Form Streak & Last 5 Results
        if (formBadges.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CrispBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (formStreakLabel.startsWith("W")) PitchGreen else AmberWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text("CURRENT FORM", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontSize = 10.sp)
                                Text(
                                    text = formStreakLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            formBadges.forEach { badge ->
                                val bg = when (badge) {
                                    "W" -> PitchGreenGlow
                                    "D" -> AmberGlow
                                    else -> CrimsonGlow
                                }
                                val fg = when (badge) {
                                    "W" -> PitchGreen
                                    "D" -> AmberWarning
                                    else -> CrimsonDispute
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .border(1.dp, fg.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = badge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pinned Top Rival Card
        if (topRival != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = AmberGlow,
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlayerInitialAvatar(username = topRival.opponent.username, division = topRival.opponent.division, size = 44.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "TOP RIVAL • ${topRival.totalMeetings} MEETINGS",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${topRival.opponent.username} (H2H ${topRival.summaryText})",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { onRematch(topRival.opponent.id) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = OnPitchGreen),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("challenge_top_rival_button")
                        ) {
                            Text("Challenge", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Playstyle Matchup Breakdown
        if (playstyleBreakdown.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CrispBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "WIN RATE VS PLAYSTYLES",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        playstyleBreakdown.forEach { row ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(row.playstyle.label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    Text(
                                        text = "${row.winRatePercent}% (${row.wins}W-${row.draws}D-${row.losses}L)",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = if (row.winRatePercent >= 50) PitchGreen else TextSecondary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(ElevatedSurface)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((row.winRatePercent / 100f).coerceIn(0.05f, 1f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (row.winRatePercent >= 50) PitchGreen else AmberWarning)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dispute History CTA + Anti-Abuse Engine Status
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ElevatedSurface,
                border = BorderStroke(1.dp, if (disputeCount > 0) CrimsonDispute.copy(alpha = 0.45f) else CrispBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (disputeCount > 0) Icons.Filled.Gavel else Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (disputeCount > 0) CrimsonDispute else PitchGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (disputeCount > 0) "Dispute Review Log ($disputeCount)" else "Fair Play Engine Active",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = if (disputeCount > 0) "View conflicting claims & AI scoreboard evidence" else "2-unique-opponent rule • 7-day cooldown • Separate ping",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    TextButton(
                        onClick = onOpenDisputeHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_dispute_history_button")
                    ) {
                        Text("View", color = if (disputeCount > 0) CrimsonDispute else PitchGreen)
                    }
                }
            }
        }

        // Recent Opponents / H2H Header
        item {
            Text(
                text = "RECENT OPPONENTS & H2H (${h2hRecords.size})",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        if (h2hRecords.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CrispBorder)
                ) {
                    Text(
                        text = "No completed scrims yet. Join a lobby to build your H2H record!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(h2hRecords, key = { it.opponent.id }) { h2h ->
                H2HRowCard(
                    record = h2h,
                    onChat = { onOpenPostMatchChat(h2h) },
                    onRematch = { onRematch(h2h.opponent.id) }
                )
            }
        }

        // Reset Demo Data & Sign Out
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onResetDemo,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reset Demo",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Logout,
                        contentDescription = "Sign out",
                        tint = CrimsonDispute,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sign Out",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonDispute
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStatTile(
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CrispBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                fontSize = 10.sp
            )
            Text(
                text = value,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun H2HRowCard(
    record: H2HRecord,
    onChat: () -> Unit,
    onRematch: () -> Unit
) {
    val opp = record.opponent
    val statusColor = when {
        record.lastStatus == MatchStatus.DISPUTED -> CrimsonDispute
        record.lastOutcomeLabel == "Won" -> PitchGreen
        record.lastOutcomeLabel == "Draw" -> AmberWarning
        else -> TextSecondary
    }
    val statusBg = when {
        record.lastStatus == MatchStatus.DISPUTED -> CrimsonGlow
        record.lastOutcomeLabel == "Won" -> PitchGreenGlow
        record.lastOutcomeLabel == "Draw" -> AmberGlow
        else -> ElevatedSurface
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CrispBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlayerInitialAvatar(username = opp.username, division = opp.division, size = 40.dp)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = opp.username,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(statusBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = record.lastOutcomeLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "H2H ${record.summaryText}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                    CleanRatingBadge(cleanRating = opp.cleanRating, compact = true)
                }
            }

            IconButton(
                onClick = onChat,
                modifier = Modifier.testTag("chat_${opp.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.ChatBubbleOutline,
                    contentDescription = "Post-match chat with ${opp.username}",
                    tint = TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            OutlinedButton(
                onClick = onRematch,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.55f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("rematch_${opp.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Replay,
                    contentDescription = "Rematch",
                    tint = PitchGreen,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Rematch",
                    style = MaterialTheme.typography.labelMedium,
                    color = PitchGreen
                )
            }
        }
    }
}
