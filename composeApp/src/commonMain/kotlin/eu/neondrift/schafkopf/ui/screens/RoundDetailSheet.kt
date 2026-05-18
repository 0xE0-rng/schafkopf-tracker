package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.model.RoundPayment
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.ui.LocalDisplayInCents
import eu.neondrift.schafkopf.ui.formatPts
import eu.neondrift.schafkopf.ui.viewmodel.RoundSummary
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoundDetailSheet(
    roundSummary: RoundSummary,
    players: List<SessionPlayer>,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val roundRepository = koinInject<RoundRepository>()
    val sessionRepository = koinInject<SessionRepository>()
    val playerRepository = koinInject<PlayerRepository>()
    var showDeleteDialog by remember { mutableStateOf(false) }
    val displayInCents = LocalDisplayInCents.current

    val round = roundSummary.round
    val payments = roundSummary.payments

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Spieldetails", style = MaterialTheme.typography.titleLarge)
            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Spieltyp")
                Text(round.gameTypeName, fontWeight = FontWeight.Bold)
            }

            val declarer = players.find { it.playerId == round.declarerId }
            if (declarer != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Ansager")
                    Text(declarer.playerName, fontWeight = FontWeight.Bold)
                }
            }

            val partner = players.find { it.playerId == round.partnerId }
            if (partner != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Partner")
                    Text(partner.playerName, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Ergebnis")
                val resultText = when (round.result) {
                    RoundResult.WIN, RoundResult.WIN_SCHNEIDER, RoundResult.WIN_SCHWARZ -> "Gewonnen"
                    RoundResult.LOSS, RoundResult.LOSS_SCHNEIDER, RoundResult.LOSS_SCHWARZ -> "Verloren"
                }
                Text(resultText, fontWeight = FontWeight.Bold)
            }

            if (round.laufende > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Laufende")
                    Text("${round.laufende}", fontWeight = FontWeight.Bold)
                }
            }

            val displayModifiers = round.appliedModifiers.filter {
                it.effectType != eu.neondrift.schafkopf.domain.model.ModifierEffectType.ADD_LAUFENDE
            }
            if (displayModifiers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Modifikatoren")
                    Text(
                        displayModifiers.joinToString(", ") {
                            if (it.modifierIcon.isNotEmpty()) "${it.modifierIcon} ${it.modifierName}" else it.modifierName
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Wert")
                Text(
                    formatPts(round.valuePts, displayInCents, signed = false),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            HorizontalDivider()
            Text("Zahlungen", style = MaterialTheme.typography.titleSmall)

            payments.forEach { payment ->
                val player = players.find { it.playerId == payment.playerId }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(player?.playerName ?: "Unbekannt")
                    val color = if (payment.amountPts >= 0)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.error
                    Text(
                        formatPts(payment.amountPts, displayInCents),
                        color = color,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Spiel löschen")
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Spiel löschen?") },
            text = { Text("Dieses Spiel wird unwiderruflich gelöscht und die Punkte zurückgesetzt.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val paysToReverse = roundSummary.payments
                            for (payment in paysToReverse) {
                                sessionRepository.reversePlayerBalance(
                                    sessionId = round.sessionId,
                                    playerId = payment.playerId,
                                    deltaPts = -payment.amountPts,
                                )
                                playerRepository.updateBalance(payment.playerId, -payment.amountPts)
                            }
                            roundRepository.delete(round.id)
                            showDeleteDialog = false
                            onDelete()
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Abbrechen") }
            },
        )
    }
}
