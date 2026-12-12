package com.example.kidoquest.auth

import android.os.Bundle
import android.util.Patterns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars
import kotlinx.coroutines.launch

class ForgotPasswordActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureKidoSystemBars()
        val authRepository = AuthRepository(this)
        setContent {
            KidoQuestTheme {
                ForgotPasswordScreen(
                    onBack = ::finish,
                    onRequestReset = authRepository::requestPasswordReset,
                )
            }
        }
    }
}

@Composable
internal fun ForgotPasswordScreen(
    initialEmail: String = "",
    initialRequestSubmitted: Boolean = false,
    onBack: () -> Unit,
    onRequestReset: suspend (String) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var requestSubmitted by rememberSaveable { mutableStateOf(initialRequestSubmitted) }
    var isLoading by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(containerColor = KidoCream, modifier = modifier.fillMaxSize()) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconButton(
                onClick = onBack,
                enabled = !isLoading,
                modifier = Modifier.size(52.dp).clip(CircleShape).background(KidoBlueLight),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại đăng nhập",
                    tint = KidoBlueDark,
                )
            }
            Text("Quên mật khẩu", style = MaterialTheme.typography.headlineSmall)
            if (requestSubmitted) {
                Text("Nếu email thuộc tài khoản KidoQuest, mật khẩu mới sẽ được gửi đến hộp thư. Hãy kiểm tra cả mục thư rác rồi dùng mật khẩu đó để đăng nhập.")
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        scope.launch {
                            isLoading = true
                            error = null
                            onRequestReset(email).onFailure {
                                error = it.message ?: "Chưa gửi lại được email."
                            }
                            isLoading = false
                        }
                    },
                ) { Text("Gửi lại mật khẩu") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } else {
                Text("Nhập email tài khoản để nhận mật khẩu mới qua email.")
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email") },
                    singleLine = true,
                    isError = error != null,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = {
                        val normalizedEmail = email.trim()
                        if (!Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
                            error = "Nhập địa chỉ email hợp lệ."
                        } else scope.launch {
                            isLoading = true
                            error = null
                            onRequestReset(normalizedEmail)
                                .onSuccess { requestSubmitted = true }
                                .onFailure { error = it.message ?: "Chưa gửi được email đặt lại." }
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading && email.isNotBlank(),
                ) {
                    if (isLoading) CircularProgressIndicator() else Text("Gửi mật khẩu mới")
                }
            }
        }
    }
}

@Preview(name = "Quên mật khẩu", showBackground = true)
@Composable
private fun ForgotPasswordRequestPreview() {
    KidoQuestTheme {
        ForgotPasswordScreen(
            initialEmail = "be@example.com",
            onBack = {},
            onRequestReset = { Result.success(Unit) },
        )
    }
}

@Preview(name = "Email đặt lại đã gửi", showBackground = true)
@Composable
private fun ForgotPasswordConfirmationPreview() {
    KidoQuestTheme {
        ForgotPasswordScreen(
            initialEmail = "be@example.com",
            initialRequestSubmitted = true,
            onBack = {},
            onRequestReset = { Result.success(Unit) },
        )
    }
}
