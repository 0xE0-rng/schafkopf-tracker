package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.domain.model.Player
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlayerListViewModel(
    private val playerRepository: PlayerRepository,
) : ViewModel() {

    val players = playerRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addPlayer(name: String) {
        viewModelScope.launch {
            playerRepository.insert(name)
        }
    }

    fun renamePlayer(id: Long, name: String) {
        viewModelScope.launch {
            playerRepository.rename(id, name)
        }
    }
}
