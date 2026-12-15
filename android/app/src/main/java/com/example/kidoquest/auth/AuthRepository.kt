package com.example.kidoquest.auth

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.kidoquest.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.text.Normalizer

data class AuthSession(
    val userId: String,
    val email: String,
    val displayName: String,
    val accessToken: String,
    val refreshToken: String,
)

class AuthSessionStore(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun read(): AuthSession? {
        val userId = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val email = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() } ?: return null
        val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty()
        return AuthSession(
            userId = userId,
            email = email,
            displayName = displayName,
            accessToken = accessToken,
            refreshToken = refreshToken,
        )
    }

    fun save(session: AuthSession) {
        prefs.edit()
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .putString(KEY_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .apply()
    }

    fun updateTokens(accessToken: String, refreshToken: String) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private companion object {
        const val PREFS_NAME = "kidoquest_auth"
        const val KEY_USER_ID = "user_id"
        const val KEY_EMAIL = "email"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
    }
}

data class RememberedCredentials(
    val email: String,
    val password: String,
)

class RememberedCredentialsStore(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun read(): RememberedCredentials? {
        if (!prefs.getBoolean(KEY_REMEMBER, false)) return null
        val email = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() } ?: return null
        val password = prefs.getString(KEY_PASSWORD, null)?.takeIf { it.isNotEmpty() } ?: return null
        return RememberedCredentials(email = email, password = password)
    }

    fun save(email: String, password: String) {
        prefs.edit()
            .putBoolean(KEY_REMEMBER, true)
            .putString(KEY_EMAIL, email)
            .putString(KEY_PASSWORD, password)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "kidoquest_remembered_auth"
        const val KEY_REMEMBER = "remember_password"
        const val KEY_EMAIL = "email"
        const val KEY_PASSWORD = "password"
    }
}

sealed interface AuthResult {
    data class Success(val session: AuthSession) : AuthResult
    data class Error(
        val message: String,
        val unauthorized: Boolean = false,
        val verificationPendingEmail: String? = null,
    ) : AuthResult
}

data class LogoutResult(
    val serverRevoked: Boolean,
    val message: String? = null,
)

data class AuthPayload(
    val userId: String? = null,
    val email: String? = null,
    val accessToken: String,
    val refreshToken: String,
    val displayName: String? = null,
)

data class ApiResponse(
    val code: Int,
    val json: JSONObject?,
    val authPayload: AuthPayload? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val retryable: Boolean = false,
)

interface AuthTransport {
    suspend fun request(
        url: String,
        method: String = "GET",
        bodyJson: String? = null,
        headers: Map<String, String> = emptyMap(),
    ): ApiResponse
}

class HttpAuthTransport : AuthTransport {
    override suspend fun request(
        url: String,
        method: String,
        bodyJson: String?,
        headers: Map<String, String>,
    ): ApiResponse = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 5000
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = false
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            if (bodyJson != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = if (raw.isNotBlank()) runCatching { JSONObject(raw) }.getOrNull() else null
            val errorObj = json?.optJSONObject("error")
            val authPayload = json?.let { parsed ->
                val access = parsed.optString("accessToken").takeIf { it.isNotBlank() }
                val refresh = parsed.optString("refreshToken").takeIf { it.isNotBlank() }
                if (access != null && refresh != null) {
                    val user = parsed.optJSONObject("user")
                    AuthPayload(
                        userId = user?.optString("id")?.takeIf { it.isNotBlank() },
                        email = user?.optString("email")?.takeIf { it.isNotBlank() },
                        accessToken = access,
                        refreshToken = refresh,
                        displayName = user?.optString("displayName")?.takeIf { it.isNotBlank() },
                    )
                } else {
                    null
                }
            }
            ApiResponse(
                code = code,
                json = json,
                authPayload = authPayload,
                errorCode = errorObj?.optString("code")?.takeIf { it.isNotBlank() },
                errorMessage = errorObj?.optString("message")?.takeIf { it.isNotBlank() },
                retryable = errorObj?.optBoolean("retryable") == true,
            )
        } finally {
            connection.disconnect()
        }
    }
}

class AuthRepository(
    private val store: AuthSessionStore,
    private val baseUrl: String = BuildConfig.API_URL,
    private val transport: AuthTransport = HttpAuthTransport(),
) {
    private val logTag = "KidoQuestAuth"

    constructor(context: Context) : this(AuthSessionStore(context))

    private companion object {
        val sessionMutex = Mutex()
    }

    fun currentSession(): AuthSession? = store.read()

    fun isConfigured(): Boolean = baseUrl.isNotBlank()

    suspend fun updateDisplayName(displayName: String, expectedUserId: String): Result<String> {
        val normalized = Normalizer.normalize(displayName.trim(), Normalizer.Form.NFC)
        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length) > 40 ||
            Regex("[\\p{Cc}\\p{Cf}]").containsMatchIn(normalized)
        ) {
            return Result.failure(IllegalArgumentException("Tên hiển thị cần từ 1 đến 40 ký tự hợp lệ."))
        }
        if (baseUrl.isBlank()) return Result.failure(IOException("Máy chủ chưa được cấu hình."))

        return try {
            val response = authorizedRequest(
                path = "/api/v1/auth/me",
                method = "PATCH",
                bodyJson = jsonObjectOf("displayName" to normalized),
                expectedUserId = expectedUserId,
            )
            if (response.code !in 200..299) {
                Result.failure(IllegalStateException(response.errorMessage ?: "Chưa cập nhật được tên hiển thị."))
            } else {
                val savedName = response.json?.optJSONObject("user")
                    ?.optString("displayName")?.trim()?.takeIf { it.isNotEmpty() } ?: normalized
                val stored = sessionMutex.withLock {
                    val current = store.read()
                    if (current?.userId != expectedUserId) {
                        false
                    } else {
                        store.save(current.copy(displayName = savedName))
                        true
                    }
                }
                if (stored) Result.success(savedName)
                else Result.failure(IllegalStateException("Tài khoản đã thay đổi. Hãy mở lại hồ sơ."))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            Result.failure(IOException("Không kết nối được máy chủ để lưu tên."))
        } catch (error: Exception) {
            Result.failure(IllegalStateException(error.message ?: "Chưa cập nhật được tên hiển thị."))
        }
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        expectedUserId: String,
    ): Result<Unit> {
        if (currentPassword.isEmpty() || currentPassword.toByteArray(Charsets.UTF_8).size > 256 ||
            newPassword.codePointCount(0, newPassword.length) < 8 ||
            newPassword.toByteArray(Charsets.UTF_8).size > 256
        ) {
            return Result.failure(IllegalArgumentException("Mật khẩu hiện tại hoặc mật khẩu mới không hợp lệ."))
        }
        if (currentPassword == newPassword) {
            return Result.failure(IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại."))
        }
        if (baseUrl.isBlank()) return Result.failure(IOException("Máy chủ chưa được cấu hình."))
        return try {
            val response = authorizedRequest(
                path = "/api/v1/auth/password/change",
                method = "POST",
                bodyJson = jsonObjectOf(
                    "currentPassword" to currentPassword,
                    "newPassword" to newPassword,
                ),
                expectedUserId = expectedUserId,
            )
            if (response.code in 200..299) Result.success(Unit)
            else Result.failure(IllegalStateException(response.errorMessage ?: "Chưa đổi được mật khẩu."))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            Result.failure(IOException("Không kết nối được máy chủ để đổi mật khẩu."))
        } catch (error: Exception) {
            Result.failure(IllegalStateException(error.message ?: "Chưa đổi được mật khẩu."))
        }
    }

    suspend fun signup(displayName: String, email: String, password: String): AuthResult {
        val startedAt = System.nanoTime()
        Log.i(logTag, "Signup: request started")
        val result = authenticate(
            path = "/api/v1/auth/signup",
            bodyJson = jsonObjectOf("email" to email.trim().lowercase(), "password" to password),
            displayName = displayName.trim(),
        )
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        when (result) {
            is AuthResult.Success -> Log.i(logTag, "Signup: succeeded in ${elapsedMs}ms; session saved")
            is AuthResult.Error -> if (result.verificationPendingEmail != null) {
                Log.i(logTag, "Signup: email verification pending after ${elapsedMs}ms; no session issued")
            } else {
                Log.w(logTag, "Signup: failed in ${elapsedMs}ms; unauthorized=${result.unauthorized}")
            }
        }
        return result
    }

    suspend fun signin(email: String, password: String): AuthResult {
        val normalizedEmail = email.trim().lowercase()
        val preservedName = store.read()?.takeIf { it.email == normalizedEmail }?.displayName.orEmpty()
        return authenticate(
            path = "/api/v1/auth/signin",
            bodyJson = jsonObjectOf("email" to normalizedEmail, "password" to password),
            displayName = preservedName,
        )
    }

    suspend fun requestPasswordReset(email: String): Result<Unit> = passwordRecoveryRequest(
        path = "/api/v1/auth/password/forgot",
        body = JSONObject().put("email", email.trim().lowercase()),
    )

    suspend fun resendVerificationEmail(email: String): Result<Unit> = passwordRecoveryRequest(
        path = "/api/v1/auth/email/resend-verification",
        body = JSONObject().put("email", email.trim().lowercase()),
    )

    suspend fun verifyEmail(email: String, code: String): Result<Unit> = passwordRecoveryRequest(
        path = "/api/v1/auth/email/verify",
        body = JSONObject().put("email", email.trim().lowercase()).put("code", code),
    )

    private suspend fun passwordRecoveryRequest(path: String, body: JSONObject): Result<Unit> {
        if (baseUrl.isBlank()) return Result.failure(IOException("Máy chủ xác thực chưa được cấu hình."))
        return try {
            val response = transport.request(
                url = baseUrl + path,
                method = "POST",
                bodyJson = body.toString(),
            )
            if (response.code in 200..299) Result.success(Unit)
            else Result.failure(IllegalStateException(response.errorMessage ?: "Yêu cầu chưa hoàn tất."))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SocketTimeoutException) {
            Result.failure(IOException("Máy chủ xác thực phản hồi quá lâu."))
        } catch (_: IOException) {
            Result.failure(IOException("Không kết nối được máy chủ xác thực."))
        } catch (error: Exception) {
            Result.failure(IllegalStateException(error.message ?: "Yêu cầu chưa hoàn tất."))
        }
    }

    suspend fun socialSignin(provider: SocialProvider, credential: String): AuthResult {
        if (credential.isBlank() || credential.length > 3072) {
            Log.w(logTag, "${provider.name}: credential rejected locally (blank or invalid length)")
            return AuthResult.Error("Thông tin đăng nhập mạng xã hội không hợp lệ.")
        }
        Log.i(logTag, "${provider.name}: credential accepted locally; starting backend request")
        return authenticate(
            path = provider.apiPath,
            bodyJson = jsonObjectOf("credential" to credential),
            displayName = "",
        )
    }

    private suspend fun authenticate(
        path: String,
        bodyJson: String,
        displayName: String,
    ): AuthResult {
        val requestStartedAt = System.nanoTime()
        if (baseUrl.isBlank()) {
            Log.e(logTag, "Authentication: backend base URL is not configured")
            return AuthResult.Error("Máy chủ xác thực chưa được cấu hình.")
        }
        return try {
            Log.i(logTag, "Authentication: POST $path")
            val response = transport.request(
                url = baseUrl + path,
                method = "POST",
                bodyJson = bodyJson,
            )
            if (path == "/api/v1/auth/signup" && response.code == 202 &&
                response.json?.optString("status") == "verification_required") {
                val pendingEmail = response.json.optString("email").takeIf { it.isNotBlank() }
                return AuthResult.Error(
                    message = response.json.optString("message", "Hãy xác minh email để hoàn tất đăng ký."),
                    verificationPendingEmail = pendingEmail,
                )
            }
            Log.i(logTag, "Authentication: response HTTP ${response.code}, errorCode=${response.errorCode ?: "none"}")
            val payload = response.authPayload
            if (response.code in 200..299 && payload?.userId != null && payload.email != null) {
                val session = AuthSession(
                    userId = payload.userId,
                    email = payload.email,
                    displayName = displayName.ifBlank { payload.displayName.orEmpty() },
                    accessToken = payload.accessToken,
                    refreshToken = payload.refreshToken,
                )
                sessionMutex.withLock { store.save(session) }
                AuthResult.Success(session)
            } else {
                Log.w(logTag, "Authentication: response did not contain a valid session payload")
                AuthResult.Error(
                    message = response.errorMessage ?: "Xác thực thất bại (${response.code}).",
                    unauthorized = response.code == 401,
                )
            }
        } catch (cancelled: CancellationException) {
            Log.i(logTag, "Authentication: request cancelled")
            throw cancelled
        } catch (error: SocketTimeoutException) {
            val elapsedMs = (System.nanoTime() - requestStartedAt) / 1_000_000
            Log.e(
                logTag,
                "Authentication: timeout for $path after ${elapsedMs}ms (${error.message ?: "no detail"})",
            )
            AuthResult.Error("Không kết nối được máy chủ xác thực.")
        } catch (error: IOException) {
            val elapsedMs = (System.nanoTime() - requestStartedAt) / 1_000_000
            Log.e(
                logTag,
                "Authentication: network I/O failed for $path after ${elapsedMs}ms (${error.javaClass.simpleName})",
            )
            AuthResult.Error("Không kết nối được máy chủ xác thực.")
        } catch (error: Exception) {
            Log.e(logTag, "Authentication: unexpected failure (${error.javaClass.simpleName})")
            AuthResult.Error("Phản hồi xác thực không hợp lệ.")
        }
    }

    suspend fun refreshSession(failedAccessToken: String? = null): AuthResult = sessionMutex.withLock {
        refreshSessionLocked(failedAccessToken)
    }

    private suspend fun refreshSessionLocked(failedAccessToken: String?): AuthResult {
        val current = store.read()
            ?: return AuthResult.Error("Phiên đăng nhập không tồn tại.", unauthorized = true)
        if (failedAccessToken != null && current.accessToken != failedAccessToken) {
            return AuthResult.Success(current)
        }
        if (baseUrl.isBlank()) {
            return AuthResult.Error("Máy chủ xác thực chưa được cấu hình.")
        }
        return try {
            val response = transport.request(
                url = "$baseUrl/api/v1/auth/refresh",
                method = "POST",
                bodyJson = jsonObjectOf("refreshToken" to current.refreshToken),
            )
            if (store.read() != current) {
                return AuthResult.Error("Phiên đăng nhập đã thay đổi.", unauthorized = true)
            }
            val payload = response.authPayload
            if (response.code in 200..299 && payload != null) {
                store.updateTokens(payload.accessToken, payload.refreshToken)
                AuthResult.Success(
                    current.copy(
                        accessToken = payload.accessToken,
                        refreshToken = payload.refreshToken,
                    ),
                )
            } else {
                if (response.code == 401) store.clear()
                AuthResult.Error(
                    message = response.errorMessage ?: "Phiên đăng nhập đã hết hạn.",
                    unauthorized = response.code == 401,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            AuthResult.Error("Không kết nối được máy chủ xác thực.")
        } catch (_: Exception) {
            store.clear()
            AuthResult.Error("Phiên đăng nhập không hợp lệ.", unauthorized = true)
        }
    }

    suspend fun authorizedRequest(
        path: String,
        method: String = "GET",
        bodyJson: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        expectedUserId: String? = null,
    ): ApiResponse {
        val session = store.read()
            ?: return ApiResponse(401, null, errorCode = "UNAUTHORIZED", errorMessage = "Phiên đăng nhập đã hết hạn.")
        if (expectedUserId != null && session.userId != expectedUserId) {
            return ApiResponse(401, null, errorCode = "ACCOUNT_CHANGED", errorMessage = "Tài khoản đã thay đổi.")
        }
        val first = transport.request(
            url = baseUrl + path,
            method = method,
            bodyJson = bodyJson,
            headers = extraHeaders + ("Authorization" to "Bearer ${session.accessToken}"),
        )
        if (store.read()?.userId != session.userId) return accountChanged()
        if (first.code != 401) return first

        return when (val refreshed = refreshSession(failedAccessToken = session.accessToken)) {
            is AuthResult.Success -> {
                if (refreshed.session.userId != session.userId) {
                    accountChanged()
                } else {
                    val response = transport.request(
                        url = baseUrl + path,
                        method = method,
                        bodyJson = bodyJson,
                        headers = extraHeaders + ("Authorization" to "Bearer ${refreshed.session.accessToken}"),
                    )
                    if (store.read()?.userId == session.userId) response else accountChanged()
                }
            }
            is AuthResult.Error -> ApiResponse(
                code = if (refreshed.unauthorized) 401 else 503,
                json = null,
                errorCode = if (refreshed.unauthorized) "UNAUTHORIZED" else "AUTH_UNAVAILABLE",
                errorMessage = refreshed.message,
                retryable = !refreshed.unauthorized,
            )
        }
    }

    private fun accountChanged() = ApiResponse(
        code = 401,
        json = null,
        errorCode = "ACCOUNT_CHANGED",
        errorMessage = "Tài khoản đã thay đổi. Hãy tải lại nội dung.",
    )

    suspend fun logout(): LogoutResult = sessionMutex.withLock { logoutLocked() }

    private suspend fun logoutLocked(): LogoutResult {
        val session = store.read()
        if (session == null) return LogoutResult(serverRevoked = true)
        try {
            if (baseUrl.isBlank()) {
                return LogoutResult(false, "Chưa kết nối máy chủ để thu hồi phiên đăng nhập.")
            }

            var logoutSession = session
            var response = sendLogout(logoutSession)
            if (response.code == 401) {
                when (val refreshed = refreshSessionLocked(failedAccessToken = session.accessToken)) {
                    is AuthResult.Success -> {
                        if (refreshed.session.userId != session.userId) {
                            return LogoutResult(false, "Tài khoản đã đổi trước khi hoàn tất đăng xuất.")
                        }
                        logoutSession = refreshed.session
                        response = sendLogout(logoutSession)
                    }
                    is AuthResult.Error -> return LogoutResult(false, refreshed.message)
                }
            }
            return if (response.code in 200..299) {
                LogoutResult(serverRevoked = true)
            } else {
                LogoutResult(
                    serverRevoked = false,
                    message = response.errorMessage ?: "Máy chủ chưa xác nhận đăng xuất.",
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            return LogoutResult(false, "Không kết nối được máy chủ; phiên trên thiết bị đã bị xóa.")
        } finally {
            store.clear()
        }
    }

    private suspend fun sendLogout(session: AuthSession): ApiResponse = transport.request(
        url = "$baseUrl/api/v1/auth/logout",
        method = "POST",
        bodyJson = jsonObjectOf("refreshToken" to session.refreshToken),
        headers = mapOf("Authorization" to "Bearer ${session.accessToken}"),
    )
}

private fun jsonObjectOf(vararg fields: Pair<String, String>): String =
    fields.joinToString(prefix = "{", postfix = "}", separator = ",") { (key, value) ->
        "${escapeJsonString(key)}:${escapeJsonString(value)}"
    }

private fun escapeJsonString(value: String): String = buildString(value.length + 2) {
    append('"')
    for (ch in value) {
        when (ch) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
        }
    }
    append('"')
}
