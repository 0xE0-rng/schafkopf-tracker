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
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.model.RoundPayment
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.SessionPlayer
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
    var showDeleteDialog by remember { mutableStateOf(false) }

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
            Text("Rundendetails", style = MaterialTheme.typography.titleLarge)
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
                    RoundResult.WIN -> "Gewonnen"
                    RoundResult.WIN_SCHNEIDER -> "Gewonnen (Schneider)"
                    RoundResult.WIN_SCHWARZ -> "Gewonnen (Schwarz)"
                    RoundResult.LOSS -> "Verloren"
                    RoundResult.LOSS_SCHNEIDER -> "Verloren (Schneider)"
                    RoundResult.LOSS_SCHWARZ -> "Verloren (Schwarz)"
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

            if (round.appliedModifiers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Multiplikatoren")
                    Text(
                        round.appliedModifiers.joinToString(", ") { it.modifierName },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Wert")
                Text("${round.valuePts} Pt", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
                        "${if (payment.amountPts >= 0) "+" else ""}${payment.amountPts} Pt",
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
                Text("Runde löschen")
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Runde löschen?") },
            text = { Text("Diese Runde wird unwiderruflich gelöscht und die Punkte zurückgesetzt.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            // Reverse payments
                            val paysToReverse = roundSummary.payments
                            for (payment in paysToReverse) {
                                sessionRepository.updatePlayerBalance(
                                    sessionId = round.sessionId,
                                    playerId = payment.playerId,
                                    deltaPts = -payment.amountPts,
                                )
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
