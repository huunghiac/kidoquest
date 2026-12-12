package com.example.kidoquest.auth

import androidx.activity.ComponentActivity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.kidoquest.BuildConfig
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

enum class SocialProvider(val apiPath: String) {
    GOOGLE("/api/v1/auth/social/google"),
    FACEBOOK("/api/v1/auth/social/facebook"),
}

class SocialAuthClient(private val activity: ComponentActivity) {
    private companion object {
        const val TAG = "KidoQuestAuth"
    }

    private val credentialManager = CredentialManager.create(activity)

    fun isGoogleConfigured(): Boolean = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    fun isFacebookConfigured(): Boolean =
        BuildConfig.FACEBOOK_APP_ID.isNotBlank() && BuildConfig.FACEBOOK_CLIENT_TOKEN.isNotBlank()

    suspend fun googleIdToken(): String {
        Log.i(TAG, "Google: building Credential Manager request")
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        Log.i(TAG, "Google: launching Credential Manager")
        val credential = credentialManager.getCredential(activity, request).credential
        Log.i(TAG, "Google: Credential Manager returned type=${credential::class.java.simpleName}")
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            Log.w(TAG, "Google: returned credential is not a Google ID token")
            throw IllegalStateException("Google không trả về ID token hợp lệ.")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        Log.i(TAG, "Google: ID token parsed successfully (token omitted)")
        return idToken
    }

    fun facebookAccessToken(
        callbackManager: CallbackManager,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit,
        onCancel: () -> Unit,
    ) {
        Log.i(TAG, "Facebook: registering login callback")
        LoginManager.getInstance().registerCallback(
            callbackManager,
            object : FacebookCallback<LoginResult> {
                override fun onSuccess(result: LoginResult) {
                    Log.i(
                        TAG,
                        "Facebook: provider login succeeded; " +
                            "grantedPermissions=${result.recentlyGrantedPermissions.sorted()}, " +
                            "declinedPermissions=${result.recentlyDeniedPermissions.sorted()} " +
                            "(access token omitted)",
                    )
                    onSuccess(result.accessToken.token)
                }

                override fun onCancel() {
                    Log.i(TAG, "Facebook: provider login cancelled")
                    onCancel()
                }

                override fun onError(error: FacebookException) {
                    Log.w(
                        TAG,
                        "Facebook: provider login error (${error.javaClass.simpleName}): " +
                            (error.localizedMessage ?: "no detail"),
                    )
                    onError(error.localizedMessage ?: "Không thể đăng nhập bằng Facebook.")
                }
            },
        )
        LoginManager.getInstance().logInWithReadPermissions(
            activity,
            callbackManager,
            listOf("email", "public_profile"),
        )
        Log.i(TAG, "Facebook: login UI launched")
    }
}
