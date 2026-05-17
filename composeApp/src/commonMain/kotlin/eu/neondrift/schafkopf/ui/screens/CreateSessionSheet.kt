package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.Player
import eu.neondrift.schafkopf.ui.viewmodel.PlayerListViewModel
import eu.neondrift.schafkopf.ui.viewmodel.SessionListViewModel
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSessionSheet(
    viewModel: SessionListViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val rulesetRepository = koinInject<RulesetRepository>()
    val playerListVm = koinViewModel<PlayerListViewModel>()
    val allPlayers by playerListVm.players.collectAsState()

    var sessionName by remember { mutableStateOf(defaultSessionName()) }
    var configs by remember { mutableStateOf<List<GameConfig>>(emptyList()) }
    var selectedConfig by remember { mutableStateOf<GameConfig?>(null) }
    var configDropdownExpanded by remember { mutableStateOf(false) }
    val selectedPlayerIds = remember { mutableStateListOf<Long>() }
    var newPlayerName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        configs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val list = mutableListOf<GameConfig>()
            rulesetRepository.observeAll().collect { list.addAll(it); return@collect }
            list
        }
        // simpler approach: collect once
    }

    LaunchedEffect(Unit) {
        rulesetRepository.observeAll().collect { list ->
            configs = list
            if (selectedConfig == null) {
                selectedConfig = list.firstOrNull { it.isDefault } ?: list.firstOrNull()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Neue Session", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = sessionName,
                onValueChange = { sessionName = it },
                label = { Text("Session-Name") },
                modifier = Modifier.fillMaxWidth(),
            )

            // Ruleset picker
            ExposedDropdownMenuBox(
                expanded = configDropdownExpanded,
                onExpandedChange = { configDropdownExpanded = it },
            ) {
                OutlinedTextField(
                    value = selectedConfig?.name ?: "Regelsatz wählen",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Regelsatz") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = configDropdownExpanded) },
                    modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = configDropdownExpanded,
                    onDismissRequest = { configDropdownExpanded = false },
                ) {
                    configs.forEach { config ->
                        DropdownMenuItem(
                            text = { Text(config.name) },
                            onClick = {
                                selectedConfig = config
                                configDropdownExpanded = false
                            },
                        )
                    }
                }
            }

            Text("Spieler auswählen", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)

            LazyColumn(modifier = Modifier.height(200.dp)) {
                items(allPlayers) { player ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = player.id in selectedPlayerIds,
                            onCheckedChange = { checked ->
                                if (checked) selectedPlayerIds.add(player.id)
                                else selectedPlayerIds.remove(player.id)
                            },
                        )
                        Text(player.name)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newPlayerName,
                    onValueChange = { newPlayerName = it },
                    label = { Text("Neuer Spieler") },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        if (newPlayerName.isNotBlank()) {
                            playerListVm.addPlayer(newPlayerName.trim())
                            newPlayerName = ""
                        }
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Spieler hinzufügen")
                }
            }

            Button(
                onClick = {
                    val config = selectedConfig ?: return@Button
                    val names = allPlayers
                        .filter { it.id in selectedPlayerIds }
                        .map { it.name }
                    viewModel.createSession(
                        name = sessionName.ifBlank { defaultSessionName() },
                        gameConfigId = config.id,
                        playerIds = selectedPlayerIds.toList(),
                        playerNames = names,
                    )
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectedConfig != null && selectedPlayerIds.size >= 4,
            ) {
                Text("Session starten")
            }
        }
    }
}

private fun defaultSessionName(): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    val day = when (now.dayOfWeek) {
        DayOfWeek.MONDAY -> "Montag"
        DayOfWeek.TUESDAY -> "Dienstag"
        DayOfWeek.WEDNESDAY -> "Mittwoch"
        DayOfWeek.THURSDAY -> "Donnerstag"
        DayOfWeek.FRIDAY -> "Freitag"
        DayOfWeek.SATURDAY -> "Samstag"
        DayOfWeek.SUNDAY -> "Sonntag"
        else -> now.dayOfWeek.name
    }
    val month = when (now.month) {
        Month.JANUARY -> "Januar"
        Month.FEBRUARY -> "Februar"
        Month.MARCH -> "März"
        Month.APRIL -> "April"
        Month.MAY -> "Mai"
        Month.JUNE -> "Juni"
        Month.JULY -> "Juli"
        Month.AUGUST -> "August"
        Month.SEPTEMBER -> "September"
        Month.OCTOBER -> "Oktober"
        Month.NOVEMBER -> "November"
        Month.DECEMBER -> "Dezember"
        else -> now.month.name
    }
    val hour = now.hour.toString().padStart(2, '0')
    val minute = now.minute.toString().padStart(2, '0')
    return "$day, ${now.dayOfMonth}. $month ${now.year} $hour:$minute"
}
