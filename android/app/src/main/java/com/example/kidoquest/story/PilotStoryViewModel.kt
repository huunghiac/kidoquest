package com.example.kidoquest.story

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.auth.ApiResponse
import com.example.kidoquest.auth.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class StoryChoice(val id: String, val label: String)

data class PilotStoryState(
    val name: String,
    val accountId: String? = null,
    val sessionId: String? = null,
    val themeId: String? = null,
    val title: String? = null,
    val maxDepth: Int = 3,
    val rootSceneId: String? = null,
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
    val progressRevision: Int = 0,
    val progressPositionMs: Long = 0L,
    val scenes: List<JourneyScene> = emptyList(),
)

class PilotStoryViewModel internal constructor(
    application: Application,
    private val authRepository: AuthRepository,
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, AuthRepository(application))
    private val mutableState = MutableStateFlow<PilotStoryState?>(null)
    val state = mutableState.asStateFlow()
    private var operationId: String? = null
    private var sessionId: String? = null
    private var accountId: String? = null
    private val useAccountApi get() = accountId != null
    private var work: Job? = null
    private var questionWork: Job? = null
    private var questionHistoryWork: Job? = null
    private var questionGeneration = 0
    private var retryOpensScene = false
    private var next: suspend () -> Unit = {}
    private val mutableQuestions = MutableStateFlow<List<WhyQuestionItem>>(emptyList())
    val questions = mutableQuestions.asStateFlow()
    private val mutableQuestionSubmitting = MutableStateFlow(false)
    val questionSubmitting = mutableQuestionSubmitting.asStateFlow()

    fun create(name: String, theme: String, maxDepth: Int = 3) {
        if (mutableState.value != null) return
        accountId = authRepository.currentSession()?.userId?.takeIf { authRepository.isConfigured() }
        mutableState.value = PilotStoryState(
            name = name,
            accountId = accountId,
            themeId = theme,
            maxDepth = maxDepth,
            usesAccount = useAccountApi,
        )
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
            mutableState.value = mutableState.value?.copy(sessionId = sessionId)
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
                openAcceptedScene(session, saved.getString("id"))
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

    fun openSession(sessionId: String) {
        if (mutableState.value != null) return
        accountId = authRepository.currentSession()?.userId?.takeIf { authRepository.isConfigured() }
        this.sessionId = sessionId
        mutableState.value = PilotStoryState(
            name = "",
            accountId = accountId,
            sessionId = sessionId,
            usesAccount = useAccountApi,
            choicePending = true,
        )
        if (!useAccountApi) {
            showError("Phiên đăng nhập đã hết hạn.", retryable = false, unauthorized = true)
            return
        }
        retryOpensScene = true
        next = {
            val payload = request("/api/v1/sessions/$sessionId")
            val session = payload.getJSONObject("session")
            val progress = session.optJSONObject("progress")
            val sceneId = progress?.takeUnless { it.isNull("sceneId") }
                ?.optString("sceneId")?.takeIf { it.isNotBlank() }
                ?: session.optString("rootSceneId").takeIf { !session.isNull("rootSceneId") && it.isNotBlank() }
                ?: throw StoryApiError("Phiên chưa có cảnh để mở.", retryable = false)
            watchSceneAudio(readScene(sessionId, sceneId, payload))
        }
        runNext()
    }

    fun openSavedScene(sceneId: String) {
        val session = sessionId ?: return
        if (mutableState.value?.choicePending == true) return
        openChoice { watchSceneAudio(readScene(session, sceneId)) }
    }

    fun tryAlternative(sceneId: String, choiceId: String) {
        val session = sessionId ?: return
        if (!useAccountApi || mutableState.value?.choicePending == true) return
        val key = UUID.randomUUID().toString()
        openChoice {
            val response = request(
                "/api/v1/sessions/$session/scenes/$sceneId/choices/$choiceId",
                JSONObject(),
                key,
            )
            val saved = response.optJSONObject("scene")
            if (saved != null) {
                openAcceptedScene(session, saved.getString("id"))
            } else {
                operationId = response.getString("operationId")
                next = { poll() }
                poll()
            }
        }
    }

    private suspend fun openAcceptedScene(session: String, scene: String) {
        next = { watchSceneAudio(readScene(session, scene)) }
        next()
    }

    fun askQuestion(question: String) {
        val session = sessionId ?: return
        val scene = mutableState.value?.sceneId ?: return
        val text = question.trim()
        if (!useAccountApi || mutableQuestionSubmitting.value || text.isBlank()) return
        val key = UUID.randomUUID().toString()
        val generation = questionGeneration
        mutableQuestionSubmitting.value = true
        questionWork = viewModelScope.launch {
            try {
                questionHistoryWork?.join()
                mutableQuestions.value += WhyQuestionItem(text, WhyAnswerStatus.LOADING)
                val accepted = request(
                    "/api/v1/sessions/$session/scenes/$scene/questions",
                    JSONObject().put("question", text),
                    key,
                )
                val answer = pollQuestion(session, scene, accepted.getString("operationId"), text)
                ensureActive()
                finishQuestion(answer)
            } catch (error: StoryApiError) {
                if (error.unauthorized) {
                    showError(error.message.orEmpty(), retryable = false, unauthorized = true)
                }
                finishQuestion(WhyQuestionItem(text, WhyAnswerStatus.ERROR, errorMessage = error.message))
            } catch (_: IOException) {
                finishQuestion(WhyQuestionItem(text, WhyAnswerStatus.ERROR, errorMessage = "Mất kết nối khi gửi câu hỏi."))
            } catch (_: JSONException) {
                finishQuestion(WhyQuestionItem(text, WhyAnswerStatus.ERROR, errorMessage = "Phản hồi câu hỏi không hợp lệ."))
            } finally {
                if (questionGeneration == generation) mutableQuestionSubmitting.value = false
            }
        }
    }

    private suspend fun pollQuestion(session: String, scene: String, operationId: String, text: String): WhyQuestionItem {
        repeat(60) {
            val operation = request("/api/v1/operations/$operationId").getJSONObject("operation")
            when (operation.getString("status")) {
                "succeeded" -> {
                    val id = operation.getJSONObject("result").getString("questionId")
                    return request("/api/v1/sessions/$session/scenes/$scene/questions/$id")
                        .getJSONObject("question").toQuestionItem()
                }
                "failed", "interrupted" -> return WhyQuestionItem(
                    text,
                    WhyAnswerStatus.ERROR,
                    errorMessage = operation.optJSONObject("error")?.optString("message")
                        ?.takeIf(String::isNotBlank) ?: "Chưa thể trả lời câu hỏi.",
                )
            }
            delay(1500L)
        }
        return WhyQuestionItem(
            text,
            WhyAnswerStatus.ERROR,
            errorMessage = "Câu hỏi vẫn đang được xử lý. Mở lại mục Vì sao? để kiểm tra.",
        )
    }

    private fun finishQuestion(item: WhyQuestionItem) {
        val items = mutableQuestions.value
        mutableQuestions.value = if (items.lastOrNull()?.status == WhyAnswerStatus.LOADING) {
            items.dropLast(1) + item
        } else {
            items + item
        }
    }

    fun loadQuestions() {
        val session = sessionId ?: return
        val scene = mutableState.value?.sceneId ?: return
        if (!useAccountApi || questionHistoryWork?.isActive == true || mutableQuestionSubmitting.value) return
        questionHistoryWork = viewModelScope.launch {
            try {
                val items = request("/api/v1/sessions/$session/scenes/$scene/questions?limit=20").getJSONArray("items")
                val history = (0 until items.length()).reversed().map { items.getJSONObject(it).toQuestionItem() }
                if (history.isNotEmpty()) mutableQuestions.value = history
            } catch (error: StoryApiError) {
                if (error.unauthorized) showError(error.message.orEmpty(), retryable = false, unauthorized = true)
            } catch (_: IOException) {
                // Keep the already displayed answers when the history request fails.
            } catch (_: JSONException) {
                // A malformed history response must not interrupt reading the scene.
            }
        }
    }

    private fun JSONObject.toQuestionItem(): WhyQuestionItem {
        val evidence = optJSONArray("evidence")?.optJSONObject(0)
        val evidenceSceneId = evidence?.optString("sceneId")
        val evidenceDepth = mutableState.value?.scenes?.firstOrNull { it.id == evidenceSceneId }?.depth
        val answered = optString("status") == "answered"
        return WhyQuestionItem(
            question = getString("question"),
            status = if (answered) WhyAnswerStatus.ANSWERED else WhyAnswerStatus.INSUFFICIENT_CONTEXT,
            answer = if (answered) optString("answer").takeIf { !isNull("answer") && it.isNotBlank() } else null,
            evidenceSceneLabel = evidenceDepth?.let { "Cảnh $it" },
            evidenceQuote = evidence?.optString("quote"),
        )
    }

    private fun openChoice(action: suspend () -> Unit) {
        work?.cancel()
        val current = mutableState.value ?: return
        mutableState.value = current.copy(choicePending = true, error = null, canRetry = false)
        retryOpensScene = true
        next = action
        runNext()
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
            } catch (_: JSONException) {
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

    private suspend fun readScene(session: String, sceneId: String, savedPayload: JSONObject? = null): JSONObject {
        val prefix = if (useAccountApi) "/api/v1/sessions/" else "/pilot/sessions/"
        val payload = savedPayload ?: request("$prefix$session")
        val scenes = payload.getJSONArray("scenes")
        val scene = (0 until scenes.length()).asSequence().map(scenes::getJSONObject)
            .firstOrNull { it.getString("id") == sceneId }
            ?: throw StoryApiError("Cảnh chưa sẵn sàng. Bấm để kiểm tra lại.", retryable = true)
        val journeyScenes = (0 until scenes.length()).map { scenes.getJSONObject(it) }.map { item ->
            val choicesJson = item.optJSONArray("choices") ?: org.json.JSONArray()
            JourneyScene(
                id = item.getString("id"),
                parentSceneId = item.optString("parentSceneId").takeUnless { item.isNull("parentSceneId") },
                sourceChoiceId = item.optString("sourceChoiceId").takeUnless { item.isNull("sourceChoiceId") },
                depth = item.optInt("depth", 1),
                text = item.optString("text"),
                isEnding = item.optBoolean("isEnding"),
                choices = (0 until choicesJson.length()).map { index ->
                    val choice = choicesJson.getJSONObject(index)
                    StoryChoice(choice.getString("id"), choice.getString("label"))
                },
            )
        }
        showScene(scene, payload.optJSONObject("session"), journeyScenes)
        return scene
    }

    private fun showScene(scene: JSONObject, session: JSONObject?, journeyScenes: List<JourneyScene>) {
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
            rootSceneId = session?.optString("rootSceneId")
                ?.takeUnless { session.isNull("rootSceneId") || it.isBlank() }
                ?: journeyScenes.singleOrNull { it.parentSceneId == null }?.id,
            name = session?.optString("characterName")?.takeIf { it.isNotBlank() } ?: current.name,
            themeId = session?.optString("themeId")?.takeIf { it.isNotBlank() } ?: current.themeId,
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
            progressRevision = session?.optJSONObject("progress")?.optInt("revision", current.progressRevision)
                ?: current.progressRevision,
            progressPositionMs = session?.optJSONObject("progress")
                ?.takeIf { it.optString("sceneId") == sceneId }
                ?.optLong("positionMs", 0L) ?: 0L,
            accountId = accountId,
            sessionId = sessionId,
            scenes = journeyScenes,
        )
        if (current.sceneId != sceneId) {
            questionGeneration++
            questionWork?.cancel()
            questionHistoryWork?.cancel()
            questionHistoryWork = null
            mutableQuestionSubmitting.value = false
            mutableQuestions.value = emptyList()
        }
    }

    private suspend fun watchSceneAudio(scene: JSONObject, initialAudioId: String? = null) {
        val audio = scene.getJSONObject("audio")
        if (audio.getString("status") == "ready") return
        val sceneId = scene.getString("id")
        val audioId = audio.optString("operationId").takeUnless { audio.isNull("operationId") || it.isBlank() }
            ?: initialAudioId
        if (audioId == null) {
            if (audio.getString("status") == "failed") {
                showError("Chưa tạo được giọng đọc cho cảnh này.", retryable = false)
                return
            }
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
                    val error = operation.optJSONObject("error")
                    val retryable = error?.optBoolean("retryable") == true
                    if (retryable) {
                        val attempt = operation.getInt("attempt")
                        val key = UUID.randomUUID().toString()
                        next = {
                            mutableState.value = mutableState.value?.copy(audioPending = true)
                            val accepted = request("/api/v1/operations/$audioId/retry", JSONObject().put("attempt", attempt), key)
                            val newId = accepted.getString("operationId")
                            next = { pollAudio(sceneId, newId) }
                            next()
                        }
                    }
                    showError(error?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "Chưa tạo được giọng đọc cho cảnh này.", retryable)
                    return
                }
            }
            delay(2000L)
        }
        throw StoryApiError("Giọng đọc vẫn đang được xử lý. Bấm để kiểm tra lại.", retryable = true)
    }

    private fun playbackSession() = authRepository.currentSession()?.takeIf { it.userId == accountId }

    private suspend fun request(path: String, body: JSONObject? = null, key: String? = null): JSONObject {
        if (useAccountApi) {
            if (playbackSession() == null) throw StoryApiError("Phiên đăng nhập đã hết hạn.", false, unauthorized = true)
            val headers = if (key != null) mapOf("Idempotency-Key" to key) else emptyMap()
            val response: ApiResponse = authRepository.authorizedRequest(
                path = path,
                method = if (body != null) "POST" else "GET",
                bodyJson = body?.toString(),
                extraHeaders = headers,
                expectedUserId = accountId,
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
