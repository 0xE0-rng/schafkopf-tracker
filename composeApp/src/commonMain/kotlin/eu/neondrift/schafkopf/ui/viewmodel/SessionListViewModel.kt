package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.model.Session
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.domain.model.SessionStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionSummary(
    val session: Session,
    val players: List<SessionPlayer>,
)

data class SessionListState(
    val activeSessions: List<SessionSummary> = emptyList(),
    val finishedSessions: List<SessionSummary> = emptyList(),
)

class SessionListViewModel(
    private val sessionRepository: SessionRepository,
    private val playerRepository: PlayerRepository,
) : ViewModel() {

    val state = combine(
        sessionRepository.observeAll(),
        sessionRepository.observeAllActivePlayersBySession(),
    ) { sessions, playersBySession ->
        val summaries = sessions.map { session ->
            SessionSummary(session, playersBySession[session.id].orEmpty())
        }
        SessionListState(
            activeSessions = summaries.filter { it.session.status == SessionStatus.ACTIVE },
            finishedSessions = summaries.filter { it.session.status == SessionStatus.FINISHED },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionListState())

    fun createSession(
        name: String,
        gameConfigId: Long,
        playerIds: List<Long>,
        playerNames: List<String>,
    ) {
        viewModelScope.launch {
            val players = playerIds.zip(playerNames)
            sessionRepository.createWithPlayers(
                name = name,
                gameConfigId = gameConfigId,
                players = players,
            )
        }
    }
}
