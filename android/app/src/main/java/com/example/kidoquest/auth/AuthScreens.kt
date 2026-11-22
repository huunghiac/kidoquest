package com.example.kidoquest.auth

import android.util.Patterns
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    AuthBackdrop(modifier) {
        BrandHeader()
        Spacer(Modifier.height(32.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = KidoCream.copy(alpha = 0.97f),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.welcome_tagline),
                    color = KidoBlueDark,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(22.dp))
                PrimaryActionButton(
                    text = stringResource(R.string.login),
                    onClick = onLogin
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onRegister,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFFE7BD),
                        contentColor = KidoBlueDark
                    )
                ) {
                    Text(
                        stringResource(R.string.welcome_create_account),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun LoginScreen(
    onOpenRegister: () -> Unit,
    onLogin: (String) -> Unit,
    onForgotPassword: () -> Unit,
    onSocialLogin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var emailError by rememberSaveable { mutableIntStateOf(0) }
    var passwordError by rememberSaveable { mutableIntStateOf(0) }

    AuthBackdrop(modifier) {
        BrandHeader()
        AuthCard(
            activeLogin = true,
            onLoginTab = {},
            onRegisterTab = onOpenRegister
        ) {
            AuthTextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = 0
                },
                placeholder = stringResource(R.string.auth_username_or_email),
                leadingIcon = stringResource(R.string.auth_user_icon),
                isError = emailError != 0,
                errorMessage = if (emailError != 0) stringResource(emailError) else null,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            )
            AuthTextField(
                value = password,
                onValueChange = {
                    password = it
                    passwordError = 0
                },
                placeholder = stringResource(R.string.password_hint),
                leadingIcon = stringResource(R.string.auth_key_icon),
                trailingAction = {
                    passwordVisible = !passwordVisible
                },
                trailingIconText = stringResource(
                    if (passwordVisible) R.string.auth_eye_open
                    else R.string.auth_eye_closed
                ),
                trailingContentDescription = stringResource(
                    if (passwordVisible) R.string.auth_hide_password
                    else R.string.auth_show_password
                ),
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                isError = passwordError != 0,
                errorMessage = if (passwordError != 0) stringResource(passwordError) else null,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            )
            TextButton(
                onClick = onForgotPassword,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(stringResource(R.string.auth_forgot_password))
            }
            PrimaryActionButton(text = stringResource(R.string.auth_start_adventure)) {
                when {
                    !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() ->
                        emailError = R.string.error_invalid_email
                    password.isBlank() ->
                        passwordError = R.string.error_required_password
                    else -> onLogin(email.trim())
                }
            }
        }
        SocialLoginRow(onSocialLogin)
        AccountSwitch(
            prompt = stringResource(R.string.auth_no_account),
            action = stringResource(R.string.register),
            onClick = onOpenRegister
        )
    }
}

@Composable
fun RegisterScreen(
    onOpenLogin: () -> Unit,
    onRegister: (String, String) -> Unit,
    onSocialLogin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var nameError by rememberSaveable { mutableIntStateOf(0) }
    var emailError by rememberSaveable { mutableIntStateOf(0) }
    var passwordError by rememberSaveable { mutableIntStateOf(0) }
    var confirmPasswordError by rememberSaveable { mutableIntStateOf(0) }

    AuthBackdrop(modifier) {
        BrandHeader()
        AuthCard(
            activeLogin = false,
            onLoginTab = onOpenLogin,
            onRegisterTab = {}
        ) {
            AuthTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = 0
                },
                placeholder = stringResource(R.string.display_name_hint),
                leadingIcon = stringResource(R.string.auth_user_icon),
                isError = nameError != 0,
                errorMessage = if (nameError != 0) stringResource(nameError) else null,
                imeAction = ImeAction.Next
            )
            AuthTextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = 0
                },
                placeholder = stringResource(R.string.email_hint),
                leadingIcon = stringResource(R.string.auth_email_icon),
                isError = emailError != 0,
                errorMessage = if (emailError != 0) stringResource(emailError) else null,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            )
            AuthTextField(
                value = password,
                onValueChange = {
                    password = it
                    passwordError = 0
                },
                placeholder = stringResource(R.string.password_length_hint),
                leadingIcon = stringResource(R.string.auth_key_icon),
                trailingAction = { passwordVisible = !passwordVisible },
                trailingIconText = stringResource(
                    if (passwordVisible) R.string.auth_eye_open
                    else R.string.auth_eye_closed
                ),
                trailingContentDescription = stringResource(
                    if (passwordVisible) R.string.auth_hide_password
                    else R.string.auth_show_password
                ),
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                isError = passwordError != 0,
                errorMessage = if (passwordError != 0) stringResource(passwordError) else null,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            )
            AuthTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    confirmPasswordError = 0
                },
                placeholder = stringResource(R.string.confirm_password_hint),
                leadingIcon = stringResource(R.string.auth_key_icon),
                visualTransformation = PasswordVisualTransformation(),
                isError = confirmPasswordError != 0,
                errorMessage = if (confirmPasswordError != 0) {
                    stringResource(confirmPasswordError)
                } else {
                    null
                },
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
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
        }
        SocialLoginRow(onSocialLogin)
        AccountSwitch(
            prompt = stringResource(R.string.auth_has_account),
            action = stringResource(R.string.login),
            onClick = onOpenLogin
        )
    }
}

@Composable
fun ForgotPasswordScreen(
    onBackToLogin: () -> Unit,
    onResetAttempt: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var emailError by rememberSaveable { mutableIntStateOf(0) }
    var codeError by rememberSaveable { mutableIntStateOf(0) }
    var passwordError by rememberSaveable { mutableIntStateOf(0) }
    var confirmPasswordError by rememberSaveable { mutableIntStateOf(0) }

    RecoveryBackdrop(modifier) {
        Text(
            text = stringResource(
                when (step) {
                    0 -> R.string.auth_forgot_title
                    1 -> R.string.auth_otp_title
                    else -> R.string.auth_new_password_title
                }
            ),
            color = Color(0xFF593D2A),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Text(
            text = when (step) {
                0 -> stringResource(R.string.auth_forgot_description)
                1 -> stringResource(R.string.auth_otp_description, email)
                else -> stringResource(R.string.auth_new_password_description)
            },
            color = Color(0xFF684F3C),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge
        )

        if (step > 0) {
            DemoNotice(
                text = stringResource(
                    if (step == 1) R.string.auth_otp_demo_notice
                    else R.string.auth_reset_demo_notice
                )
            )
        }

        when (step) {
            0 -> {
                AuthTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        emailError = 0
                    },
                    placeholder = stringResource(R.string.email_hint),
                    leadingIcon = stringResource(R.string.auth_email_icon),
                    containerColor = Color(0xFFFFFEF8),
                    isError = emailError != 0,
                    errorMessage = if (emailError != 0) {
                        stringResource(emailError)
                    } else {
                        null
                    },
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done
                )
                PrimaryActionButton(text = stringResource(R.string.auth_send_request)) {
                    if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                        emailError = R.string.error_invalid_email
                    } else {
                        step = 1
                    }
                }
            }

            1 -> {
                AuthTextField(
                    value = code,
                    onValueChange = {
                        code = it.filter(Char::isDigit).take(6)
                        codeError = 0
                    },
                    placeholder = stringResource(R.string.auth_code_hint),
                    leadingIcon = stringResource(R.string.auth_key_icon),
                    containerColor = Color(0xFFFFFEF8),
                    isError = codeError != 0,
                    errorMessage = if (codeError != 0) stringResource(codeError) else null,
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done
                )
                PrimaryActionButton(text = stringResource(R.string.auth_verify_code)) {
                    if (code.length != 6) {
                        codeError = R.string.error_invalid_otp
                    } else {
                        step = 2
                    }
                }
            }

            else -> {
                AuthTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        passwordError = 0
                    },
                    placeholder = stringResource(R.string.auth_new_password_hint),
                    leadingIcon = stringResource(R.string.auth_lock_icon),
                    containerColor = Color(0xFFFFFEF8),
                    visualTransformation = PasswordVisualTransformation(),
                    isError = passwordError != 0,
                    errorMessage = if (passwordError != 0) {
                        stringResource(passwordError)
                    } else {
                        null
                    },
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
                AuthTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        confirmPasswordError = 0
                    },
                    placeholder = stringResource(R.string.confirm_password_hint),
                    leadingIcon = stringResource(R.string.auth_lock_icon),
                    containerColor = Color(0xFFFFFEF8),
                    visualTransformation = PasswordVisualTransformation(),
                    isError = confirmPasswordError != 0,
                    errorMessage = if (confirmPasswordError != 0) {
                        stringResource(confirmPasswordError)
                    } else {
                        null
                    },
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                )
                PrimaryActionButton(text = stringResource(R.string.auth_reset_password)) {
                    when {
                        newPassword.length < 8 ->
                            passwordError = R.string.error_short_password
                        newPassword != confirmPassword ->
                            confirmPasswordError = R.string.error_password_mismatch
                        else -> onResetAttempt()
                    }
                }
            }
        }

        TextButton(
            onClick = {
                if (step == 0) onBackToLogin() else step -= 1
            }
        ) {
            Text(
                stringResource(
                    if (step == 0) R.string.auth_back_to_login
                    else R.string.auth_change_step
                ),
                color = Color(0xFF593D2A)
            )
        }
        Spacer(Modifier.height(4.dp))
        RecoveryIllustration()
    }
}

@Composable
private fun RecoveryBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0xFFFFFCF3))
            val hill = Path().apply {
                moveTo(0f, size.height * 0.66f)
                quadraticTo(
                    size.width * 0.42f,
                    size.height * 0.58f,
                    size.width,
                    size.height * 0.68f
                )
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(hill, Color(0xFFE7F1DC).copy(alpha = 0.72f))
            drawCircle(
                color = Color(0xFFF7E7BE).copy(alpha = 0.32f),
                radius = size.minDimension * 0.34f,
                center = Offset(size.width * 0.08f, size.height * 0.58f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
private fun RecoveryIllustration() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.auth_envelope_illustration),
            fontSize = 46.sp
        )
        Text(
            text = stringResource(R.string.auth_mail_route_illustration),
            modifier = Modifier.padding(horizontal = 14.dp),
            color = Color(0xFF8F7351),
            fontSize = 28.sp
        )
        Text(
            text = stringResource(R.string.auth_mailbox_illustration),
            fontSize = 46.sp
        )
    }
}

@Composable
private fun AuthBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier.fillMaxSize()) {
        AuthLandscape(Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
private fun AuthLandscape(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF42BDEB), Color(0xFF9BE6EF), Color(0xFF62C56F))
            )
        )
        drawCircle(
            color = Color(0xFFFFD75E),
            radius = size.minDimension * 0.055f,
            center = Offset(size.width * 0.84f, size.height * 0.15f)
        )
        drawCloud(size.width * 0.18f, size.height * 0.27f, size.width * 0.18f)
        drawCloud(size.width * 0.84f, size.height * 0.32f, size.width * 0.14f)
        drawHill(
            color = Color(0xFF42A85F),
            startX = -size.width * 0.1f,
            peakX = size.width * 0.36f,
            peakY = size.height * 0.75f,
            endX = size.width * 0.72f
        )
        drawHill(
            color = Color(0xFF237B5B),
            startX = size.width * 0.35f,
            peakX = size.width * 0.82f,
            peakY = size.height * 0.79f,
            endX = size.width * 1.15f
        )
        drawTree(size.width * 0.08f, size.height * 0.87f, size.minDimension * 0.055f)
        drawTree(size.width * 0.91f, size.height * 0.88f, size.minDimension * 0.07f)
        drawTree(size.width * 0.99f, size.height * 0.9f, size.minDimension * 0.045f)
        listOf(
            Offset(size.width * 0.08f, size.height * 0.72f),
            Offset(size.width * 0.89f, size.height * 0.62f),
            Offset(size.width * 0.18f, size.height * 0.47f),
            Offset(size.width * 0.76f, size.height * 0.48f)
        ).forEach {
            drawCircle(Color(0xFFFFF3A3), size.minDimension * 0.006f, it)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCloud(
    x: Float,
    y: Float,
    cloudWidth: Float
) {
    val cloudColor = Color.White.copy(alpha = 0.68f)
    drawCircle(cloudColor, cloudWidth * 0.22f, Offset(x, y))
    drawCircle(cloudColor, cloudWidth * 0.3f, Offset(x + cloudWidth * 0.25f, y - cloudWidth * 0.08f))
    drawCircle(cloudColor, cloudWidth * 0.23f, Offset(x + cloudWidth * 0.53f, y))
    drawRect(
        cloudColor,
        topLeft = Offset(x - cloudWidth * 0.2f, y),
        size = androidx.compose.ui.geometry.Size(cloudWidth * 0.92f, cloudWidth * 0.22f)
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHill(
    color: Color,
    startX: Float,
    peakX: Float,
    peakY: Float,
    endX: Float
) {
    val path = Path().apply {
        moveTo(startX, size.height)
        lineTo(startX, peakY + size.height * 0.08f)
        quadraticTo(peakX, peakY - size.height * 0.1f, endX, peakY + size.height * 0.04f)
        lineTo(size.width + size.width * 0.2f, size.height)
        close()
    }
    drawPath(path, color)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTree(
    x: Float,
    baseY: Float,
    radius: Float
) {
    drawCircle(Color(0xFF145D4B), radius, Offset(x, baseY - radius * 1.2f))
    drawCircle(Color(0xFF1E7052), radius * 0.72f, Offset(x + radius * 0.62f, baseY - radius * 0.75f))
}

@Composable
private fun BrandHeader() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = buildAnnotatedString {
                pushStyle(SpanStyle(color = Color(0xFFFFC43D), fontWeight = FontWeight.Black))
                append(stringResource(R.string.brand_kido))
                pop()
                pushStyle(SpanStyle(color = Color(0xFF087CA8), fontWeight = FontWeight.Black))
                append(stringResource(R.string.brand_quest))
                pop()
                pushStyle(SpanStyle(color = Color(0xFFFFD34D), fontSize = 23.sp))
                append(stringResource(R.string.brand_sparkle))
                pop()
            },
            fontSize = 42.sp,
            lineHeight = 48.sp,
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = stringResource(R.string.welcome_tagline),
            color = Color(0xFF123C50),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun AuthCard(
    activeLogin: Boolean,
    onLoginTab: () -> Unit,
    onRegisterTab: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        color = KidoCream.copy(alpha = 0.98f)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AuthTab(
                    text = stringResource(R.string.login),
                    selected = activeLogin,
                    onClick = onLoginTab,
                    modifier = Modifier.weight(1f)
                )
                AuthTab(
                    text = stringResource(R.string.register),
                    selected = !activeLogin,
                    onClick = onRegisterTab,
                    modifier = Modifier.weight(1f)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
private fun AuthTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(44.dp),
        onClick = onClick,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        color = if (selected) Color(0xFFFFE8BF) else Color(0xFFF2D9A9)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (selected) KidoBlueDark else Color(0xFF8B775A),
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: String,
    modifier: Modifier = Modifier,
    trailingAction: (() -> Unit)? = null,
    trailingIconText: String? = null,
    trailingContentDescription: String? = null,
    containerColor: Color = Color(0xFFFFEBC7),
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    errorMessage: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next
) {
    Column(modifier = modifier) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            placeholder = {
                Text(
                    placeholder,
                    color = Color(0xFF887858),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Text(leadingIcon, style = MaterialTheme.typography.titleMedium)
            },
            trailingIcon = if (trailingAction != null && trailingIconText != null) {
                {
                    TextButton(
                        onClick = trailingAction,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = trailingContentDescription.orEmpty()
                            }
                    ) {
                        Text(trailingIconText, color = KidoBlueDark)
                    }
                }
            } else {
                null
            },
            singleLine = true,
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = containerColor,
                unfocusedContainerColor = containerColor,
                errorContainerColor = Color(0xFFFFE4D9),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                errorIndicatorColor = Color.Transparent,
                focusedTextColor = KidoInk,
                unfocusedTextColor = KidoInk
            )
        )
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 12.dp, top = 2.dp)
            )
        }
    }
}

@Composable
private fun SocialLoginRow(onSocialLogin: (String) -> Unit) {
    val google = stringResource(R.string.auth_google)
    val facebook = stringResource(R.string.auth_facebook)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.auth_or_continue_with),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            SocialLoginButton(
                letter = stringResource(R.string.auth_google_icon),
                label = google,
                color = Color.White,
                letterColor = Color(0xFF4285F4),
                onClick = { onSocialLogin(google) }
            )
            SocialLoginButton(
                letter = stringResource(R.string.auth_facebook_icon),
                label = facebook,
                color = Color(0xFF1877F2),
                letterColor = Color.White,
                onClick = { onSocialLogin(facebook) }
            )
        }
    }
}

@Composable
private fun SocialLoginButton(
    letter: String,
    label: String,
    color: Color,
    letterColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            onClick = onClick,
            shape = CircleShape,
            color = color,
            shadowElevation = 4.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(letter, color = letterColor, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
        }
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AccountSwitch(
    prompt: String,
    action: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(prompt, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onClick) {
            Text(action, color = Color(0xFFFFE06D), fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun PrimaryActionButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(5.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF58BC37),
            contentColor = Color.White
        )
    ) {
        Text(text, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun DemoNotice(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFFF1D4)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(12.dp),
            color = Color(0xFF765322),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginScreenPreview() {
    KidoQuestTheme {
        LoginScreen(
            onOpenRegister = {},
            onLogin = {},
            onForgotPassword = {},
            onSocialLogin = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ForgotPasswordScreenPreview() {
    KidoQuestTheme {
        ForgotPasswordScreen(onBackToLogin = {}, onResetAttempt = {})
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun RegisterScreenPreview() {
    KidoQuestTheme {
        RegisterScreen(
            onOpenLogin = {},
            onRegister = { _, _ -> },
            onSocialLogin = {}
        )
    }
}
