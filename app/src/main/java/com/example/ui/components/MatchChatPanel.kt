package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MatchChatMessage
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnPitchGreen
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reusable moderated 1-on-1 match chat card with:
 * - Pre-match / post-match quick preset chips
 * - Live message bubbles
 * - Inline anti-scam/profanity block warning
 * - Mute/Block opponent and Report message controls
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchChatPanel(
    title: String,
    subtitle: String,
    myUserId: String,
    opponentName: String,
    isBlocked: Boolean,
    isReadOnly: Boolean = false,
    presets: List<String>,
    messages: List<MatchChatMessage>,
    onSendPreset: (String) -> Unit,
    onSendMessage: (String) -> String?, // Returns error message if blocked by moderation
    onReportMessage: (MatchChatMessage) -> Unit,
    onToggleBlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    var moderationError by remember { mutableStateOf<String?>(null) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, if (isBlocked) CrimsonDispute.copy(alpha = 0.5f) else CrispBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubble,
                        contentDescription = null,
                        tint = if (isBlocked) CrimsonDispute else PitchGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isBlocked) "$opponentName is blocked & muted" else subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBlocked) CrimsonDispute else PitchGreen,
                            fontSize = 10.sp
                        )
                    }
                }
                IconButton(
                    onClick = onToggleBlock,
                    modifier = Modifier.testTag("chat_toggle_block_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = if (isBlocked) "Unblock opponent" else "Block and mute opponent",
                        tint = if (isBlocked) CrimsonDispute else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Quick Presets
            if (!isBlocked && !isReadOnly) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    moderationError = null
                                    onSendPreset(preset)
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = ElevatedSurface,
                            border = BorderStroke(1.dp, CrispBorder)
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Message Thread
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg.copy(alpha = 0.72f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "No messages yet. Links, phone numbers & bank details are auto-blocked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                } else {
                    messages.takeLast(12).forEach { msg ->
                        val isMe = msg.senderId == myUserId
                        val ts = timeFormatter.format(Date(msg.timestampMillis))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isMe && !isBlocked) {
                                IconButton(
                                    onClick = { onReportMessage(msg) },
                                    modifier = Modifier.testTag("report_chat_msg_${msg.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Flag,
                                        contentDescription = "Report message",
                                        tint = if (msg.reported) CrimsonDispute else TextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 12.dp,
                                    topEnd = 12.dp,
                                    bottomStart = if (isMe) 12.dp else 4.dp,
                                    bottomEnd = if (isMe) 4.dp else 12.dp
                                ),
                                color = if (isMe) PitchGreenGlow else ElevatedSurface,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        msg.reported -> CrimsonDispute.copy(alpha = 0.6f)
                                        isMe -> PitchGreen.copy(alpha = 0.45f)
                                        else -> CrispBorder
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isBlocked && !isMe) "[Hidden message]" else msg.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isMe) TextPrimary else if (isBlocked) TextMuted else TextPrimary
                                    )
                                    Text(
                                        text = "${if (isMe) "You" else msg.senderName} • $ts${if (msg.reported) " • Reported" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (msg.reported) CrimsonDispute else TextMuted,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (moderationError != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = CrimsonGlow,
                    border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = moderationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonDispute,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Input Row
            if (isReadOnly) {
                Text(
                    text = "24-hour post-match chat window has closed (read-only archive).",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning
                )
            } else if (!isBlocked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = {
                            draft = it
                            if (moderationError != null) moderationError = null
                        },
                        placeholder = {
                            Text(
                                text = "Message $opponentName…",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PitchGreen,
                            unfocusedBorderColor = CrispBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = PitchGreen,
                            focusedContainerColor = ElevatedSurface,
                            unfocusedContainerColor = ElevatedSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("match_chat_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (draft.isNotBlank()) PitchGreen else ElevatedSurface,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clickable(enabled = draft.isNotBlank()) {
                                val err = onSendMessage(draft)
                                if (err != null) {
                                    moderationError = err
                                } else {
                                    draft = ""
                                    moderationError = null
                                }
                            }
                            .testTag("match_chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send chat message",
                                tint = if (draft.isNotBlank()) OnPitchGreen else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
