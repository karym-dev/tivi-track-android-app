package com.tivitrack.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.SingletonImageLoader
import com.tivitrack.app.data.backup.TvtBackupManager
import com.tivitrack.app.data.local.TiviTrackDatabase
import com.tivitrack.app.data.repository.LocalTrackingRepository
import com.tivitrack.app.domain.model.UserProfile
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val userProfile: UserProfile = UserProfile(
        name = "",
        onboardingCompleted = true
    ),
    val cacheSizeLabel: String = "0 KB",
    val pendingExportUri: Uri? = null,
    val pendingImportUri: Uri? = null,
    val isBackupWorking: Boolean = false,
    val backupDialogError: String? = null,
    val statusMessage: String? = null
)

class SettingsViewModel(
    private val appContext: Context,
    private val repository: LocalTrackingRepository,
    private val backupManager: TvtBackupManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        observeProfile()
        refreshCacheSize()
    }

    fun updateUserName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            try {
                repository.saveUserProfile(
                    _uiState.value.userProfile.copy(name = trimmed)
                )
                _uiState.update { it.copy(statusMessage = "Nombre actualizado.") }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(statusMessage = "No se pudo actualizar el nombre.") }
            }
        }
    }

    fun onExportLocationSelected(uri: Uri) {
        _uiState.update {
            it.copy(
                pendingExportUri = uri,
                backupDialogError = null
            )
        }
    }

    fun dismissExportDialog() {
        _uiState.update {
            it.copy(
                pendingExportUri = null,
                backupDialogError = null
            )
        }
    }

    fun confirmExport(password: String) {
        val uri = _uiState.value.pendingExportUri ?: return
        _uiState.update { it.copy(isBackupWorking = true, backupDialogError = null) }

        viewModelScope.launch {
            try {
                backupManager.exportBackup(uri, password)
                _uiState.update {
                    it.copy(
                        isBackupWorking = false,
                        pendingExportUri = null,
                        backupDialogError = null,
                        statusMessage = "Respaldo .tvtbackup exportado correctamente."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBackupWorking = false,
                        backupDialogError = e.localizedMessage ?: "No se pudo exportar el respaldo."
                    )
                }
            }
        }
    }

    fun onImportFileSelected(uri: Uri) {
        _uiState.update {
            it.copy(
                pendingImportUri = uri,
                backupDialogError = null
            )
        }
    }

    fun dismissImportDialog() {
        _uiState.update {
            it.copy(
                pendingImportUri = null,
                backupDialogError = null
            )
        }
    }

    fun confirmImport(password: String) {
        val uri = _uiState.value.pendingImportUri ?: return
        _uiState.update { it.copy(isBackupWorking = true, backupDialogError = null) }

        viewModelScope.launch {
            try {
                backupManager.importBackup(uri, password)
                _uiState.update {
                    it.copy(
                        isBackupWorking = false,
                        pendingImportUri = null,
                        backupDialogError = null,
                        statusMessage = "Respaldo restaurado correctamente."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBackupWorking = false,
                        backupDialogError = e.localizedMessage ?: "No se pudo restaurar el respaldo."
                    )
                }
            }
        }
    }

    fun clearImageCache() {
        viewModelScope.launch {
            try {
                clearCoilMediaCache()
                refreshCacheSize()
                _uiState.update { it.copy(statusMessage = "Caché de imágenes limpiada.") }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(statusMessage = "No se pudo limpiar la caché de imágenes.") }
            }
        }
    }

    fun resetLibrary() {
        viewModelScope.launch {
            try {
                repository.clearLibrary()
                clearCoilMediaCache()
                refreshCacheSize()
                _uiState.update {
                    it.copy(statusMessage = "Biblioteca y caché multimedia limpiadas. Tu perfil se conservó.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(statusMessage = "No se pudo reiniciar la biblioteca.") }
            }
        }
    }

    private suspend fun clearCoilMediaCache() {
        withContext(Dispatchers.IO) {
            val imageLoader = SingletonImageLoader.get(appContext)
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun observeProfile() {
        viewModelScope.launch {
            repository.userProfile.collect { profile ->
                _uiState.update { it.copy(userProfile = profile) }
            }
        }
    }

    private fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = try {
                withContext(Dispatchers.IO) {
                    SingletonImageLoader.get(appContext).diskCache?.size ?: 0L
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                0L
            }
            _uiState.update { it.copy(cacheSizeLabel = formatCacheSize(bytes)) }
        }
    }

    private fun formatCacheSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        return if (kb < 1024.0) {
            String.format(Locale.US, "%.0f KB", kb)
        } else {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val database = TiviTrackDatabase.getInstance(appContext)
                val repository = LocalTrackingRepository(database)
                val backupManager = TvtBackupManager(appContext, repository)
                SettingsViewModel(
                    appContext = appContext,
                    repository = repository,
                    backupManager = backupManager
                )
            }
        }
    }
}
