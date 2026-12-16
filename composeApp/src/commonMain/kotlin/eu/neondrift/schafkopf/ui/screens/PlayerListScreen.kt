package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.domain.model.Player
import eu.neondrift.schafkopf.ui.LocalDisplayInCents
import eu.neondrift.schafkopf.ui.formatPts
import eu.neondrift.schafkopf.ui.viewmodel.PlayerListViewModel
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerListScreen(
    onPlayerClick: (Long) -> Unit,
) {
    val viewModel = koinViewModel<PlayerListViewModel>()
    val players by viewModel.players.collectAsState()
    val duplicateNameError by viewModel.duplicateNameError.collectAsState()

    var query by remember { mutableStateOf("") }
    val filteredPlayers = remember(players, query) {
        if (query.isBlank()) players
        else players.filter { it.name.contains(query, ignoreCase = true) }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Player?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var canDeleteTarget by remember { mutableStateOf(false) }
    var confirmDeleteTarget by remember { mutableStateOf<Player?>(null) }

    LaunchedEffect(renameTarget) {
        canDeleteTarget = false
        val p = renameTarget ?: return@LaunchedEffect
        canDeleteTarget = !viewModel.hasGames(p.id)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Spieler") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Spieler hinzufügen")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    placeholder = { Text("Suchen…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Löschen")
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    ),
                )
            }
            items(filteredPlayers) { player ->
                PlayerRow(
                    player = player,
                    onClick = { onPlayerClick(player.id) },
                    onLongClick = {
                        canDeleteTarget = false
                        renameDraft = player.name
                        renameTarget = player
                    },
                )
                HorizontalDivider()
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false; newName = "" },
            title = { Text("Neuer Spieler") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            viewModel.addPlayer(newName.trim())
                            newName = ""
                            showAddDialog = false
                        }
                    },
                    enabled = newName.isNotBlank(),
                ) { Text("Hinzufügen") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false; newName = "" }) { Text("Abbrechen") }
            },
        )
    }

    renameTarget?.let { player ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Spieler bearbeiten") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameDraft.isNotBlank()) {
                            viewModel.renamePlayer(player.id, renameDraft.trim())
                            renameTarget = null
                        }
                    },
                    enabled = renameDraft.isNotBlank(),
                ) { Text("Speichern") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canDeleteTarget) {
                        TextButton(
                            onClick = { confirmDeleteTarget = player; renameTarget = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Löschen") }
                    }
                    TextButton(onClick = { renameTarget = null }) { Text("Abbrechen") }
                }
            },
        )
    }

    confirmDeleteTarget?.let { player ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTarget = null },
            title = { Text("Spieler löschen") },
            text = { Text("\"${player.name}\" dauerhaft entfernen?") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deletePlayer(player.id); confirmDeleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTarget = null }) { Text("Abbrechen") }
            },
        )
    }

    duplicateNameError?.let { name ->
        AlertDialog(
            onDismissRequest = { viewModel.clearDuplicateError() },
            title = { Text("Name bereits vergeben") },
            text = { Text("Ein Spieler mit dem Namen \"$name\" existiert bereits.") },
            confirmButton = {
                Button(onClick = { viewModel.clearDuplicateError() }) { Text("OK") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerRow(
    player: Player,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(player.name, fontWeight = FontWeight.Medium)
        val balanceColor = if (player.totalBalancePts >= 0)
            MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        Text(
            formatPts(player.totalBalancePts, LocalDisplayInCents.current),
            color = balanceColor,
            fontWeight = FontWeight.Bold,
        )
    }
}
