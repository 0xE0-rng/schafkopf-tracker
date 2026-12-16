package eu.neondrift.schafkopf.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.neondrift.schafkopf.platform.DeviceSyncState
import eu.neondrift.schafkopf.platform.rememberDeviceSyncFactory
import eu.neondrift.schafkopf.platform.rememberQrScanner
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import eu.neondrift.schafkopf.ui.viewmodel.SyncRole
import eu.neondrift.schafkopf.ui.viewmodel.SyncViewModel
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncScreen(onBack: () -> Unit) {
    val viewModel = koinViewModel<SyncViewModel>()
    val state by viewModel.state.collectAsState()
    val factory = rememberDeviceSyncFactory()
    val clipboard = LocalClipboardManager.current

    var remoteCodeDraft by remember { mutableStateOf("") }
    // Scanning a valid code submits it directly — no manual "Verbinden" tap needed
    val scanQr = rememberQrScanner { scanned ->
        remoteCodeDraft = scanned
        viewModel.submitRemoteCode(scanned)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Geräte-Sync") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            if (factory == null) {
                Text(
                    "Geräte-Sync ist auf dieser Plattform nicht verfügbar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }

            when {
                state.finished -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Sync abgeschlossen", fontWeight = FontWeight.Bold)
                            Text("${state.sentSessions ?: 0} Sessions gesendet")
                            Text("${state.importedSessions ?: 0} Sessions importiert")
                            val skipped = state.skippedSessions ?: 0
                            if (skipped > 0) {
                                Text(
                                    "$skipped übersprungen (bereits vorhanden oder ohne Spiele)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Fertig") }
                }

                state.role == SyncRole.NONE -> {
                    Text(
                        "Überträgt abgeschlossene Sessions zwischen zwei Geräten — direkt, ohne Server. " +
                            "Beide Geräte sollten im selben WLAN sein.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    RoleCard(
                        title = "Sync anbieten",
                        subtitle = "Dieses Gerät erstellt den Einladungs-Code (Gerät A)",
                        onClick = { viewModel.start(SyncRole.HOST, factory) },
                    )
                    RoleCard(
                        title = "Sync beitreten",
                        subtitle = "Code von Gerät A eingeben (Gerät B)",
                        onClick = { viewModel.start(SyncRole.GUEST, factory) },
                    )
                }

                state.connectionState == DeviceSyncState.CONNECTED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(Modifier.height(24.dp))
                        Text("Verbunden — Sessions werden übertragen…")
                    }
                }

                else -> {
                    val isHost = state.role == SyncRole.HOST

                    // Step 1: own code (host: offer; guest: answer after pasting the offer)
                    state.localCode?.let { code ->
                        Text(
                            if (isHost) "1. Diesen Code an Gerät B senden:"
                            else "2. Diesen Antwort-Code an Gerät A senden:",
                            fontWeight = FontWeight.Bold,
                        )
                        // QR for scanning with the other device; text code as fallback
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .background(Color.White, MaterialTheme.shapes.medium)
                                .padding(12.dp),
                        ) {
                            Image(
                                painter = rememberQrCodePainter(code),
                                contentDescription = "Sync-Code als QR",
                                modifier = Modifier.size(240.dp),
                            )
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                code,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 4,
                            )
                        }
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(code)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Code kopieren") }
                    }

                    if (state.busy) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(Modifier.height(24.dp))
                            Text(if (isHost) "Code wird erstellt…" else "Verbindung wird aufgebaut…")
                        }
                    }

                    // Step 2: paste the other device's code
                    val showRemoteInput = when {
                        isHost -> state.localCode != null && !state.answerSubmitted
                        else -> state.localCode == null
                    }
                    if (isHost && state.answerSubmitted && !state.busy) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(Modifier.height(24.dp))
                            Text("Verbindung wird aufgebaut…")
                        }
                    }
                    if (showRemoteInput && !state.busy) {
                        Text(
                            if (isHost) "2. Antwort-Code von Gerät B eingeben:"
                            else "1. Code von Gerät A eingeben:",
                            fontWeight = FontWeight.Bold,
                        )
                        scanQr?.let { launchScanner ->
                            Button(
                                onClick = launchScanner,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("QR-Code scannen") }
                            Text(
                                "…oder Code einfügen:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedTextField(
                            value = remoteCodeDraft,
                            onValueChange = { remoteCodeDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("SKS1:…") },
                            minLines = 3,
                            maxLines = 6,
                        )
                        Button(
                            onClick = { viewModel.submitRemoteCode(remoteCodeDraft.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = remoteCodeDraft.isNotBlank(),
                        ) { Text("Verbinden") }
                    }

                    if (isHost && state.localCode != null && !state.busy &&
                        state.connectionState == DeviceSyncState.CONNECTING && remoteCodeDraft.isBlank()
                    ) {
                        Text(
                            "Warte auf den Antwort-Code von Gerät B…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            state.error?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }

            if (state.connectionState == DeviceSyncState.FAILED) {
                Text(
                    "Verbindung fehlgeschlagen. Beide Geräte ins selbe WLAN bringen und erneut versuchen.",
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.role != SyncRole.NONE && !state.finished &&
                (state.error != null || state.connectionState == DeviceSyncState.FAILED || state.connectionState == DeviceSyncState.CLOSED)
            ) {
                OutlinedButton(
                    onClick = {
                        remoteCodeDraft = ""
                        viewModel.reset()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Neu starten") }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RoleCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
