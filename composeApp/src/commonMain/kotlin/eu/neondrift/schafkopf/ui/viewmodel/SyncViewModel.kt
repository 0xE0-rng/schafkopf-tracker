package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.SessionImportService
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.CsvImporter
import eu.neondrift.schafkopf.domain.SyncProtocol
import eu.neondrift.schafkopf.domain.buildSessionCsv
import eu.neondrift.schafkopf.domain.model.SessionStatus
import eu.neondrift.schafkopf.platform.DeviceSyncConnection
import eu.neondrift.schafkopf.platform.DeviceSyncState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

enum class SyncRole { NONE, HOST, GUEST }

data class SyncUiState(
    val role: SyncRole = SyncRole.NONE,
    val localCode: String? = null,
    val connectionState: DeviceSyncState = DeviceSyncState.IDLE,
    val busy: Boolean = false,
    val answerSubmitted: Boolean = false,
    val sentSessions: Int? = null,
    val importedSessions: Int? = null,
    val skippedSessions: Int? = null,
    val error: String? = null,
) {
    val finished: Boolean get() = importedSessions != null
}

/**
 * Bidirectional one-shot sync: once the data channel opens, both devices send
 * all their finished sessions and import every session they don't already have
 * (matched by exact start timestamp).
 */
class SyncViewModel(
    private val sessionRepository: SessionRepository,
    private val roundRepository: RoundRepository,
    private val importService: SessionImportService,
) : ViewModel() {

    private val _state = MutableStateFlow(SyncUiState())
    val state = _state.asStateFlow()

    private var connection: DeviceSyncConnection? = null
    private var stateJob: Job? = null
    private var exchangeJob: Job? = null
    private var exchangeStarted = false

    fun start(role: SyncRole, createConnection: () -> DeviceSyncConnection) {
        if (connection != null || role == SyncRole.NONE) return
        exchangeStarted = false
        _state.update { it.copy(role = role, busy = role == SyncRole.HOST, error = null, answerSubmitted = false) }

        val conn = try {
            createConnection()
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, error = "Sync konnte nicht gestartet werden: ${e.message}") }
            return
        }
        connection = conn

        stateJob = viewModelScope.launch {
            conn.state.collect { s ->
                _state.update { it.copy(connectionState = s) }
                when (s) {
                    DeviceSyncState.CONNECTED -> {
                        if (!exchangeStarted) {
                            exchangeStarted = true
                            exchangeJob = viewModelScope.launch { exchange(conn) }
                        }
                    }
                    DeviceSyncState.FAILED, DeviceSyncState.CLOSED -> {
                        if (!_state.value.finished) {
                            exchangeJob?.cancel()
                            if (_state.value.error == null && s == DeviceSyncState.CLOSED && exchangeStarted) {
                                _state.update { it.copy(error = "Verbindung vor Abschluss der Übertragung getrennt") }
                            }
                        }
                    }
                    else -> {}
                }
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
        if (code.isBlank() || _state.value.busy) return
        if (_state.value.role == SyncRole.HOST && _state.value.answerSubmitted) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                when (_state.value.role) {
                    SyncRole.HOST -> {
                        conn.acceptAnswer(code)
                        _state.update { it.copy(busy = false, answerSubmitted = true) }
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

    fun reset() {
        exchangeJob?.cancel()
        exchangeJob = null
        stateJob?.cancel()
        stateJob = null
        exchangeStarted = false
        connection?.close()
        connection = null
        _state.value = SyncUiState()
    }

    private suspend fun exchange(conn: DeviceSyncConnection) {
        try {
            val payload = buildPayload()
            conn.send(payload.first)
            _state.update { it.copy(sentSessions = payload.second) }

            val received = withTimeoutOrNull(30_000) { conn.incoming.first() }
                ?: error("Zeitüberschreitung beim Warten auf Daten vom anderen Gerät")
            val (imported, skipped) = importPayload(received)
            _state.update { it.copy(importedSessions = imported, skippedSessions = skipped) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = "Sync fehlgeschlagen: ${e.message}") }
        }
    }

    private suspend fun buildPayload(): Pair<String, Int> {
        // Export finished sessions only so in-progress sessions aren't frozen on the peer
        val sessions = sessionRepository.getAll().filter { it.status == SessionStatus.FINISHED }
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
            // Match by exact start timestamp so renaming a synced session does not duplicate balances
            val isDuplicate = existing.any {
                it.startedAt.toEpochMilliseconds() == s.startedAtMillis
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
        exchangeJob?.cancel()
        stateJob?.cancel()
        connection?.close()
        connection = null
    }
}
