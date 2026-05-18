package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.data.repository.SettingsRepository
import eu.neondrift.schafkopf.domain.CsvImporter
import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.Round
import eu.neondrift.schafkopf.domain.model.RoundResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsState(
    val displayInCents: Boolean = false,
    val pendingImport: CsvImporter.ParsedSession? = null,
    val importError: String? = null,
    val importSuccess: Boolean = false,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: SessionRepository,
    private val playerRepository: PlayerRepository,
    private val rulesetRepository: RulesetRepository,
    private val roundRepository: RoundRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.update {
                it.copy(displayInCents = settingsRepository.displayInCents.value)
            }
        }
    }

    fun setDisplayInCents(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDisplayInCents(value)
            _state.update { it.copy(displayInCents = value) }
        }
    }

    fun onCsvContent(content: String) {
        val parsed = CsvImporter.parse(content)
        if (parsed == null) {
            _state.update { it.copy(importError = "CSV konnte nicht gelesen werden. Bitte prüfe das Format.") }
        } else {
            _state.update { it.copy(pendingImport = parsed, importError = null) }
        }
    }

    fun dismissImport() {
        _state.update { it.copy(pendingImport = null, importError = null) }
    }

    fun dismissError() {
        _state.update { it.copy(importError = null) }
    }

    fun dismissSuccess() {
        _state.update { it.copy(importSuccess = false) }
    }

    fun confirmImport(sessionName: String) {
        val parsed = _state.value.pendingImport ?: return
        viewModelScope.launch {
            try {
                val config = rulesetRepository.getDefault()
                    ?: rulesetRepository.observeAll().first().firstOrNull()
                    ?: return@launch

                val gameTypes = rulesetRepository.getEnabledGameTypes(config.id)
                val fallbackGameType = gameTypes.firstOrNull() ?: return@launch

                val sessionId = sessionRepository.create(
                    name = sessionName,
                    gameConfigId = config.id,
                )

                val playerIdMap = mutableMapOf<String, Long>()
                parsed.playerNames.forEachIndexed { index, name ->
                    val existing = playerRepository.getByNameExact(name)
                    val playerId = if (existing != null) existing.id else playerRepository.insert(name)
                    playerIdMap[name] = playerId
                    sessionRepository.addPlayer(sessionId, playerId, name, index)
                }

                val balanceAccum = parsed.playerNames.associateWith { 0 }.toMutableMap()

                for (round in parsed.rounds) {
                    val gt = gameTypes.firstOrNull { it.name.equals(round.gameTypeName, ignoreCase = true) }
                        ?: fallbackGameType
                    val declarerId = playerIdMap[round.declarerName]
                    val partnerId = playerIdMap[round.partnerName].takeIf { round.partnerName.isNotBlank() }

                    val roundModel = Round(
                        sessionId = sessionId,
                        gameTypeId = gt.id,
                        gameTypeName = round.gameTypeName,
                        gameCategory = gt.category,
                        declarerId = declarerId,
                        partnerId = partnerId,
                        result = round.result,
                        valuePts = round.valuePts,
                    )

                    val payments = round.payments.mapKeys { (name, _) ->
                        playerIdMap[name] ?: return@mapKeys -1L
                    }.filterKeys { it != -1L }

                    roundRepository.insert(roundModel, payments)

                    for ((name, amount) in round.payments) {
                        balanceAccum[name] = (balanceAccum[name] ?: 0) + amount
                    }
                }

                for ((name, balance) in balanceAccum) {
                    val playerId = playerIdMap[name] ?: continue
                    sessionRepository.updatePlayerBalance(sessionId, playerId, balance)
                    playerRepository.updateBalance(playerId, balance)
                }

                sessionRepository.finish(sessionId)

                _state.update { it.copy(pendingImport = null, importSuccess = true) }
            } catch (e: Exception) {
                _state.update { it.copy(importError = "Import fehlgeschlagen: ${e.message}") }
            }
        }
    }
}
