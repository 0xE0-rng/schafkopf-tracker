package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.SessionImportService
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.CsvImporter
import eu.neondrift.schafkopf.domain.SyncProtocol
import eu.neondrift.schafkopf.domain.buildSessionCsv
import eu.neondrift.schafkopf.platform.DeviceSyncConnection
import eu.neondrift.schafkopf.platform.DeviceSyncState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

enum class SyncRole { NONE, HOST, GUEST }

data class SyncUiState(
    val role: SyncRole = SyncRole.NONE,
    val localCode: String? = null,
    val connectionState: DeviceSyncState = DeviceSyncState.IDLE,
    val busy: Boolean = false,
    val sentSessions: Int? = null,
    val importedSessions: Int? = null,
    val skippedSessions: Int? = null,
    val error: String? = null,
) {
    val finished: Boolean get() = importedSessions != null
}

/**
 * Bidirectional one-shot sync: once the data channel opens, both devices send
 * all their sessions and import every session they don't already have
 * (matched by name + exact start timestamp).
 */
class SyncViewModel(
    private val sessionRepository: SessionRepository,
    private val roundRepository: RoundRepository,
    private val importService: SessionImportService,
) : ViewModel() {

    private val _state = MutableStateFlow(SyncUiState())
    val state = _state.asStateFlow()

    private var connection: DeviceSyncConnection? = null

    fun start(role: SyncRole, createConnection: () -> DeviceSyncConnection) {
        if (connection != null || role == SyncRole.NONE) return
        _state.update { it.copy(role = role, busy = role == SyncRole.HOST, error = null) }

        val conn = try {
            createConnection()
        } catch (e: Exception) {
            _state.update { it.copy(error = "Sync konnte nicht gestartet werden: ${e.message}") }
            return
        }
        connection = conn

        viewModelScope.launch {
            conn.state.collect { s ->
                _state.update { it.copy(connectionState = s) }
                if (s == DeviceSyncState.CONNECTED) exchange(conn)
            }
        }

        if (role == SyncRole.HOST) {
            viewModelScope.launch {
                try {
                    val offer = conn.createOffer()
                    _state.update { it.copy(localCode = offer, busy = false) }
                } catch (e: Exception) {
                    _state.update { it.copy(error = "Code konnte nicht erstellt werden: ${e.message}", busy = false) }
                }
            }
        }
    }

    /** Host: the guest's answer code. Guest: the host's offer code. */
    fun submitRemoteCode(code: String) {
        val conn = connection ?: return
        if (code.isBlank()) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                when (_state.value.role) {
                    SyncRole.HOST -> {
                        conn.acceptAnswer(code)
                        _state.update { it.copy(busy = false) }
                    }
                    SyncRole.GUEST -> {
                        val answer = conn.acceptOffer(code)
                        _state.update { it.copy(localCode = answer, busy = false) }
                    }
                    SyncRole.NONE -> {}
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Ungültiger Code: ${e.message}", busy = false) }
            }
        }
    }

    private suspend fun exchange(conn: DeviceSyncConnection) {
        try {
            val payload = buildPayload()
            conn.send(payload.first)
            _state.update { it.copy(sentSessions = payload.second) }

            val received = conn.incoming.first()
            val (imported, skipped) = importPayload(received)
            _state.update { it.copy(importedSessions = imported, skippedSessions = skipped) }
        } catch (e: Exception) {
            _state.update { it.copy(error = "Sync fehlgeschlagen: ${e.message}") }
        }
    }

    private suspend fun buildPayload(): Pair<String, Int> {
        val sessions = sessionRepository.getAll()
        val syncSessions = sessions.map { session ->
            val players = sessionRepository.getAllPlayers(session.id)
            val rounds = roundRepository.observeBySession(session.id).first()
            val withPayments = rounds.map { it to roundRepository.getPayments(it.id) }
            SyncProtocol.SyncSession(
                name = session.name,
                startedAtMillis = session.startedAt.toEpochMilliseconds(),
                endedAtMillis = session.endedAt?.toEpochMilliseconds(),
                csv = buildSessionCsv(players, withPayments),
            )
        }
        return SyncProtocol.encode(syncSessions) to syncSessions.size
    }

    /** @return imported count to skipped count */
    private suspend fun importPayload(text: String): Pair<Int, Int> {
        val sessions = SyncProtocol.decode(text)
            ?: error("Antwort des anderen Geräts nicht lesbar")
        val existing = sessionRepository.getAll()
        var imported = 0
        var skipped = 0
        for (s in sessions) {
            val isDuplicate = existing.any {
                it.name == s.name && it.startedAt.toEpochMilliseconds() == s.startedAtMillis
            }
            val parsed = if (isDuplicate) null else CsvImporter.parse(s.csv)
            if (parsed == null) {
                skipped++
                continue
            }
            val sessionId = importService.import(
                parsed = parsed,
                sessionName = s.name,
                startedAt = Instant.fromEpochMilliseconds(s.startedAtMillis),
                endedAt = s.endedAtMillis?.let { Instant.fromEpochMilliseconds(it) } ?: Clock.System.now(),
            )
            if (sessionId != null) imported++ else skipped++
        }
        return imported to skipped
    }

    override fun onCleared() {
        connection?.close()
        connection = null
    }
}
