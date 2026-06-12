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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.domain.model.SessionStatus
import eu.neondrift.schafkopf.platform.rememberShareLauncher
import eu.neondrift.schafkopf.ui.LocalDisplayInCents
import eu.neondrift.schafkopf.ui.formatPts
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
    val isDeleted by viewModel.isDeleted.collectAsState()
    val shareLauncher = rememberShareLauncher()

    LaunchedEffect(isDeleted) { if (isDeleted) onBack() }

    var showRecordRound by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showEndDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var selectedRound by remember { mutableStateOf<RoundSummary?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var togglePlayerTarget by remember { mutableStateOf<SessionPlayer?>(null) }
    var statsPlayerTarget by remember { mutableStateOf<SessionPlayer?>(null) }

    val activePlayerCount = state.players.count { it.leftAt == null }
    val canRecordRound = state.session?.status == SessionStatus.ACTIVE && activePlayerCount >= 4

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
                                text = { Text("Bearbeiten") },
                                onClick = {
                                    menuExpanded = false
                                    showEditSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Session beenden") },
                                onClick = {
                                    menuExpanded = false
                                    showEndDialog = true
                                },
                                enabled = state.session?.status == SessionStatus.ACTIVE,
                            )
                            if (state.session?.status == SessionStatus.FINISHED) {
                                DropdownMenuItem(
                                    text = { Text("Session wieder öffnen") },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.reopenSession()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Exportieren / Teilen") },
                                onClick = {
                                    menuExpanded = false
                                    val csv = viewModel.generateCsv()
                                    shareLauncher(csv, state.session?.name ?: "Session")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Session löschen") },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteConfirm = true
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (canRecordRound) {
                FloatingActionButton(onClick = { showRecordRound = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Spiel aufzeichnen")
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
                        val displayInCents = LocalDisplayInCents.current
                        state.players.forEachIndexed { index, player ->
                            if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            val isInactive = player.leftAt != null
                            val textAlpha = if (isInactive) 0.45f else 1f
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = { statsPlayerTarget = player },
                                        onLongClick = if (state.session?.status == SessionStatus.ACTIVE) {
                                            { togglePlayerTarget = player }
                                        } else null,
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    player.playerName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (isInactive) TextDecoration.LineThrough else null,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
                                )
                                val balanceColor = if (player.balancePts >= 0)
                                    MaterialTheme.colorScheme.primary.copy(alpha = textAlpha)
                                else
                                    MaterialTheme.colorScheme.error.copy(alpha = textAlpha)
                                Text(
                                    formatPts(player.balancePts, displayInCents),
                                    color = balanceColor,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (isInactive) TextDecoration.LineThrough else null,
                                )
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
                            val displayInCents = LocalDisplayInCents.current
                            Text("Abrechnung", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            state.settlement.forEach { transfer ->
                                val fromPlayer = state.players.find { it.playerId == transfer.fromPlayerId }
                                val toPlayer = state.players.find { it.playerId == transfer.toPlayerId }
                                if (fromPlayer != null && toPlayer != null) {
                                    val amount = formatPts(transfer.amountPts, displayInCents, signed = false)
                                    Text(
                                        "${fromPlayer.playerName} zahlt ${toPlayer.playerName} $amount",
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
                                onClick = { selectedRound = roundSummary },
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
                                    declarer != null && partner != null -> "${declarer.playerName} (+${partner.playerName})"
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
                                val visibleMods = round.appliedModifiers.filter {
                                    it.effectType != eu.neondrift.schafkopf.domain.model.ModifierEffectType.ADD_LAUFENDE
                                }
                                if (visibleMods.isNotEmpty()) {
                                    val label = visibleMods.joinToString(" ") { m ->
                                        m.modifierIcon.ifEmpty { m.modifierName }
                                    }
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
                                // Ramsch rounds are stored with result=WIN and declarerId=loser,
                                // so the generic win/loss chip would mislabel them.
                                val isRamsch = round.gameCategory == GameCategory.RAMSCH
                                val isWin = round.result == RoundResult.WIN ||
                                    round.result == RoundResult.WIN_SCHNEIDER ||
                                    round.result == RoundResult.WIN_SCHWARZ
                                val chipLabel = when {
                                    isRamsch && round.isDurchmarsch -> "Durchmarsch"
                                    isRamsch -> "Ramsch"
                                    else -> round.result.displayName()
                                }
                                val resultColor = when {
                                    isRamsch && !round.isDurchmarsch -> MaterialTheme.colorScheme.error
                                    isRamsch -> MaterialTheme.colorScheme.primary
                                    isWin -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.error
                                }
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text(chipLabel) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = resultColor.copy(alpha = 0.12f),
                                        labelColor = resultColor,
                                    ),
                                )
                                val displayInCents = LocalDisplayInCents.current
                                Text(formatPts(round.valuePts, displayInCents, signed = false), fontWeight = FontWeight.Bold)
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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Session löschen?") },
            text = { Text("Diese Session und alle enthaltenen Spiele werden unwiderruflich gelöscht. Die Gesamtbilanzen der Spieler werden angepasst.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteSession()
                }) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Abbrechen") }
            },
        )
    }

    if (showEditSheet) {
        SessionEditSheet(
            sessionId = sessionId,
            onDismiss = { showEditSheet = false },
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
            onDelete = { selectedRound = null },
        )
    }

    statsPlayerTarget?.let { player ->
        PlayerSessionStatsSheet(
            playerName = player.playerName,
            playerId = player.playerId,
            sessionBalancePts = player.balancePts,
            rounds = state.rounds,
            onDismiss = { statsPlayerTarget = null },
        )
    }

    togglePlayerTarget?.let { player ->
        val isInactive = player.leftAt != null
        AlertDialog(
            onDismissRequest = { togglePlayerTarget = null },
            title = { Text(player.playerName) },
            text = {
                Text(
                    if (isInactive)
                        "Spieler reaktivieren? ${player.playerName} wird wieder als aktiver Mitspieler eingetragen."
                    else
                        "Spieler entfernen? ${player.playerName} wird als inaktiv markiert und nimmt nicht mehr an neuen Spielen teil."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.togglePlayerActive(player.playerId)
                    togglePlayerTarget = null
                }) {
                    Text(if (isInactive) "Reaktivieren" else "Entfernen")
                }
            },
            dismissButton = {
                TextButton(onClick = { togglePlayerTarget = null }) { Text("Abbrechen") }
            },
        )
    }
}

private fun RoundResult.displayName(): String = when (this) {
    RoundResult.WIN -> "Gewonnen"
    RoundResult.WIN_SCHNEIDER -> "Schneider"
    RoundResult.WIN_SCHWARZ -> "Schwarz"
    RoundResult.LOSS -> "Verloren"
    RoundResult.LOSS_SCHNEIDER -> "Schneider verloren"
    RoundResult.LOSS_SCHWARZ -> "Schwarz verloren"
}
