package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.PlayerProfile
import com.example.ui.components.AsyncDrawableBanner
import com.example.ui.components.BrandWordmark
import com.example.ui.components.DivisionBadge
import com.example.ui.components.PlayerInitialAvatar
import com.example.ui.components.SignalBarsIndicator
import com.example.util.ScrimCardExporter
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ShareScrimCardModal(
    player: PlayerProfile,
    formStreak: String,
    onDismiss: () -> Unit,
    onNotice: (String, Boolean) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val shareText = buildString {
        appendLine("⚽ ${player.username} • ScrimHub FC Verified Card")
        appendLine("📍 ${player.region} | ${player.divisionLabel} | ${player.platform.label}")
        appendLine("🧠 Style: ${player.playstyle.label} | Form: $formStreak")
        appendLine("✅ Clean: ${player.cleanRating}% | Reliability: ${player.reliabilityScore}%")
        appendLine("📶 Avg Ping: ${"%.1f".format(player.avgPingBars)} / 5 bars")
        appendLine("🏆 Win Rate: ${player.winRatePercent}% (${player.wins}W-${player.draws}D-${player.losses}L)")
        append("Ready for a verified Friend Match scrim?")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Screenshot-Ready Dark Esports Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp),
                shape = RoundedCornerShape(24.dp),
                color = ObsidianBg,
                border = BorderStroke(1.5.dp, PitchGreen.copy(alpha = 0.7f)),
                shadowElevation = 16.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncDrawableBanner(
                        resId = R.drawable.img_scrim_card_bg_1797992397280,
                        contentDescription = "Scrim card esports backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ObsidianBg.copy(alpha = 0.55f),
                                        ObsidianBg.copy(alpha = 0.35f),
                                        ObsidianBg.copy(alpha = 0.85f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrandWordmark()
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_share_card_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close scrim card",
                                    tint = TextPrimary
                                )
                            }
                        }

                        // Center Identity
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PlayerInitialAvatar(username = player.username, division = player.division, size = 78.dp)
                            Text(
                                text = player.username,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp,
                                color = TextPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DivisionBadge(division = player.division)
                                Text(
                                    text = "${player.region} • ${player.platform.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PitchGreenGlow)
                                    .border(1.dp, PitchGreen.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = null,
                                        tint = PitchGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = player.playstyle.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PitchGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Bottom Stats Grid
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CardSurface.copy(alpha = 0.88f))
                                .border(1.dp, CrispBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                CardMetric("CLEAN RATING", "${player.cleanRating}%", PitchGreen)
                                CardMetric("WIN RATE", "${player.winRatePercent}%", TextPrimary)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "PING BARS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        fontSize = 10.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    SignalBarsIndicator(bars = player.avgPingBars, showNumeric = true)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${player.reliabilityScore}% RELIABLE • $formStreak",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = AmberWarning
                                )
                                Text(
                                    text = "${player.wins}W-${player.draws}D-${player.losses}L",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Direct PNG Export + Gallery Save + Copy Stats Actions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            ScrimCardExporter.saveCardToGallery(context, player, formStreak)
                                .onSuccess { file -> onNotice("Saved $file to Gallery (Pictures/ScrimHubFC)!", false) }
                                .onFailure { err -> onNotice(err.message ?: "Could not save PNG card.", true) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_png_card_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = PitchGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PNG", color = PitchGreen, style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            ScrimCardExporter.shareCardPng(context, player, formStreak)
                                .onFailure { err -> onNotice(err.message ?: "Could not share PNG card.", true) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PitchGreen,
                            contentColor = OnPitchGreen
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("system_share_card_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share PNG", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(shareText))
                        onNotice("Stats copied! Paste to WhatsApp Status, X, or TikTok.", false)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CrispBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_stats_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Stats Text", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CardMetric(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.Start) {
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
            fontSize = 22.sp,
            color = color
        )
    }
}
