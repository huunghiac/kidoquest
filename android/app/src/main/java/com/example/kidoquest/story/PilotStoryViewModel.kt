package com.example.kidoquest.story

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.auth.ApiResponse
import com.example.kidoquest.auth.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class PilotStoryState(
    val name: String,
    val themeId: String? = null,
    val title: String? = null,
    val maxDepth: Int = 3,
    val text: String? = null,
    val choices: List<String> = emptyList(),
    val audioUrl: String? = null,
    val audioPending: Boolean = false,
    val textSavedAudioDeferred: Boolean = false,
    val error: String? = null,
    val canRetry: Boolean = false,
    val sessionExpired: Boolean = false,
)

class PilotStoryViewModel(application: Application) : AndroidViewModel(application) {
    private val authRepository = AuthRepository(application)
    private val mutableState = MutableStateFlow<PilotStoryState?>(null)
    val state = mutableState.asStateFlow()
    private var operationId: String? = null
    private var sessionId: String? = null
    private var attempt = 1
    private var useAccountApi = false
    private var next: suspend () -> Unit = {}

    fun create(name: String, theme: String, maxDepth: Int = 3) {
        if (mutableState.value != null) return
        useAccountApi = authRepository.currentSession() != null && authRepository.isConfigured()
        mutableState.value = PilotStoryState(name = name, themeId = theme, maxDepth = maxDepth)
        val key = UUID.randomUUID().toString()
        val input = JSONObject()
            .put("characterName", name)
            .put("themeId", theme)
            .apply {
                if (useAccountApi) {
                    put("goalId", "help")
                    put("maxDepth", maxDepth)
                }
            }
        next = {
            val accepted = request(
                path = if (useAccountApi) "/api/v1/sessions" else "/pilot/sessions",
                body = input,
                key = key,
            )
            operationId = accepted.getString("operationId")
            sessionId = accepted.getString("sessionId")
            next = { poll() }
            poll()
        }
        runNext()
    }

    fun retry() {
        val current = mutableState.value ?: return
        if (!current.canRetry) return
        mutableState.value = current.copy(error = null, canRetry = false, audioPending = current.text != null)
        runNext()
    }

    private fun runNext() = viewModelScope.launch {
        try {
            next()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: StoryApiError) {
            mutableState.value = mutableState.value?.copy(
                error = error.message,
                audioPending = false,
                canRetry = error.retryable,
                sessionExpired = error.unauthorized,
            )
        } catch (_: Exception) {
            mutableState.value = mutableState.value?.copy(
                error = "Mất kết nối với máy chủ.",
                audioPending = false,
                canRetry = true,
            )
        }
    }

    private suspend fun poll() {
        val id = requireNotNull(operationId)
        val session = requireNotNull(sessionId)
        val opPrefix = if (useAccountApi) "/api/v1/operations/" else "/pilot/operations/"
        val sessionPrefix = if (useAccountApi) "/api/v1/sessions/" else "/pilot/sessions/"

        repeat(60) {
            val operation = request("$opPrefix$id").getJSONObject("operation")
            attempt = operation.getInt("attempt")
            val status = operation.getString("status")
            val terminal = status == "succeeded" || status == "failed" || status == "interrupted"
            if (operation.optJSONObject("result") != null && (mutableState.value?.text == null || terminal)) {
                val payload = request("$sessionPrefix$session")
                val sessionObj = payload.optJSONObject("session")
                val scene = payload.getJSONArray("scenes").getJSONObject(0)
                val choices = scene.getJSONArray("choices")
                val audio = scene.getJSONObject("audio")
                val audioStatus = audio.optString("status", "pending")
                val relativeUrl = audio.optString("url").takeIf {
                    it.isNotBlank() && it != "null" && audioStatus == "ready"
                }
                val resolvedAudioUrl = when {
                    relativeUrl == null -> null
                    relativeUrl.startsWith("http://") || relativeUrl.startsWith("https://") -> relativeUrl
                    useAccountApi -> BuildConfig.API_URL + relativeUrl
                    else -> BuildConfig.PILOT_URL + relativeUrl
                }
                val deferredAudio = useAccountApi && status == "succeeded" && resolvedAudioUrl == null
                mutableState.value = mutableState.value?.copy(
                    title = sessionObj?.optString("title")?.takeIf { it.isNotBlank() },
                    maxDepth = sessionObj?.optInt("maxDepth", mutableState.value?.maxDepth ?: 3)
                        ?: (mutableState.value?.maxDepth ?: 3),
                    text = scene.getString("text"),
                    choices = (0 until choices.length()).map { choices.getJSONObject(it).getString("label") },
                    audioUrl = resolvedAudioUrl,
                    audioPending = !deferredAudio && audioStatus == "pending",
                    textSavedAudioDeferred = deferredAudio,
                )
            }
            if (status == "succeeded") return
            if (status == "failed" || status == "interrupted") {
                val error = operation.optJSONObject("error")
                val retryable = error?.optBoolean("retryable") == true
                if (!useAccountApi && retryable) {
                    val key = UUID.randomUUID().toString()
                    val failedAttempt = attempt
                    next = {
                        request(
                            "$opPrefix$id/retry",
                            JSONObject().put("attempt", failedAttempt),
                            key,
                        )
                        next = { poll() }
                        poll()
                    }
                }
                mutableState.value = mutableState.value?.copy(
                    error = error?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "Chưa hoàn tất tạo truyện.",
                    canRetry = !useAccountApi && retryable,
                )
                return
            }
            delay(if (it < 4) 1000L else 2000L)
        }
        throw StoryApiError("Truyện vẫn đang được xử lý. Bấm để kiểm tra lại.", retryable = true)
    }

    private suspend fun request(path: String, body: JSONObject? = null, key: String? = null): JSONObject {
        if (useAccountApi) {
            val headers = if (key != null) mapOf("Idempotency-Key" to key) else emptyMap()
            val response: ApiResponse = authRepository.authorizedRequest(
                path = path,
                method = if (body != null) "POST" else "GET",
                bodyJson = body?.toString(),
                extraHeaders = headers,
            )
            if (response.code == 401) {
                throw StoryApiError(
                    response.errorMessage ?: "Phiên đăng nhập đã hết hạn.",
                    retryable = false,
                    unauthorized = true,
                )
            }
            val json = response.json ?: throw StoryApiError("Không nhận được phản hồi hợp lệ.", retryable = true)
            if (response.code !in 200..299) {
                throw StoryApiError(
                    response.errorMessage ?: "Máy chủ báo lỗi.",
                    retryable = response.retryable,
                )
            }
            return json
        }

        return withContext(Dispatchers.IO) {
            val base = BuildConfig.PILOT_URL
            if (base.isBlank()) throw StoryApiError("API thử chỉ có trong bản debug.", retryable = false)
            val connection = URL(base + path).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 5000
                connection.readTimeout = 8000
                connection.instanceFollowRedirects = false
                if (body != null) {
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.setRequestProperty("Idempotency-Key", requireNotNull(key))
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val code = connection.responseCode
                val result = if (code in 200..299) connection.inputStream else connection.errorStream
                val json = result?.bufferedReader(Charsets.UTF_8)?.use { JSONObject(it.readText()) }
                    ?: throw IOException("No response")
                if (code !in 200..299) {
                    val error = json.optJSONObject("error")
                    throw StoryApiError(
                        error?.optString("message") ?: "Máy chủ báo lỗi.",
                        retryable = error?.optBoolean("retryable") == true,
                    )
                }
                json
            } finally {
                connection.disconnect()
            }
        }
    }

    private class StoryApiError(
        message: String,
        val retryable: Boolean,
        val unauthorized: Boolean = false,
    ) : IOException(message)
}
