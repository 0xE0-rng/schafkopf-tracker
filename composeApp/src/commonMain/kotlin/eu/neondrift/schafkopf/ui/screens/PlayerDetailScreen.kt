package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.ui.LocalDisplayInCents
import eu.neondrift.schafkopf.ui.formatPts
import eu.neondrift.schafkopf.ui.viewmodel.PlayerDetailViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerDetailScreen(
    playerId: Long,
    onBack: () -> Unit,
) {
    val viewModel = koinViewModel<PlayerDetailViewModel>(parameters = { parametersOf(playerId) })
    val state by viewModel.state.collectAsState()
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.player?.name ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        renameDraft = state.player?.name ?: ""
                        showRenameDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Umbenennen")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Balance card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val balance = state.player?.totalBalancePts ?: 0
                        val balanceColor = if (balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        val displayInCents = LocalDisplayInCents.current
                        Text("Gesamtstand", style = MaterialTheme.typography.labelMedium)
                        Text(
                            formatPts(balance, displayInCents),
                            style = MaterialTheme.typography.headlineMedium,
                            color = balanceColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Graph card
            if (state.balanceHistory.size >= 2) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Verlauf", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(12.dp))
                            BalanceGraph(
                                balanceHistory = state.balanceHistory,
                                positiveColor = MaterialTheme.colorScheme.primary,
                                negativeColor = MaterialTheme.colorScheme.error,
                                zeroLineColor = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                            )
                        }
                    }
                }
            }

            // Stats card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Statistik", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))

                        StatRow("Sessions gespielt", "${state.sessionCount}")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        StatRow("Spiele gespielt", "${state.roundCount}")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        val winRate = if (state.roundCount > 0)
                            (state.winCount * 100 / state.roundCount).toInt()
                        else 0
                        StatRow("Gewonnen", "${state.winCount} (${winRate}%)")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        StatRow("Verloren", "${state.lossCount}")

                        if (state.bestGame != null || state.worstGame != null) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            val displayInCents = LocalDisplayInCents.current
                            state.bestGame?.let { best ->
                                StatRow(
                                    "Bestes Spiel",
                                    formatPts(best.toInt(), displayInCents),
                                    valueColor = MaterialTheme.colorScheme.primary,
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            state.worstGame?.let { worst ->
                                StatRow(
                                    "Schlechtestes Spiel",
                                    formatPts(worst.toInt(), displayInCents),
                                    valueColor = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Spieler umbenennen") },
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
                            viewModel.rename(renameDraft.trim())
                            showRenameDialog = false
                        }
                    },
                    enabled = renameDraft.isNotBlank(),
                ) { Text("Speichern") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Abbrechen") }
            },
        )
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun BalanceGraph(
    balanceHistory: List<Int>,
    positiveColor: Color,
    negativeColor: Color,
    zeroLineColor: Color,
    modifier: Modifier = Modifier,
) {
    if (balanceHistory.size < 2) return

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minVal = balanceHistory.min().toFloat()
        val maxVal = balanceHistory.max().toFloat()
        val range = if (maxVal == minVal) 1f else maxVal - minVal

        val zeroY = h * (maxVal / range).coerceIn(0f, 1f)

        // Dashed zero line
        val dashLen = 8.dp.toPx()
        val gapLen = 4.dp.toPx()
        var x = 0f
        while (x < w) {
            drawLine(
                color = zeroLineColor,
                start = Offset(x, zeroY),
                end = Offset((x + dashLen).coerceAtMost(w), zeroY),
                strokeWidth = 1.dp.toPx(),
            )
            x += dashLen + gapLen
        }

        // Compute pixel points
        val n = balanceHistory.size
        val points = balanceHistory.mapIndexed { i, b ->
            Offset(
                x = i.toFloat() / (n - 1) * w,
                y = h * (maxVal - b) / range,
            )
        }

        // Build path
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }

        val lineColor = if (balanceHistory.last() >= 0) positiveColor else negativeColor
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        // Endpoint dot
        val last = points.last()
        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = last)
    }
}
