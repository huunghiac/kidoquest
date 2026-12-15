package com.example.kidoquest.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kidoquest.auth.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileAuthState(
    val isLoggingOut: Boolean = false,
    val logoutCompleted: Boolean = false,
    val logoutWarning: String? = null,
)

class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val authRepository = AuthRepository(application)
    private val mutableAuthState = MutableStateFlow(ProfileAuthState())
    val authState = mutableAuthState.asStateFlow()

    suspend fun updateDisplayName(displayName: String, userId: String): Result<String> =
        authRepository.updateDisplayName(displayName, userId)

    suspend fun changePassword(currentPassword: String, newPassword: String, userId: String): Result<Unit> =
        authRepository.changePassword(currentPassword, newPassword, userId)

    fun logout() {
        if (mutableAuthState.value.isLoggingOut || mutableAuthState.value.logoutCompleted) return
        mutableAuthState.value = ProfileAuthState(isLoggingOut = true)
        viewModelScope.launch {
            try {
                val result = authRepository.logout()
                mutableAuthState.value = ProfileAuthState(
                    logoutCompleted = true,
                    logoutWarning = if (result.serverRevoked) null else result.message,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableAuthState.value = ProfileAuthState(
                    logoutCompleted = true,
                    logoutWarning = error.message ?: "Đã xóa phiên trên thiết bị nhưng chưa xác nhận với máy chủ.",
                )
            }
        }
    }
}
