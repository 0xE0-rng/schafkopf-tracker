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
    val winCount: Long = 0,
    val lossCount: Long = 0,
    val bestGame: Long? = null,
    val worstGame: Long? = null,
    val balanceHistory: List<Int> = emptyList(),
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
            val winCount = playerRepository.getWinCount(playerId)
            val lossCount = playerRepository.getLossCount(playerId)
            val bestGame = playerRepository.getBestGame(playerId)
            val worstGame = playerRepository.getWorstGame(playerId)
            val payments = playerRepository.getPaymentHistory(playerId)
            val balanceHistory = buildList {
                add(0)
                var running = 0
                payments.forEach { amount ->
                    running += amount
                    add(running)
                }
            }
            _state.update {
                it.copy(
                    player = player,
                    sessionCount = sessionCount,
                    roundCount = roundCount,
                    winCount = winCount,
                    lossCount = lossCount,
                    bestGame = bestGame,
                    worstGame = worstGame,
                    balanceHistory = balanceHistory,
                )
            }
        }
    }

    fun rename(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            if (playerRepository.existsByName(trimmed, excludePlayerId = playerId)) return@launch
            playerRepository.rename(playerId, trimmed)
            val player = playerRepository.getById(playerId)
            _state.update { it.copy(player = player) }
        }
    }
}
