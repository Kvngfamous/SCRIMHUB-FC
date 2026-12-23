package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LobbyWithHost
import com.example.model.MatchFormat
import com.example.model.PlayerProfile
import com.example.model.ScrimRule
import com.example.model.SUPPORTED_REGIONS
import com.example.util.ScrimNotificationHelper
import com.example.ui.LobbyFilters
import com.example.ui.components.AsyncDrawableBanner
import com.example.ui.components.BrandWordmark
import com.example.ui.components.CleanRatingBadge
import com.example.ui.components.DivisionBadge
import com.example.ui.components.PlayerInitialAvatar
import com.example.ui.components.RuleTagChip
import com.example.ui.components.SignalBarsIndicator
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LobbiesScreen(
    currentUser: PlayerProfile?,
    lobbies: List<LobbyWithHost>,
    filters: LobbyFilters,
    onlineCountInRegion: Int,
    totalOnlineCount: Int = onlineCountInRegion,
    isCloudPresenceLive: Boolean = false,
    onUpdateFilters: ((LobbyFilters) -> LobbyFilters) -> Unit,
    onClearFilters: () -> Unit,
    onJoinLobby: (String) -> Unit,
    onOpenHostSheet: () -> Unit,
    onOpenTournaments: () -> Unit,
    onOpenCoinsArena: () -> Unit,
    onOpenPlayerSearch: () -> Unit,
    pitchCoins: Int,
    onTriggerPeakHourAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRegion = currentUser?.region ?: "Abuja"
    val hasActiveFilters = filters != LobbyFilters()
    val context = LocalContext.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onTriggerPeakHourAlert()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Brand Row + Compliant Notification Bell
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandWordmark()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onOpenPlayerSearch,
                            modifier = Modifier.testTag("lobbies_search_players_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search players by name or code",
                                tint = PitchGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ScrimNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onTriggerPeakHourAlert()
                                }
                            },
                            modifier = Modifier.testTag("peak_hour_alert_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Send Peak Hour notification alert",
                                tint = AmberWarning,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (currentUser != null) {
                            CleanRatingBadge(cleanRating = currentUser.cleanRating, compact = true)
                        }
                    }
                }
            }

            // Peak Hour Banner
            item {
                PeakHourBanner(
                    region = activeRegion,
                    onlineCount = onlineCountInRegion,
                    totalOnlineCount = totalOnlineCount,
                    isCloudPresenceLive = isCloudPresenceLive
                )
            }

            // Weekly City Cup & Virtual Pitch Coins Arena Quick Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenTournaments() }
                            .testTag("open_tournaments_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = AmberGlow,
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "City Cups",
                                tint = AmberWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "City Cups",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AmberWarning,
                                    maxLines = 1
                                )
                                Text(
                                    text = "LIVE Bracket",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenCoinsArena() }
                            .testTag("open_coins_arena_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = PitchGreenGlow,
                        border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalanceWallet,
                                contentDescription = "ScrimHub Wallet",
                                tint = PitchGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Wallet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PitchGreen,
                                    maxLines = 1
                                )
                                Text(
                                    text = "%,d CR".format(pitchCoins),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Filter Pills Bar
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE SCRIM LOBBIES (${lobbies.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        if (hasActiveFilters) {
                            TextButton(
                                onClick = onClearFilters,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FilterListOff,
                                    contentDescription = "Clear filters",
                                    tint = AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", color = AmberWarning, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Region Pills
                        val regionNext = listOf("All") + SUPPORTED_REGIONS
                        FilterCyclePill(
                            label = if (filters.region == "All") "Region: All" else filters.region,
                            active = filters.region != "All",
                            onClick = {
                                val nextIdx = (regionNext.indexOf(filters.region) + 1) % regionNext.size
                                onUpdateFilters { it.copy(region = regionNext[nextIdx]) }
                            }
                        )

                        // Division Band Pill
                        val divOptions = listOf("All", "Div 1–2", "Div 3–5", "Div 6–10")
                        FilterCyclePill(
                            label = if (filters.divisionBand == "All") "Division: All" else filters.divisionBand,
                            active = filters.divisionBand != "All",
                            onClick = {
                                val nextIdx = (divOptions.indexOf(filters.divisionBand) + 1) % divOptions.size
                                onUpdateFilters { it.copy(divisionBand = divOptions[nextIdx]) }
                            }
                        )

                        // Min Clean Rating Pills
                        listOf(0 to "Clean: All", 90 to "90%+ Clean", 95 to "95%+ Clean").forEach { (minVal, label) ->
                            FilterPillToggle(
                                label = label,
                                active = filters.minCleanRating == minVal && minVal > 0,
                                selected = filters.minCleanRating == minVal,
                                onClick = {
                                    onUpdateFilters { it.copy(minCleanRating = minVal) }
                                }
                            )
                        }

                        // Rule & Squad Preset Filters
                        listOf(
                            "No Smart Assist",
                            "Standard Teams",
                            "Bo3",
                            ScrimRule.DREAM_TEAM_3000.label,
                            ScrimRule.U23_ONLY.label,
                            ScrimRule.AUTHENTIC_CLUB.label
                        ).forEach { ruleName ->
                            val isActive = filters.rule == ruleName
                            FilterPillToggle(
                                label = ruleName,
                                active = isActive,
                                selected = isActive,
                                onClick = {
                                    onUpdateFilters {
                                        it.copy(rule = if (it.rule == ruleName) "All" else ruleName)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (lobbies.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, CrispBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = if (hasActiveFilters) "No matching scrims right now" else "No live scrims right now",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (hasActiveFilters) {
                                    "Relax a filter or host your own verified room."
                                } else {
                                    "Be the first to host a room — all active players will see it live."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Button(
                                onClick = if (hasActiveFilters) onClearFilters else onOpenHostSheet,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasActiveFilters) ElevatedSurface else PitchGreen,
                                    contentColor = if (hasActiveFilters) PitchGreen else OnPitchGreen
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag(if (hasActiveFilters) "empty_clear_filters_button" else "empty_host_scrim_button")
                            ) {
                                Text(
                                    text = if (hasActiveFilters) "Show All Lobbies" else "Host a Scrim",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                items(lobbies, key = { it.lobby.id }) { item ->
                    LobbyCard(
                        item = item,
                        onJoin = { onJoinLobby(item.lobby.id) }
                    )
                }
            }
        }

        // + Host a Scrim FAB
        ExtendedFloatingActionButton(
            onClick = onOpenHostSheet,
            containerColor = PitchGreen,
            contentColor = OnPitchGreen,
            shape = RoundedCornerShape(16.dp),
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = {
                Text(
                    text = "Host a Scrim",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("host_scrim_fab")
        )
    }
}

@Composable
private fun PeakHourBanner(
    region: String,
    onlineCount: Int,
    totalOnlineCount: Int,
    isCloudPresenceLive: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(106.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.35f)),
        color = CardSurface
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncDrawableBanner(
                resId = R.drawable.img_pitch_banner_1797992398552,
                contentDescription = "Peak hour arena banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                ObsidianBg.copy(alpha = 0.92f),
                                ObsidianBg.copy(alpha = 0.72f),
                                ObsidianBg.copy(alpha = 0.35f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(PitchGreen)
                    )
                    Text(
                        text = (if (isCloudPresenceLive) "$region Live Network" else "$region Peak Hour Live").uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = PitchGreen,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val countLabel = if (isCloudPresenceLive) {
                        if (totalOnlineCount == 1) "1 player online now" else "$totalOnlineCount players online now"
                    } else {
                        if (onlineCount == 1) "1 player online right now" else "$onlineCount players online right now"
                    }
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(13.dp)
                        )
                        val subtitle = if (isCloudPresenceLive) {
                            "$onlineCount active in $region • Shared live rooms"
                        } else {
                            "8:00 PM – 10:00 PM • Fast 5-bar regional matching"
                        }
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LobbyCard(
    item: LobbyWithHost,
    onJoin: () -> Unit
) {
    val host = item.host
    val lobby = item.lobby

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lobby_card_${lobby.id}"),
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (lobby.isRankedLadder) AmberWarning.copy(alpha = 0.35f) else CrispBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Host header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayerInitialAvatar(username = host.username, division = host.division, size = 44.dp)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = host.username,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        DivisionBadge(division = host.division)
                        if (item.isCloud) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PitchGreenGlow)
                                    .border(1.dp, PitchGreen.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (item.isHostedByMe) "YOUR ROOM" else "LIVE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PitchGreen,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${host.region} • ${host.platform.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                CleanRatingBadge(cleanRating = host.cleanRating, compact = true)
            }

            // Metrics strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ElevatedSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    SignalBarsIndicator(bars = host.avgPingBars, showNumeric = true)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (host.reliabilityScore >= 90) AmberWarning else TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${host.reliabilityScore}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (host.reliabilityScore >= 90) AmberWarning else TextSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "••••",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (lobby.format == MatchFormat.BO3) AmberGlow else PitchGreenGlow)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = lobby.format.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lobby.format == MatchFormat.BO3) AmberWarning else PitchGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Rules & Join Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lobby.rules.forEach { rule ->
                        RuleTagChip(
                            label = rule,
                            highlighted = rule.contains("Ranked", ignoreCase = true) || rule.equals("Bo3", ignoreCase = true)
                        )
                    }
                    RuleTagChip(label = "Min ${lobby.minCleanRating}%")
                }

                Button(
                    onClick = onJoin,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (item.isHostedByMe) ElevatedSurface else PitchGreen,
                        contentColor = if (item.isHostedByMe) AmberWarning else OnPitchGreen
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .testTag("join_room_${lobby.id}")
                ) {
                    Text(
                        text = if (item.isHostedByMe) "Close Room" else "Join Room",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterCyclePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (active) PitchGreenGlow else CardSurface,
        border = BorderStroke(1.dp, if (active) PitchGreen else CrispBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) PitchGreen else TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FilterPillToggle(
    label: String,
    active: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val highlight = active || selected
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (highlight) PitchGreenGlow else CardSurface,
        border = BorderStroke(1.dp, if (highlight) PitchGreen.copy(alpha = 0.7f) else CrispBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlight) PitchGreen else TextSecondary,
                maxLines = 1
            )
        }
    }
}
