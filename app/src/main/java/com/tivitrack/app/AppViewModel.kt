package com.tivitrack.app

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tivitrack.app.data.local.TiviTrackDatabase
import com.tivitrack.app.data.repository.LocalTrackingRepository
import com.tivitrack.app.domain.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
    val isProfileLoaded: Boolean = false,
    val userProfile: UserProfile = UserProfile(
        name = "",
        onboardingCompleted = false
    )
)

class AppViewModel(
    private val repository: LocalTrackingRepository
) : ViewModel() {

    val uiState: StateFlow<AppUiState> = repository.userProfile
        .map { profile ->
            AppUiState(
                isProfileLoaded = true,
                userProfile = profile
            )
        }
        .catch {
            emit(AppUiState(isProfileLoaded = true))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppUiState()
        )

    fun completeOnboarding(name: String) {
        viewModelScope.launch {
            try {
                repository.saveUserProfile(
                    uiState.value.userProfile.copy(
                        name = name.trim(),
                        onboardingCompleted = true
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Evita cierre inesperado si falla la escritura local del perfil
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val database = TiviTrackDatabase.getInstance(context)
                AppViewModel(LocalTrackingRepository(database))
            }
        }
    }
}
