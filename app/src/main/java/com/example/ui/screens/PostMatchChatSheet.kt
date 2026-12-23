package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.ChatModerationEngine
import com.example.model.MatchChatMessage
import com.example.model.POST_MATCH_CHAT_PRESETS
import com.example.model.PostMatchChatTarget
import com.example.ui.components.MatchChatPanel
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostMatchChatSheet(
    target: PostMatchChatTarget,
    myUserId: String,
    messages: List<MatchChatMessage>,
    isBlocked: Boolean,
    onDismiss: () -> Unit,
    onSendPreset: (String) -> Unit,
    onSendMessage: (String) -> String?,
    onReportMessage: (MatchChatMessage) -> Unit,
    onToggleBlock: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val withinWindow = ChatModerationEngine.isWithinPostMatchWindow(target.lastMatchAt)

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
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Post-Match Chat • ${target.opponent.username}",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "${target.summaryText} • ${if (withinWindow) "24h window open" else "Archived"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            MatchChatPanel(
                title = "1-on-1 Match Thread",
                subtitle = if (withinWindow) "Moderated • Cloud-synced" else "Read-only archive",
                myUserId = myUserId,
                opponentName = target.opponent.username,
                isBlocked = isBlocked,
                isReadOnly = !withinWindow,
                presets = POST_MATCH_CHAT_PRESETS,
                messages = messages,
                onSendPreset = onSendPreset,
                onSendMessage = onSendMessage,
                onReportMessage = onReportMessage,
                onToggleBlock = onToggleBlock
            )
        }
    }
}
