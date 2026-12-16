package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.ModifierRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.domain.ScoreCalculator
import eu.neondrift.schafkopf.domain.RoundInput
import eu.neondrift.schafkopf.domain.nextDealerSeat
import eu.neondrift.schafkopf.domain.resolveDealerSeat
import eu.neondrift.schafkopf.domain.model.AppliedModifier
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.ModifierDisplayLocation
import eu.neondrift.schafkopf.domain.model.ModifierKind
import eu.neondrift.schafkopf.domain.model.Round
import eu.neondrift.schafkopf.domain.model.RoundResult
import eu.neondrift.schafkopf.domain.model.Session
import eu.neondrift.schafkopf.domain.model.SessionPlayer
import eu.neondrift.schafkopf.domain.model.kind
import eu.neondrift.schafkopf.domain.model.triggersOnSchneider
import eu.neondrift.schafkopf.domain.model.triggersOnSchwarz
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
    val allModifiers: List<Modifier> = emptyList(),
    val appliedModifierIds: Set<Long> = emptySet(),
    val selectedGameType: GameType? = null,
    val sittingOutPlayerId: Long? = null,
    val sittingOutPlayerIds: Set<Long> = emptySet(),
    val declarerId: Long? = null,
    val partnerId: Long? = null,
    val result: RoundResult? = null,
    val laufende: Int = 0,
    val ramschLoserId: Long? = null,
    val isDurchmarsch: Boolean = false,
    val ramschContraPlayerIds: Set<Long> = emptySet(),
    val ramschJungfrauPlayerIds: Set<Long> = emptySet(),
    val ramschKlopfenPlayerIds: Set<Long> = emptySet(),
    val previewValuePts: Int = 0,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
) {
    // Single source of truth: every grouping is derived from allModifiers via Modifier.kind
    val toggleModifiers: List<Modifier> get() = allModifiers.filter { it.kind == ModifierKind.TOGGLE }
    val resultModifiers: List<Modifier> get() = allModifiers.filter { it.kind == ModifierKind.RESULT_TRIGGERED }
    val laufendeModifiers: List<Modifier> get() = allModifiers.filter { it.kind == ModifierKind.LAUFENDE }

    val inlineToggleModifiers: List<Modifier>
        get() = toggleModifiers.filter { it.displayLocation == ModifierDisplayLocation.ALWAYS }
    val overflowToggleModifiers: List<Modifier>
        get() = toggleModifiers.filter { it.displayLocation == ModifierDisplayLocation.OVERFLOW }

    /** The configured modifier rendered as the Schneider result chip, if any. */
    val schneiderModifier: Modifier? get() = resultModifiers.firstOrNull { it.triggersOnSchneider() }

    /** The configured modifier rendered as the Schwarz result chip, if any. */
    val schwarzModifier: Modifier?
        get() = resultModifiers.firstOrNull { it.triggersOnSchwarz() && !it.triggersOnSchneider() }

    fun getAppliedModifiers(): List<AppliedModifier> {
        val playerApplied = toggleModifiers
            .filter { it.id in appliedModifierIds }
            .map { AppliedModifier(it.id, it.name, it.effectType, it.effectValue, it.icon) }

        val triggered = result?.let { res ->
            resultModifiers
                .filter { res in it.triggeredByResults() }
                .map { AppliedModifier(it.id, it.name, it.effectType, it.effectValue, it.icon) }
        } ?: emptyList()

        val laufendeApplied = if (laufende > 0 && laufende >= (selectedGameType?.minLaufende ?: Int.MAX_VALUE)) {
            laufendeModifiers.map { AppliedModifier(it.id, it.name, it.effectType, it.effectValue, it.icon) }
        } else emptyList()

        return (playerApplied + triggered + laufendeApplied)
            .sortedBy { am -> allModifiers.find { it.id == am.modifierId }?.sortOrder ?: Int.MAX_VALUE }
    }

    // The selected player is the loser, or the winner when Durchmarsch is on —
    // the two selections must never clear each other.
    fun withRamschLoser(playerId: Long): RecordRoundState =
        copy(
            ramschLoserId = playerId,
            ramschJungfrauPlayerIds = ramschJungfrauPlayerIds - playerId,
        )

    fun withDurchmarschToggled(): RecordRoundState {
        val next = !isDurchmarsch
        return copy(
            isDurchmarsch = next,
            ramschJungfrauPlayerIds = if (next) emptySet() else ramschJungfrauPlayerIds,
        )
    }

    fun cleared(): RecordRoundState = RecordRoundState(
        session = session,
        activePlayers = activePlayers,
        playingPlayers = activePlayers,
        config = config,
        gameTypes = gameTypes,
        allModifiers = allModifiers,
    )
}

class RecordRoundViewModel(
    private val sessionId: Long,
    private val sessionRepository: SessionRepository,
    private val roundRepository: RoundRepository,
    private val rulesetRepository: RulesetRepository,
    private val modifierRepository: ModifierRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RecordRoundState())
    val state = _state.asStateFlow()

    init {
        loadSessionData()
    }

    private fun loadSessionData() {
        viewModelScope.launch {
            val session = sessionRepository.getById(sessionId)
            val activePlayers = sessionRepository.getActivePlayers(sessionId)
            val config = session?.let { rulesetRepository.getById(it.gameConfigId) }
            val gameTypes = config?.let { rulesetRepository.getEnabledGameTypes(it.id) } ?: emptyList()
            val allModifiers = config?.let {
                modifierRepository.getByConfig(it.id).filter { m -> m.isEnabled }
            } ?: emptyList()

            _state.update { s ->
                s.copy(
                    session = session,
                    activePlayers = activePlayers,
                    playingPlayers = activePlayers,
                    config = config,
                    gameTypes = gameTypes,
                    allModifiers = allModifiers,
                )
            }
        }
    }

    private fun suggestedSittingOutIds(activePlayers: List<SessionPlayer>, currentDealerSeat: Int): Set<Long> {
        val needSitOut = (activePlayers.size - 4).coerceAtLeast(0)
        if (needSitOut == 0) return emptySet()
        val ordered = activePlayers.sortedBy { it.seatOrder }
        val seats = ordered.map { it.seatOrder }
        val startSeat = resolveDealerSeat(seats, currentDealerSeat)
        val startIdx = ordered.indexOfFirst { it.seatOrder == startSeat }.coerceAtLeast(0)
        return (0 until needSitOut)
            .map { offset -> ordered[(startIdx + offset) % ordered.size].playerId }
            .toSet()
    }

    fun selectGameType(gameType: GameType) {
        val activePlayers = _state.value.activePlayers
        val session = _state.value.session
        val needSitOut = (activePlayers.size - 4).coerceAtLeast(0)
        val isRamsch = gameType.category == GameCategory.RAMSCH

        if (needSitOut > 0) {
            val suggestedSet = suggestedSittingOutIds(activePlayers, session?.currentDealerSeat ?: 0)
            val suggestedPrimary = suggestedSet.firstOrNull()
            _state.update { s ->
                s.cleared().copy(
                    selectedGameType = gameType,
                    step = RecordRoundStep.SittingOutStep(suggestedPrimary),
                    sittingOutPlayerId = suggestedPrimary,
                    sittingOutPlayerIds = suggestedSet,
                    playingPlayers = activePlayers.filter { it.playerId !in suggestedSet },
                )
            }
        } else {
            _state.update { s ->
                s.cleared().copy(
                    selectedGameType = gameType,
                    step = if (isRamsch) RecordRoundStep.RamschResultStep else RecordRoundStep.DeclarerStep,
                    sittingOutPlayerId = null,
                    sittingOutPlayerIds = emptySet(),
                    playingPlayers = activePlayers,
                )
            }
        }
        recalculatePreview()
    }

    fun selectSittingOut(playerId: Long) {
        val activePlayers = _state.value.activePlayers
        val needSitOut = (activePlayers.size - 4).coerceAtLeast(1)
        val isRamsch = _state.value.selectedGameType?.category == GameCategory.RAMSCH
        if (needSitOut == 1) {
            val sitOut = setOf(playerId)
            _state.update { s ->
                s.copy(
                    sittingOutPlayerId = playerId,
                    sittingOutPlayerIds = sitOut,
                    playingPlayers = activePlayers.filter { it.playerId !in sitOut },
                    declarerId = null,
                    partnerId = null,
                    result = null,
                    ramschLoserId = null,
                    isDurchmarsch = false,
                    ramschContraPlayerIds = emptySet(),
                    ramschJungfrauPlayerIds = emptySet(),
                    ramschKlopfenPlayerIds = emptySet(),
                    step = if (isRamsch) RecordRoundStep.RamschResultStep else RecordRoundStep.DeclarerStep,
                )
            }
            recalculatePreview()
        } else {
            toggleSittingOut(playerId)
        }
    }

    fun toggleSittingOut(playerId: Long) {
        val activePlayers = _state.value.activePlayers
        val needSitOut = (activePlayers.size - 4).coerceAtLeast(1)
        _state.update { s ->
            val next = s.sittingOutPlayerIds.toMutableSet()
            if (playerId in next) {
                next.remove(playerId)
            } else if (next.size < needSitOut) {
                next.add(playerId)
            }
            s.copy(
                sittingOutPlayerIds = next,
                sittingOutPlayerId = next.firstOrNull(),
                playingPlayers = activePlayers.filter { it.playerId !in next },
                declarerId = null,
                partnerId = null,
                result = null,
                ramschLoserId = null,
                isDurchmarsch = false,
                ramschContraPlayerIds = emptySet(),
                ramschJungfrauPlayerIds = emptySet(),
                ramschKlopfenPlayerIds = emptySet(),
            )
        }
    }

    fun confirmSittingOut() {
        val s = _state.value
        val needSitOut = (s.activePlayers.size - 4).coerceAtLeast(0)
        if (s.sittingOutPlayerIds.size != needSitOut) return
        val isRamsch = s.selectedGameType?.category == GameCategory.RAMSCH
        _state.update { cur ->
            cur.copy(
                playingPlayers = cur.activePlayers.filter { it.playerId !in cur.sittingOutPlayerIds },
                step = if (isRamsch) RecordRoundStep.RamschResultStep else RecordRoundStep.DeclarerStep,
            )
        }
        recalculatePreview()
    }

    fun selectDeclarer(playerId: Long) {
        val gameType = _state.value.selectedGameType ?: return
        when {
            gameType.isSie -> {
                _state.update { s -> s.copy(declarerId = playerId) }
                confirm()
            }
            gameType.category == GameCategory.RAMSCH -> {
                _state.update { s ->
                    s.copy(declarerId = playerId, step = RecordRoundStep.RamschResultStep)
                }
            }
            gameType.category == GameCategory.SAUSPIEL -> {
                if (_state.value.declarerId == null) {
                    _state.update { s -> s.copy(declarerId = playerId) }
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

    fun toggleModifier(modifierId: Long) {
        _state.update { s ->
            val modifier = s.toggleModifiers.find { it.id == modifierId } ?: return@update s
            val isCurrentlyApplied = modifierId in s.appliedModifierIds
            val newIds = if (isCurrentlyApplied) {
                val dependents = s.toggleModifiers.filter { it.requiresModifierId == modifierId }.map { it.id }.toSet()
                s.appliedModifierIds - modifierId - dependents
            } else {
                val requiredId = modifier.requiresModifierId
                val withRequired = if (requiredId != null && requiredId !in s.appliedModifierIds) {
                    s.appliedModifierIds + requiredId
                } else s.appliedModifierIds
                withRequired + modifierId
            }
            s.copy(appliedModifierIds = newIds)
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
            if (s.isDurchmarsch || playerId == s.ramschLoserId) return@update s
            val set = s.ramschJungfrauPlayerIds.toMutableSet()
            if (playerId in set) {
                set.remove(playerId)
            } else {
                val maxJungfrauen = (s.playingPlayers.size - 1).coerceAtLeast(0)
                if (set.size < maxJungfrauen) {
                    set.add(playerId)
                }
            }
            s.copy(ramschJungfrauPlayerIds = set)
        }
        recalculatePreview()
    }

    fun toggleRamschKlopfen(playerId: Long) {
        _state.update { s ->
            val set = s.ramschKlopfenPlayerIds.toMutableSet()
            if (playerId in set) set.remove(playerId) else set.add(playerId)
            s.copy(ramschKlopfenPlayerIds = set)
        }
        recalculatePreview()
    }

    fun setRamschLoser(playerId: Long) {
        _state.update { s -> s.withRamschLoser(playerId) }
        recalculatePreview()
    }

    fun toggleDurchmarsch() {
        _state.update { s -> s.withDurchmarschToggled() }
        recalculatePreview()
    }

    fun reset() {
        _state.update { s -> s.cleared() }
        loadSessionData()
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
            // Ramsch skips the declarer step entirely, so back goes to where it came from
            RecordRoundStep.RamschResultStep -> {
                if (current.activePlayers.size >= 5) {
                    RecordRoundStep.SittingOutStep(current.sittingOutPlayerId)
                } else {
                    RecordRoundStep.GameTypeStep
                }
            }
            RecordRoundStep.GameTypeStep -> RecordRoundStep.GameTypeStep
        }
        val clearingResult = newStep != RecordRoundStep.ResultStep && newStep != RecordRoundStep.RamschResultStep
        val clearingDeclarer = newStep == RecordRoundStep.GameTypeStep || newStep is RecordRoundStep.SittingOutStep
        _state.update { s ->
            s.copy(
                step = newStep,
                declarerId = if (clearingDeclarer) null else s.declarerId,
                partnerId = if (clearingDeclarer || newStep == RecordRoundStep.DeclarerStep) null else s.partnerId,
                result = if (clearingResult) null else s.result,
                laufende = if (clearingResult) 0 else s.laufende,
                appliedModifierIds = if (clearingResult) emptySet() else s.appliedModifierIds,
                ramschLoserId = if (clearingResult) null else s.ramschLoserId,
                isDurchmarsch = if (clearingResult) false else s.isDurchmarsch,
                ramschContraPlayerIds = if (clearingResult) emptySet() else s.ramschContraPlayerIds,
                ramschJungfrauPlayerIds = if (clearingResult) emptySet() else s.ramschJungfrauPlayerIds,
                ramschKlopfenPlayerIds = if (clearingResult) emptySet() else s.ramschKlopfenPlayerIds,
            )
        }
    }

    fun confirm() {
        val s = _state.value
        if (s.isSaving || s.isSaved) return
        val gameType = s.selectedGameType ?: return
        val config = s.config ?: return
        val playingPlayers = s.playingPlayers
        val playerIds = playingPlayers.map { it.playerId }
        val playerIdSet = playerIds.toSet()

        if (gameType.category == GameCategory.SAUSPIEL && playerIds.size != 4) return

        val isRamsch = gameType.category == GameCategory.RAMSCH
        val appliedModifiers = if (gameType.isSie || isRamsch) emptyList() else s.getAppliedModifiers()
        val effectiveLaufende = if (gameType.isSie || isRamsch) 0 else s.laufende
        val effectiveDurchmarsch = if (isRamsch) s.isDurchmarsch else false
        val effectiveContra = if (isRamsch) s.ramschContraPlayerIds.intersect(playerIdSet) else emptySet()
        val effectiveJungfrau = if (isRamsch && !effectiveDurchmarsch) {
            s.ramschJungfrauPlayerIds.intersect(playerIdSet) - setOfNotNull(s.ramschLoserId)
        } else emptySet()
        val effectiveKlopfen = if (isRamsch) s.ramschKlopfenPlayerIds.intersect(playerIdSet) else emptySet()

        val calculation = when {
            gameType.isSie -> {
                val declarerId = s.declarerId?.takeIf { it in playerIdSet } ?: return
                ScoreCalculator.calculate(
                    RoundInput.Sie(
                        gameType = gameType,
                        config = config,
                        declarerId = declarerId,
                        playerIds = playerIds,
                    )
                )
            }
            isRamsch -> {
                val loserId = s.ramschLoserId?.takeIf { it in playerIdSet } ?: return
                ScoreCalculator.calculate(
                    RoundInput.Ramsch(
                        gameType = gameType,
                        config = config,
                        playerIds = playerIds,
                        loserId = loserId,
                        isDurchmarsch = effectiveDurchmarsch,
                        contraPlayerIds = effectiveContra,
                        jungfrauPlayerIds = effectiveJungfrau,
                        klopfenPlayerIds = effectiveKlopfen,
                    )
                )
            }
            else -> {
                val declarerId = s.declarerId?.takeIf { it in playerIdSet } ?: return
                val result = s.result ?: return
                if (gameType.category == GameCategory.SAUSPIEL) {
                    val partner = s.partnerId
                    if (partner == null || partner !in playerIdSet || partner == declarerId) return
                }
                ScoreCalculator.calculate(
                    RoundInput.Normal(
                        gameType = gameType,
                        config = config,
                        declarerId = declarerId,
                        partnerId = if (gameType.category == GameCategory.SAUSPIEL) s.partnerId else null,
                        playerIds = playerIds,
                        result = result,
                        laufende = effectiveLaufende,
                        appliedModifiers = appliedModifiers,
                    )
                )
            }
        }

        _state.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            try {
                val result = if (gameType.isSie || isRamsch) RoundResult.WIN else (s.result ?: RoundResult.WIN)
                val session = s.session
                val nextSeat = if (session != null && s.activePlayers.size >= 5) {
                    nextDealerSeat(s.activePlayers.map { it.seatOrder }, session.currentDealerSeat)
                } else null

                val round = Round(
                    sessionId = sessionId,
                    gameTypeId = gameType.id,
                    gameTypeName = gameType.name,
                    gameCategory = gameType.category,
                    // For Ramsch this is the loser — or the winner when isDurchmarsch is set
                    declarerId = if (isRamsch) s.ramschLoserId else s.declarerId,
                    partnerId = if (gameType.category == GameCategory.SAUSPIEL) s.partnerId else null,
                    sittingOutPlayerId = s.sittingOutPlayerIds.firstOrNull(),
                    result = result,
                    isDurchmarsch = effectiveDurchmarsch,
                    laufende = effectiveLaufende,
                    appliedModifiers = appliedModifiers,
                    valuePts = calculation.valuePts,
                    dealerSeat = session?.currentDealerSeat ?: 0,
                )

                // Balances and dealer seat advance are applied inside the same transaction as the round insert
                roundRepository.insert(
                    round = round,
                    payments = calculation.payments,
                    appliedModifiers = appliedModifiers,
                    ramschContraPlayerIds = effectiveContra,
                    ramschJungfrauPlayerIds = effectiveJungfrau,
                    ramschKlopfenPlayerIds = effectiveKlopfen,
                    nextDealerSeat = nextSeat,
                )

                _state.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private fun recalculatePreview() {
        val s = _state.value
        val gameType = s.selectedGameType ?: return
        val config = s.config ?: return
        val playerIds = s.playingPlayers.map { it.playerId }
        val appliedModifiers = s.getAppliedModifiers()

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
                            klopfenPlayerIds = s.ramschKlopfenPlayerIds,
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
                            appliedModifiers = appliedModifiers,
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
