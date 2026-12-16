package eu.neondrift.schafkopf.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.neondrift.schafkopf.data.SessionImportService
import eu.neondrift.schafkopf.data.repository.SettingsRepository
import eu.neondrift.schafkopf.domain.CsvImporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsState(
    val displayInCents: Boolean = false,
    val pendingImport: CsvImporter.ParsedSession? = null,
    val isImporting: Boolean = false,
    val importError: String? = null,
    val importSuccess: Boolean = false,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val importService: SessionImportService,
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
        val s = _state.value
        if (s.isImporting) return
        val parsed = s.pendingImport ?: return
        _state.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            try {
                val sessionId = importService.import(parsed, sessionName)
                if (sessionId == null) {
                    _state.update { it.copy(isImporting = false, importError = "Kein Regelsatz vorhanden.") }
                    return@launch
                }
                _state.update { it.copy(isImporting = false, pendingImport = null, importSuccess = true) }
            } catch (e: Exception) {
                _state.update { it.copy(isImporting = false, importError = "Import fehlgeschlagen: ${e.message}") }
            }
        }
    }
}
