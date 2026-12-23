package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BracketMatch
import com.example.model.Tournament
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
fun TournamentsScreen(
    tournaments: List<Tournament>,
    myUsername: String,
    onClose: () -> Unit,
    onToggleRegistration: (String) -> Unit,
    onLaunchCupMatch: (tournamentId: String, opponentName: String) -> Unit,
    onAdvanceRound: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_tournaments_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to lobbies",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly City Cups",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Live knockout brackets & auto room matching",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AmberGlow,
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${tournaments.size} CUPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(tournaments, key = { it.id }) { cup ->
                    TournamentCard(
                        cup = cup,
                        myUsername = myUsername,
                        onToggleRegistration = { onToggleRegistration(cup.id) },
                        onPlayMatch = { opp -> onLaunchCupMatch(cup.id, opp) },
                        onAdvanceRound = { onAdvanceRound(cup.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TournamentCard(
    cup: Tournament,
    myUsername: String,
    onToggleRegistration: () -> Unit,
    onPlayMatch: (String) -> Unit,
    onAdvanceRound: () -> Unit
) {
    val activeUserMatch = cup.matches.firstOrNull {
        it.winner == null && (it.playerA == myUsername || it.playerB == myUsername)
    }
    val nextOpponent = activeUserMatch?.let {
        if (it.playerA == myUsername) it.playerB else it.playerA
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tournament_card_${cup.id}"),
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(
            1.dp,
            if (cup.championName != null) AmberWarning.copy(alpha = 0.7f)
            else if (cup.userRegistered) PitchGreen.copy(alpha = 0.45f)
            else CrispBorder
        )
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (cup.championName != null) AmberGlow else PitchGreenGlow.copy(alpha = 0.35f),
                            CardSurface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = cup.startsLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cup.championName != null) AmberWarning else PitchGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cup.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${cup.region} • ${cup.registeredCount}/${cup.capacity} players",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElevatedSurface)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = cup.capacity.toString() + "P KO",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = TextPrimary
                    )
                }
            }

            // Prize & Sponsor Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = AmberWarning,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cup.prizeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberWarning,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cup.sponsorLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Bracket Rounds
            val rounds = listOf("QF" to "Quarterfinals", "SF" to "Semifinals", "FINAL" to "Grand Final")
            rounds.forEach { (code, label) ->
                val roundMatches = cup.matches.filter { it.round == code }
                if (roundMatches.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                        roundMatches.forEach { bm ->
                            BracketMatchRow(match = bm, myUsername = myUsername)
                        }
                    }
                }
            }

            // Champion Banner
            if (cup.championName != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = AmberGlow,
                    border = BorderStroke(1.dp, AmberWarning)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Tournament champion",
                            tint = AmberWarning,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Champion: ${cup.championName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberWarning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else if (activeUserMatch != null && nextOpponent != null && !nextOpponent.startsWith("TBD")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onPlayMatch(nextOpponent) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PitchGreen,
                            contentColor = OnPitchGreen
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("play_cup_match_${cup.id}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play Tie", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onAdvanceRound,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("advance_cup_round_${cup.id}")
                    ) {
                        Icon(Icons.Filled.FastForward, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sim Win", color = AmberWarning, maxLines = 1)
                    }
                }
            } else {
                Button(
                    onClick = onToggleRegistration,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (cup.userRegistered) ElevatedSurface else PitchGreen,
                        contentColor = if (cup.userRegistered) TextPrimary else OnPitchGreen
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("toggle_cup_reg_${cup.id}")
                ) {
                    Text(
                        text = if (cup.userRegistered) "Registered • Tap to Withdraw" else "Join Cup Bracket",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun BracketMatchRow(match: BracketMatch, myUsername: String) {
    val highlight = match.isUserMatch || match.playerA == myUsername || match.playerB == myUsername
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (highlight) PitchGreenGlow else ElevatedSurface,
        border = BorderStroke(1.dp, if (highlight) PitchGreen.copy(alpha = 0.6f) else CrispBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = match.playerA,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    match.winner == match.playerA -> PitchGreen
                    match.playerA == myUsername -> TextPrimary
                    else -> TextSecondary
                },
                fontWeight = if (match.winner == match.playerA || match.playerA == myUsername) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = match.scoreText ?: "VS",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (match.scoreText != null) AmberWarning else TextMuted,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            Text(
                text = match.playerB,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    match.winner == match.playerB -> PitchGreen
                    match.playerB == myUsername -> TextPrimary
                    else -> TextSecondary
                },
                fontWeight = if (match.winner == match.playerB || match.playerB == myUsername) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
