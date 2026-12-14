package com.example.kidoquest.auth

import android.util.Patterns
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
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
import com.example.kidoquest.theme.KidoError
import com.example.kidoquest.theme.KidoErrorLight
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoQuestTheme

@Composable
fun LoginScreen(
    onOpenRegister: () -> Unit,
    onForgotPassword: () -> Unit = {},
    onLogin: (String, String, Boolean) -> Unit,
    onSocialLogin: (SocialProvider) -> Unit,
    initialEmail: String = "",
    initialPassword: String = "",
    initialRememberPassword: Boolean = false,
    isLoading: Boolean = false,
    serverError: String? = null,
    onClearServerError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var password by rememberSaveable(initialPassword) { mutableStateOf(initialPassword) }
    var rememberPassword by rememberSaveable(initialRememberPassword) { mutableStateOf(initialRememberPassword) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var emailError by rememberSaveable { mutableIntStateOf(0) }
    var passwordError by rememberSaveable { mutableIntStateOf(0) }

    AuthBackdrop(modifier) {
        BrandHeader()
        AuthCard(title = stringResource(R.string.login)) {
            if (!serverError.isNullOrBlank()) {
                AuthErrorBanner(serverError)
            }
            AuthTextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = 0
                    onClearServerError()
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
                    onClearServerError()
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isLoading) { rememberPassword = !rememberPassword }
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = rememberPassword,
                        onCheckedChange = { rememberPassword = it },
                        enabled = !isLoading,
                        colors = CheckboxDefaults.colors(
                            checkedColor = KidoGreen,
                            uncheckedColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    Text(
                        text = stringResource(R.string.auth_remember_password),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(
                    onClick = onForgotPassword,
                    enabled = !isLoading,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                ) { Text("Quên mật khẩu?") }
            }
            PrimaryActionButton(
                text = stringResource(
                    if (isLoading) R.string.auth_signing_in else R.string.auth_start_adventure
                ),
                enabled = !isLoading
            ) {
                val trimmedEmail = email.trim()
                when {
                    !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() ->
                        emailError = R.string.error_invalid_email
                    trimmedEmail.length > 254 ->
                        emailError = R.string.error_email_too_long
                    password.isBlank() ->
                        passwordError = R.string.error_required_password
                    password.toByteArray(Charsets.UTF_8).size > 256 ->
                        passwordError = R.string.error_password_too_long
                    else -> onLogin(trimmedEmail, password, rememberPassword)
                }
            }
        }
        SocialLoginRow(onSocialLogin, enabled = !isLoading)
        AccountSwitch(
            prompt = stringResource(R.string.auth_no_account),
            action = stringResource(R.string.register),
            onClick = { if (!isLoading) onOpenRegister() }
        )
    }
}

@Composable
fun RegisterScreen(
    onOpenLogin: () -> Unit,
    onRegister: (String, String, String) -> Unit,
    onSocialLogin: (SocialProvider) -> Unit,
    verificationPendingEmail: String? = null,
    onVerifyEmail: (String, String) -> Unit = { _, _ -> },
    onResendVerification: (String) -> Unit = {},
    isLoading: Boolean = false,
    serverError: String? = null,
    onClearServerError: () -> Unit = {},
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
    var verificationCode by rememberSaveable(verificationPendingEmail) { mutableStateOf("") }

    AuthBackdrop(modifier) {
        BrandHeader()
        AuthCard(title = stringResource(R.string.register)) {
            if (!serverError.isNullOrBlank()) {
                AuthErrorBanner(serverError)
            }
            if (!verificationPendingEmail.isNullOrBlank()) {
                Text("Đã gửi mã kích hoạt đến:", color = MaterialTheme.colorScheme.onSurface)
                Text(
                    verificationPendingEmail,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text("Nhập mã 4 chữ số trong email. Mã có hiệu lực trong 10 phút.", color = MaterialTheme.colorScheme.onSurface)
                BasicTextField(
                    value = verificationCode,
                    onValueChange = { value ->
                        verificationCode = value.filter { it in '0'..'9' }.take(4)
                        onClearServerError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    decorationBox = { innerTextField ->
                        Box {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                repeat(4) { index ->
                                    val isCurrent = index == verificationCode.length && verificationCode.length < 4
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(58.dp)
                                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (isCurrent) 2.dp else 1.dp,
                                                color = if (isCurrent) KidoGreen else MaterialTheme.colorScheme.outline,
                                                shape = RoundedCornerShape(14.dp),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = verificationCode.getOrNull(index)?.toString().orEmpty(),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.headlineSmall,
                                        )
                                    }
                                }
                            }
                            Box(Modifier.size(1.dp).alpha(0f)) { innerTextField() }
                        }
                    },
                )
                PrimaryActionButton("Kích hoạt tài khoản", enabled = !isLoading && verificationCode.length == 4) {
                    if (!isLoading && verificationCode.length == 4) {
                        onVerifyEmail(verificationPendingEmail, verificationCode)
                    }
                }
                PrimaryActionButton("Gửi lại mã xác minh", enabled = !isLoading) {
                    if (!isLoading) {
                        verificationCode = ""
                        onClearServerError()
                        onResendVerification(verificationPendingEmail)
                    }
                }
                AccountSwitch(
                    prompt = "Đã xác minh email?",
                    action = stringResource(R.string.login),
                    onClick = { if (!isLoading) onOpenLogin() },
                )
            } else {
                AuthTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = 0
                        onClearServerError()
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
                        onClearServerError()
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
                        onClearServerError()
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
                PrimaryActionButton(
                    text = stringResource(
                        if (isLoading) R.string.auth_registering else R.string.register
                    ),
                    enabled = !isLoading
                ) {
                    val trimmedEmail = email.trim()
                    when {
                        name.isBlank() -> nameError = R.string.error_required_name
                        !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() ->
                            emailError = R.string.error_invalid_email
                        trimmedEmail.length > 254 ->
                            emailError = R.string.error_email_too_long
                        password.isBlank() -> passwordError = R.string.error_required_password
                        password.codePointCount(0, password.length) < 8 -> passwordError = R.string.error_short_password
                        password.toByteArray(Charsets.UTF_8).size > 256 ->
                            passwordError = R.string.error_password_too_long
                        password != confirmPassword ->
                            confirmPasswordError = R.string.error_password_mismatch
                        else -> onRegister(name.trim(), trimmedEmail, password)
                    }
                }
            }
        }
        if (verificationPendingEmail.isNullOrBlank()) {
            SocialLoginRow(onSocialLogin, enabled = !isLoading)
            AccountSwitch(
                prompt = stringResource(R.string.auth_has_account),
                action = stringResource(R.string.login),
                onClick = { if (!isLoading) onOpenLogin() }
            )
        }
    }
}

@Composable
internal fun AuthBackdrop(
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
    val colors = MaterialTheme.colorScheme
    val darkMode = colors.background.luminance() < 0.5f
    Canvas(modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (darkMode) listOf(colors.background, colors.surface)
                else listOf(Color(0xFF42BDEB), Color(0xFF9BE6EF), Color(0xFF62C56F))
            )
        )
        if (!darkMode) {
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
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun AuthCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.98f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            content()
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
    containerColor: Color? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    errorMessage: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next
) {
    val fieldContainerColor = containerColor ?: MaterialTheme.colorScheme.surfaceVariant
    Column(modifier = modifier) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    placeholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        Text(trailingIconText, color = MaterialTheme.colorScheme.primary)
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
                focusedContainerColor = fieldContainerColor,
                unfocusedContainerColor = fieldContainerColor,
                errorContainerColor = MaterialTheme.colorScheme.errorContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                errorIndicatorColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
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
private fun SocialLoginRow(onSocialLogin: (SocialProvider) -> Unit, enabled: Boolean) {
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
                enabled = enabled,
                onClick = { onSocialLogin(SocialProvider.GOOGLE) }
            )
            SocialLoginButton(
                letter = stringResource(R.string.auth_facebook_icon),
                label = facebook,
                color = Color(0xFF1877F2),
                letterColor = Color.White,
                enabled = enabled,
                onClick = { onSocialLogin(SocialProvider.FACEBOOK) }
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
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            onClick = onClick,
            enabled = enabled,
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
private fun AuthErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = KidoErrorLight
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            color = KidoError,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PrimaryActionButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(5.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = KidoGreen,
            contentColor = Color.White
        )
    ) {
        Text(text, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
internal fun LoginScreenPreview() {
    KidoQuestTheme {
        LoginScreen(
            onOpenRegister = {},
            onLogin = { _, _, _ -> },
            onSocialLogin = {}
        )
    }
}

@Preview(name = "Đăng nhập lỗi server", showBackground = true, heightDp = 800)
@Composable
private fun LoginErrorPreview() {
    KidoQuestTheme {
        LoginScreen(
            onOpenRegister = {},
            onLogin = { _, _, _ -> },
            onSocialLogin = {},
            serverError = "Email hoặc mật khẩu không đúng."
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Preview(name = "Đăng ký cỡ chữ lớn", showBackground = true, widthDp = 360, heightDp = 800, fontScale = 1.5f)
@Composable
internal fun RegisterScreenPreview() {
    KidoQuestTheme {
        RegisterScreen(
            onOpenLogin = {},
            onRegister = { _, _, _ -> },
            onSocialLogin = {}
        )
    }
}

@Preview(name = "Nhập mã kích hoạt", showBackground = true, widthDp = 360, heightDp = 800)
@Preview(name = "Nhập mã kích hoạt · chữ lớn", showBackground = true, widthDp = 360, heightDp = 800, fontScale = 1.3f)
@Composable
private fun RegisterVerificationCodePreview() {
    KidoQuestTheme {
        RegisterScreen(
            onOpenLogin = {},
            onRegister = { _, _, _ -> },
            onSocialLogin = {},
            verificationPendingEmail = "be@example.com",
        )
    }
}
