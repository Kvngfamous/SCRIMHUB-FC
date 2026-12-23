package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DisputeRecord
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisputeHistorySheet(
    disputes: List<DisputeRecord>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardSurface,
        contentColor = TextPrimary,
        dragHandle = {
            Surface(
                modifier = Modifier.padding(vertical = 12.dp),
                color = CrispBorder,
                shape = RoundedCornerShape(999.dp)
            ) {
                Spacer(modifier = Modifier.width(40.dp).height(4.dp))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = null,
                    tint = CrimsonDispute,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Dispute Review History",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Conflicting claims & AI scoreboard evidence log",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (disputes.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedSurface,
                    border = BorderStroke(1.dp, CrispBorder)
                ) {
                    Text(
                        text = "Zero disputes logged — clean fair play record!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PitchGreen,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                disputes.forEach { d ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ElevatedSurface,
                        border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = CrimsonDispute,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "vs ${d.opponentName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(CrimsonGlow)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = d.statusLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonDispute,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = "Room ${d.roomCode} • ${dateFmt.format(Date(d.timestampMillis))}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextMuted
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Your claim: ${d.myClaim.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "Opponent: ${d.opponentClaim.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonDispute
                                )
                            }

                            if (d.aiScoreText != null || !d.aiNotes.isNullOrBlank()) {
                                val notesLower = d.aiNotes.orEmpty().lowercase()
                                val flagged = "suspicious" in notesLower || "ai-generated" in notesLower || "not a scoreboard" in notesLower
                                val boxBg = if (flagged) CrimsonGlow else PitchGreenGlow
                                val accent = if (flagged) CrimsonDispute else PitchGreen
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = boxBg,
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (flagged) Icons.Filled.Warning else Icons.Filled.DocumentScanner,
                                            contentDescription = "AI scoreboard evidence",
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column {
                                            if (d.aiScoreText != null) {
                                                Text(
                                                    text = if (flagged) {
                                                        "AI Tamper Warning • Read: ${d.aiScoreText}"
                                                    } else {
                                                        "AI Scoreboard Read: ${d.aiScoreText}"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = accent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (!d.aiNotes.isNullOrBlank()) {
                                                Text(
                                                    text = d.aiNotes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
