package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.domain.model.Player
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerDetailState(
    val player: Player? = null,
    val sessionCount: Long = 0,
    val roundCount: Long = 0,
)

class PlayerDetailViewModel(
    private val playerId: Long,
    private val playerRepository: PlayerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PlayerDetailState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val player = playerRepository.getById(playerId)
            val sessionCount = playerRepository.getSessionCount(playerId)
            val roundCount = playerRepository.getRoundCount(playerId)
            _state.update { it.copy(player = player, sessionCount = sessionCount, roundCount = roundCount) }
        }
    }

    fun rename(name: String) {
        viewModelScope.launch {
            playerRepository.rename(playerId, name)
            val player = playerRepository.getById(playerId)
            _state.update { it.copy(player = player) }
        }
    }
}
