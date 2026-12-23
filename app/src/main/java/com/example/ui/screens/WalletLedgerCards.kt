package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HalfScreenshot
import com.example.model.MatchResultClaim
import com.example.model.RatingEvent
import com.example.model.RiskFlag
import com.example.model.ScreenshotHalf
import com.example.model.VirtualChallenge
import com.example.model.WalletTransaction
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CyanInfo
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun EscrowChallengeCard(
    challenge: VirtualChallenge,
    onPickHalfScreenshot: (ScreenshotHalf) -> Unit,
    onVerifyWithAi: () -> Unit,
    onCancel: () -> Unit,
    onSettle: (MatchResultClaim, Boolean) -> Unit
) {
    val readyToSettle = challenge.hasBothHalves
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (readyToSettle) PitchGreenGlow.copy(alpha = 0.25f) else AmberGlow,
        border = BorderStroke(
            1.5.dp,
            if (readyToSettle) PitchGreen.copy(alpha = 0.65f) else AmberWarning.copy(alpha = 0.65f)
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
                        text = "vs ${challenge.opponentName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${challenge.format.label} • ${challenge.status.label} • Elo ${challenge.opponentElo}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianBg.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "NET ${challenge.estimatedWinPayout} CR",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = AmberWarning,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            // Dual-half screenshot gate (matches `complete_submissions` view)
            Text(
                text = if (readyToSettle) {
                    "BOTH HALVES VERIFIED • READY TO SETTLE (${challenge.estimatedWinRake} CR RAKE)"
                } else {
                    "REQUIRED EVIDENCE: 1ST & 2ND HALF SCREENSHOTS (SHA-256 CHECKED)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (readyToSettle) PitchGreen else AmberWarning,
                fontSize = 10.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HalfScreenshotButton(
                    half = ScreenshotHalf.FIRST,
                    screenshot = challenge.firstHalfScreenshot,
                    onClick = { onPickHalfScreenshot(ScreenshotHalf.FIRST) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_half_1_${challenge.id}")
                )
                HalfScreenshotButton(
                    half = ScreenshotHalf.SECOND,
                    screenshot = challenge.secondHalfScreenshot,
                    onClick = { onPickHalfScreenshot(ScreenshotHalf.SECOND) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_half_2_${challenge.id}")
                )
            }

            if (readyToSettle) {
                val aiCheck = challenge.aiVerification
                if (challenge.aiVerifying) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, CyanInfo.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = CyanInfo,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "AI checking edits, AI tells, team names & 1H→2H progression…",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                } else if (aiCheck != null) {
                    val accent = if (aiCheck.isFlagged) CrimsonDispute else PitchGreen
                    val bg = if (aiCheck.isFlagged) CrimsonGlow else PitchGreenGlow
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = bg,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "AI: ${aiCheck.verdict.replace('_', ' ')} (${aiCheck.tamperRiskScore}% risk)",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "1H ${aiCheck.firstHalfScore} → 2H ${aiCheck.secondHalfScore} • Rec: ${aiCheck.recommendedWinner}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = aiCheck.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            aiCheck.signals.take(3).forEach { sig ->
                                Text(
                                    text = "• $sig",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onVerifyWithAi,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CyanInfo.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("ai_verify_halves_${challenge.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DocumentScanner,
                            contentDescription = "AI integrity check",
                            tint = CyanInfo,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AI Integrity Check (Both Halves)",
                            color = CyanInfo,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { onSettle(MatchResultClaim.WIN, false) },
                    enabled = readyToSettle,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PitchGreen,
                        contentColor = OnPitchGreen,
                        disabledContainerColor = ElevatedSurface,
                        disabledContentColor = TextMuted
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("settle_coin_win_${challenge.id}")
                ) {
                    Text("Won", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onSettle(MatchResultClaim.DRAW, false) },
                    enabled = readyToSettle,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (readyToSettle) CyanInfo.copy(alpha = 0.6f) else CrispBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text(
                        "Draw",
                        color = if (readyToSettle) CyanInfo else TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { onSettle(MatchResultClaim.LOSS, false) },
                    enabled = readyToSettle,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CrispBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text(
                        "Lost",
                        color = if (readyToSettle) TextSecondary else TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { onSettle(MatchResultClaim.WIN, true) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Dispute", color = CrimsonDispute, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CrispBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("cancel_challenge_${challenge.id}")
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Cancel & Refund ${challenge.stakeCoins} CR",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun HalfScreenshotButton(
    half: ScreenshotHalf,
    screenshot: HalfScreenshot?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val attached = screenshot != null
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (attached) PitchGreen else CrispBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (attached) PitchGreenGlow.copy(alpha = 0.45f) else CardSurface
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Icon(
            imageVector = if (attached) Icons.Filled.CheckCircle else Icons.Filled.PhotoLibrary,
            contentDescription = "${half.label} screenshot",
            tint = if (attached) PitchGreen else TextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(
                text = half.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (attached) PitchGreen else TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (screenshot != null) {
                Text(
                    text = screenshot.shortHash,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun WalletTransactionRow(tx: WalletTransaction, formattedTime: String) {
    val accent = when {
        tx.amountDelta > 0 -> PitchGreen
        tx.amountDelta < 0 -> AmberWarning
        else -> TextSecondary
    }
    val deltaText = if (tx.amountDelta > 0) "+${tx.amountDelta} CR" else "${tx.amountDelta} CR"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ElevatedSurface,
        border = BorderStroke(1.dp, CrispBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tx.amountDelta >= 0) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tx.type.dbValue} • $formattedTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = deltaText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = accent
                )
                Text(
                    text = "bal %,d".format(tx.balanceAfter),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
internal fun RatingEventRow(event: RatingEvent) {
    val positive = event.delta >= 0
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CrispBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.TrendingUp,
                    contentDescription = null,
                    tint = if (positive) PitchGreen else CrimsonDispute,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "vs ${event.opponentName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "K=${event.kFactor}${if (event.repeatPairReduced) " (repeat pair dampened)" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (event.repeatPairReduced) AmberWarning else TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
            Text(
                text = "${event.before} → ${event.after} (${if (positive) "+" else ""}${event.delta})",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (positive) PitchGreen else CrimsonDispute
            )
        }
    }
}

@Composable
internal fun RiskFlagRow(flag: RiskFlag) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CrimsonGlow.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = flag.flag,
                tint = CrimsonDispute,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = flag.flag,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = CrimsonDispute
                )
                Text(
                    text = flag.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
        }
    }
}
