package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LeaderboardEntry
import com.example.model.PlayerProfile
import com.example.model.PlayerSearchResult
import com.example.ui.components.CleanRatingBadge
import com.example.ui.components.DivisionBadge
import com.example.ui.components.PlayerInitialAvatar
import com.example.ui.components.PlayerSearchBar
import com.example.ui.components.PlayerSearchEmptyState
import com.example.ui.components.PlayerSearchResultCard
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrispBorder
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
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun LeaderboardScreen(
    currentUser: PlayerProfile?,
    entries: List<LeaderboardEntry>,
    regionOnly: Boolean,
    searchQuery: String,
    searchResults: List<PlayerSearchResult>,
    isSearchingPlayers: Boolean,
    searchError: String?,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onCopyCode: (String) -> Unit,
    onChatPlayer: (PlayerProfile) -> Unit,
    onChallengePlayer: (PlayerProfile) -> Unit,
    onToggleScope: (Boolean) -> Unit,
    onOpenTournaments: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val countdownText = remember(nowMillis) { formatCountdownToNextMonday(nowMillis) }
    val userRegion = currentUser?.region ?: "Abuja"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Regional Leaderboard",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Weighted Verified Scrim Points • Opponent Div & Clean %",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Player Search (Name or SHF-XXXXXX Code)
        item {
            PlayerSearchBar(
                query = searchQuery,
                isSearching = isSearchingPlayers,
                myPlayerCode = currentUser?.playerCode,
                onQueryChange = onSearchQueryChange,
                onClear = onClearSearch,
                onCopyMyCode = onCopyCode
            )
        }

        if (searchQuery.trim().length >= 2) {
            item {
                Text(
                    text = if (isSearchingPlayers) "SEARCHING PLAYERS…" else "SEARCH RESULTS (${searchResults.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
            if (searchResults.isEmpty()) {
                item {
                    PlayerSearchEmptyState(
                        query = searchQuery.trim(),
                        isSearching = isSearchingPlayers,
                        errorNote = searchError
                    )
                }
            } else {
                if (searchError != null) {
                    item {
                        Text(
                            text = searchError,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                    }
                }
                items(searchResults, key = { "search_${it.profile.id}" }) { result ->
                    PlayerSearchResultCard(
                        result = result,
                        onCopyCode = onCopyCode,
                        onChat = onChatPlayer,
                        onChallenge = onChallengePlayer
                    )
                }
            }
        }

        // Region Toggle
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CrispBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ScopeTab(
                        label = "$userRegion Only",
                        selected = regionOnly,
                        onClick = { onToggleScope(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("leaderboard_region_tab")
                    )
                    ScopeTab(
                        label = "All Regions",
                        selected = !regionOnly,
                        onClick = { onToggleScope(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("leaderboard_all_tab")
                    )
                }
            }
        }

        // Weekly Reset Countdown + Sponsor Slot
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(AmberGlow, CardSurface)
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = AmberWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "WEEKLY RESET (MON 00:00)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = countdownText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianBg.copy(alpha = 0.55f))
                            .clickable { onOpenTournaments() }
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                            .testTag("leaderboard_city_cups_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            tint = PitchGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Weekly Top 3 + City Cups • View Live Brackets",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = "Open City Cups",
                            tint = PitchGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Rankings List
        items(entries, key = { it.player.id }) { entry ->
            val isMe = currentUser?.id == entry.player.id
            LeaderboardRowCard(entry = entry, isMe = isMe)
        }
    }
}

@Composable
private fun ScopeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable { onClick() },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) PitchGreen else Color.Transparent
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) OnPitchGreen else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    entry: LeaderboardEntry,
    isMe: Boolean
) {
    val rankColor = when (entry.rank) {
        1 -> AmberWarning
        2 -> Color(0xFFCBD5E1)
        3 -> Color(0xFFFB923C)
        else -> TextMuted
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isMe) PitchGreenGlow else CardSurface,
        border = BorderStroke(
            width = if (isMe) 1.5.dp else 1.dp,
            color = if (isMe) PitchGreen else if (entry.rank <= 3) rankColor.copy(alpha = 0.35f) else CrispBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Rank Indicator
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (entry.rank <= 3) rankColor.copy(alpha = 0.16f) else ElevatedSurface),
                contentAlignment = Alignment.Center
            ) {
                if (entry.rank == 1) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Rank 1",
                        tint = AmberWarning,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "#${entry.rank}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = rankColor
                    )
                }
            }

            PlayerInitialAvatar(username = entry.player.username, division = entry.player.division, size = 38.dp)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isMe) "${entry.player.username} (You)" else entry.player.username,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isMe) PitchGreen else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    DivisionBadge(division = entry.player.division)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${entry.player.region} • ${entry.matchesPlayed}M (${entry.wins}W)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    CleanRatingBadge(cleanRating = entry.cleanRating, compact = true)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${entry.player.reliabilityScore}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = AmberWarning
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.points}",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = if (isMe) PitchGreen else TextPrimary
                )
                Text(
                    text = "PTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

private fun formatCountdownToNextMonday(nowMillis: Long): String {
    val nextMonday = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        val dayOfWeek = get(Calendar.DAY_OF_WEEK)
        val daysUntilMonday = when (dayOfWeek) {
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 7
            else -> Calendar.SATURDAY - dayOfWeek + 2
        }
        add(Calendar.DAY_OF_YEAR, daysUntilMonday)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diffSec = ((nextMonday.timeInMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val days = diffSec / 86400
    val hours = (diffSec % 86400) / 3600
    val mins = (diffSec % 3600) / 60
    val secs = diffSec % 60
    return "${days}d ${hours.toString().padStart(2, '0')}h ${mins.toString().padStart(2, '0')}m ${secs.toString().padStart(2, '0')}s"
}
