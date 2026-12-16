package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.domain.model.Player
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlayerListViewModel(
    private val playerRepository: PlayerRepository,
) : ViewModel() {

    val players = playerRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _duplicateNameError = MutableStateFlow<String?>(null)
    val duplicateNameError = _duplicateNameError.asStateFlow()

    fun addPlayer(name: String) {
        viewModelScope.launch {
            if (playerRepository.existsByName(name)) {
                _duplicateNameError.update { name }
            } else {
                playerRepository.insert(name)
            }
        }
    }

    fun clearDuplicateError() {
        _duplicateNameError.update { null }
    }

    fun renamePlayer(id: Long, name: String) {
        viewModelScope.launch {
            if (playerRepository.existsByName(name, excludePlayerId = id)) {
                _duplicateNameError.update { name }
            } else {
                playerRepository.rename(id, name)
            }
        }
    }

    suspend fun hasGames(id: Long): Boolean = playerRepository.hasGames(id)

    fun deletePlayer(id: Long) {
        viewModelScope.launch { playerRepository.deletePlayer(id) }
    }
}
