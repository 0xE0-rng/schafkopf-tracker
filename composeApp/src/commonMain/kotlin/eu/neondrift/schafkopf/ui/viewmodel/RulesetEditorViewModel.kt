package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RulesetEditorState(
    val config: GameConfig? = null,
    val gameTypes: List<GameType> = emptyList(),
    val isSaved: Boolean = false,
)

class RulesetEditorViewModel(
    private val configId: Long,
    private val rulesetRepository: RulesetRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RulesetEditorState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val config = rulesetRepository.getById(configId)
            val gameTypes = rulesetRepository.getGameTypes(configId)
            _state.update { s ->
                s.copy(config = config, gameTypes = gameTypes)
            }
        }
    }

    fun updateConfig(config: GameConfig) {
        _state.update { s -> s.copy(config = config) }
    }

    fun saveConfig() {
        val config = _state.value.config ?: return
        viewModelScope.launch {
            rulesetRepository.update(config)
            _state.update { s -> s.copy(isSaved = true) }
        }
    }

    fun addGameType(gameType: GameType) {
        viewModelScope.launch {
            val id = rulesetRepository.insertGameType(gameType)
            val types = rulesetRepository.getGameTypes(configId)
            _state.update { s -> s.copy(gameTypes = types) }
        }
    }

    fun updateGameType(gameType: GameType) {
        viewModelScope.launch {
            rulesetRepository.updateGameType(gameType)
            val types = rulesetRepository.getGameTypes(configId)
            _state.update { s -> s.copy(gameTypes = types) }
        }
    }

    fun deleteGameType(id: Long) {
        viewModelScope.launch {
            rulesetRepository.deleteGameType(id)
            val types = rulesetRepository.getGameTypes(configId)
            _state.update { s -> s.copy(gameTypes = types) }
        }
    }

    fun reorderGameType(id: Long, newOrder: Int) {
        viewModelScope.launch {
            val types = _state.value.gameTypes.toMutableList()
            val index = types.indexOfFirst { it.id == id }
            if (index >= 0) {
                val gt = types[index]
                types[index] = gt.copy(sortOrder = newOrder)
                rulesetRepository.updateGameType(types[index])
                _state.update { s -> s.copy(gameTypes = types.sortedBy { it.sortOrder }) }
            }
        }
    }
}
