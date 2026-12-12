package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars
import com.facebook.CallbackManager
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.launch

class LoginActivity : ComponentActivity() {
    private val authLogTag = "KidoQuestAuth"
    private val callbackManager = CallbackManager.Factory.create()
    companion object {
        const val EXTRA_VERIFIED_EMAIL = "extra_verified_email"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureKidoSystemBars()
        val authRepository = AuthRepository(this)
        val rememberedCredentialsStore = RememberedCredentialsStore(this)
        val rememberedCredentials = rememberedCredentialsStore.read()
        val socialAuthClient = SocialAuthClient(this)
        val initialExpired = intent.getBooleanExtra(AuthActions.EXTRA_SESSION_EXPIRED, false)
        setContent {
            KidoQuestTheme {
                var isLoading by remember { mutableStateOf(false) }
                var serverError by remember {
                    mutableStateOf(
                        if (initialExpired) getString(R.string.auth_session_expired) else null,
                    )
                }
                val completeSocialLogin: (SocialProvider, String) -> Unit = { provider, credential ->
                    lifecycleScope.launch {
                        Log.i(authLogTag, "${provider.name} sign-in: sending credential to backend")
                        when (val result = authRepository.socialSignin(provider, credential)) {
                            is AuthResult.Success -> {
                                Log.i(authLogTag, "${provider.name} sign-in: backend authentication succeeded")
                                AuthActions.openHome(this@LoginActivity, result.session)
                            }
                            is AuthResult.Error -> {
                                Log.w(authLogTag, "${provider.name} sign-in: backend authentication rejected")
                                isLoading = false
                                serverError = result.message
                            }
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    if (!initialExpired && authRepository.currentSession() != null && authRepository.isConfigured()) {
                        isLoading = true
                        when (val restored = authRepository.refreshSession()) {
                            is AuthResult.Success -> AuthActions.openHome(this@LoginActivity, restored.session)
                            is AuthResult.Error -> {
                                isLoading = false
                                serverError = if (restored.unauthorized) {
                                    getString(R.string.auth_session_expired)
                                } else {
                                    restored.message
                                }
                            }
                        }
                    }
                }

                LoginScreen(
                    initialEmail = rememberedCredentials?.email
                        ?: intent.getStringExtra(EXTRA_VERIFIED_EMAIL).orEmpty(),
                    initialPassword = rememberedCredentials?.password.orEmpty(),
                    initialRememberPassword = rememberedCredentials != null,
                    onOpenRegister = {
                        startActivity(Intent(this, RegisterActivity::class.java))
                        finish()
                    },
                    onForgotPassword = { startActivity(Intent(this, ForgotPasswordActivity::class.java)) },
                    onLogin = { email, password, rememberPassword ->
                        isLoading = true
                        serverError = null
                        lifecycleScope.launch {
                            when (val result = authRepository.signin(email, password)) {
                                is AuthResult.Success -> {
                                    if (rememberPassword) {
                                        rememberedCredentialsStore.save(email, password)
                                    } else {
                                        rememberedCredentialsStore.clear()
                                    }
                                    AuthActions.openHome(this@LoginActivity, result.session)
                                }
                                is AuthResult.Error -> {
                                    isLoading = false
                                    serverError = result.message
                                }
                            }
                        }
                    },
                    onSocialLogin = { provider ->
                        serverError = null
                        when (provider) {
                            SocialProvider.GOOGLE -> {
                                Log.i(authLogTag, "Google sign-in: requested")
                                if (!socialAuthClient.isGoogleConfigured()) {
                                    Log.w(authLogTag, "Google sign-in: client ID is not configured")
                                    serverError = getString(R.string.auth_google_not_configured)
                                } else {
                                    isLoading = true
                                    lifecycleScope.launch {
                                        try {
                                            val credential = socialAuthClient.googleIdToken()
                                            Log.i(authLogTag, "Google sign-in: credential received")
                                            completeSocialLogin(provider, credential)
                                        } catch (_: GetCredentialCancellationException) {
                                            Log.i(authLogTag, "Google sign-in: cancelled by user")
                                            isLoading = false
                                        } catch (error: GetCredentialException) {
                                            val detail = if (error is GetCredentialCustomException) {
                                                "type=${error.type}, detail=${error.message.orEmpty()}"
                                            } else {
                                                error.message.orEmpty()
                                            }
                                            Log.w(
                                                authLogTag,
                                                "Google sign-in: credential request failed (${error.javaClass.simpleName}); $detail",
                                            )
                                            isLoading = false
                                            serverError = getString(R.string.auth_social_signin_failed)
                                        } catch (error: GoogleIdTokenParsingException) {
                                            Log.w(authLogTag, "Google sign-in: ID token parsing failed (${error.javaClass.simpleName})")
                                            isLoading = false
                                            serverError = getString(R.string.auth_social_response_invalid)
                                        } catch (error: IllegalStateException) {
                                            Log.w(authLogTag, "Google sign-in: invalid credential (${error.message})")
                                            isLoading = false
                                            serverError = error.message ?: getString(R.string.auth_social_signin_failed)
                                        }
                                    }
                                }
                            }
                            SocialProvider.FACEBOOK -> {
                                Log.i(authLogTag, "Facebook sign-in: requested")
                                if (!socialAuthClient.isFacebookConfigured()) {
                                    Log.w(authLogTag, "Facebook sign-in: app ID or client token is not configured")
                                    serverError = getString(R.string.auth_facebook_not_configured)
                                } else {
                                    isLoading = true
                                    socialAuthClient.facebookAccessToken(
                                        callbackManager = callbackManager,
                                        onSuccess = { token ->
                                            Log.i(authLogTag, "Facebook sign-in: access token received")
                                            completeSocialLogin(provider, token)
                                        },
                                        onError = {
                                            Log.w(authLogTag, "Facebook sign-in: provider login failed")
                                            isLoading = false
                                            serverError = getString(R.string.auth_social_signin_failed)
                                        },
                                        onCancel = {
                                            Log.i(authLogTag, "Facebook sign-in: cancelled by user")
                                            isLoading = false
                                        },
                                    )
                                }
                            }
                        }
                    },
                    isLoading = isLoading,
                    serverError = serverError,
                    onClearServerError = { serverError = null },
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    @Deprecated("Required for Facebook Login SDK callback forwarding.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        callbackManager.onActivityResult(requestCode, resultCode, data)
    }
}
