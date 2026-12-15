package com.example.kidoquest.profile

import android.graphics.Bitmap
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.kidoquest.R
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.home.MainActivity
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileActivity : ComponentActivity() {
    private val profile by viewModels<ProfileViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureKidoSystemBars()
        val session = AuthSessionStore(this).read()
        val userId = session?.userId
        val initialDisplayName = session?.displayName?.ifBlank {
            intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        } ?: intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = session?.email ?: intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        val avatarStore = AvatarStore(this)
        val settings = getSharedPreferences("kidoquest_profile_settings", MODE_PRIVATE)
        setContent {
            var editingProfile by remember { mutableStateOf(false) }
            var notificationsEnabled by remember { mutableStateOf(settings.getBoolean("notifications", true)) }
            var fontScale by remember { mutableStateOf(settings.getFloat("font_scale", 1f)) }
            var darkMode by remember { mutableStateOf(settings.getBoolean("dark_mode", false)) }
            KidoQuestTheme(darkTheme = darkMode, fontScale = fontScale) {
                val authState by profile.authState.collectAsStateWithLifecycle()
                var displayName by remember { mutableStateOf(initialDisplayName) }
                var avatar by remember { mutableStateOf(avatarStore.read(userId)) }
                var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }
                val galleryPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia(),
                ) { uri ->
                    if (uri != null) {
                        Toast.makeText(
                            this@ProfileActivity,
                            R.string.profile_avatar_loading,
                            Toast.LENGTH_SHORT,
                        ).show()
                        lifecycleScope.launch {
                            val loaded = withContext(Dispatchers.IO) {
                                avatarStore.decodeForCrop(uri)
                            }
                            if (loaded != null) {
                                cropBitmap = loaded
                            } else {
                                Toast.makeText(
                                    this@ProfileActivity,
                                    R.string.profile_avatar_error,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }
                }
                LaunchedEffect(authState.logoutCompleted) {
                    if (authState.logoutCompleted) {
                        authState.logoutWarning?.let { warning ->
                            Toast.makeText(
                                this@ProfileActivity,
                                warning,
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                        AuthActions.openLogin(this@ProfileActivity)
                    }
                }
                if (editingProfile) ProfileScreen(
                    displayName = displayName,
                    email = email,
                    isConnected = session != null,
                    isLoggingOut = authState.isLoggingOut,
                    avatar = avatar,
                    cropBitmap = cropBitmap,
                    onSaveDisplayName = { newName ->
                        if (userId == null) {
                            Result.failure(IllegalStateException(getString(R.string.profile_name_requires_account)))
                        } else {
                            profile.updateDisplayName(newName, userId).onSuccess { displayName = it }
                        }
                    },
                    onChangePassword = { currentPassword, newPassword ->
                        if (userId == null) {
                            Result.failure(IllegalStateException("Cần đăng nhập để đổi mật khẩu."))
                        } else {
                            profile.changePassword(currentPassword, newPassword, userId)
                        }
                    },
                    onChangePasswordSucceeded = {
                        Toast.makeText(
                            this@ProfileActivity,
                            "Đổi mật khẩu thành công.",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onSelectPresetAvatar = { presetId ->
                        avatar = avatarStore.savePreset(userId, presetId)
                    },
                    onPickGalleryAvatar = {
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onCancelAvatarCrop = { cropBitmap = null },
                    onConfirmAvatarCrop = { cropRect ->
                        val source = cropBitmap
                        if (source != null) {
                            cropBitmap = null
                            Toast.makeText(
                                this@ProfileActivity,
                                R.string.profile_avatar_saving,
                                Toast.LENGTH_SHORT,
                            ).show()
                            lifecycleScope.launch {
                                val saved = withContext(Dispatchers.IO) {
                                    avatarStore.saveCropped(userId, source, cropRect)
                                }
                                source.recycle()
                                if (saved != null) {
                                    avatar = saved
                                } else {
                                    Toast.makeText(
                                        this@ProfileActivity,
                                        R.string.profile_avatar_error,
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }
                        }
                    },
                    onBack = { editingProfile = false },
                    onHome = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            },
                        )
                        finish()
                    },
                    onLibrary = {
                        startActivity(
                            Intent(this, LibraryActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                                putExtra(AuthActions.EXTRA_EMAIL, email)
                            },
                        )
                        finish()
                    },
                    onLogout = profile::logout,
                ) else ProfileHomeScreen(
                    displayName = displayName.ifBlank { email.substringBefore("@").ifBlank { "Bạn nhỏ" } },
                    email = email,
                    avatar = avatar,
                    onBack = { finish() },
                    onEditProfile = { editingProfile = true },
                    onLogout = profile::logout,
                    isLoggingOut = authState.isLoggingOut,
                    onHome = {
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        })
                        finish()
                    },
                    onLibrary = {
                        startActivity(Intent(this, LibraryActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
                        finish()
                    },
                    notificationsEnabled = notificationsEnabled,
                    onNotificationsChanged = { enabled ->
                        notificationsEnabled = enabled
                        settings.edit().putBoolean("notifications", enabled).apply()
                    },
                    fontScale = fontScale,
                    onFontScaleChanged = { scale ->
                        fontScale = scale
                        settings.edit().putFloat("font_scale", scale).apply()
                    },
                    isDarkMode = darkMode,
                    onDarkModeChanged = { enabled ->
                        darkMode = enabled
                        settings.edit().putBoolean("dark_mode", enabled).apply()
                        configureKidoSystemBars(enabled)
                    },
                )
            }
        }
    }
}
