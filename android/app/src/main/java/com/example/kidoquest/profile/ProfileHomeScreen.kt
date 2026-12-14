package com.example.kidoquest.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.story.StoryPlaybackMiniPlayer
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.theme.KidoPageBrush
import com.example.kidoquest.ui.KidoBottomNavBar
import com.example.kidoquest.ui.KidoNavTab

@Composable
fun ProfileHomeScreen(
    displayName: String,
    email: String,
    avatar: AvatarSelection,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onLogout: () -> Unit,
    isLoggingOut: Boolean,
    onHome: () -> Unit,
    onLibrary: () -> Unit,
    notificationsEnabled: Boolean,
    onNotificationsChanged: (Boolean) -> Unit,
    fontScale: Float,
    onFontScaleChanged: (Float) -> Unit,
    isDarkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
    previewDialog: ProfileDialogPreview? = null,
) {
    var showSettings by remember(previewDialog) { mutableStateOf(previewDialog == ProfileDialogPreview.SETTINGS) }
    var showHelp by remember(previewDialog) { mutableStateOf(previewDialog == ProfileDialogPreview.HELP) }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column {
                StoryPlaybackMiniPlayer()
                KidoBottomNavBar(selected = KidoNavTab.PROFILE, onHome = onHome, onLibrary = onLibrary, onProfile = {})
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().let { base ->
                if (isDarkMode) base.background(MaterialTheme.colorScheme.background)
                else base.background(KidoPageBrush())
            }
                .padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại", tint = MaterialTheme.colorScheme.onSurface)
                }
                Text("Hồ sơ", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            }
            Card(
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    UserAvatarImage(avatar, null, Modifier.size(72.dp).clip(CircleShape))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(displayName.ifBlank { "Bạn nhỏ" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(email.ifBlank { "Chưa có email" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp)) {
                Column {
                    ProfileMenuRow("Chỉnh sửa hồ sơ", "Cập nhật tên, ảnh đại diện và thông tin tài khoản", Icons.Default.Edit, onEditProfile)
                    ProfileMenuRow("Cài đặt", "Thông báo, cỡ chữ và giao diện", Icons.Default.Settings) { showSettings = true }
                    ProfileMenuRow("Trợ giúp và hỗ trợ", "Cách sử dụng và thông tin liên hệ", Icons.AutoMirrored.Filled.HelpOutline) { showHelp = true }
                }
            }
            Button(
                onClick = onLogout, enabled = !isLoggingOut,
                modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text(if (isLoggingOut) "Đang đăng xuất…" else "Đăng xuất", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (showSettings) AlertDialog(
        onDismissRequest = { showSettings = false },
        title = { Text("Cài đặt", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = KidoGreen)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("Thông báo", fontWeight = FontWeight.SemiBold)
                        Text("Cho phép nhận thông báo từ ứng dụng", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = notificationsEnabled, onCheckedChange = onNotificationsChanged)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.TextFields, contentDescription = null, tint = KidoGreen)
                        Text("Cỡ chữ", modifier = Modifier.padding(start = 12.dp), fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.9f to "Nhỏ", 1f to "Vừa", 1.15f to "Lớn").forEach { (scale, label) ->
                            val selected = fontScale == scale
                            TextButton(onClick = { onFontScaleChanged(scale) }) {
                                Text(if (selected) "✓ $label" else label, color = if (selected) KidoGreen else MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Brightness4, contentDescription = null, tint = KidoGreen)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("Chế độ tối", fontWeight = FontWeight.SemiBold)
                        Text(if (isDarkMode) "Đang bật giao diện tối" else "Đang dùng giao diện sáng", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = isDarkMode, onCheckedChange = onDarkModeChanged)
                }
            }
        },
        confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Xong") } },
    )
    if (showHelp) AlertDialog(
        onDismissRequest = { showHelp = false },
        title = { Text("Trợ giúp và hỗ trợ", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Cách sử dụng KidoQuest\n• Chọn truyện hoặc tạo hành trình mới.\n• Nghe truyện và chọn hướng đi cho nhân vật.\n• Mở Thư viện để tiếp tục các hành trình đã lưu.\n• Vào Hồ sơ để chỉnh sửa thông tin và cài đặt.")
                Text("Hỗ trợ:", fontWeight = FontWeight.Medium)
                Text("Kidoquest118@gmail.com", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = { TextButton(onClick = { showHelp = false }) { Text("Đóng") } },
    )
}

enum class ProfileDialogPreview { SETTINGS, HELP }

@Composable
private fun ProfileMenuRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = KidoGreen, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(name = "Hồ sơ chính", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
internal fun ProfileHomeScreenPreview() {
    KidoQuestTheme {
        ProfileHomeScreen(
            displayName = "Bé Na",
            email = "be.na@example.com",
            avatar = AvatarPresets.default,
            onBack = {},
            onEditProfile = {},
            onLogout = {},
            isLoggingOut = false,
            onHome = {},
            onLibrary = {},
            notificationsEnabled = true,
            onNotificationsChanged = {},
            fontScale = 1f,
            onFontScaleChanged = {},
            isDarkMode = false,
            onDarkModeChanged = {},
        )
    }
}

@Preview(name = "Cài đặt hồ sơ", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
internal fun ProfileSettingsPreview() {
    KidoQuestTheme {
        ProfileHomeScreen(
            displayName = "Bé Na", email = "be.na@example.com", avatar = AvatarPresets.default,
            onBack = {}, onEditProfile = {}, onLogout = {}, isLoggingOut = false,
            onHome = {}, onLibrary = {}, notificationsEnabled = true,
            onNotificationsChanged = {}, fontScale = 1f, onFontScaleChanged = {},
            isDarkMode = false, onDarkModeChanged = {}, previewDialog = ProfileDialogPreview.SETTINGS,
        )
    }
}

@Preview(name = "Trợ giúp và hỗ trợ", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
internal fun ProfileHelpPreview() {
    KidoQuestTheme {
        ProfileHomeScreen(
            displayName = "Bé Na", email = "be.na@example.com", avatar = AvatarPresets.default,
            onBack = {}, onEditProfile = {}, onLogout = {}, isLoggingOut = false,
            onHome = {}, onLibrary = {}, notificationsEnabled = true,
            onNotificationsChanged = {}, fontScale = 1f, onFontScaleChanged = {},
            isDarkMode = false, onDarkModeChanged = {}, previewDialog = ProfileDialogPreview.HELP,
        )
    }
}
