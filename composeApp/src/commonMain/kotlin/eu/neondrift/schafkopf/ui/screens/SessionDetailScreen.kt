package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.SessionStatus
import eu.neondrift.schafkopf.ui.viewmodel.RoundSummary
import eu.neondrift.schafkopf.ui.viewmodel.SessionDetailViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SessionDetailScreen(
    sessionId: Long,
    onBack: () -> Unit,
) {
    val viewModel = koinViewModel<SessionDetailViewModel>(parameters = { parametersOf(sessionId) })
    val state by viewModel.state.collectAsState()

    var showRecordRound by remember { mutableStateOf(false) }
    var showEndDialog by remember { mutableStateOf(false) }
    var selectedRound by remember { mutableStateOf<RoundSummary?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.session?.name ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menü")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Session beenden") },
                                onClick = {
                                    menuExpanded = false
                                    showEndDialog = true
                                },
                                enabled = state.session?.status == SessionStatus.ACTIVE,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.session?.status == SessionStatus.ACTIVE) {
                FloatingActionButton(onClick = { showRecordRound = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Runde aufzeichnen")
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val status = state.session?.status ?: SessionStatus.ACTIVE
                    val statusColor = if (status == SessionStatus.ACTIVE)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.outline
                    SuggestionChip(
                        onClick = {},
                        label = { Text(if (status == SessionStatus.ACTIVE) "Aktiv" else "Beendet") },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = statusColor.copy(alpha = 0.12f),
                            labelColor = statusColor,
                        ),
                    )
                    val dealerPlayer = state.players.find { it.playerId == state.currentDealerPlayerId }
                    if (dealerPlayer != null) {
                        Text(
                            "Sitzt aus: ${dealerPlayer.playerName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Scoreboard
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Punktestand", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        state.players.forEachIndexed { index, player ->
                            if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(player.playerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Column(horizontalAlignment = Alignment.End) {
                                    val balanceColor = if (player.balancePts >= 0)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.error
                                    Text(
                                        "${if (player.balancePts >= 0) "+" else ""}${player.balancePts} Pt",
                                        color = balanceColor,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val session = state.session
                                    if (session != null && !(session.pointValueNumerator == 1 && session.pointValueDenominator == 1)) {
                                        val cents = player.balancePts * session.pointValueNumerator / session.pointValueDenominator
                                        Text(
                                            "${if (cents >= 0) "+" else ""}${cents} ct",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = balanceColor.copy(alpha = 0.7f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Settlement (if finished)
            if (state.session?.status == SessionStatus.FINISHED && state.settlement.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Abrechnung", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            state.settlement.forEach { transfer ->
                                val fromPlayer = state.players.find { it.playerId == transfer.fromPlayerId }
                                val toPlayer = state.players.find { it.playerId == transfer.toPlayerId }
                                if (fromPlayer != null && toPlayer != null) {
                                    Text(
                                        "${fromPlayer.playerName} zahlt ${toPlayer.playerName} ${transfer.amountPts} Pt",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Round history
            if (state.rounds.isNotEmpty()) {
                item {
                    Text("Spiele", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                items(state.rounds) { roundSummary ->
                    val round = roundSummary.round
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { selectedRound = roundSummary },
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(round.gameTypeName, fontWeight = FontWeight.SemiBold)
                                val declarer = state.players.find { it.playerId == round.declarerId }
                                val partner = state.players.find { it.playerId == round.partnerId }
                                val playerLabel = when {
                                    declarer != null && partner != null -> "${declarer.playerName} + ${partner.playerName}"
                                    declarer != null -> declarer.playerName
                                    else -> null
                                }
                                if (playerLabel != null) {
                                    Text(
                                        playerLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (round.appliedModifiers.isNotEmpty()) {
                                    val icons = round.appliedModifiers.mapNotNull { m -> m.modifierIcon.takeIf { it.isNotEmpty() } }
                                    val names = round.appliedModifiers.map { it.modifierName }
                                    val label = if (icons.size == round.appliedModifiers.size) icons.joinToString(" ") else names.joinToString(", ")
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val isWin = round.result == RoundResult.WIN ||
                                    round.result == RoundResult.WIN_SCHNEIDER ||
                                    round.result == RoundResult.WIN_SCHWARZ
                                val resultColor = if (isWin)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.error
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text(round.result.displayName()) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = resultColor.copy(alpha = 0.12f),
                                        labelColor = resultColor,
                                    ),
                                )
                                Text("${round.valuePts} Pt", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (showEndDialog) {
        AlertDialog(
            onDismissRequest = { showEndDialog = false },
            title = { Text("Session beenden?") },
            text = { Text("Willst du die Session wirklich beenden?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.endSession()
                    showEndDialog = false
                }) { Text("Beenden") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDialog = false }) { Text("Abbrechen") }
            },
        )
    }

    if (showRecordRound) {
        RecordRoundSheet(
            sessionId = sessionId,
            onDismiss = { showRecordRound = false },
        )
    }

    selectedRound?.let { roundSummary ->
        RoundDetailSheet(
            roundSummary = roundSummary,
            players = state.players,
            onDismiss = { selectedRound = null },
            onDelete = {
                selectedRound = null
            },
        )
    }
}

private fun RoundResult.displayName(): String = when (this) {
    RoundResult.WIN -> "Gewonnen"
    RoundResult.WIN_SCHNEIDER -> "Schneider"
    RoundResult.WIN_SCHWARZ -> "Schwarz"
    RoundResult.LOSS -> "Verloren"
    RoundResult.LOSS_SCHNEIDER -> "Schneider"
    RoundResult.LOSS_SCHWARZ -> "Schwarz"
}
