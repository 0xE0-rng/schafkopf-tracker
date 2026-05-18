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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.data.DefaultRuleset
import eu.neondrift.schafkopf.data.repository.ModifierRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.domain.model.GameConfig
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesetListScreen(
    onRulesetClick: (Long) -> Unit,
    onBack: () -> Unit = {},
) {
    val rulesetRepository = koinInject<RulesetRepository>()
    val modifierRepository = koinInject<ModifierRepository>()
    val scope = rememberCoroutineScope()
    val configs by rulesetRepository.observeAll()
        .collectAsState(emptyList())

    var deleteCandidate by remember { mutableStateOf<GameConfig?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Regelsätze") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    scope.launch {
                        val defaultConfig = rulesetRepository.getDefault()
                        val newConfig = (defaultConfig ?: DefaultRuleset.config).copy(
                            id = 0,
                            name = "Neuer Regelsatz",
                            isDefault = false,
                        )
                        val newId = rulesetRepository.insert(newConfig)
                        val sourceId = defaultConfig?.id
                        if (sourceId != null) {
                            rulesetRepository.getGameTypes(sourceId).forEach { gt ->
                                rulesetRepository.insertGameType(gt.copy(id = 0, configId = newId))
                            }
                            modifierRepository.getByConfig(sourceId).forEach { m ->
                                modifierRepository.insert(m.copy(id = 0, configId = newId))
                            }
                        } else {
                            DefaultRuleset.gameTypes(newId).forEach { rulesetRepository.insertGameType(it) }
                            DefaultRuleset.modifiers(newId).forEach { modifierRepository.insert(it) }
                        }
                        onRulesetClick(newId)
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Neuer Regelsatz")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            items(configs) { config ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRulesetClick(config.id) }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(config.name, fontWeight = FontWeight.Medium)
                        if (config.isDefault) {
                            SuggestionChip(
                                onClick = {},
                                label = { Text("Standard") },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            )
                        }
                    }
                    if (!config.isDefault) {
                        IconButton(onClick = { deleteCandidate = config }) {
                            Icon(Icons.Default.Delete, contentDescription = "Löschen", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                HorizontalDivider()
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    deleteCandidate?.let { config ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Regelsatz löschen?") },
            text = { Text("\"${config.name}\" wird gelöscht.") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { rulesetRepository.delete(config.id) }
                    deleteCandidate = null
                }) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Abbrechen") }
            },
        )
    }
}
