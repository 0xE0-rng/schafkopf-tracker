package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.ScoreCalculator
import eu.neondrift.schafkopf.domain.RoundInput
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.Round
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.Session
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class RecordRoundStep {
    object GameTypeStep : RecordRoundStep()
    data class SittingOutStep(val suggestedId: Long?) : RecordRoundStep()
    object DeclarerStep : RecordRoundStep()
    object ResultStep : RecordRoundStep()
    object RamschResultStep : RecordRoundStep()
}

data class RecordRoundState(
    val step: RecordRoundStep = RecordRoundStep.GameTypeStep,
    val gameTypes: List<GameType> = emptyList(),
    val activePlayers: List<SessionPlayer> = emptyList(),
    val playingPlayers: List<SessionPlayer> = emptyList(),
    val config: GameConfig? = null,
    val session: Session? = null,
    val selectedGameType: GameType? = null,
    val sittingOutPlayerId: Long? = null,
    val declarerId: Long? = null,
    val partnerId: Long? = null,
    val result: RoundResult? = null,
    val laufende: Int = 0,
    val kontra: Boolean = false,
    val re: Boolean = false,
    val ramschLoserId: Long? = null,
    val isDurchmarsch: Boolean = false,
    val ramschContraPlayerIds: Set<Long> = emptySet(),
    val ramschJungfrauPlayerIds: Set<Long> = emptySet(),
    val previewValuePts: Int = 0,
    val isSaved: Boolean = false,
)

class RecordRoundViewModel(
    private val sessionId: Long,
    private val sessionRepository: SessionRepository,
    private val roundRepository: RoundRepository,
    private val rulesetRepository: RulesetRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RecordRoundState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val session = sessionRepository.getById(sessionId)
            val activePlayers = sessionRepository.getActivePlayers(sessionId)
            val config = session?.let { rulesetRepository.getById(it.gameConfigId) }
            val gameTypes = config?.let { rulesetRepository.getEnabledGameTypes(it.id) } ?: emptyList()

            _state.update { s ->
                s.copy(
                    session = session,
                    activePlayers = activePlayers,
                    playingPlayers = activePlayers,
                    config = config,
                    gameTypes = gameTypes,
                )
            }
        }
    }

    fun selectGameType(gameType: GameType) {
        val activePlayers = _state.value.activePlayers
        val session = _state.value.session
        val is5Player = activePlayers.size >= 5

        val isRamsch = gameType.category == GameCategory.RAMSCH

        if (is5Player) {
            val dealerSeat = session?.currentDealerSeat ?: 0
            val suggestedSittingOut = activePlayers.find { it.seatOrder == dealerSeat }?.playerId
            _state.update { s ->
                s.copy(
                    selectedGameType = gameType,
                    step = RecordRoundStep.SittingOutStep(suggestedSittingOut),
                    sittingOutPlayerId = suggestedSittingOut,
                    playingPlayers = activePlayers.filter { it.playerId != suggestedSittingOut },
                )
            }
        } else {
            _state.update { s ->
                s.copy(
                    selectedGameType = gameType,
                    step = if (isRamsch) RecordRoundStep.RamschResultStep else RecordRoundStep.DeclarerStep,
                    sittingOutPlayerId = null,
                    playingPlayers = activePlayers,
                )
            }
        }
        recalculatePreview()
    }

    fun selectSittingOut(playerId: Long) {
        val activePlayers = _state.value.activePlayers
        val isRamsch = _state.value.selectedGameType?.category == GameCategory.RAMSCH
        _state.update { s ->
            s.copy(
                sittingOutPlayerId = playerId,
                playingPlayers = activePlayers.filter { it.playerId != playerId },
                step = if (isRamsch) RecordRoundStep.RamschResultStep else RecordRoundStep.DeclarerStep,
            )
        }
    }

    fun selectDeclarer(playerId: Long) {
        val gameType = _state.value.selectedGameType ?: return
        when {
            gameType.isSie -> {
                _state.update { s -> s.copy(declarerId = playerId) }
                confirm()
            }
            gameType.category == GameCategory.RAMSCH -> {
                // shouldn't happen - ramsch goes to RamschResult
                _state.update { s ->
                    s.copy(declarerId = playerId, step = RecordRoundStep.RamschResultStep)
                }
            }
            gameType.category == GameCategory.SAUSPIEL -> {
                if (_state.value.declarerId == null) {
                    _state.update { s -> s.copy(declarerId = playerId) }
                    // Stay in declarer step for partner selection
                }
            }
            else -> {
                _state.update { s ->
                    s.copy(declarerId = playerId, step = RecordRoundStep.ResultStep)
                }
            }
        }
        recalculatePreview()
    }

    fun selectPartner(playerId: Long) {
        _state.update { s ->
            s.copy(partnerId = playerId, step = RecordRoundStep.ResultStep)
        }
        recalculatePreview()
    }

    fun selectResult(result: RoundResult) {
        _state.update { s -> s.copy(result = result) }
        recalculatePreview()
    }

    fun setLaufende(n: Int) {
        _state.update { s -> s.copy(laufende = maxOf(0, n)) }
        recalculatePreview()
    }

    fun toggleKontra() {
        _state.update { s ->
            val newKontra = !s.kontra
            s.copy(kontra = newKontra, re = if (!newKontra) false else s.re)
        }
        recalculatePreview()
    }

    fun toggleRe() {
        _state.update { s ->
            if (s.kontra) s.copy(re = !s.re) else s
        }
        recalculatePreview()
    }

    fun toggleRamschContra(playerId: Long) {
        _state.update { s ->
            val set = s.ramschContraPlayerIds.toMutableSet()
            if (playerId in set) set.remove(playerId) else set.add(playerId)
            s.copy(ramschContraPlayerIds = set)
        }
        recalculatePreview()
    }

    fun toggleRamschJungfrau(playerId: Long) {
        _state.update { s ->
            val set = s.ramschJungfrauPlayerIds.toMutableSet()
            if (playerId in set) set.remove(playerId) else set.add(playerId)
            s.copy(ramschJungfrauPlayerIds = set)
        }
        recalculatePreview()
    }

    fun setRamschLoser(playerId: Long) {
        _state.update { s -> s.copy(ramschLoserId = playerId, isDurchmarsch = false) }
        recalculatePreview()
    }

    fun toggleDurchmarsch() {
        _state.update { s -> s.copy(isDurchmarsch = !s.isDurchmarsch, ramschLoserId = null) }
        recalculatePreview()
    }

    fun goBack() {
        val current = _state.value
        val newStep: RecordRoundStep = when (current.step) {
            is RecordRoundStep.SittingOutStep -> RecordRoundStep.GameTypeStep
            RecordRoundStep.DeclarerStep -> {
                if (current.activePlayers.size >= 5) {
                    RecordRoundStep.SittingOutStep(current.sittingOutPlayerId)
                } else {
                    RecordRoundStep.GameTypeStep
                }
            }
            RecordRoundStep.ResultStep -> RecordRoundStep.DeclarerStep
            RecordRoundStep.RamschResultStep -> RecordRoundStep.DeclarerStep
            RecordRoundStep.GameTypeStep -> RecordRoundStep.GameTypeStep
        }
        _state.update { s ->
            s.copy(
                step = newStep,
                // Reset downstream state when going back
                declarerId = if (newStep == RecordRoundStep.GameTypeStep || newStep is RecordRoundStep.SittingOutStep) null else s.declarerId,
                partnerId = if (newStep == RecordRoundStep.GameTypeStep || newStep is RecordRoundStep.SittingOutStep || newStep == RecordRoundStep.DeclarerStep) null else s.partnerId,
                result = if (newStep != RecordRoundStep.ResultStep && newStep != RecordRoundStep.RamschResultStep) null else s.result,
            )
        }
    }

    fun confirm() {
        val s = _state.value
        val gameType = s.selectedGameType ?: return
        val config = s.config ?: return
        val playingPlayers = s.playingPlayers
        val playerIds = playingPlayers.map { it.playerId }

        viewModelScope.launch {
            val calculation = when {
                gameType.isSie -> {
                    val declarerId = s.declarerId ?: return@launch
                    ScoreCalculator.calculate(
                        RoundInput.Sie(
                            gameType = gameType,
                            config = config,
                            declarerId = declarerId,
                            playerIds = playerIds,
                        )
                    )
                }
                gameType.category == GameCategory.RAMSCH -> {
                    // ramschLoserId = loser in normal Ramsch, winner in Durchmarsch
                    val loserId = s.ramschLoserId ?: return@launch
                    ScoreCalculator.calculate(
                        RoundInput.Ramsch(
                            gameType = gameType,
                            config = config,
                            playerIds = playerIds,
                            loserId = loserId,
                            isDurchmarsch = s.isDurchmarsch,
                            contraPlayerIds = s.ramschContraPlayerIds,
                            jungfrauPlayerIds = s.ramschJungfrauPlayerIds,
                        )
                    )
                }
                else -> {
                    val declarerId = s.declarerId ?: return@launch
                    val result = s.result ?: return@launch
                    ScoreCalculator.calculate(
                        RoundInput.Normal(
                            gameType = gameType,
                            config = config,
                            declarerId = declarerId,
                            partnerId = s.partnerId,
                            playerIds = playerIds,
                            result = result,
                            laufende = s.laufende,
                            kontra = s.kontra,
                            re = s.re,
                        )
                    )
                }
            }

            val result = if (gameType.isSie) RoundResult.WIN else (s.result ?: RoundResult.WIN)
            val loserId = if (gameType.category == GameCategory.RAMSCH && s.isDurchmarsch) null else s.ramschLoserId

            val round = Round(
                sessionId = sessionId,
                gameTypeId = gameType.id,
                gameTypeName = gameType.name,
                gameCategory = gameType.category,
                declarerId = if (gameType.category == GameCategory.RAMSCH) loserId else s.declarerId,
                partnerId = s.partnerId,
                sittingOutPlayerId = s.sittingOutPlayerId,
                result = result,
                isDurchmarsch = s.isDurchmarsch,
                laufende = s.laufende,
                kontra = s.kontra,
                re = s.re,
                valuePts = calculation.valuePts,
                dealerSeat = s.session?.currentDealerSeat ?: 0,
            )

            roundRepository.insert(
                round = round,
                payments = calculation.payments.mapValues { it.value },
                ramschContraPlayerIds = s.ramschContraPlayerIds,
                ramschJungfrauPlayerIds = s.ramschJungfrauPlayerIds,
            )

            // Update session player balances
            for ((playerId, amount) in calculation.payments) {
                sessionRepository.updatePlayerBalance(sessionId, playerId, amount)
            }

            // Advance dealer if 5+ players
            val session = s.session
            if (session != null && s.activePlayers.size >= 5) {
                val nextSeat = (session.currentDealerSeat + 1) % s.activePlayers.size
                sessionRepository.updateDealerSeat(sessionId, nextSeat)
            }

            _state.update { it.copy(isSaved = true) }
        }
    }

    private fun recalculatePreview() {
        val s = _state.value
        val gameType = s.selectedGameType ?: return
        val config = s.config ?: return
        val playerIds = s.playingPlayers.map { it.playerId }

        val calculation = try {
            when {
                gameType.isSie -> {
                    val declarerId = s.declarerId ?: return
                    ScoreCalculator.calculate(
                        RoundInput.Sie(
                            gameType = gameType,
                            config = config,
                            declarerId = declarerId,
                            playerIds = playerIds,
                        )
                    )
                }
                gameType.category == GameCategory.RAMSCH -> {
                    val loserId = s.ramschLoserId ?: playerIds.firstOrNull() ?: return
                    ScoreCalculator.calculate(
                        RoundInput.Ramsch(
                            gameType = gameType,
                            config = config,
                            playerIds = playerIds,
                            loserId = loserId,
                            isDurchmarsch = s.isDurchmarsch,
                            contraPlayerIds = s.ramschContraPlayerIds,
                            jungfrauPlayerIds = s.ramschJungfrauPlayerIds,
                        )
                    )
                }
                else -> {
                    val declarerId = s.declarerId ?: return
                    val result = s.result ?: RoundResult.WIN
                    ScoreCalculator.calculate(
                        RoundInput.Normal(
                            gameType = gameType,
                            config = config,
                            declarerId = declarerId,
                            partnerId = s.partnerId,
                            playerIds = playerIds,
                            result = result,
                            laufende = s.laufende,
                            kontra = s.kontra,
                            re = s.re,
                        )
                    )
                }
            }
        } catch (e: Exception) {
            return
        }

        _state.update { it.copy(previewValuePts = calculation.valuePts) }
    }
}
