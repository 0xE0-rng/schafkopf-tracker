package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.ModifierRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.Modifier
import eu.neondrift.schafkopf.domain.model.RamschContraType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RulesetEditorState(
    val config: GameConfig? = null,
    val gameTypes: List<GameType> = emptyList(),
    val modifiers: List<Modifier> = emptyList(),
    val isSaved: Boolean = false,
    val isDefault: Boolean = false,
    val defaultSnackbarVisible: Boolean = false,
)

class RulesetEditorViewModel(
    private val configId: Long,
    private val rulesetRepository: RulesetRepository,
    private val modifierRepository: ModifierRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RulesetEditorState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val config = rulesetRepository.getById(configId)
            val gameTypes = rulesetRepository.getGameTypes(configId)
            val modifiers = modifierRepository.getByConfig(configId)
            _state.update { s ->
                s.copy(
                    config = config,
                    gameTypes = gameTypes,
                    modifiers = modifiers,
                    isDefault = config?.isDefault ?: false,
                )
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
            rulesetRepository.insertGameType(gameType)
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

    fun addModifier(modifier: Modifier) {
        viewModelScope.launch {
            modifierRepository.insert(modifier)
            val modifiers = modifierRepository.getByConfig(configId)
            _state.update { s -> s.copy(modifiers = modifiers) }
        }
    }

    fun updateModifier(modifier: Modifier) {
        viewModelScope.launch {
            modifierRepository.update(modifier)
            val modifiers = modifierRepository.getByConfig(configId)
            _state.update { s -> s.copy(modifiers = modifiers) }
        }
    }

    fun deleteModifier(id: Long) {
        viewModelScope.launch {
            modifierRepository.delete(id)
            val modifiers = modifierRepository.getByConfig(configId)
            _state.update { s -> s.copy(modifiers = modifiers) }
        }
    }

    fun setAsDefault() {
        viewModelScope.launch {
            rulesetRepository.setAsDefault(configId)
            _state.update { s ->
                s.copy(
                    isDefault = true,
                    config = s.config?.copy(isDefault = true),
                    defaultSnackbarVisible = true,
                )
            }
        }
    }

    fun dismissDefaultSnackbar() {
        _state.update { s -> s.copy(defaultSnackbarVisible = false) }
    }

    fun toYaml(): String {
        val s = _state.value
        val config = s.config ?: return ""
        val sb = StringBuilder()
        sb.appendLine("name: ${config.name}")
        sb.appendLine("laufende_unit_pts: ${config.laufendeUnitPts}")
        sb.appendLine("schneider_bonus_pts: ${config.schneiderBonusPts}")
        sb.appendLine("schwarz_bonus_pts: ${config.schwarzBonusPts}")
        sb.appendLine("ramsch:")
        sb.appendLine("  enabled: ${config.ramschEnabled}")
        sb.appendLine("  contra_type: ${config.ramschContraType.name}")
        if (config.ramschContraType == RamschContraType.PERSONAL) {
            sb.appendLine("  contra_bonus_pts: ${config.ramschContraBonusPts}")
        }
        sb.appendLine("  durchmarsch_threshold: ${config.ramschDurchmarschThreshold}")
        sb.appendLine("  jungfrau_enabled: ${config.ramschJungfrauEnabled}")
        if (config.ramschJungfrauEnabled) {
            sb.appendLine("  jungfrau_stacks: ${config.ramschJungfrauStacks}")
        }
        if (s.modifiers.isNotEmpty()) {
            sb.appendLine("modifiers:")
            for (m in s.modifiers) {
                sb.appendLine("  - name: ${m.name}")
                if (m.icon.isNotEmpty()) sb.appendLine("    icon: ${m.icon}")
                sb.appendLine("    effect: ${m.effectType.name.lowercase()}(${m.effectValue})")
                sb.appendLine("    display: ${m.displayLocation.name.lowercase()}")
                sb.appendLine("    enabled: ${m.isEnabled}")
            }
        }
        sb.appendLine("game_types:")
        for (gt in s.gameTypes) {
            sb.appendLine("  - name: ${gt.name}")
            sb.appendLine("    category: ${gt.category.name}")
            sb.appendLine("    base_value_pts: ${gt.baseValuePts}")
            if (gt.minLaufende > 0) sb.appendLine("    min_laufende: ${gt.minLaufende}")
            if (gt.isSie) sb.appendLine("    sie: true")
            sb.appendLine("    enabled: ${gt.isEnabled}")
        }
        return sb.toString().trimEnd()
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
