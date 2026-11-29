package com.example.kidoquest.story

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.auth.ApiResponse
import com.example.kidoquest.auth.AuthRepository
import com.example.kidoquest.auth.AuthResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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

data class StoryChoice(val id: String, val label: String)

data class PilotStoryState(
    val name: String,
    val themeId: String? = null,
    val title: String? = null,
    val maxDepth: Int = 3,
    val sceneId: String? = null,
    val parentSceneId: String? = null,
    val depth: Int = 1,
    val isEnding: Boolean = false,
    val usesAccount: Boolean = false,
    val choicePending: Boolean = false,
    val text: String? = null,
    val choices: List<StoryChoice> = emptyList(),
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
    private var accountId: String? = null
    private val useAccountApi get() = accountId != null
    private var work: Job? = null
    private var retryOpensScene = false
    private var next: suspend () -> Unit = {}

    fun create(name: String, theme: String, maxDepth: Int = 3) {
        if (mutableState.value != null) return
        accountId = authRepository.currentSession()?.userId?.takeIf { authRepository.isConfigured() }
        mutableState.value = PilotStoryState(name = name, themeId = theme, maxDepth = maxDepth, usesAccount = useAccountApi)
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

    fun choose(choiceId: String) {
        val current = mutableState.value ?: return
        val parent = current.sceneId ?: return
        val session = sessionId ?: return
        if (!useAccountApi || current.choicePending || current.isEnding || current.choices.none { it.id == choiceId }) return
        val key = UUID.randomUUID().toString()
        openChoice {
            val response = request("/api/v1/sessions/$session/scenes/$parent/choices/$choiceId", JSONObject(), key)
            val saved = response.optJSONObject("scene")
            if (saved != null) {
                showScene(saved)
                watchSceneAudio(saved)
            } else {
                operationId = response.getString("operationId")
                next = { poll() }
                poll()
            }
        }
    }

    fun openParent() {
        val parent = mutableState.value?.parentSceneId ?: return
        if (mutableState.value?.choicePending == true) return
        openChoice {
            val scene = readScene(requireNotNull(sessionId), parent)
            watchSceneAudio(scene)
        }
    }

    private fun openChoice(action: suspend () -> Unit) {
        work?.cancel()
        val current = mutableState.value ?: return
        mutableState.value = current.copy(choicePending = true, error = null, canRetry = false)
        retryOpensScene = true
        next = action
        runNext()
    }

    private fun playbackSession() = authRepository.currentSession()?.takeIf { it.userId == accountId }

    fun audioToken(): String? = playbackSession()?.accessToken

    suspend fun refreshAudioToken(failedToken: String): String? {
        if (playbackSession() == null) return null
        val refreshed = authRepository.refreshSession(failedToken)
        if (refreshed is AuthResult.Error && refreshed.unauthorized) {
            mutableState.value = mutableState.value?.copy(sessionExpired = true)
        }
        return audioToken()?.takeIf { it != failedToken }
    }

    fun retry() {
        val current = mutableState.value ?: return
        if (!current.canRetry) return
        mutableState.value = current.copy(error = null, canRetry = false, choicePending = retryOpensScene)
        runNext()
    }

    private fun runNext() {
        work = viewModelScope.launch {
            try {
                next()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: StoryApiError) {
                showError(error.message ?: "Chưa hoàn tất yêu cầu.", error.retryable, error.unauthorized)
            } catch (_: IOException) {
                showError("Mất kết nối với máy chủ.", retryable = true)
            } catch (_: org.json.JSONException) {
                showError("Phản hồi truyện không hợp lệ.", retryable = true)
            }
        }
    }

    private fun showError(message: String, retryable: Boolean, unauthorized: Boolean = false) {
        mutableState.value = mutableState.value?.copy(
            error = message, choicePending = false, audioPending = false,
            canRetry = retryable, sessionExpired = unauthorized,
        )
    }

    private suspend fun poll() {
        val id = requireNotNull(operationId)
        val session = requireNotNull(sessionId)
        val prefix = if (useAccountApi) "/api/v1/operations/" else "/pilot/operations/"
        repeat(60) {
            val operation = request("$prefix$id").getJSONObject("operation")
            val status = operation.getString("status")
            val result = operation.optJSONObject("result")
            val sceneId = result?.optString("sceneId")?.takeIf { it.isNotBlank() }
            val unsuccessful = status == "failed" || status == "interrupted"
            val terminal = status == "succeeded" || unsuccessful
            if (sceneId != null && (useAccountApi || mutableState.value?.sceneId != sceneId || terminal)) {
                val scene = readScene(session, sceneId)
                if (useAccountApi) {
                    watchSceneAudio(scene, result.optString("audioOperationId").takeIf { it.isNotBlank() })
                    return
                }
            }
            if (unsuccessful) {
                val error = operation.optJSONObject("error")
                val retryable = !useAccountApi && error?.optBoolean("retryable") == true
                if (retryable) {
                    val key = UUID.randomUUID().toString()
                    val failedAttempt = operation.getInt("attempt")
                    next = {
                        request("$prefix$id/retry", JSONObject().put("attempt", failedAttempt), key)
                        next = { poll() }
                        poll()
                    }
                }
                showError(error?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: "Chưa hoàn tất tạo truyện.", retryable)
                return
            }
            if (terminal) return
            delay(if (it < 4) 1000L else 2000L)
        }
        throw StoryApiError("Truyện vẫn đang được xử lý. Bấm để kiểm tra lại.", retryable = true)
    }

    private suspend fun readScene(session: String, sceneId: String): JSONObject {
        val prefix = if (useAccountApi) "/api/v1/sessions/" else "/pilot/sessions/"
        val payload = request("$prefix$session")
        val scenes = payload.getJSONArray("scenes")
        val scene = (0 until scenes.length()).asSequence().map(scenes::getJSONObject)
            .firstOrNull { it.getString("id") == sceneId }
            ?: throw StoryApiError("Cảnh chưa sẵn sàng. Bấm để kiểm tra lại.", retryable = true)
        showScene(scene, payload.optJSONObject("session"))
        return scene
    }

    private fun showScene(scene: JSONObject, session: JSONObject? = null) {
        val current = mutableState.value ?: return
        val sceneId = scene.getString("id")
        val choices = scene.getJSONArray("choices")
        val audio = scene.getJSONObject("audio")
        val audioStatus = audio.getString("status")
        val relativeUrl = audio.optString("url").takeIf { audioStatus == "ready" && it.isNotBlank() }
        val audioUrl = when {
            relativeUrl == null -> null
            useAccountApi -> {
                val path = "/api/v1/sessions/$sessionId/scenes/$sceneId/audio.mp3"
                (BuildConfig.API_URL + path).takeIf { relativeUrl == path }
            }
            else -> BuildConfig.PILOT_URL + relativeUrl
        }
        mutableState.value = current.copy(
            title = session?.optString("title")?.takeIf { it.isNotBlank() } ?: current.title,
            maxDepth = session?.optInt("maxDepth", current.maxDepth) ?: current.maxDepth,
            sceneId = sceneId,
            parentSceneId = scene.optString("parentSceneId").takeUnless { scene.isNull("parentSceneId") },
            depth = scene.optInt("depth", 1),
            isEnding = scene.optBoolean("isEnding"),
            text = scene.getString("text"),
            choices = (0 until choices.length()).map {
                val choice = choices.getJSONObject(it)
                StoryChoice(choice.getString("id"), choice.getString("label"))
            },
            choicePending = false,
            audioUrl = audioUrl,
            audioPending = audioStatus == "pending",
            textSavedAudioDeferred = audioStatus == "ready" && audioUrl == null,
            error = null,
            canRetry = false,
        )
    }

    private suspend fun watchSceneAudio(scene: JSONObject, initialAudioId: String? = null) {
        val audio = scene.getJSONObject("audio")
        if (audio.getString("status") == "ready") return
        val sceneId = scene.getString("id")
        val audioId = audio.optString("operationId").takeUnless { audio.isNull("operationId") || it.isBlank() }
            ?: initialAudioId
        if (audioId == null) {
            mutableState.value = mutableState.value?.copy(audioPending = false, textSavedAudioDeferred = true)
            return // Opening saved content is read-only, including old scenes without audio jobs.
        }
        retryOpensScene = false
        next = { pollAudio(sceneId, audioId) }
        pollAudio(sceneId, audioId)
    }

    private suspend fun pollAudio(sceneId: String, audioId: String) {
        repeat(60) {
            val operation = request("/api/v1/operations/$audioId").getJSONObject("operation")
            when (operation.getString("status")) {
                "succeeded" -> {
                    readScene(requireNotNull(sessionId), sceneId)
                    return
                }
                "failed", "interrupted" -> {
                    showError(operation.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "Chưa tạo được giọng đọc cho cảnh này.", retryable = false)
                    return
                }
            }
            delay(2000L)
        }
        throw StoryApiError("Giọng đọc vẫn đang được xử lý. Bấm để kiểm tra lại.", retryable = true)
    }

    private suspend fun request(path: String, body: JSONObject? = null, key: String? = null): JSONObject {
        if (useAccountApi) {
            if (playbackSession() == null) throw StoryApiError("Phiên đăng nhập đã hết hạn.", false, unauthorized = true)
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
