package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FairPlayTag
import com.example.model.MatchResultClaim
import com.example.model.ScoreboardScanResult
import com.example.ui.ScoreboardScanUiState
import com.example.ui.components.InteractiveSignalBarSelector
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PostMatchRatingSheet(
    opponentName: String,
    isRankedLadder: Boolean,
    scanState: ScoreboardScanUiState,
    onScanScreenshot: (Uri) -> Unit,
    onClearScan: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (MatchResultClaim, MatchResultClaim, Int, List<FairPlayTag>, String?, ScoreboardScanResult?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var myClaim by rememberSaveable { mutableStateOf(MatchResultClaim.WIN) }
    var simulateDispute by rememberSaveable { mutableStateOf(false) }
    var connectionBars by rememberSaveable { mutableIntStateOf(5) }
    var selectedTags by remember { mutableStateOf(setOf(FairPlayTag.CLEAN_GAME)) }
    var pickedUri by rememberSaveable { mutableStateOf<String?>(null) }

    val scanResult = (scanState as? ScoreboardScanUiState.Success)?.result
    LaunchedEffect(scanResult) {
        if (scanResult != null) {
            myClaim = scanResult.suggestedResult
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        pickedUri = uri?.toString()
        onClearScan()
    }

    val effectiveOppClaim = if (simulateDispute) MatchResultClaim.WIN else myClaim.inverse()
    val willDispute = myClaim == MatchResultClaim.WIN && effectiveOppClaim == MatchResultClaim.WIN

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Post-Match Check",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Quick 3-second reputation & result verification vs $opponentName.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            // Result Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MATCH RESULT",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MatchResultClaim.entries.forEach { claim ->
                        val selected = myClaim == claim
                        val accent = when (claim) {
                            MatchResultClaim.WIN -> PitchGreen
                            MatchResultClaim.DRAW -> AmberWarning
                            MatchResultClaim.LOSS -> CrimsonDispute
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { myClaim = claim }
                                .testTag("result_claim_${claim.dbValue}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent.copy(alpha = 0.16f) else ElevatedSurface,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) accent else CrispBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = claim.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) accent else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Simulated Opponent Claim Toggle (for testing VERIFIED vs DISPUTED)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (willDispute) CrimsonGlow else ElevatedSurface,
                border = BorderStroke(
                    1.dp,
                    if (willDispute) CrimsonDispute.copy(alpha = 0.6f) else CrispBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DEMO: SIMULATED OPPONENT CLAIM",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (willDispute) CrimsonDispute else TextMuted,
                        fontSize = 10.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { simulateDispute = false },
                            shape = RoundedCornerShape(8.dp),
                            color = if (!simulateDispute) PitchGreenGlow else CardSurface,
                            border = BorderStroke(1.dp, if (!simulateDispute) PitchGreen else CrispBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Agrees (${myClaim.inverse().label})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (!simulateDispute) PitchGreen else TextSecondary
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { simulateDispute = true },
                            shape = RoundedCornerShape(8.dp),
                            color = if (simulateDispute) CrimsonGlow else CardSurface,
                            border = BorderStroke(1.dp, if (simulateDispute) CrimsonDispute else CrispBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Also Claims Win",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (simulateDispute) CrimsonDispute else TextSecondary
                                )
                            }
                        }
                    }
                    if (willDispute) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = CrimsonDispute,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Conflict detected: match will be marked DISPUTED (0 pts).",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonDispute
                            )
                        }
                    }
                }
            }

            // Connection Quality (separate from clean rating!)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "CONNECTION QUALITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "Tracked separately from Clean %",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }
                InteractiveSignalBarSelector(
                    selectedBars = connectionBars,
                    onSelect = { connectionBars = it }
                )
            }

            // Fair Play Tags (pick 1-2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FAIR PLAY TAGS (PICK 1–2)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "${selectedTags.size}/2 selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = PitchGreen,
                        fontSize = 10.sp
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FairPlayTag.entries.forEach { tag ->
                        val isSelected = tag in selectedTags
                        val accent = when {
                            tag.isNegativeConduct -> CrimsonDispute
                            tag.isConnectionOnly -> AmberWarning
                            else -> PitchGreen
                        }
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    selectedTags = when {
                                        isSelected && selectedTags.size > 1 -> selectedTags - tag
                                        isSelected -> selectedTags
                                        selectedTags.size < 2 -> selectedTags + tag
                                        else -> selectedTags.drop(1).toSet() + tag
                                    }
                                }
                                .testTag("fair_play_tag_${tag.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) accent.copy(alpha = 0.16f) else ElevatedSurface,
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) accent else CrispBorder
                            )
                        ) {
                            Text(
                                text = tag.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) accent else TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Single negative reports never penalize alone (2-unique-opponent rule).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            // Optional Screenshot Upload + Automated AI Scoreboard Check (Zero-permission Photo Picker)
            if (isRankedLadder) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("pick_scoreboard_screenshot_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (pickedUri != null) PitchGreenGlow else ElevatedSurface,
                        border = BorderStroke(
                            1.dp,
                            if (pickedUri != null) PitchGreen else CrispBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (pickedUri != null) Icons.Filled.CheckCircle else Icons.Filled.AddPhotoAlternate,
                                contentDescription = "Attach match screenshot",
                                tint = if (pickedUri != null) PitchGreen else AmberWarning,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (pickedUri != null) "Screenshot Attached • Tap to Change" else "Optional Proof Screenshot + AI Check",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (pickedUri != null) PitchGreen else TextPrimary
                                )
                                Text(
                                    text = "Ranked scrim • Gemini reads full-time score automatically",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    if (pickedUri != null) {
                        when (scanState) {
                            ScoreboardScanUiState.Scanning -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = ElevatedSurface,
                                    border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = PitchGreen,
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = "Scanning eFootball scoreboard with AI…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                            is ScoreboardScanUiState.Success -> {
                                val res = scanState.result
                                val flagged = res.isFlagged
                                val isHighRisk = res.tamperRiskScore >= 70 || res.authenticityVerdict == "LIKELY_AI_GENERATED"
                                val cardBg = when {
                                    isHighRisk -> CrimsonGlow
                                    flagged -> AmberWarning.copy(alpha = 0.14f)
                                    else -> PitchGreenGlow
                                }
                                val accent = when {
                                    isHighRisk -> CrimsonDispute
                                    flagged -> AmberWarning
                                    else -> PitchGreen
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "AI READ: ${res.homeTeam} ${res.scoreText} ${res.awayTeam}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${res.verdictLabel.uppercase()} • ${res.tamperRiskScore}% RISK",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp
                                            )
                                        }
                                        Text(
                                            text = "Suggested '${res.suggestedResult.label}' (${res.confidence}). ${res.notes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        if (res.tamperSignals.isNotEmpty()) {
                                            res.tamperSignals.take(3).forEach { sig ->
                                                Text(
                                                    text = "• $sig",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            is ScoreboardScanUiState.Error -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = CrimsonGlow,
                                    border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = scanState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrimsonDispute,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            ScoreboardScanUiState.Idle -> {
                                OutlinedButton(
                                    onClick = { onScanScreenshot(Uri.parse(pickedUri)) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("scan_scoreboard_ai_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DocumentScanner,
                                        contentDescription = null,
                                        tint = PitchGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Scan Scoreboard with AI",
                                        color = PitchGreen,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSubmit(
                        myClaim,
                        effectiveOppClaim,
                        connectionBars,
                        selectedTags.toList(),
                        pickedUri,
                        scanResult
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (willDispute) CrimsonDispute else PitchGreen,
                    contentColor = if (willDispute) TextPrimary else OnPitchGreen
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_rating_button")
            ) {
                Text(
                    text = if (willDispute) "Submit (Mark Disputed)" else "Submit & Verify Match",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
