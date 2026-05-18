package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.domain.SessionPlayerStats
import eu.neondrift.schafkopf.domain.computeSessionPlayerStats
import eu.neondrift.schafkopf.ui.LocalDisplayInCents
import eu.neondrift.schafkopf.ui.formatPts
import eu.neondrift.schafkopf.ui.viewmodel.RoundSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSessionStatsSheet(
    playerName: String,
    playerId: Long,
    sessionBalancePts: Int,
    rounds: List<RoundSummary>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val displayInCents = LocalDisplayInCents.current

    val playerAmounts = rounds.flatMap { rs ->
        rs.payments.filter { it.playerId == playerId }.map { it.amountPts }
    }
    val stats = computeSessionPlayerStats(playerAmounts)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(playerName, style = MaterialTheme.typography.titleLarge)
            HorizontalDivider()

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val balanceColor = if (sessionBalancePts >= 0)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.error
                    Text("Session-Stand", style = MaterialTheme.typography.labelMedium)
                    Text(
                        formatPts(sessionBalancePts, displayInCents),
                        style = MaterialTheme.typography.headlineMedium,
                        color = balanceColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Statistik", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))

                    StatRow("Spiele gespielt", "${stats.roundsPlayed}")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    val winRate = if (stats.roundsPlayed > 0) stats.wins * 100 / stats.roundsPlayed else 0
                    StatRow("Gewonnen", "${stats.wins} (${winRate}%)")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    StatRow("Verloren", "${stats.losses}")

                    if (stats.bestGamePts != null || stats.worstGamePts != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        stats.bestGamePts?.let { best ->
                            StatRow(
                                "Bestes Spiel",
                                formatPts(best, displayInCents),
                                valueColor = if (best >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                        stats.worstGamePts?.let { worst ->
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            StatRow(
                                "Schlechtestes Spiel",
                                formatPts(worst, displayInCents),
                                valueColor = if (worst >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
