package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.model.Player
import eu.neondrift.schafkopf.domain.model.Session
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionEditState(
    val session: Session? = null,
    val sessionPlayers: List<SessionPlayer> = emptyList(),
    val allPlayers: List<Player> = emptyList(),
    val sessionName: String = "",
    val isDismissed: Boolean = false,
)

class SessionEditViewModel(
    private val sessionId: Long,
    private val sessionRepository: SessionRepository,
    private val playerRepository: PlayerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SessionEditState())
    val state = _state.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        _state.update { it.copy(isDismissed = false) }
        viewModelScope.launch {
            val session = sessionRepository.getById(sessionId) ?: return@launch
            val sessionPlayers = sessionRepository.getAllPlayers(sessionId)
            val allPlayers = playerRepository.observeAll().first()
            _state.update { s ->
                s.copy(
                    session = session,
                    sessionPlayers = sessionPlayers,
                    allPlayers = allPlayers,
                    sessionName = session.name,
                    isDismissed = false,
                )
            }
        }
    }

    fun setName(name: String) {
        _state.update { it.copy(sessionName = name) }
    }

    fun save() {
        val s = _state.value
        val session = s.session ?: return
        viewModelScope.launch {
            if (s.sessionName.isNotBlank() && s.sessionName != session.name) {
                sessionRepository.rename(sessionId, s.sessionName)
            }
            _state.update { it.copy(isDismissed = true) }
        }
    }

    fun unfinish() {
        viewModelScope.launch {
            sessionRepository.unfinish(sessionId)
            _state.update { it.copy(isDismissed = true) }
        }
    }

    fun removePlayer(playerId: Long) {
        viewModelScope.launch {
            sessionRepository.removePlayer(sessionId, playerId)
            val sessionPlayers = sessionRepository.getAllPlayers(sessionId)
            _state.update { it.copy(sessionPlayers = sessionPlayers) }
        }
    }

    fun reactivatePlayer(playerId: Long) {
        viewModelScope.launch {
            sessionRepository.reactivatePlayer(sessionId, playerId)
            val sessionPlayers = sessionRepository.getAllPlayers(sessionId)
            _state.update { it.copy(sessionPlayers = sessionPlayers) }
        }
    }

    suspend fun playerHasGames(playerId: Long): Boolean =
        sessionRepository.countRoundPaymentsForPlayerInSession(sessionId, playerId) > 0

    fun addPlayer(playerId: Long, playerName: String) {
        viewModelScope.launch {
            val players = sessionRepository.getAllPlayers(sessionId)
            if (players.any { it.playerId == playerId }) return@launch
            val nextSeat = (players.maxOfOrNull { it.seatOrder } ?: -1) + 1
            sessionRepository.addPlayer(sessionId, playerId, playerName, nextSeat)
            val sessionPlayers = sessionRepository.getAllPlayers(sessionId)
            _state.update { it.copy(sessionPlayers = sessionPlayers) }
        }
    }
}
