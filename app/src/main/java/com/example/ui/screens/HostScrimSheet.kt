package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MatchFormat
import com.example.model.ScrimRule
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HostScrimSheet(
    onDismiss: () -> Unit,
    onCreateLobby: (String, MatchFormat, Boolean, List<String>, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var roomCode by rememberSaveable { mutableStateOf("4082-7391") }
    var maskCode by rememberSaveable { mutableStateOf(true) }
    var format by rememberSaveable { mutableStateOf(MatchFormat.SINGLE) }
    var isRanked by rememberSaveable { mutableStateOf(true) }
    var minClean by rememberSaveable { mutableFloatStateOf(90f) }
    var selectedRules by remember {
        mutableStateOf(setOf(ScrimRule.NO_SMART_ASSIST.label, ScrimRule.STANDARD_TEAMS.label))
    }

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
                    text = "Host a Verified Scrim",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Your eFootball room code stays masked until a verified opponent joins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            // Room Code Input (masked toggle)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "EFOOTBALL ROOM CODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { if (it.length <= 12) roomCode = it },
                    leadingIcon = {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = PitchGreen)
                    },
                    trailingIcon = {
                        IconButton(onClick = { maskCode = !maskCode }) {
                            Icon(
                                imageVector = if (maskCode) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (maskCode) "Show room code" else "Mask room code",
                                tint = TextSecondary
                            )
                        }
                    },
                    visualTransformation = if (maskCode) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 1.5.sp
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PitchGreen,
                        unfocusedBorderColor = CrispBorder,
                        focusedContainerColor = ElevatedSurface,
                        unfocusedContainerColor = ElevatedSurface,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("host_room_code_input")
                )
            }

            // Format Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MATCH FORMAT",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MatchFormat.entries.forEach { item ->
                        val selected = format == item
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { format = item },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) PitchGreenGlow else ElevatedSurface,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) PitchGreen else CrispBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) PitchGreen else TextPrimary
                                )
                                Text(
                                    text = if (item == MatchFormat.SINGLE) "Single fixture" else "Best of 3 series",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Ranked / Ladder Switch
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = ElevatedSurface,
                border = BorderStroke(1.dp, CrispBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ranked / Ladder Scrim",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isRanked) AmberWarning else TextPrimary
                        )
                        Text(
                            text = "+25% leaderboard points & optional proof screenshot",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = isRanked,
                        onCheckedChange = { isRanked = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnPitchGreen,
                            checkedTrackColor = AmberWarning
                        )
                    )
                }
            }

            // Rules Checkboxes
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SCRIM & SQUAD PRESET RULES",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                val availableRules = listOf(
                    ScrimRule.NO_SMART_ASSIST.label,
                    ScrimRule.STANDARD_TEAMS.label,
                    ScrimRule.NO_LEGEND_BOOST.label,
                    ScrimRule.EXTRA_TIME.label,
                    ScrimRule.DREAM_TEAM_3000.label,
                    ScrimRule.U23_ONLY.label,
                    ScrimRule.AUTHENTIC_CLUB.label
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableRules.forEach { rule ->
                        val checked = rule in selectedRules
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    selectedRules = if (checked) selectedRules - rule else selectedRules + rule
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (checked) PitchGreenGlow else ElevatedSurface,
                            border = BorderStroke(1.dp, if (checked) PitchGreen else CrispBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedRules = if (checked) selectedRules - rule else selectedRules + rule
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = PitchGreen,
                                        checkmarkColor = OnPitchGreen
                                    )
                                )
                                Text(
                                    text = rule,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (checked) PitchGreen else TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Min Clean Rating Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "MIN. CLEAN RATING",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "${minClean.roundToInt()}%+",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = PitchGreen,
                        fontSize = 13.sp
                    )
                }
                Slider(
                    value = minClean,
                    onValueChange = { minClean = it },
                    valueRange = 75f..98f,
                    colors = SliderDefaults.colors(
                        thumbColor = PitchGreen,
                        activeTrackColor = PitchGreen,
                        inactiveTrackColor = ElevatedSurface
                    )
                )
            }

            Button(
                onClick = {
                    onCreateLobby(
                        roomCode,
                        format,
                        isRanked,
                        selectedRules.toList(),
                        minClean.roundToInt()
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PitchGreen,
                    contentColor = OnPitchGreen
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_lobby_button")
            ) {
                Text(
                    text = "Launch Scrim Room",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
