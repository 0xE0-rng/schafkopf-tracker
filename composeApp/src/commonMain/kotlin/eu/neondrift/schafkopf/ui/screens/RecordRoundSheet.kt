package eu.neondrift.schafkopf.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.Modifier as SchafkopfModifier
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.ui.LocalDisplayInCents
import eu.neondrift.schafkopf.ui.formatPts
import eu.neondrift.schafkopf.ui.viewmodel.RecordRoundStep
import eu.neondrift.schafkopf.ui.viewmodel.RecordRoundViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordRoundSheet(
    sessionId: Long,
    onDismiss: () -> Unit,
) {
    val viewModel = koinViewModel<RecordRoundViewModel>(parameters = { parametersOf(sessionId) })
    val state by viewModel.state.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        viewModel.reset()
        viewModel.state.collect { s ->
            if (s.isSaved) onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val stepLabel = when (state.step) {
                    RecordRoundStep.GameTypeStep -> "Spieltyp"
                    is RecordRoundStep.SittingOutStep -> "Aussitzender"
                    RecordRoundStep.DeclarerStep -> "Ansager"
                    RecordRoundStep.ResultStep -> "Ergebnis"
                    RecordRoundStep.RamschResultStep -> "Ramsch-Ergebnis"
                }
                Text(stepLabel, style = MaterialTheme.typography.titleLarge)
                Row {
                    if (state.step != RecordRoundStep.GameTypeStep) {
                        TextButton(onClick = viewModel::goBack) { Text("Zurück") }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Abbrechen")
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            AnimatedContent(targetState = state.step) { step ->
                when (step) {
                    RecordRoundStep.GameTypeStep -> GameTypeStepContent(
                        gameTypes = state.gameTypes,
                        onSelect = viewModel::selectGameType,
                    )
                    is RecordRoundStep.SittingOutStep -> SittingOutStepContent(
                        players = state.activePlayers,
                        suggestedId = step.suggestedId,
                        selectedId = state.sittingOutPlayerId,
                        onSelect = viewModel::selectSittingOut,
                    )
                    RecordRoundStep.DeclarerStep -> DeclarerStepContent(
                        players = state.playingPlayers,
                        declarerId = state.declarerId,
                        partnerId = state.partnerId,
                        gameType = state.selectedGameType,
                        onSelectDeclarer = viewModel::selectDeclarer,
                        onSelectPartner = viewModel::selectPartner,
                    )
                    RecordRoundStep.ResultStep -> ResultStepContent(
                        players = state.playingPlayers,
                        result = state.result,
                        laufende = state.laufende,
                        modifiers = state.modifiers,
                        appliedModifierIds = state.appliedModifierIds,
                        minLaufende = state.selectedGameType?.minLaufende ?: 3,
                        previewValuePts = state.previewValuePts,
                        onSelectResult = viewModel::selectResult,
                        onSetLaufende = viewModel::setLaufende,
                        onToggleModifier = viewModel::toggleModifier,
                        onConfirm = viewModel::confirm,
                    )
                    RecordRoundStep.RamschResultStep -> RamschResultStepContent(
                        players = state.playingPlayers,
                        loserId = state.ramschLoserId,
                        isDurchmarsch = state.isDurchmarsch,
                        contraPlayerIds = state.ramschContraPlayerIds,
                        jungfrauPlayerIds = state.ramschJungfrauPlayerIds,
                        klopfenPlayerIds = state.ramschKlopfenPlayerIds,
                        jungfrauEnabled = state.config?.ramschJungfrauEnabled ?: false,
                        contraType = state.config?.ramschContraType?.name ?: "NONE",
                        previewValuePts = state.previewValuePts,
                        onSetLoser = viewModel::setRamschLoser,
                        onToggleDurchmarsch = viewModel::toggleDurchmarsch,
                        onToggleContra = viewModel::toggleRamschContra,
                        onToggleJungfrau = viewModel::toggleRamschJungfrau,
                        onToggleKlopfen = viewModel::toggleRamschKlopfen,
                        onConfirm = viewModel::confirm,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameTypeStepContent(
    gameTypes: List<GameType>,
    onSelect: (GameType) -> Unit,
) {
    val displayInCents = LocalDisplayInCents.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 2,
    ) {
        gameTypes.forEach { gt ->
            Card(
                modifier = Modifier.weight(1f),
                onClick = { onSelect(gt) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(gt.name, fontWeight = FontWeight.Bold)
                    Text(
                        formatPts(gt.baseValuePts, displayInCents, signed = false),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SittingOutStepContent(
    players: List<SessionPlayer>,
    suggestedId: Long?,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    val currentId = selectedId ?: suggestedId
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val selected = players.find { it.playerId == currentId }
        if (selected != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Sitzt aus:", style = MaterialTheme.typography.labelMedium)
                    Text(selected.playerName, style = MaterialTheme.typography.headlineSmall)
                }
            }
            Button(
                onClick = { onSelect(selected.playerId) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Weiter mit ${selected.playerName}")
            }
        }
        Text("Ändern:", style = MaterialTheme.typography.labelMedium)
        players.forEach { player ->
            OutlinedButton(
                onClick = { onSelect(player.playerId) },
                modifier = Modifier.fillMaxWidth(),
                colors = if (player.playerId == currentId)
                    ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                else
                    ButtonDefaults.outlinedButtonColors(),
            ) {
                Text(player.playerName)
            }
        }
    }
}

@Composable
private fun DeclarerStepContent(
    players: List<SessionPlayer>,
    declarerId: Long?,
    partnerId: Long?,
    gameType: GameType?,
    onSelectDeclarer: (Long) -> Unit,
    onSelectPartner: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val isSauspiel = gameType?.category == GameCategory.SAUSPIEL

        if (declarerId == null) {
            Text("Ansager wählen:", style = MaterialTheme.typography.labelMedium)
        } else if (isSauspiel) {
            Text("Partner wählen:", style = MaterialTheme.typography.labelMedium)
        }

        players.forEach { player ->
            val isSelected = player.playerId == declarerId || player.playerId == partnerId
            val isDisabled = isSauspiel && declarerId != null && player.playerId == declarerId

            Button(
                onClick = {
                    if (!isSauspiel || declarerId == null) {
                        onSelectDeclarer(player.playerId)
                    } else if (player.playerId != declarerId) {
                        onSelectPartner(player.playerId)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isDisabled,
                colors = if (isSelected)
                    ButtonDefaults.buttonColors()
                else
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(player.playerName)
                    if (player.playerId == declarerId) Text("(Ansager)", style = MaterialTheme.typography.bodySmall)
                    if (player.playerId == partnerId) Text("(Partner)", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ResultStepContent(
    players: List<SessionPlayer>,
    result: RoundResult?,
    laufende: Int,
    modifiers: List<SchafkopfModifier>,
    appliedModifierIds: Set<Long>,
    minLaufende: Int,
    previewValuePts: Int,
    onSelectResult: (RoundResult) -> Unit,
    onSetLaufende: (Int) -> Unit,
    onToggleModifier: (Long) -> Unit,
    onConfirm: () -> Unit,
) {
    val displayInCents = LocalDisplayInCents.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Win/Loss
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = result == RoundResult.WIN || result == RoundResult.WIN_SCHNEIDER || result == RoundResult.WIN_SCHWARZ,
                onClick = { onSelectResult(RoundResult.WIN) },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
            ) { Text("Gewonnen") }
            SegmentedButton(
                selected = result == RoundResult.LOSS || result == RoundResult.LOSS_SCHNEIDER || result == RoundResult.LOSS_SCHWARZ,
                onClick = { onSelectResult(RoundResult.LOSS) },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
            ) { Text("Verloren") }
        }

        // All chips: Schneider, Schwarz, then all modifiers (always + overflow)
        if (result != null) {
            val isWin = result == RoundResult.WIN || result == RoundResult.WIN_SCHNEIDER || result == RoundResult.WIN_SCHWARZ
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = result == (if (isWin) RoundResult.WIN_SCHNEIDER else RoundResult.LOSS_SCHNEIDER) ||
                        result == (if (isWin) RoundResult.WIN_SCHWARZ else RoundResult.LOSS_SCHWARZ),
                    onClick = {
                        val next = when (result) {
                            RoundResult.WIN -> RoundResult.WIN_SCHNEIDER
                            RoundResult.WIN_SCHNEIDER -> RoundResult.WIN
                            RoundResult.WIN_SCHWARZ -> RoundResult.WIN_SCHNEIDER
                            RoundResult.LOSS -> RoundResult.LOSS_SCHNEIDER
                            RoundResult.LOSS_SCHNEIDER -> RoundResult.LOSS
                            RoundResult.LOSS_SCHWARZ -> RoundResult.LOSS_SCHNEIDER
                        }
                        onSelectResult(next)
                    },
                    label = { Text("Schneider") },
                )
                FilterChip(
                    selected = result == (if (isWin) RoundResult.WIN_SCHWARZ else RoundResult.LOSS_SCHWARZ),
                    onClick = {
                        val next = when (result) {
                            RoundResult.WIN, RoundResult.WIN_SCHNEIDER -> RoundResult.WIN_SCHWARZ
                            RoundResult.WIN_SCHWARZ -> RoundResult.WIN
                            RoundResult.LOSS, RoundResult.LOSS_SCHNEIDER -> RoundResult.LOSS_SCHWARZ
                            RoundResult.LOSS_SCHWARZ -> RoundResult.LOSS
                        }
                        onSelectResult(next)
                    },
                    label = { Text("Schwarz") },
                )
                modifiers.forEach { mod ->
                    val requirementMet = mod.requiresModifierId == null || mod.requiresModifierId in appliedModifierIds
                    FilterChip(
                        selected = mod.id in appliedModifierIds,
                        onClick = { if (requirementMet) onToggleModifier(mod.id) },
                        enabled = requirementMet,
                        label = { Text(if (mod.icon.isNotEmpty()) "${mod.icon} ${mod.name}" else mod.name) },
                    )
                }
            }
        }

        // Laufende
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Laufende (mind. $minLaufende)")
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSetLaufende(laufende - 1) }) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "-")
                }
                Text("$laufende", modifier = Modifier.padding(horizontal = 8.dp))
                IconButton(onClick = { onSetLaufende(laufende + 1) }) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "+")
                }
            }
        }

        // Value preview
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Box(modifier = Modifier.padding(12.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "${formatPts(previewValuePts, displayInCents, signed = false)} pro Spieler",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Button(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            enabled = result != null,
        ) {
            Text("Aufzeichnen")
        }
    }
}

@Composable
private fun RamschResultStepContent(
    players: List<SessionPlayer>,
    loserId: Long?,
    isDurchmarsch: Boolean,
    contraPlayerIds: Set<Long>,
    jungfrauPlayerIds: Set<Long>,
    klopfenPlayerIds: Set<Long>,
    jungfrauEnabled: Boolean,
    contraType: String,
    previewValuePts: Int,
    onSetLoser: (Long) -> Unit,
    onToggleDurchmarsch: () -> Unit,
    onToggleContra: (Long) -> Unit,
    onToggleJungfrau: (Long) -> Unit,
    onToggleKlopfen: (Long) -> Unit,
    onConfirm: () -> Unit,
) {
    val displayInCents = LocalDisplayInCents.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Durchmarsch")
            Switch(checked = isDurchmarsch, onCheckedChange = { onToggleDurchmarsch() })
        }

        val loserLabel = if (isDurchmarsch) "Gewinner" else "Verlierer"
        players.forEach { player ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(player.playerName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                FilterChip(
                    selected = player.playerId == loserId,
                    onClick = { onSetLoser(player.playerId) },
                    label = { Text(loserLabel) },
                )
                FilterChip(
                    selected = player.playerId in klopfenPlayerIds,
                    onClick = { onToggleKlopfen(player.playerId) },
                    label = { Text("🤜 Klopfen") },
                )
                if (jungfrauEnabled) {
                    FilterChip(
                        selected = player.playerId in jungfrauPlayerIds,
                        onClick = { onToggleJungfrau(player.playerId) },
                        label = { Text("Jungfrau") },
                    )
                }
                if (contraType != "NONE") {
                    FilterChip(
                        selected = player.playerId in contraPlayerIds,
                        onClick = { onToggleContra(player.playerId) },
                        label = { Text("Contra") },
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Box(modifier = Modifier.padding(12.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    formatPts(previewValuePts, displayInCents, signed = false),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Button(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            enabled = loserId != null,
        ) {
            Text("Aufzeichnen")
        }
    }
}
