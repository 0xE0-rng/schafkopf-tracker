package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.ModifierRepository
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.ScoreCalculator
import eu.neondrift.schafkopf.domain.buildSessionCsv
import eu.neondrift.schafkopf.domain.nextDealerSeat
import eu.neondrift.schafkopf.domain.resolveDealerSeat
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.Round
import eu.neondrift.schafkopf.domain.model.Session
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.domain.model.SessionStatus
import eu.neondrift.schafkopf.domain.model.Transfer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoundSummary(
    val round: Round,
    val payments: List<eu.neondrift.schafkopf.domain.model.RoundPayment>,
)

data class SessionDetailState(
    val session: Session? = null,
    val players: List<SessionPlayer> = emptyList(),
    val rounds: List<RoundSummary> = emptyList(),
    val config: GameConfig? = null,
    val modifiers: List<Modifier> = emptyList(),
    val settlement: List<Transfer> = emptyList(),
    val currentDealerPlayerId: Long? = null,
)

class SessionDetailViewModel(
    private val sessionId: Long,
    private val sessionRepository: SessionRepository,
    private val roundRepository: RoundRepository,
    private val rulesetRepository: RulesetRepository,
    private val modifierRepository: ModifierRepository,
) : ViewModel() {

    private val _isDeleted = MutableStateFlow(false)
    val isDeleted = _isDeleted.asStateFlow()

    val state = combine(
        sessionRepository.observeActive(),
        sessionRepository.observeAll(),
        sessionRepository.observeAllPlayers(sessionId),
        roundRepository.observeBySession(sessionId),
    ) { activeSessions, allSessions, players, rounds ->
        val session = allSessions.find { it.id == sessionId }
        val config = session?.let { rulesetRepository.getById(it.gameConfigId) }
        val modifiers = config?.let { modifierRepository.getByConfig(it.id) } ?: emptyList()
        val roundSummaries = rounds.map { round ->
            val payments = roundRepository.getPayments(round.id)
            val modifiers = roundRepository.getModifiers(round.id)
            RoundSummary(round.copy(appliedModifiers = modifiers), payments)
        }
        val activePlayers = players.filter { it.leftAt == null }
        val settlement = if (session?.status == SessionStatus.FINISHED) {
            val balances = players.associate { it.playerId to it.balancePts }
            ScoreCalculator.calculateSettlement(balances)
        } else emptyList()

        val currentDealerPlayer = if (activePlayers.size >= 5) {
            val dealerSeat = resolveDealerSeat(activePlayers.map { it.seatOrder }, session?.currentDealerSeat ?: 0)
            activePlayers.find { it.seatOrder == dealerSeat }?.playerId
        } else null

        SessionDetailState(
            session = session,
            players = players.sortedWith(compareBy({ it.leftAt != null }, { -it.balancePts })),
            rounds = roundSummaries,
            config = config,
            modifiers = modifiers,
            settlement = settlement,
            currentDealerPlayerId = currentDealerPlayer,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionDetailState())

    fun addPlayer(playerId: Long, playerName: String) {
        viewModelScope.launch {
            val players = sessionRepository.getAllPlayers(sessionId)
            if (players.any { it.playerId == playerId }) return@launch
            val nextSeat = (players.maxOfOrNull { it.seatOrder } ?: -1) + 1
            sessionRepository.addPlayer(sessionId, playerId, playerName, nextSeat)
        }
    }

    fun removePlayer(playerId: Long) {
        viewModelScope.launch {
            sessionRepository.removePlayer(sessionId, playerId)
        }
    }

    fun togglePlayerActive(playerId: Long) {
        viewModelScope.launch {
            val player = state.value.players.find { it.playerId == playerId } ?: return@launch
            if (player.leftAt == null) {
                sessionRepository.removePlayer(sessionId, playerId)
            } else {
                sessionRepository.reactivatePlayer(sessionId, playerId)
            }
        }
    }

    fun endSession() {
        viewModelScope.launch {
            sessionRepository.finish(sessionId)
        }
    }

    fun advanceDealer() {
        viewModelScope.launch {
            val session = sessionRepository.getById(sessionId) ?: return@launch
            val players = sessionRepository.getActivePlayers(sessionId)
            if (players.size >= 5) {
                val nextSeat = nextDealerSeat(players.map { it.seatOrder }, session.currentDealerSeat)
                sessionRepository.updateDealerSeat(sessionId, nextSeat)
            }
        }
    }

    fun reopenSession() {
        viewModelScope.launch {
            sessionRepository.unfinish(sessionId)
        }
    }

    fun deleteSession() {
        viewModelScope.launch {
            sessionRepository.delete(sessionId)
            _isDeleted.value = true
        }
    }

    fun generateCsv(): String {
        val s = state.value
        return buildSessionCsv(s.players, s.rounds.map { it.round to it.payments })
    }
}
