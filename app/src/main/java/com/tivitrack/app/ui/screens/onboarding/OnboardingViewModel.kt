package com.tivitrack.app.ui.screens.onboarding

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tivitrack.app.data.backup.TvtBackupManager
import com.tivitrack.app.data.local.TiviTrackDatabase
import com.tivitrack.app.data.repository.LocalTrackingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingRestoreUiState(
    val pendingRestoreUri: Uri? = null,
    val isRestoring: Boolean = false,
    val restoreError: String? = null
)

class OnboardingViewModel(
    private val backupManager: TvtBackupManager
) : ViewModel() {

    private val _restoreState = MutableStateFlow(OnboardingRestoreUiState())
    val restoreState: StateFlow<OnboardingRestoreUiState> = _restoreState.asStateFlow()

    fun onBackupFileSelected(uri: Uri) {
        _restoreState.update {
            it.copy(
                pendingRestoreUri = uri,
                restoreError = null
            )
        }
    }

    fun dismissRestoreDialog() {
        _restoreState.update {
            it.copy(
                pendingRestoreUri = null,
                restoreError = null
            )
        }
    }

    fun confirmRestore(
        password: String,
        onSuccess: () -> Unit
    ) {
        val uri = _restoreState.value.pendingRestoreUri ?: return
        _restoreState.update { it.copy(isRestoring = true, restoreError = null) }

        viewModelScope.launch {
            try {
                backupManager.importBackup(uri, password)
                _restoreState.update {
                    it.copy(
                        pendingRestoreUri = null,
                        isRestoring = false,
                        restoreError = null
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _restoreState.update {
                    it.copy(
                        isRestoring = false,
                        restoreError = e.localizedMessage ?: "No se pudo restaurar el respaldo."
                    )
                }
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val database = TiviTrackDatabase.getInstance(appContext)
                val repository = LocalTrackingRepository(database)
                val backupManager = TvtBackupManager(appContext, repository)
                OnboardingViewModel(backupManager)
            }
        }
    }
}
