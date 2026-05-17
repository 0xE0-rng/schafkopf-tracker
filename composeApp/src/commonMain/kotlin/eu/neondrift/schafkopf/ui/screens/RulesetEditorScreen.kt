package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import eu.neondrift.schafkopf.domain.model.Modifier as SchafkopfModifier
import eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation
import eu.neondrift.schafkopf.domain.model.ModifierEffectType
import eu.neondrift.schafkopf.domain.model.RamschContraType
import eu.neondrift.schafkopf.ui.viewmodel.RulesetEditorViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesetEditorScreen(
    configId: Long,
    onBack: () -> Unit,
    onYamlClick: () -> Unit,
) {
    val viewModel = koinViewModel<RulesetEditorViewModel>(parameters = { parametersOf(configId) })
    val state by viewModel.state.collectAsState()
    var showAddGameTypeDialog by remember { mutableStateOf(false) }
    var editingGameType by remember { mutableStateOf<GameType?>(null) }
    var showAddModifierDialog by remember { mutableStateOf(false) }
    var editingModifier by remember { mutableStateOf<SchafkopfModifier?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onBack()
    }

    LaunchedEffect(state.defaultSnackbarVisible) {
        if (state.defaultSnackbarVisible) {
            snackbarHostState.showSnackbar("Als Standard gesetzt")
            viewModel.dismissDefaultSnackbar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.config?.name ?: "Regelsatz") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.saveConfig() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    if (!state.isDefault) {
                        IconButton(onClick = { viewModel.setAsDefault() }) {
                            Icon(Icons.Default.Star, contentDescription = "Als Standard setzen")
                        }
                    }
                    IconButton(onClick = onYamlClick) {
                        Text("YAML", style = MaterialTheme.typography.labelSmall)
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Multiplikatoren", style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { showAddModifierDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Multiplikator hinzufügen")
                        }
                    }
                }
                items(state.modifiers) { mod ->
                    ModifierRow(
                        item = mod,
                        onToggle = { viewModel.updateModifier(mod.copy(isEnabled = it)) },
                        onEdit = { editingModifier = mod },
                    )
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
                        onEdit = { editingGameType = gt },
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

    editingGameType?.let { gt ->
        EditGameTypeDialog(
            gameType = gt,
            onConfirm = { updated ->
                viewModel.updateGameType(updated)
                editingGameType = null
            },
            onDelete = {
                viewModel.deleteGameType(gt.id)
                editingGameType = null
            },
            onDismiss = { editingGameType = null },
        )
    }

    if (showAddModifierDialog) {
        ModifierDialog(
            configId = configId,
            item = null,
            onConfirm = { mod ->
                viewModel.addModifier(mod)
                showAddModifierDialog = false
            },
            onDismiss = { showAddModifierDialog = false },
        )
    }

    editingModifier?.let { mod ->
        ModifierDialog(
            configId = configId,
            item = mod,
            onConfirm = { updated ->
                viewModel.updateModifier(updated)
                editingModifier = null
            },
            onDelete = {
                viewModel.deleteModifier(mod.id)
                editingModifier = null
            },
            onDismiss = { editingModifier = null },
        )
    }
}

@Composable
private fun ModifierRow(
    item: SchafkopfModifier,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            if (item.icon.isNotEmpty()) {
                Text(item.icon, style = MaterialTheme.typography.titleMedium)
            }
            Column {
                Text(item.name, fontWeight = FontWeight.Medium)
                val effectLabel = when (item.effectType) {
                    ModifierEffectType.MULTIPLY -> "×${item.effectValue}"
                    ModifierEffectType.ADD_FLAT -> "+${item.effectValue} Pt"
                }
                val locationLabel = when (item.displayLocation) {
                    ModifierDisplayLocation.ALWAYS -> "immer sichtbar"
                    ModifierDisplayLocation.OVERFLOW -> "im ···-Menü"
                }
                Text(
                    "$effectLabel · $locationLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = item.isEnabled, onCheckedChange = onToggle)
    }
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModifierDialog(
    configId: Long,
    item: SchafkopfModifier?,
    onConfirm: (SchafkopfModifier) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(item?.name ?: "") }
    var icon by remember { mutableStateOf(item?.icon ?: "") }
    var effectType by remember { mutableStateOf(item?.effectType ?: ModifierEffectType.MULTIPLY) }
    var effectValue by remember { mutableStateOf((item?.effectValue ?: 2).toString()) }
    var displayLocation by remember { mutableStateOf(item?.displayLocation ?: ModifierDisplayLocation.ALWAYS) }
    var effectExpanded by remember { mutableStateOf(false) }
    var locationExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Multiplikator löschen?") },
            text = { Text("\"${item?.name}\" wird gelöscht.") },
            confirmButton = { Button(onClick = { onDelete?.invoke() }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Abbrechen") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Multiplikator hinzufügen" else "Multiplikator bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = icon,
                        onValueChange = { if (it.length <= 2) icon = it },
                        label = { Text("Icon") },
                        modifier = Modifier.weight(0.25f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        modifier = Modifier.weight(0.75f),
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val suggestions = listOf("🤜","⚔️","🔄","🃏","⚡","🔥","💥","👑","🏆","💎","🎯","🎲","🔔","🚀","⭐","🌟","♠️","♥️","♦️","♣️","🎪","🎵","🤚","✊","🎴")
                    items(suggestions.size) { i ->
                        val emoji = suggestions[i]
                        FilterChip(
                            selected = icon == emoji,
                            onClick = { icon = emoji },
                            label = { Text(emoji) },
                        )
                    }
                }
                ExposedDropdownMenuBox(expanded = effectExpanded, onExpandedChange = { effectExpanded = it }) {
                    OutlinedTextField(
                        value = if (effectType == ModifierEffectType.MULTIPLY) "Multiplizieren (×)" else "Addieren (+)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Effekt-Typ") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(effectExpanded) },
                        modifier = Modifier
                            .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = effectExpanded, onDismissRequest = { effectExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Multiplizieren (×)") },
                            onClick = { effectType = ModifierEffectType.MULTIPLY; effectExpanded = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Addieren (+)") },
                            onClick = { effectType = ModifierEffectType.ADD_FLAT; effectExpanded = false },
                        )
                    }
                }
                OutlinedTextField(
                    value = effectValue,
                    onValueChange = { effectValue = it },
                    label = { Text(if (effectType == ModifierEffectType.MULTIPLY) "Faktor" else "Bonus (Pt)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(expanded = locationExpanded, onExpandedChange = { locationExpanded = it }) {
                    OutlinedTextField(
                        value = if (displayLocation == ModifierDisplayLocation.ALWAYS) "Immer sichtbar" else "Im ···-Menü",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Anzeige") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(locationExpanded) },
                        modifier = Modifier
                            .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = locationExpanded, onDismissRequest = { locationExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Immer sichtbar") },
                            onClick = { displayLocation = ModifierDisplayLocation.ALWAYS; locationExpanded = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Im ···-Menü") },
                            onClick = { displayLocation = ModifierDisplayLocation.OVERFLOW; locationExpanded = false },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = effectValue.toIntOrNull() ?: (item?.effectValue ?: 2)
                    onConfirm(
                        (item ?: SchafkopfModifier(configId = configId, name = name, sortOrder = 99)).copy(
                            name = name,
                            icon = icon,
                            effectType = effectType,
                            effectValue = value,
                            displayLocation = displayLocation,
                        )
                    )
                },
                enabled = name.isNotBlank(),
            ) { Text("Speichern") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("Löschen") }
                }
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )
}

@Composable
private fun IntField(label: String, value: Int, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { onChange(it.toIntOrNull() ?: value) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GameTypeRow(gameType: GameType, onToggle: (Boolean) -> Unit, onEdit: () -> Unit) {
    Row(
        modifier = androidx.compose.ui.Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
            Text(gameType.name, fontWeight = FontWeight.Medium)
            Text(
                buildString {
                    append(gameType.category.displayName())
                    append(" · ${gameType.baseValuePts} Pt")
                    if (gameType.minLaufende > 0) append(" · mind. ${gameType.minLaufende} Laufende")
                },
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
private fun EditGameTypeDialog(
    gameType: GameType,
    onConfirm: (GameType) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(gameType.name) }
    var category by remember { mutableStateOf(gameType.category) }
    var baseValue by remember { mutableStateOf(gameType.baseValuePts.toString()) }
    var minLaufende by remember { mutableStateOf(gameType.minLaufende.toString()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Spieltyp löschen?") },
            text = { Text("\"${gameType.name}\" wird gelöscht.") },
            confirmButton = {
                Button(onClick = onDelete) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Abbrechen") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spieltyp bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { categoryExpanded = it }) {
                    OutlinedTextField(
                        value = category.displayName(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategorie") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                        modifier = Modifier
                            .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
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
                OutlinedTextField(
                    value = baseValue,
                    onValueChange = { baseValue = it },
                    label = { Text("Basiswert (Pt)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = minLaufende,
                    onValueChange = { minLaufende = it },
                    label = { Text("Min. Laufende") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(gameType.copy(
                        name = name,
                        category = category,
                        baseValuePts = baseValue.toIntOrNull() ?: gameType.baseValuePts,
                        minLaufende = minLaufende.toIntOrNull() ?: gameType.minLaufende,
                    ))
                },
                enabled = name.isNotBlank(),
            ) { Text("Speichern") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Löschen")
                }
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )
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
    var categoryExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spieltyp hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { categoryExpanded = it }) {
                    OutlinedTextField(
                        value = category.displayName(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategorie") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                        modifier = Modifier
                            .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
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
                OutlinedTextField(
                    value = baseValue,
                    onValueChange = { baseValue = it },
                    label = { Text("Basiswert (Pt)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = minLaufende,
                    onValueChange = { minLaufende = it },
                    label = { Text("Min. Laufende") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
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
