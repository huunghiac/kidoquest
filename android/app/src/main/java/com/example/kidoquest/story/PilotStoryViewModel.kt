package com.example.kidoquest.story

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.auth.ApiResponse
import com.example.kidoquest.auth.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONException
import java.io.IOException
import java.util.UUID

data class StoryChoice(val id: String, val label: String)

data class PilotStoryState(
    val name: String,
    val accountId: String? = null,
    val sessionId: String? = null,
    val themeId: String? = null,
    val goalId: String? = "help",
    val title: String? = null,
    val maxDepth: Int = 3,
    val rootSceneId: String? = null,
    val sceneId: String? = null,
    val parentSceneId: String? = null,
    val depth: Int = 1,
    val isEnding: Boolean = false,
    val usesAccount: Boolean = false,
    val choicePending: Boolean = false,
    val autoPlaySceneId: String? = null,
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
    private var autoPlayNextScene = false
    private var next: suspend () -> Unit = {}
    private val mutableQuestions = MutableStateFlow<List<WhyQuestionItem>>(emptyList())
    val questions = mutableQuestions.asStateFlow()
    private val mutableQuestionSubmitting = MutableStateFlow(false)
    val questionSubmitting = mutableQuestionSubmitting.asStateFlow()
    private val mutableAutoReadAnswer = MutableStateFlow<String?>(null)
    val autoReadAnswer = mutableAutoReadAnswer.asStateFlow()
    private var autoReadGeneration = 0
    private var answerAudioRetry: Job? = null
    private val sceneActionsShown = mutableSetOf<String>()

    fun markSceneActionsShown(sceneId: String) { sceneActionsShown += sceneId }
    fun hasShownSceneActions(sceneId: String): Boolean = sceneId in sceneActionsShown

    fun clearAutoReadAnswer() {
        autoReadGeneration++
        mutableAutoReadAnswer.value = null
    }

    fun create(
        name: String,
        theme: String,
        maxDepth: Int = 3,
        goalId: String = "help",
        storyTemplateId: String? = null,
        storyTitle: String? = null,
        customTheme: String? = null,
        customGoal: String? = null,
        storyIdeaId: String? = null,
    ) {
        if (mutableState.value != null) return
        accountId = authRepository.currentSession()?.userId?.takeIf { authRepository.isConfigured() }
        mutableState.value = PilotStoryState(
            name = name,
            accountId = accountId,
            themeId = theme,
            goalId = goalId,
            title = storyTitle ?: "Chuyến phiêu lưu của $name",
            maxDepth = maxDepth,
            usesAccount = useAccountApi,
        )
        if (!useAccountApi) {
            showError("Phiên đăng nhập đã hết hạn.", retryable = false, unauthorized = true)
            return
        }
        retryOpensScene = true
        val key = UUID.randomUUID().toString()
        val input = JSONObject()
            .put("characterName", name)
            .put("themeId", theme)
            .put("goalId", goalId)
            .put("maxDepth", maxDepth)
        storyTemplateId?.let { input.put("storyTemplateId", it) }
        customTheme?.let { input.put("customTheme", it) }
        customGoal?.let { input.put("customGoal", it) }
        storyIdeaId?.let { input.put("storyIdeaId", it) }
        next = {
            val accepted = request(
                path = "/api/v1/sessions",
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
        if (current.isEnding || current.choices.none { it.id == choiceId }) return
        tryAlternative(parent, choiceId)
    }

    fun openParent() {
        val parent = mutableState.value?.parentSceneId ?: return
        if (mutableState.value?.choicePending == true) return
        openChoice(autoPlayWhenReady = false) {
            val scene = readScene(requireNotNull(sessionId), parent)
            watchSceneAudio(scene)
        }
    }

    fun openSession(sessionId: String, requestedSceneId: String? = null) {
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
            val sceneId = requestedSceneId ?: progress?.takeUnless { it.isNull("sceneId") }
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
        openChoice(autoPlayWhenReady = false) { watchSceneAudio(readScene(session, sceneId)) }
    }

    fun tryAlternative(sceneId: String, choiceId: String) {
        val session = sessionId ?: return
        if (!useAccountApi || mutableState.value?.choicePending == true) return
        val key = UUID.randomUUID().toString()
        openChoice(autoPlayWhenReady = true) {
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
        val readingGeneration = autoReadGeneration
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
                if (readingGeneration == autoReadGeneration &&
                    answer.audioStatus in listOf(AnswerAudioStatus.PENDING, AnswerAudioStatus.READY)
                ) mutableAutoReadAnswer.value = answer.questionId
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
        // Leave room for worker queueing and saving after a 90 s provider wait.
        repeat(80) {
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
            errorMessage = "Câu hỏi vẫn đang được xử lý. Mở lại mục Hỏi và đáp để kiểm tra.",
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

    suspend fun watchAnswerAudio(questionId: String) {
        val path = questionPath(questionId) ?: return
        val generation = questionGeneration
        val attempt = mutableQuestions.value.firstOrNull { it.questionId == questionId }?.audioAttempt ?: return
        // Each observation belongs to the open sheet; reopening can resume polling.
        repeat(80) {
            delay(1500L)
            if (generation != questionGeneration) return
            try {
                val result = request(path).getJSONObject("question").toQuestionItem()
                currentCoroutineContext().ensureActive()
                if (result.audioAttempt < attempt) return@repeat
                updateQuestion(result)
                if (result.audioStatus != AnswerAudioStatus.PENDING) return
            } catch (error: StoryApiError) {
                if (error.unauthorized) {
                    showError(error.message.orEmpty(), retryable = false, unauthorized = true)
                    return
                }
            } catch (_: IOException) {
                // The persisted job can finish while Android is temporarily offline.
            } catch (_: JSONException) {
                breakAnswerAudioWait(questionId)
                return
            }
        }
        breakAnswerAudioWait(questionId)
    }

    private fun breakAnswerAudioWait(questionId: String) {
        val item = mutableQuestions.value.firstOrNull { it.questionId == questionId } ?: return
        updateQuestion(item.copy(audioStatus = AnswerAudioStatus.FAILED, audioCanRetry = true))
    }

    fun retryAnswerAudio(item: WhyQuestionItem) {
        val id = item.questionId ?: return
        val path = questionPath(id) ?: return
        if (!item.audioCanRetry || answerAudioRetry?.isActive == true) return
        val generation = questionGeneration
        answerAudioRetry = viewModelScope.launch {
            try {
                val body = JSONObject().apply { if (item.audioAttempt > 0) put("attempt", item.audioAttempt) }
                val result = request("$path/audio", body, UUID.randomUUID().toString())
                ensureActive()
                if (generation == questionGeneration) {
                    val ready = result.optJSONObject("question")?.toQuestionItem()
                    updateQuestion(ready ?: item.copy(audioStatus = AnswerAudioStatus.PENDING, audioAttempt = item.audioAttempt + 1, audioCanRetry = false))
                }
            } catch (error: StoryApiError) {
                if (error.unauthorized) showError(error.message.orEmpty(), retryable = false, unauthorized = true)
                else if (generation == questionGeneration) {
                    // Refresh the attempt if another client queued it first.
                    runCatching { request(path).getJSONObject("question").toQuestionItem() }
                        .getOrNull()?.let { ensureActive(); updateQuestion(it) }
                }
            } catch (_: IOException) {
                // Preserve the text and allow another explicit retry.
            } catch (_: JSONException) {
                // Preserve the current card if the server reply was malformed.
            }
        }
    }

    private fun questionPath(id: String): String? {
        val session = sessionId ?: return null
        val scene = mutableState.value?.sceneId ?: return null
        return "/api/v1/sessions/$session/scenes/$scene/questions/$id"
    }

    private fun updateQuestion(item: WhyQuestionItem) {
        mutableQuestions.value = mutableQuestions.value.map { if (it.questionId == item.questionId) item else it }
    }

    private fun JSONObject.toQuestionItem(): WhyQuestionItem {
        val evidence = optJSONArray("evidence")?.optJSONObject(0)
        val evidenceSceneId = evidence?.optString("sceneId")
        val evidenceDepth = mutableState.value?.scenes?.firstOrNull { it.id == evidenceSceneId }?.depth
        val answered = optString("status") == "answered"
        val audio = optJSONObject("audio")
        val status = when (audio?.optString("status")) {
            "pending" -> AnswerAudioStatus.PENDING
            "ready" -> AnswerAudioStatus.READY
            "failed" -> AnswerAudioStatus.FAILED
            else -> AnswerAudioStatus.NONE
        }
        val attempt = audio?.optInt("attempt") ?: 0
        return WhyQuestionItem(
            question = getString("question"),
            status = if (answered) WhyAnswerStatus.ANSWERED else WhyAnswerStatus.INSUFFICIENT_CONTEXT,
            answer = if (answered) optString("answer").takeIf { !isNull("answer") && it.isNotBlank() } else null,
            evidenceSceneLabel = evidenceDepth?.let { "Cảnh $it" },
            evidenceQuote = evidence?.optString("quote"),
            questionId = optString("id").takeIf(String::isNotBlank),
            audioStatus = status,
            audioUrl = audio?.takeUnless { it.isNull("url") }?.optString("url")?.takeIf(String::isNotBlank),
            audioAttempt = attempt,
            audioCanRetry = answered && (status == AnswerAudioStatus.NONE || status == AnswerAudioStatus.FAILED && attempt < 3),
        )
    }

    fun onAutoPlayStarted(sceneId: String) {
        val current = mutableState.value ?: return
        if (current.autoPlaySceneId == sceneId) {
            mutableState.value = current.copy(autoPlaySceneId = null)
        }
    }

    private fun openChoice(autoPlayWhenReady: Boolean, action: suspend () -> Unit) {
        work?.cancel()
        val current = mutableState.value ?: return
        autoPlayNextScene = autoPlayWhenReady
        mutableState.value = current.copy(
            choicePending = true,
            autoPlaySceneId = null,
            error = null,
            canRetry = false,
        )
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
        val current = mutableState.value ?: return
        if (!retryable) autoPlayNextScene = false
        mutableState.value = current.copy(
            error = message, choicePending = false, audioPending = false,
            autoPlaySceneId = if (retryable) current.autoPlaySceneId else null,
            canRetry = retryable, sessionExpired = unauthorized,
        )
    }

    private suspend fun poll() {
        val id = requireNotNull(operationId)
        val session = requireNotNull(sessionId)
        val path = "/api/v1/operations/$id"
        repeat(60) {
            val operation = request(path).getJSONObject("operation")
            val status = operation.getString("status")
            val result = operation.optJSONObject("result")
            val sceneId = result?.optString("sceneId")?.takeIf { it.isNotBlank() }
            val unsuccessful = status == "failed" || status == "interrupted"
            if (sceneId != null) {
                val scene = readScene(session, sceneId)
                watchSceneAudio(scene, result.optString("audioOperationId").takeIf { it.isNotBlank() })
                return
            }
            if (unsuccessful) {
                val error = operation.optJSONObject("error")
                val retryable = status == "failed" && error?.optBoolean("retryable") == true
                if (retryable) {
                    val key = UUID.randomUUID().toString()
                    val failedAttempt = operation.getInt("attempt")
                    next = {
                        request("$path/retry", JSONObject().put("attempt", failedAttempt), key)
                        next = { poll() }
                        poll()
                    }
                }
                val message = error?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: "Chưa hoàn tất tạo truyện."
                val recovery = if (mutableState.value?.sceneId == null) "Quay lại để tạo truyện mới."
                    else "Chọn nhánh khác để tiếp tục."
                showError(if (status == "interrupted") "$message $recovery" else message, retryable)
                return
            }
            if (status == "succeeded") return
            delay(if (it < 4) 1000L else 2000L)
        }
        throw StoryApiError("Truyện vẫn đang được xử lý. Bấm để kiểm tra lại.", retryable = true)
    }

    private suspend fun readScene(session: String, sceneId: String, savedPayload: JSONObject? = null): JSONObject {
        val payload = savedPayload ?: request("/api/v1/sessions/$session")
        val scenes = payload.getJSONArray("scenes")
        val scene = (0 until scenes.length()).asSequence().map(scenes::getJSONObject)
            .firstOrNull { it.getString("id") == sceneId }
            ?: throw StoryApiError("Cảnh chưa sẵn sàng. Bấm để kiểm tra lại.", retryable = true)
        val journeyScenes = (0 until scenes.length()).map { scenes.getJSONObject(it) }.map { item ->
            JourneyScene(
                id = item.getString("id"),
                parentSceneId = item.optString("parentSceneId").takeUnless { item.isNull("parentSceneId") },
                sourceChoiceId = item.optString("sourceChoiceId").takeUnless { item.isNull("sourceChoiceId") },
                depth = item.optInt("depth", 1),
                text = item.optString("text"),
                isEnding = item.optBoolean("isEnding"),
                choices = item.storyChoices(),
                audioUrl = savedSceneAudioUrl(session, item),
            )
        }
        showScene(scene, payload.optJSONObject("session"), journeyScenes)
        return scene
    }

    private fun showScene(scene: JSONObject, session: JSONObject?, journeyScenes: List<JourneyScene>) {
        val current = mutableState.value ?: return
        val sceneId = scene.getString("id")
        val autoPlaySceneId = when {
            autoPlayNextScene -> sceneId.also { autoPlayNextScene = false }
            current.autoPlaySceneId == sceneId -> sceneId
            else -> null
        }
        val audio = scene.getJSONObject("audio")
        val audioStatus = audio.getString("status")
        val audioUrl = savedSceneAudioUrl(sessionId.orEmpty(), scene)
        mutableState.value = current.copy(
            title = session?.optString("title")?.takeIf { it.isNotBlank() } ?: current.title,
            maxDepth = session?.optInt("maxDepth", current.maxDepth) ?: current.maxDepth,
            rootSceneId = session?.optString("rootSceneId")
                ?.takeUnless { session.isNull("rootSceneId") || it.isBlank() }
                ?: journeyScenes.singleOrNull { it.parentSceneId == null }?.id,
            name = session?.optString("characterName")?.takeIf { it.isNotBlank() } ?: current.name,
            themeId = session?.optString("themeId")?.takeIf { it.isNotBlank() } ?: current.themeId,
            goalId = session?.optString("goalId")?.takeIf { it.isNotBlank() } ?: current.goalId,
            sceneId = sceneId,
            autoPlaySceneId = autoPlaySceneId,
            parentSceneId = scene.optString("parentSceneId").takeUnless { scene.isNull("parentSceneId") },
            depth = scene.optInt("depth", 1),
            isEnding = scene.optBoolean("isEnding"),
            text = scene.getString("text"),
            choices = scene.storyChoices(),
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
            answerAudioRetry?.cancel()
            clearAutoReadAnswer()
            questionWork?.cancel()
            questionHistoryWork?.cancel()
            questionHistoryWork = null
            mutableQuestionSubmitting.value = false
            mutableQuestions.value = emptyList()
        }
    }

    private fun JSONObject.storyChoices(): List<StoryChoice> {
        val choices = optJSONArray("choices") ?: return emptyList()
        return List(choices.length()) { index ->
            val choice = choices.getJSONObject(index)
            StoryChoice(choice.getString("id"), choice.getString("label"))
        }
    }

    private fun savedSceneAudioUrl(session: String, scene: JSONObject): String? {
        if (BuildConfig.API_URL.isBlank()) return null
        val sceneId = scene.optString("id").takeIf { it.isNotBlank() } ?: return null
        val audio = scene.optJSONObject("audio") ?: return null
        if (audio.optString("status") != "ready") return null
        val relativeUrl = audio.optString("url")
        val allowedUrls = setOf(
            "/api/v1/sessions/$session/scenes/$sceneId/audio.mp3",
            "/api/v1/sessions/$session/scenes/$sceneId/audio.wav",
        )
        return relativeUrl.takeIf { it in allowedUrls }?.let(BuildConfig.API_URL::plus)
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

    private class StoryApiError(
        message: String,
        val retryable: Boolean,
        val unauthorized: Boolean = false,
    ) : IOException(message)
}
