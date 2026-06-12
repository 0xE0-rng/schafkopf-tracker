package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.neondrift.schafkopf.domain.SessionPlayerStats
import eu.neondrift.schafkopf.domain.computeSessionPlayerStats
import eu.neondrift.schafkopf.domain.cumulativePointsNewestFirst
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

    // Cumulative score over rounds (includes only rounds where this player participated).
    // state.rounds is newest-first; the chart needs chronological order.
    val cumulativePoints = cumulativePointsNewestFirst(
        rounds.map { rs -> rs.payments.find { it.playerId == playerId }?.amountPts }
    )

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
                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    Text("Session-Stand", style = MaterialTheme.typography.labelMedium)
                    Text(
                        formatPts(sessionBalancePts, displayInCents),
                        style = MaterialTheme.typography.headlineMedium,
                        color = balanceColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (cumulativePoints.size >= 2) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Verlauf", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(8.dp))
                        ScoreDevelopmentChart(
                            cumulativePoints = cumulativePoints,
                            displayInCents = displayInCents,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            errorColor = MaterialTheme.colorScheme.error,
                            outlineColor = MaterialTheme.colorScheme.outline,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                        )
                    }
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
private fun ScoreDevelopmentChart(
    cumulativePoints: List<Int>,
    displayInCents: Boolean,
    primaryColor: Color,
    errorColor: Color,
    outlineColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 9.sp, color = labelColor)
    val positiveStyle = TextStyle(fontSize = 9.sp, color = primaryColor)
    val negativeStyle = TextStyle(fontSize = 9.sp, color = errorColor)
    val neutralStyle = TextStyle(fontSize = 9.sp, color = outlineColor)

    val n = cumulativePoints.size
    val maxVal = cumulativePoints.max()
    val minVal = cumulativePoints.min()

    val yTicks = buildList {
        add(maxVal)
        if (minVal < 0 && maxVal > 0) add(0)
        if (minVal != maxVal) add(minVal)
    }
    val measuredYLabels = yTicks.map { tick ->
        val label = if (displayInCents) "${tick}ct" else "${tick}Pt"
        val style = when {
            tick > 0 -> positiveStyle
            tick < 0 -> negativeStyle
            else -> neutralStyle
        }
        textMeasurer.measure(label, style)
    }
    val xTickCount = minOf(5, n)
    val xIndices = (0 until xTickCount).map { i ->
        if (xTickCount == 1) 0 else (i * (n - 1) / (xTickCount - 1))
    }.distinct()
    val measuredXLabels = xIndices.map { idx -> textMeasurer.measure("${idx + 1}", labelStyle) }

    Canvas(modifier = modifier) {
        val range = maxOf(maxVal - minVal, 1).toFloat()

        val leftPad = 48.dp.toPx()
        val rightPad = 8.dp.toPx()
        val topPad = 12.dp.toPx()
        val botPad = 22.dp.toPx()
        val chartW = size.width - leftPad - rightPad
        val chartH = size.height - topPad - botPad

        fun xAt(i: Int) = leftPad + i.toFloat() / (n - 1) * chartW
        fun yAt(v: Int) = topPad + chartH - (v - minVal) / range * chartH

        if (minVal < 0 && maxVal > 0) {
            val y0 = yAt(0)
            drawLine(
                color = outlineColor.copy(alpha = 0.5f),
                start = Offset(leftPad, y0),
                end = Offset(size.width - rightPad, y0),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
            )
        }

        val path = Path()
        cumulativePoints.forEachIndexed { i, v ->
            if (i == 0) path.moveTo(xAt(i), yAt(v)) else path.lineTo(xAt(i), yAt(v))
        }
        val lineColor = if (cumulativePoints.last() >= 0) primaryColor else errorColor
        drawPath(
            path, lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        cumulativePoints.forEachIndexed { i, v ->
            drawCircle(lineColor, 3.dp.toPx(), Offset(xAt(i), yAt(v)))
        }

        yTicks.forEachIndexed { idx, tick ->
            val y = yAt(tick)
            val measured = measuredYLabels[idx]
            drawLine(
                color = outlineColor.copy(alpha = 0.35f),
                start = Offset(leftPad - 4.dp.toPx(), y),
                end = Offset(leftPad, y),
                strokeWidth = 1.dp.toPx(),
            )
            drawText(
                measured,
                topLeft = Offset(leftPad - 6.dp.toPx() - measured.size.width, y - measured.size.height / 2f),
            )
        }

        val yBase = topPad + chartH
        xIndices.forEachIndexed { idx, roundIdx ->
            val x = xAt(roundIdx)
            val measured = measuredXLabels[idx]
            drawLine(
                color = outlineColor.copy(alpha = 0.35f),
                start = Offset(x, yBase),
                end = Offset(x, yBase + 4.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )
            drawText(
                measured,
                topLeft = Offset(x - measured.size.width / 2f, yBase + 6.dp.toPx()),
            )
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: Color = Color.Unspecified,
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
