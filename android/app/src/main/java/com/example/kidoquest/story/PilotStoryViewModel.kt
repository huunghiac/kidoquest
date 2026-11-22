package com.example.kidoquest.story

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.kidoquest.BuildConfig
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
    val text: String? = null,
    val choices: List<String> = emptyList(),
    val audioUrl: String? = null,
    val audioPending: Boolean = false,
    val error: String? = null,
    val canRetry: Boolean = false,
)

class PilotStoryViewModel : ViewModel() {
    private val mutableState = MutableStateFlow<PilotStoryState?>(null)
    val state = mutableState.asStateFlow()
    private var operationId: String? = null
    private var sessionId: String? = null
    private var attempt = 1
    private var next: suspend () -> Unit = {}

    fun create(name: String, theme: String) {
        if (mutableState.value != null) return
        mutableState.value = PilotStoryState(name)
        val key = UUID.randomUUID().toString()
        val input = JSONObject().put("characterName", name).put("themeId", theme)
        next = {
            val accepted = request("/pilot/sessions", input, key)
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
        } catch (error: Exception) {
            val message = (error as? PilotApiError)?.message ?: "Mất kết nối với máy chủ thử."
            mutableState.value = mutableState.value?.copy(
                error = message, audioPending = false, canRetry = (error as? PilotApiError)?.retryable ?: true,
            )
        }
    }

    private suspend fun poll() {
        val id = requireNotNull(operationId)
        val session = requireNotNull(sessionId)
        repeat(60) {
            val operation = request("/pilot/operations/$id").getJSONObject("operation")
            attempt = operation.getInt("attempt")
            val status = operation.getString("status")
            val terminal = status == "succeeded" || status == "failed"
            if (operation.optJSONObject("result") != null && (mutableState.value?.text == null || terminal)) {
                val scene = request("/pilot/sessions/$session").getJSONArray("scenes").getJSONObject(0)
                val choices = scene.getJSONArray("choices")
                val audio = scene.getJSONObject("audio")
                val relativeUrl = audio.optString("url").takeIf { it == "/pilot/sessions/$session/audio.mp3" }
                mutableState.value = mutableState.value?.copy(
                    text = scene.getString("text"),
                    choices = (0 until choices.length()).map { choices.getJSONObject(it).getString("label") },
                    audioUrl = relativeUrl?.let { BuildConfig.PILOT_URL + it },
                    audioPending = audio.getString("status") == "pending",
                )
            }
            if (status == "succeeded") return
            if (status == "failed") {
                val error = operation.getJSONObject("error")
                if (error.optBoolean("retryable")) {
                    val key = UUID.randomUUID().toString()
                    val failedAttempt = attempt
                    next = {
                        request("/pilot/operations/$id/retry", JSONObject().put("attempt", failedAttempt), key)
                        next = { poll() }
                        poll()
                    }
                }
                mutableState.value = mutableState.value?.copy(
                    error = error.getString("message"), canRetry = error.optBoolean("retryable"),
                )
                return
            }
            delay(if (it < 4) 1000L else 2000L)
        }
        throw PilotApiError("Truyện vẫn đang được xử lý. Bấm để kiểm tra lại.", true)
    }

    private suspend fun request(path: String, body: JSONObject? = null, key: String? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val base = BuildConfig.PILOT_URL
            if (base.isBlank()) throw PilotApiError("API thử chỉ có trong bản debug.", false)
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
                    throw PilotApiError(error?.optString("message") ?: "Máy chủ báo lỗi.", error?.optBoolean("retryable") == true)
                }
                json
            } finally {
                connection.disconnect()
            }
        }

    private class PilotApiError(message: String, val retryable: Boolean) : IOException(message)
}