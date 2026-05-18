package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.domain.model.SessionStatus
import eu.neondrift.schafkopf.ui.LocalDisplayInCents
import eu.neondrift.schafkopf.ui.formatPts
import eu.neondrift.schafkopf.ui.viewmodel.SessionListViewModel
import eu.neondrift.schafkopf.ui.viewmodel.SessionSummary
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionListScreen(
    onSessionClick: (Long) -> Unit,
) {
    val viewModel = koinViewModel<SessionListViewModel>()
    val state by viewModel.state.collectAsState()
    var showCreateSheet by remember { mutableStateOf(false) }
    var editSessionId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Schafkopf") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateSheet = true }) {
                Icon(Icons.Default.Add, contentDescription = "Neue Session")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.activeSessions.isNotEmpty()) {
                item {
                    Text(
                        "Aktiv",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(state.activeSessions) { summary ->
                    SessionCard(
                        summary = summary,
                        onClick = { onSessionClick(summary.session.id) },
                        onLongClick = { editSessionId = summary.session.id },
                    )
                }
            }
            if (state.finishedSessions.isNotEmpty()) {
                item {
                    Text(
                        "Beendet",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(state.finishedSessions) { summary ->
                    SessionCard(
                        summary = summary,
                        onClick = { onSessionClick(summary.session.id) },
                        onLongClick = { editSessionId = summary.session.id },
                    )
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (showCreateSheet) {
        CreateSessionSheet(
            viewModel = viewModel,
            onDismiss = { showCreateSheet = false },
        )
    }

    editSessionId?.let { sessionId ->
        SessionEditSheet(
            sessionId = sessionId,
            onDismiss = { editSessionId = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionCard(
    summary: SessionSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val session = summary.session
    val players = summary.players

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(session.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val statusColor = if (session.status == SessionStatus.ACTIVE)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.outline
                SuggestionChip(
                    onClick = {},
                    label = { Text(if (session.status == SessionStatus.ACTIVE) "Aktiv" else "Beendet") },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = statusColor.copy(alpha = 0.12f),
                        labelColor = statusColor,
                    ),
                )
            }
            val date = session.startedAt.toLocalDateTime(TimeZone.currentSystemDefault())
            Text(
                "${date.dayOfMonth}.${date.monthNumber}.${date.year}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            val displayInCents = LocalDisplayInCents.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                players.forEach { player ->
                    val balanceColor = if (player.balancePts >= 0)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.error
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(player.playerName, style = MaterialTheme.typography.labelSmall)
                        Text(
                            formatPts(player.balancePts, displayInCents),
                            style = MaterialTheme.typography.labelSmall,
                            color = balanceColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
    }
}
