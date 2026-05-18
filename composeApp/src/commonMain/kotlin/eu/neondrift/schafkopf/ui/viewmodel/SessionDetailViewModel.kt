package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.ModifierRepository
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.ScoreCalculator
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
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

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
            val dealerSeat = session?.currentDealerSeat ?: 0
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
            val players = sessionRepository.getActivePlayers(sessionId)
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
                val nextSeat = (session.currentDealerSeat + 1) % players.size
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
        val players = s.players
        val sb = StringBuilder()

        val header = (listOf("Spiel", "Datum", "Spieltyp", "Ansager", "Partner", "Ergebnis", "Wert") +
            players.map { "\"${it.playerName}\"" }).joinToString(",")
        sb.appendLine(header)

        s.rounds.reversed().forEachIndexed { index, rs ->
            val round = rs.round
            val dt = round.playedAt.toLocalDateTime(TimeZone.currentSystemDefault())
            val date = "${dt.dayOfMonth}.${dt.monthNumber}.${dt.year}"
            val declarer = players.find { it.playerId == round.declarerId }?.playerName ?: ""
            val partner = players.find { it.playerId == round.partnerId }?.playerName ?: ""
            val paymentCols = players.map { player ->
                rs.payments.find { it.playerId == player.playerId }?.amountPts?.let {
                    if (it >= 0) "+$it" else "$it"
                } ?: "0"
            }
            val row = listOf(
                "${index + 1}", date,
                "\"${round.gameTypeName}\"",
                "\"$declarer\"", "\"$partner\"",
                round.result.name, "${round.valuePts}",
            ) + paymentCols
            sb.appendLine(row.joinToString(","))
        }
        return sb.toString().trimEnd()
    }
}
