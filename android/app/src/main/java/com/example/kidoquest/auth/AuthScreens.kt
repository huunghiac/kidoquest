package com.example.kidoquest.auth

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoQuestTheme

@Composable
fun WelcomeScreen(
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KidoCream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .background(KidoOrange, CircleShape)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.sparkle_icon),
                color = KidoInk,
                style = MaterialTheme.typography.headlineMedium
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.app_name),
            color = KidoBlueDark,
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.welcome_tagline),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(36.dp))
        PrimaryActionButton(
            text = stringResource(R.string.login),
            onClick = onLogin
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onRegister,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = KidoBlueDark
            )
        ) {
            Text(stringResource(R.string.welcome_create_account))
        }
    }
}

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onOpenRegister: () -> Unit,
    onLogin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var emailError by rememberSaveable { mutableIntStateOf(0) }
    var passwordError by rememberSaveable { mutableIntStateOf(0) }

    AuthScreenFrame(
        title = stringResource(R.string.login_title),
        subtitle = stringResource(R.string.login_description),
        onBack = onBack,
        modifier = modifier
    ) {
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                emailError = 0
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.email_label)) },
            placeholder = { Text(stringResource(R.string.email_hint)) },
            singleLine = true,
            isError = emailError != 0,
            supportingText = {
                if (emailError != 0) Text(stringResource(emailError))
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            )
        )
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                passwordError = 0
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_label)) },
            placeholder = { Text(stringResource(R.string.password_hint)) },
            singleLine = true,
            isError = passwordError != 0,
            supportingText = {
                if (passwordError != 0) Text(stringResource(passwordError))
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            )
        )
        PrimaryActionButton(text = stringResource(R.string.login)) {
            when {
                !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() ->
                    emailError = R.string.error_invalid_email
                password.isBlank() ->
                    passwordError = R.string.error_required_password
                else -> onLogin(email.trim())
            }
        }
        Text(
            text = stringResource(R.string.login_demo_notice),
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        TextButton(
            onClick = onOpenRegister,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.login_switch_register))
        }
    }
}

@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onRegister: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var nameError by rememberSaveable { mutableIntStateOf(0) }
    var emailError by rememberSaveable { mutableIntStateOf(0) }
    var passwordError by rememberSaveable { mutableIntStateOf(0) }
    var confirmPasswordError by rememberSaveable { mutableIntStateOf(0) }

    AuthScreenFrame(
        title = stringResource(R.string.register_title),
        subtitle = stringResource(R.string.register_description),
        onBack = onBack,
        modifier = modifier
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                nameError = 0
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.display_name_label)) },
            placeholder = { Text(stringResource(R.string.display_name_hint)) },
            singleLine = true,
            isError = nameError != 0,
            supportingText = {
                if (nameError != 0) Text(stringResource(nameError))
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            )
        )
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                emailError = 0
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.email_label)) },
            placeholder = { Text(stringResource(R.string.email_hint)) },
            singleLine = true,
            isError = emailError != 0,
            supportingText = {
                if (emailError != 0) Text(stringResource(emailError))
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            )
        )
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                passwordError = 0
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_label)) },
            placeholder = { Text(stringResource(R.string.password_length_hint)) },
            singleLine = true,
            isError = passwordError != 0,
            supportingText = {
                if (passwordError != 0) Text(stringResource(passwordError))
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            )
        )
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
                confirmPassword = it
                confirmPasswordError = 0
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.confirm_password_label)) },
            placeholder = { Text(stringResource(R.string.confirm_password_hint)) },
            singleLine = true,
            isError = confirmPasswordError != 0,
            supportingText = {
                if (confirmPasswordError != 0) Text(stringResource(confirmPasswordError))
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            )
        )
        PrimaryActionButton(text = stringResource(R.string.register)) {
            when {
                name.isBlank() -> nameError = R.string.error_required_name
                !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() ->
                    emailError = R.string.error_invalid_email
                password.length < 8 -> passwordError = R.string.error_short_password
                password != confirmPassword ->
                    confirmPasswordError = R.string.error_password_mismatch
                else -> onRegister(name.trim(), email.trim())
            }
        }
        Text(
            text = stringResource(R.string.register_demo_notice),
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        TextButton(
            onClick = onOpenLogin,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.register_switch_login))
        }
    }
}

@Composable
private fun AuthScreenFrame(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KidoCream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back_button))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = KidoInk)
        Text(
            text = subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge
        )
        content()
    }
}

@Composable
private fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = KidoOrange,
            contentColor = KidoInk
        )
    ) {
        Text(text)
    }
}

@Preview(showBackground = true)
@Composable
private fun WelcomeScreenPreview() {
    KidoQuestTheme {
        WelcomeScreen(onLogin = {}, onRegister = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    KidoQuestTheme {
        LoginScreen(onBack = {}, onOpenRegister = {}, onLogin = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun RegisterScreenPreview() {
    KidoQuestTheme {
        RegisterScreen(onBack = {}, onOpenLogin = {}, onRegister = { _, _ -> })
    }
}
