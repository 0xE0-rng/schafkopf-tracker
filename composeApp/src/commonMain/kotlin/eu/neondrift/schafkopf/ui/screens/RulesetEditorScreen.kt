package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.RamschContraType
import eu.neondrift.schafkopf.ui.viewmodel.RulesetEditorViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesetEditorScreen(
    configId: Long,
    onBack: () -> Unit,
) {
    val viewModel = koinViewModel<RulesetEditorViewModel>(parameters = { parametersOf(configId) })
    val state by viewModel.state.collectAsState()
    var showAddGameTypeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.config?.name ?: "Regelsatz") },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveConfig()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddGameTypeDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Spieltyp hinzufügen") },
            )
        },
    ) { padding ->
        val config = state.config

        if (config != null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text("Allgemein", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                item {
                    OutlinedTextField(
                        value = config.name,
                        onValueChange = { viewModel.updateConfig(config.copy(name = it)) },
                        label = { Text("Name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    Text("Modifikatoren", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                item {
                    IntField("Laufende-Einheit (Pt)", config.laufendeUnitPts) {
                        viewModel.updateConfig(config.copy(laufendeUnitPts = it))
                    }
                }
                item {
                    IntField("Schneider-Bonus (Pt)", config.schneiderBonusPts) {
                        viewModel.updateConfig(config.copy(schneiderBonusPts = it))
                    }
                }
                item {
                    IntField("Schwarz-Bonus (Pt)", config.schwarzBonusPts) {
                        viewModel.updateConfig(config.copy(schwarzBonusPts = it))
                    }
                }
                item {
                    SwitchRow("Kontra aktiviert", config.kontraEnabled) {
                        viewModel.updateConfig(config.copy(kontraEnabled = it))
                    }
                }
                item {
                    SwitchRow("Re aktiviert", config.reEnabled) {
                        viewModel.updateConfig(config.copy(reEnabled = it))
                    }
                }

                item {
                    Text("Ramsch", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                item {
                    SwitchRow("Ramsch aktiviert", config.ramschEnabled) {
                        viewModel.updateConfig(config.copy(ramschEnabled = it))
                    }
                }
                if (config.ramschEnabled) {
                    item {
                        IntField("Durchmarsch-Schwelle (Augen)", config.ramschDurchmarschThreshold) {
                            viewModel.updateConfig(config.copy(ramschDurchmarschThreshold = it))
                        }
                    }
                    item {
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                            OutlinedTextField(
                                value = config.ramschContraType.displayName(),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Ramsch Contra-Typ") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                                modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            )
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                RamschContraType.entries.forEach { type ->
                                    DropdownMenuItem(
                                        text = { Text(type.displayName()) },
                                        onClick = {
                                            viewModel.updateConfig(config.copy(ramschContraType = type))
                                            expanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        SwitchRow("Jungfrau aktiviert", config.ramschJungfrauEnabled) {
                            viewModel.updateConfig(config.copy(ramschJungfrauEnabled = it))
                        }
                    }
                    if (config.ramschJungfrauEnabled) {
                        item {
                            SwitchRow("Jungfrau stapelt (×2^n)", config.ramschJungfrauStacks) {
                                viewModel.updateConfig(config.copy(ramschJungfrauStacks = it))
                            }
                        }
                    }
                }

                item {
                    Text("Spieltypen", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                items(state.gameTypes) { gt ->
                    GameTypeRow(
                        gameType = gt,
                        onToggle = { viewModel.updateGameType(gt.copy(isEnabled = it)) },
                    )
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showAddGameTypeDialog) {
        AddGameTypeDialog(
            configId = configId,
            onConfirm = { gt ->
                viewModel.addGameType(gt)
                showAddGameTypeDialog = false
            },
            onDismiss = { showAddGameTypeDialog = false },
        )
    }
}

@Composable
private fun IntField(label: String, value: Int, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { onChange(it.toIntOrNull() ?: value) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GameTypeRow(gameType: GameType, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(gameType.name, fontWeight = FontWeight.Medium)
            Text(
                "${gameType.category.displayName()} · ${gameType.baseValuePts} Pt",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = gameType.isEnabled, onCheckedChange = onToggle)
    }
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddGameTypeDialog(
    configId: Long,
    onConfirm: (GameType) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(GameCategory.SOLO) }
    var baseValue by remember { mutableStateOf("50") }
    var minLaufende by remember { mutableStateOf("3") }
    var isTout by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spieltyp hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { categoryExpanded = it }) {
                    OutlinedTextField(
                        value = category.displayName(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategorie") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                        modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        GameCategory.entries.filter { it != GameCategory.RAMSCH }.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.displayName()) },
                                onClick = { category = cat; categoryExpanded = false },
                            )
                        }
                    }
                }
                OutlinedTextField(value = baseValue, onValueChange = { baseValue = it }, label = { Text("Basiswert (Pt)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = minLaufende, onValueChange = { minLaufende = it }, label = { Text("Min. Laufende") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Tout")
                    Switch(checked = isTout, onCheckedChange = { isTout = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(GameType(
                        configId = configId,
                        name = name,
                        category = category,
                        baseValuePts = baseValue.toIntOrNull() ?: 50,
                        minLaufende = minLaufende.toIntOrNull() ?: 3,
                        isTout = isTout,
                        isEnabled = true,
                        sortOrder = 99,
                    ))
                },
                enabled = name.isNotBlank(),
            ) { Text("Hinzufügen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

private fun RamschContraType.displayName() = when (this) {
    RamschContraType.NONE -> "Keiner"
    RamschContraType.GLOBAL -> "Global"
    RamschContraType.PERSONAL -> "Persönlich"
}

private fun GameCategory.displayName() = when (this) {
    GameCategory.SAUSPIEL -> "Sauspiel"
    GameCategory.WENZ -> "Wenz"
    GameCategory.GEIER -> "Geier"
    GameCategory.SOLO -> "Solo"
    GameCategory.RAMSCH -> "Ramsch"
    GameCategory.CUSTOM -> "Custom"
}
