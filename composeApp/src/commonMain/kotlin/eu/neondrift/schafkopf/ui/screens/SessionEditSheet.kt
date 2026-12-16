package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.domain.model.Player
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.domain.model.SessionStatus
import eu.neondrift.schafkopf.ui.viewmodel.SessionEditViewModel
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEditSheet(
    sessionId: Long,
    onDismiss: () -> Unit,
) {
    val viewModel = koinViewModel<SessionEditViewModel>(
        key = "session_edit_$sessionId",
        parameters = { parametersOf(sessionId) },
    )
    val state by viewModel.state.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var removeCandidate by remember { mutableStateOf<SessionPlayer?>(null) }
    var removeCandidateHasGames by remember { mutableStateOf(false) }
    var showAddPlayer by remember { mutableStateOf(false) }

    LaunchedEffect(sessionId) {
        viewModel.reload()
    }
    LaunchedEffect(state.isDismissed) {
        if (state.isDismissed) onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Session bearbeiten", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Schließen")
                }
            }

            OutlinedTextField(
                value = state.sessionName,
                onValueChange = viewModel::setName,
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Spieler", style = MaterialTheme.typography.titleSmall)
            state.sessionPlayers.forEach { player ->
                val isInactive = player.leftAt != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        player.playerName,
                        textDecoration = if (isInactive) TextDecoration.LineThrough else null,
                        color = if (isInactive)
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                        else
                            MaterialTheme.colorScheme.onSurface,
                    )
                    if (isInactive) {
                        TextButton(onClick = { viewModel.reactivatePlayer(player.playerId) }) {
                            Text("Reaktivieren")
                        }
                    } else {
                        IconButton(onClick = {
                            scope.launch {
                                val hasGames = viewModel.playerHasGames(player.playerId)
                                removeCandidateHasGames = hasGames
                                removeCandidate = player
                            }
                        }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Entfernen",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                HorizontalDivider()
            }

            TextButton(onClick = { showAddPlayer = true }) {
                Text("Spieler hinzufügen")
            }

            val session = state.session
            if (session?.status == SessionStatus.FINISHED) {
                Button(
                    onClick = viewModel::unfinish,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                ) {
                    Text("Session wieder öffnen")
                }
            }

            Button(
                onClick = viewModel::save,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.sessionName.isNotBlank(),
            ) {
                Text("Speichern")
            }
        }
    }

    removeCandidate?.let { player ->
        if (removeCandidateHasGames) {
            AlertDialog(
                onDismissRequest = { removeCandidate = null },
                title = { Text("Spieler entfernen?") },
                text = {
                    Text("${player.playerName} hat bereits Spiele gespielt. Er wird in den inaktiven Pool verschoben – Spielstände bleiben erhalten.")
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.removePlayer(player.playerId)
                        removeCandidate = null
                    }) { Text("Entfernen") }
                },
                dismissButton = {
                    TextButton(onClick = { removeCandidate = null }) { Text("Abbrechen") }
                },
            )
        } else {
            LaunchedEffect(player.playerId) {
                viewModel.removePlayer(player.playerId)
                removeCandidate = null
            }
        }
    }

    if (showAddPlayer) {
        val sessionPlayerIds = state.sessionPlayers.map { it.playerId }.toSet()
        val available = state.allPlayers.filter { it.id !in sessionPlayerIds }
        AddPlayerToSessionDialog(
            availablePlayers = available,
            onAdd = { player ->
                viewModel.addPlayer(player.id, player.name)
                showAddPlayer = false
            },
            onDismiss = { showAddPlayer = false },
        )
    }
}

@Composable
private fun AddPlayerToSessionDialog(
    availablePlayers: List<Player>,
    onAdd: (Player) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spieler hinzufügen") },
        text = {
            if (availablePlayers.isEmpty()) {
                Text("Alle Spieler sind bereits in dieser Session.")
            } else {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(availablePlayers) { player ->
                        TextButton(
                            onClick = { onAdd(player) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(player.name)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
