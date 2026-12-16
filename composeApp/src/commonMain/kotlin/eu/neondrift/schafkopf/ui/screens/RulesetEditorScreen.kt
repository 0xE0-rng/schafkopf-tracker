package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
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
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import eu.neondrift.schafkopf.domain.model.RoundResult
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
    var fabMenuExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleResumeEffect(Unit) {
        viewModel.reload()
        onPauseOrDispose {}
    }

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
            Box {
                ExtendedFloatingActionButton(
                    onClick = { fabMenuExpanded = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Hinzufügen") },
                )
                DropdownMenu(expanded = fabMenuExpanded, onDismissRequest = { fabMenuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Spieltyp hinzufügen") },
                        onClick = {
                            fabMenuExpanded = false
                            showAddGameTypeDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Modifikator hinzufügen") },
                        onClick = {
                            fabMenuExpanded = false
                            showAddModifierDialog = true
                        },
                    )
                }
            }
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
                items(state.modifiers) { mod ->
                    ModifierRow(
                        item = mod,
                        onToggle = { viewModel.updateModifier(mod.copy(isEnabled = it)) },
                        onEdit = { editingModifier = mod },
                    )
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
                    ModifierEffectType.ADD_LAUFENDE -> "${item.effectValue} Pt/Laufende"
                }
                val secondaryLabel = if (item.triggerResult.isNotEmpty()) {
                    "· Automatisch (${triggerLabel(item.triggerResult)})"
                } else {
                    val loc = when (item.displayLocation) {
                        ModifierDisplayLocation.ALWAYS -> "immer sichtbar"
                        ModifierDisplayLocation.OVERFLOW -> "im ···-Menü"
                    }
                    "· $loc"
                }
                Text(
                    "Reihenfolge: ${item.sortOrder} · $effectLabel $secondaryLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = item.isEnabled, onCheckedChange = onToggle)
    }
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var selectedTriggers by remember {
        mutableStateOf(
            item?.triggerResult?.split(",")
                ?.mapNotNull { runCatching { RoundResult.valueOf(it.trim()) }.getOrNull() }
                ?.toSet() ?: emptySet()
        )
    }
    var sortOrder by remember { mutableStateOf((item?.sortOrder ?: 0).toString()) }
    var effectExpanded by remember { mutableStateOf(false) }
    var locationExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Modifikator löschen?") },
            text = { Text("\"${item?.name}\" wird gelöscht.") },
            confirmButton = { Button(onClick = { onDelete?.invoke() }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Abbrechen") } },
        )
        return
    }

    val triggerableResults = listOf(
        RoundResult.WIN_SCHNEIDER to "S gewonnen",
        RoundResult.LOSS_SCHNEIDER to "S verloren",
        RoundResult.WIN_SCHWARZ to "SZ gewonnen",
        RoundResult.LOSS_SCHWARZ to "SZ verloren",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Modifikator hinzufügen" else "Modifikator bearbeiten") },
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val suggestions = listOf("🤜","⚔️","🔄","🃏","✂️","☠️","⚡","🔥","💥","👑","🏆","💎","🎯","🎲","🔔","🚀","⭐","🌟","♠️","♥️","♦️","♣️","🤚","✊","🎴")
                    items(suggestions.size) { i ->
                        val emoji = suggestions[i]
                        FilterChip(selected = icon == emoji, onClick = { icon = emoji }, label = { Text(emoji) })
                    }
                }
                ExposedDropdownMenuBox(expanded = effectExpanded, onExpandedChange = { effectExpanded = it }) {
                    OutlinedTextField(
                        value = when (effectType) {
                            ModifierEffectType.MULTIPLY -> "Multiplizieren (×)"
                            ModifierEffectType.ADD_FLAT -> "Addieren (+)"
                            ModifierEffectType.ADD_LAUFENDE -> "Laufende bonus (Pt/Laufende)"
                        },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Effekt-Typ") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(effectExpanded) },
                        modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = effectExpanded, onDismissRequest = { effectExpanded = false }) {
                        DropdownMenuItem(text = { Text("Multiplizieren (×)") }, onClick = { effectType = ModifierEffectType.MULTIPLY; effectExpanded = false })
                        DropdownMenuItem(text = { Text("Addieren (+)") }, onClick = { effectType = ModifierEffectType.ADD_FLAT; effectExpanded = false })
                        DropdownMenuItem(text = { Text("Laufende bonus (Pt/Laufende)") }, onClick = { effectType = ModifierEffectType.ADD_LAUFENDE; effectExpanded = false })
                    }
                }
                OutlinedTextField(
                    value = effectValue,
                    onValueChange = { effectValue = it },
                    label = {
                        Text(when (effectType) {
                            ModifierEffectType.MULTIPLY -> "Faktor"
                            ModifierEffectType.ADD_FLAT -> "Bonus (Pt)"
                            ModifierEffectType.ADD_LAUFENDE -> "Einheit (Pt pro Laufende)"
                        })
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { sortOrder = it },
                    label = { Text("Reihenfolge") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (effectType != ModifierEffectType.ADD_LAUFENDE && selectedTriggers.isEmpty()) {
                    ExposedDropdownMenuBox(expanded = locationExpanded, onExpandedChange = { locationExpanded = it }) {
                        OutlinedTextField(
                            value = if (displayLocation == ModifierDisplayLocation.ALWAYS) "Immer sichtbar" else "Im ···-Menü",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Anzeige") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(locationExpanded) },
                            modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = locationExpanded, onDismissRequest = { locationExpanded = false }) {
                            DropdownMenuItem(text = { Text("Immer sichtbar") }, onClick = { displayLocation = ModifierDisplayLocation.ALWAYS; locationExpanded = false })
                            DropdownMenuItem(text = { Text("Im ···-Menü") }, onClick = { displayLocation = ModifierDisplayLocation.OVERFLOW; locationExpanded = false })
                        }
                    }
                }
                if (effectType != ModifierEffectType.ADD_LAUFENDE) {
                    Text("Automatisch auslösen bei:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        triggerableResults.forEach { (result, label) ->
                            FilterChip(
                                selected = result in selectedTriggers,
                                onClick = {
                                    selectedTriggers = if (result in selectedTriggers) selectedTriggers - result else selectedTriggers + result
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val parsedVal = effectValue.toIntOrNull()
            val validVal = parsedVal != null && (if (effectType == ModifierEffectType.MULTIPLY) parsedVal >= 1 else parsedVal >= 0)
            Button(
                onClick = {
                    val minVal = if (effectType == ModifierEffectType.MULTIPLY) 1 else 0
                    val value = (effectValue.toIntOrNull() ?: (item?.effectValue ?: 2)).coerceAtLeast(minVal)
                    val order = sortOrder.toIntOrNull() ?: (item?.sortOrder ?: 0)
                    val triggerStr = if (effectType == ModifierEffectType.ADD_LAUFENDE) "" else selectedTriggers.joinToString(",") { it.name }
                    onConfirm(
                        (item ?: SchafkopfModifier(configId = configId, name = name, sortOrder = order)).copy(
                            name = name.trim(),
                            icon = icon,
                            effectType = effectType,
                            effectValue = value,
                            sortOrder = order,
                            displayLocation = if (effectType == ModifierEffectType.ADD_LAUFENDE) ModifierDisplayLocation.ALWAYS else if (selectedTriggers.isNotEmpty()) ModifierDisplayLocation.ALWAYS else displayLocation,
                            triggerResult = triggerStr,
                        )
                    )
                },
                enabled = name.isNotBlank() && validVal,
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

private fun triggerLabel(triggerResult: String): String {
    val hasSchwarz = "SCHWARZ" in triggerResult
    val hasSchneider = "SCHNEIDER" in triggerResult
    return when {
        hasSchneider && hasSchwarz -> "Schneider & Schwarz"
        hasSchwarz -> "Schwarz"
        hasSchneider -> "Schneider"
        else -> "Automatisch"
    }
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
                    append("Reihenfolge: ${gameType.sortOrder} · ${gameType.category.displayName()} · ${gameType.baseValuePts} Pt")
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
    var sortOrder by remember { mutableStateOf(gameType.sortOrder.toString()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // Ramsch-specific state
    var ramschContraType by remember { mutableStateOf(gameType.ramschContraType) }
    var ramschContraBonusPts by remember { mutableStateOf(gameType.ramschContraBonusPts.toString()) }
    var ramschDurchmarschThreshold by remember { mutableStateOf(gameType.ramschDurchmarschThreshold.toString()) }
    var ramschJungfrauEnabled by remember { mutableStateOf(gameType.ramschJungfrauEnabled) }
    var ramschJungfrauStacks by remember { mutableStateOf(gameType.ramschJungfrauStacks) }
    var ramschContraExpanded by remember { mutableStateOf(false) }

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
                        GameCategory.entries.forEach { cat ->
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
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { sortOrder = it },
                    label = { Text("Reihenfolge") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (category == GameCategory.RAMSCH) {
                    ExposedDropdownMenuBox(expanded = ramschContraExpanded, onExpandedChange = { ramschContraExpanded = it }) {
                        OutlinedTextField(
                            value = ramschContraType.displayName(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Ramsch Contra-Typ") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(ramschContraExpanded) },
                            modifier = Modifier
                                .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = ramschContraExpanded, onDismissRequest = { ramschContraExpanded = false }) {
                            RamschContraType.entries.forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type.displayName()) },
                                    onClick = { ramschContraType = type; ramschContraExpanded = false },
                                )
                            }
                        }
                    }
                    if (ramschContraType == RamschContraType.PERSONAL) {
                        OutlinedTextField(
                            value = ramschContraBonusPts,
                            onValueChange = { ramschContraBonusPts = it },
                            label = { Text("Contra-Bonus (Pt)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = ramschDurchmarschThreshold,
                        onValueChange = { ramschDurchmarschThreshold = it },
                        label = { Text("Durchmarsch-Schwelle (Augen)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SwitchRow("Jungfrau aktiviert", ramschJungfrauEnabled) { ramschJungfrauEnabled = it }
                    if (ramschJungfrauEnabled) {
                        SwitchRow("Jungfrau stapelt (×2^n)", ramschJungfrauStacks) { ramschJungfrauStacks = it }
                    }
                }
            }
        },
        confirmButton = {
            val validNumbers = (baseValue.toIntOrNull()?.let { it >= 0 } == true) &&
                (minLaufende.toIntOrNull()?.let { it >= 0 } == true) &&
                (ramschContraBonusPts.toIntOrNull()?.let { it >= 0 } ?: true)
            Button(
                onClick = {
                    onConfirm(gameType.copy(
                        name = name.trim(),
                        category = category,
                        baseValuePts = (baseValue.toIntOrNull() ?: gameType.baseValuePts).coerceAtLeast(0),
                        minLaufende = (minLaufende.toIntOrNull() ?: gameType.minLaufende).coerceAtLeast(0),
                        sortOrder = sortOrder.toIntOrNull() ?: gameType.sortOrder,
                        ramschContraType = ramschContraType,
                        ramschContraBonusPts = (ramschContraBonusPts.toIntOrNull() ?: gameType.ramschContraBonusPts).coerceAtLeast(0),
                        ramschDurchmarschThreshold = (ramschDurchmarschThreshold.toIntOrNull() ?: gameType.ramschDurchmarschThreshold).coerceAtLeast(0),
                        ramschJungfrauEnabled = ramschJungfrauEnabled,
                        ramschJungfrauStacks = ramschJungfrauStacks,
                    ))
                },
                enabled = name.isNotBlank() && validNumbers,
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
    var sortOrder by remember { mutableStateOf("99") }
    var categoryExpanded by remember { mutableStateOf(false) }
    // Ramsch-specific state
    var ramschContraType by remember { mutableStateOf(RamschContraType.NONE) }
    var ramschContraBonusPts by remember { mutableStateOf("0") }
    var ramschDurchmarschThreshold by remember { mutableStateOf("120") }
    var ramschJungfrauEnabled by remember { mutableStateOf(false) }
    var ramschJungfrauStacks by remember { mutableStateOf(false) }
    var ramschContraExpanded by remember { mutableStateOf(false) }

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
                        GameCategory.entries.forEach { cat ->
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
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { sortOrder = it },
                    label = { Text("Reihenfolge") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (category == GameCategory.RAMSCH) {
                    ExposedDropdownMenuBox(expanded = ramschContraExpanded, onExpandedChange = { ramschContraExpanded = it }) {
                        OutlinedTextField(
                            value = ramschContraType.displayName(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Ramsch Contra-Typ") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(ramschContraExpanded) },
                            modifier = Modifier
                                .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = ramschContraExpanded, onDismissRequest = { ramschContraExpanded = false }) {
                            RamschContraType.entries.forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type.displayName()) },
                                    onClick = { ramschContraType = type; ramschContraExpanded = false },
                                )
                            }
                        }
                    }
                    if (ramschContraType == RamschContraType.PERSONAL) {
                        OutlinedTextField(
                            value = ramschContraBonusPts,
                            onValueChange = { ramschContraBonusPts = it },
                            label = { Text("Contra-Bonus (Pt)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = ramschDurchmarschThreshold,
                        onValueChange = { ramschDurchmarschThreshold = it },
                        label = { Text("Durchmarsch-Schwelle (Augen)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SwitchRow("Jungfrau aktiviert", ramschJungfrauEnabled) { ramschJungfrauEnabled = it }
                    if (ramschJungfrauEnabled) {
                        SwitchRow("Jungfrau stapelt (×2^n)", ramschJungfrauStacks) { ramschJungfrauStacks = it }
                    }
                }
            }
        },
        confirmButton = {
            val validNumbers = (baseValue.toIntOrNull()?.let { it >= 0 } == true) &&
                (minLaufende.toIntOrNull()?.let { it >= 0 } == true) &&
                (ramschContraBonusPts.toIntOrNull()?.let { it >= 0 } ?: true)
            Button(
                onClick = {
                    onConfirm(GameType(
                        configId = configId,
                        name = name.trim(),
                        category = category,
                        baseValuePts = (baseValue.toIntOrNull() ?: 50).coerceAtLeast(0),
                        minLaufende = (minLaufende.toIntOrNull() ?: 3).coerceAtLeast(0),
                        isEnabled = true,
                        sortOrder = sortOrder.toIntOrNull() ?: 99,
                        ramschContraType = ramschContraType,
                        ramschContraBonusPts = (ramschContraBonusPts.toIntOrNull() ?: 0).coerceAtLeast(0),
                        ramschDurchmarschThreshold = (ramschDurchmarschThreshold.toIntOrNull() ?: 120).coerceAtLeast(0),
                        ramschJungfrauEnabled = ramschJungfrauEnabled,
                        ramschJungfrauStacks = ramschJungfrauStacks,
                    ))
                },
                enabled = name.isNotBlank() && validNumbers,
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
