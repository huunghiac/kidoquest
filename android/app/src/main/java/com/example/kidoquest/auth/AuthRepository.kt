package com.example.kidoquest.auth

import android.content.Context
import android.content.SharedPreferences
import com.example.kidoquest.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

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

    private companion object {
        const val PREFS_NAME = "kidoquest_auth"
        const val KEY_USER_ID = "user_id"
        const val KEY_EMAIL = "email"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
    }
}

sealed interface AuthResult {
    data class Success(val session: AuthSession) : AuthResult
    data class Error(val message: String, val unauthorized: Boolean = false) : AuthResult
}

data class AuthPayload(
    val userId: String? = null,
    val email: String? = null,
    val accessToken: String,
    val refreshToken: String,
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
    constructor(context: Context) : this(AuthSessionStore(context))

    private val refreshMutex = Mutex()

    fun currentSession(): AuthSession? = store.read()

    fun isConfigured(): Boolean = baseUrl.isNotBlank()

    suspend fun signup(displayName: String, email: String, password: String): AuthResult =
        authenticate(
            path = "/api/v1/auth/signup",
            bodyJson = jsonObjectOf("email" to email.trim().lowercase(), "password" to password),
            displayName = displayName.trim(),
        )

    suspend fun signin(email: String, password: String): AuthResult {
        val normalizedEmail = email.trim().lowercase()
        val preservedName = store.read()?.takeIf { it.email == normalizedEmail }?.displayName.orEmpty()
        return authenticate(
            path = "/api/v1/auth/signin",
            bodyJson = jsonObjectOf("email" to normalizedEmail, "password" to password),
            displayName = preservedName,
        )
    }

    private suspend fun authenticate(
        path: String,
        bodyJson: String,
        displayName: String,
    ): AuthResult {
        if (baseUrl.isBlank()) {
            return AuthResult.Error("Máy chủ xác thực chưa được cấu hình.")
        }
        return try {
            val response = transport.request(
                url = baseUrl + path,
                method = "POST",
                bodyJson = bodyJson,
            )
            val payload = response.authPayload
            if (response.code in 200..299 && payload?.userId != null && payload.email != null) {
                val session = AuthSession(
                    userId = payload.userId,
                    email = payload.email,
                    displayName = displayName,
                    accessToken = payload.accessToken,
                    refreshToken = payload.refreshToken,
                )
                store.save(session)
                AuthResult.Success(session)
            } else {
                AuthResult.Error(
                    message = response.errorMessage ?: "Xác thực thất bại (${response.code}).",
                    unauthorized = response.code == 401,
                )
            }
        } catch (_: IOException) {
            AuthResult.Error("Không kết nối được máy chủ xác thực.")
        } catch (_: Exception) {
            AuthResult.Error("Phản hồi xác thực không hợp lệ.")
        }
    }

    suspend fun refreshSession(failedAccessToken: String? = null): AuthResult = refreshMutex.withLock {
        val current = store.read()
            ?: return@withLock AuthResult.Error("Phiên đăng nhập không tồn tại.", unauthorized = true)
        if (failedAccessToken != null && current.accessToken != failedAccessToken) {
            return@withLock AuthResult.Success(current)
        }
        if (baseUrl.isBlank()) {
            return@withLock AuthResult.Error("Máy chủ xác thực chưa được cấu hình.")
        }
        return@withLock try {
            val response = transport.request(
                url = "$baseUrl/api/v1/auth/refresh",
                method = "POST",
                bodyJson = jsonObjectOf("refreshToken" to current.refreshToken),
            )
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
    ): ApiResponse {
        val session = store.read()
            ?: return ApiResponse(401, null, errorCode = "UNAUTHORIZED", errorMessage = "Phiên đăng nhập đã hết hạn.")
        val first = transport.request(
            url = baseUrl + path,
            method = method,
            bodyJson = bodyJson,
            headers = extraHeaders + ("Authorization" to "Bearer ${session.accessToken}"),
        )
        if (first.code != 401) return first

        return when (val refreshed = refreshSession(failedAccessToken = session.accessToken)) {
            is AuthResult.Success -> transport.request(
                url = baseUrl + path,
                method = method,
                bodyJson = bodyJson,
                headers = extraHeaders + ("Authorization" to "Bearer ${refreshed.session.accessToken}"),
            )
            is AuthResult.Error -> ApiResponse(
                code = if (refreshed.unauthorized) 401 else 503,
                json = null,
                errorCode = if (refreshed.unauthorized) "UNAUTHORIZED" else "AUTH_UNAVAILABLE",
                errorMessage = refreshed.message,
                retryable = !refreshed.unauthorized,
            )
        }
    }

    suspend fun logout() {
        val session = store.read()
        try {
            if (session != null && baseUrl.isNotBlank()) {
                val first = transport.request(
                    url = "$baseUrl/api/v1/auth/logout",
                    method = "POST",
                    bodyJson = jsonObjectOf("refreshToken" to session.refreshToken),
                    headers = mapOf("Authorization" to "Bearer ${session.accessToken}"),
                )
                if (first.code == 401) {
                    val refreshed = refreshSession(failedAccessToken = session.accessToken)
                    if (refreshed is AuthResult.Success) {
                        transport.request(
                            url = "$baseUrl/api/v1/auth/logout",
                            method = "POST",
                            bodyJson = jsonObjectOf("refreshToken" to refreshed.session.refreshToken),
                            headers = mapOf("Authorization" to "Bearer ${refreshed.session.accessToken}"),
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Always revoke local state even when server is unreachable.
        } finally {
            store.clear()
        }
    }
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
