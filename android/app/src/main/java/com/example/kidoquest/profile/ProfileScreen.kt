package com.example.kidoquest.profile

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.story.StoryPlaybackMiniPlayer
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoCreamDark
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.theme.KidoSkyBottom
import com.example.kidoquest.theme.KidoSkyTop
import com.example.kidoquest.ui.KidoBottomNavBar
import com.example.kidoquest.ui.KidoNavTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    displayName: String,
    email: String,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onHome: () -> Unit = {},
    onLibrary: () -> Unit = {},
    avatar: AvatarSelection = AvatarPresets.default,
    cropBitmap: Bitmap? = null,
    onSaveDisplayName: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Cần đăng nhập để lưu tên hiển thị."))
    },
    onChangePassword: suspend (String, String) -> Result<Unit> = { _, _ ->
        Result.failure(IllegalStateException("Cần đăng nhập để đổi mật khẩu."))
    },
    onChangePasswordSucceeded: () -> Unit = {},
    onSelectPresetAvatar: (String) -> Unit = {},
    onPickGalleryAvatar: () -> Unit = {},
    onCancelAvatarCrop: () -> Unit = {},
    onConfirmAvatarCrop: (AvatarCropRect) -> Unit = {},
    isConnected: Boolean = false,
    isLoggingOut: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val initialVisibleName = displayName.ifBlank {
        email.substringBefore("@").takeIf { it.isNotBlank() } ?: stringResource(R.string.default_profile_name)
    }
    var visibleName by remember(displayName, email) { mutableStateOf(initialVisibleName) }
    val visibleEmail = email.ifBlank { stringResource(R.string.default_profile_email) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var editingName by remember { mutableStateOf(visibleName) }
    var nameSaveError by remember { mutableStateOf<String?>(null) }
    var isSavingName by remember { mutableStateOf(false) }
    var changePasswordError by remember { mutableStateOf<String?>(null) }
    var isChangingPassword by remember { mutableStateOf(false) }
    var launchGalleryPicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val changeAvatarDesc = stringResource(R.string.profile_change_avatar)
    val editNameDesc = stringResource(R.string.profile_edit_name)
    val emptyNameError = stringResource(R.string.profile_name_empty_error)
    val saveNameError = stringResource(R.string.profile_name_save_error)
    LaunchedEffect(launchGalleryPicker) {
        if (launchGalleryPicker) {
            launchGalleryPicker = false
            onPickGalleryAvatar()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column {
                StoryPlaybackMiniPlayer()
                KidoBottomNavBar(
                    selected = KidoNavTab.PROFILE,
                    onHome = onHome,
                    onLibrary = onLibrary,
                    onProfile = {},
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(KidoSkyTop, KidoSkyBottom, KidoCream),
                    ),
                )
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_button),
                        tint = KidoInk,
                    )
                }
                Text(
                    text = stringResource(R.string.profile),
                    color = KidoInk,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = KidoCream.copy(alpha = 0.97f),
                shadowElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .semantics { contentDescription = changeAvatarDesc }
                                .clickable { showAvatarDialog = true },
                        ) {
                            UserAvatarImage(
                                avatar = avatar,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .border(2.dp, Color.White, CircleShape),
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(30.dp),
                                shape = CircleShape,
                                color = KidoGreen,
                                border = BorderStroke(2.dp, Color.White),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.profile),
                                color = KidoBlue,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                stringResource(R.string.profile_welcome, visibleName),
                                color = KidoInk,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                stringResource(R.string.profile_adventurer_label),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    ProfileInfoRow(
                                        label = R.string.display_name_label,
                                        value = visibleName,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingName = visibleName
                                        nameSaveError = null
                                        showEditNameDialog = true
                                    },
                                    enabled = isConnected && !isSavingName,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = editNameDesc,
                                        tint = if (isConnected) KidoBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (!isConnected) {
                                Text(
                                    stringResource(R.string.profile_name_requires_account),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth().height(1.dp),
                                color = KidoCreamDark,
                            ) {}
                            ProfileInfoRow(
                                label = R.string.email_label,
                                value = visibleEmail,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            changePasswordError = null
                            showChangePasswordDialog = true
                        },
                        enabled = isConnected && !isChangingPassword,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Text("Đổi mật khẩu", fontWeight = FontWeight.Bold)
                    }
                    if (!isConnected) {
                        Text(
                            "Đăng nhập bằng tài khoản email để đổi mật khẩu.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Button(
                        onClick = onLogout,
                        enabled = !isLoggingOut,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KidoCreamDark,
                            contentColor = KidoInk,
                        ),
                    ) {
                        Text(
                            stringResource(
                                if (isLoggingOut) R.string.logging_out else R.string.logout,
                            ),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showAvatarDialog) {
        AvatarPickerDialog(
            current = avatar,
            onSelectPreset = { presetId ->
                onSelectPresetAvatar(presetId)
                showAvatarDialog = false
            },
            onPickGallery = {
                showAvatarDialog = false
                launchGalleryPicker = true
            },
            onDismiss = { showAvatarDialog = false },
        )
    }
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSavingName) showEditNameDialog = false },
            title = {
                Text(
                    stringResource(R.string.profile_edit_name),
                    color = KidoInk,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editingName,
                        onValueChange = { value ->
                            if (value.codePointCount(0, value.length) <= 40) editingName = value
                            nameSaveError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.display_name_label)) },
                        placeholder = { Text(stringResource(R.string.display_name_hint)) },
                        singleLine = true,
                        enabled = !isSavingName,
                        isError = nameSaveError != null,
                    )
                    nameSaveError?.let { message ->
                        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val value = editingName.trim()
                        if (value.isEmpty()) {
                            nameSaveError = emptyNameError
                        } else {
                            scope.launch {
                                isSavingName = true
                                val result = try {
                                    onSaveDisplayName(value)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    Result.failure(error)
                                }
                                isSavingName = false
                                result.onSuccess { savedName ->
                                    visibleName = savedName
                                    showEditNameDialog = false
                                }.onFailure { error ->
                                    nameSaveError = error.message ?: saveNameError
                                }
                            }
                        }
                    },
                    enabled = !isSavingName && editingName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
                ) {
                    Text(stringResource(if (isSavingName) R.string.profile_name_saving else R.string.profile_name_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }, enabled = !isSavingName) {
                    Text(stringResource(R.string.profile_name_cancel))
                }
            },
        )
    }
    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            isLoading = isChangingPassword,
            error = changePasswordError,
            onDismiss = { if (!isChangingPassword) showChangePasswordDialog = false },
            onEdit = { changePasswordError = null },
            onConfirm = { currentPassword, newPassword ->
                scope.launch {
                    isChangingPassword = true
                    changePasswordError = null
                    val result = try {
                        onChangePassword(currentPassword, newPassword)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                    isChangingPassword = false
                    result.onSuccess {
                        showChangePasswordDialog = false
                        onChangePasswordSucceeded()
                    }.onFailure { error ->
                        changePasswordError = error.message ?: "Chưa đổi được mật khẩu."
                    }
                }
            },
        )
    }
    cropBitmap?.let { bitmap ->
        AvatarCropDialog(
            bitmap = bitmap,
            onDismiss = onCancelAvatarCrop,
            onApply = onConfirmAvatarCrop,
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    isLoading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            Text("Đổi mật khẩu", color = KidoInk, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Nhập mật khẩu hiện tại rồi đặt mật khẩu mới.")
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; onEdit() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Mật khẩu hiện tại") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; onEdit() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Mật khẩu mới") },
                    supportingText = {
                        Text(if (newPassword.toByteArray(Charsets.UTF_8).size > 256) "Mật khẩu tối đa 256 byte." else "Ít nhất 8 ký tự")
                    },
                    singleLine = true,
                    enabled = !isLoading,
                    isError = newPassword.toByteArray(Charsets.UTF_8).size > 256,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; onEdit() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nhập lại mật khẩu mới") },
                    singleLine = true,
                    enabled = !isLoading,
                    isError = confirmPassword.isNotEmpty() && confirmPassword != newPassword,
                    supportingText = {
                        if (confirmPassword.isNotEmpty() && confirmPassword != newPassword) {
                            Text("Mật khẩu nhập lại chưa khớp.")
                        }
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(currentPassword, newPassword) },
                enabled = !isLoading && currentPassword.isNotEmpty() &&
                    newPassword.codePointCount(0, newPassword.length) >= 8 &&
                    newPassword.toByteArray(Charsets.UTF_8).size <= 256 &&
                    newPassword == confirmPassword && newPassword != currentPassword,
                colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
            ) {
                if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                else Text("Lưu mật khẩu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Hủy") }
        },
    )
}

@Preview(name = "Đổi mật khẩu", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ChangePasswordDialogPreview() {
    KidoQuestTheme {
        ChangePasswordDialog(
            isLoading = false,
            error = null,
            onDismiss = {},
            onEdit = {},
            onConfirm = { _, _ -> },
        )
    }
}

@Composable
private fun AvatarPickerDialog(
    current: AvatarSelection,
    onSelectPreset: (String) -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit,
) {
    val selectedPresetId = (current as? AvatarSelection.Preset)?.id
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.profile_choose_avatar_title),
                color = KidoInk,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AvatarPresets.all.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = preset.id == selectedPresetId
                            Image(
                                painter = painterResource(preset.resId),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) KidoGreen else KidoCreamDark,
                                        shape = CircleShape,
                                    )
                                    .clickable { onSelectPreset(preset.id) },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onPickGallery,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(stringResource(R.string.profile_choose_from_gallery))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.setup_close))
            }
        },
    )
}

@Composable
private fun ProfileInfoRow(label: Int, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(label),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            value,
            color = KidoInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
internal fun ProfileScreenPreview() {
    KidoQuestTheme {
        ProfileScreen(
            displayName = "Bé Na",
            email = "be.na@example.com",
            isConnected = true,
            onBack = {},
            onLogout = {},
        )
    }
}
