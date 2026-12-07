package com.example.kidoquest.story

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.kidoquest.auth.ApiResponse
import com.example.kidoquest.auth.AuthRepository
import com.example.kidoquest.auth.AuthSession
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.auth.AuthTransport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PilotStoryViewModelTest {
    @Test
    fun answeringWhileAudioLoadsKeepsBothJobsAndTheAnswer() = runBlocking {
        val audioStarted = CompletableDeferred<Unit>()
        val allowAudio = CompletableDeferred<Unit>()
        val historyStarted = CompletableDeferred<Unit>()
        val allowHistory = CompletableDeferred<Unit>()
        val transport = transport { path, method ->
            when {
                path == "/sessions/session" -> session(audioReady = allowAudio.isCompleted)
                path == "/operations/audio" -> {
                    audioStarted.complete(Unit)
                    allowAudio.await()
                    """{"operation":{"status":"succeeded"}}"""
                }
                path.startsWith("/sessions/session/scenes/root/questions?") -> {
                    historyStarted.complete(Unit)
                    allowHistory.await()
                    """{"items":[]}"""
                }
                path.endsWith("/questions") && method == "POST" -> """{"operationId":"answer"}"""
                path == "/operations/answer" -> """{"operation":{"status":"succeeded","result":{"questionId":"q"}}}"""
                path.endsWith("/questions/q") -> """
                    {"question":{"question":"Vì sao Bông dừng lại?","status":"answered","answer":"Bông nghe tiếng chim.",
                    "evidence":[{"sceneId":"root","quote":"Bông nghe tiếng chim."}]}}
                """
                else -> error("Unexpected request $method $path")
            }
        }
        withStory(transport) { story ->
            withContext(Dispatchers.Main.immediate) { story.openSession("session") }
            withTimeout(5000) { audioStarted.await() }
            withContext(Dispatchers.Main.immediate) { story.loadQuestions() }
            withTimeout(5000) { historyStarted.await() }
            withContext(Dispatchers.Main.immediate) { story.askQuestion("Vì sao Bông dừng lại?") }
            allowHistory.complete(Unit)
            val answered = withTimeout(5000) {
                story.questions.first { it.singleOrNull()?.status == WhyAnswerStatus.ANSWERED }
            }.single()
            assertEquals("Cảnh 1", answered.evidenceSceneLabel)
            allowAudio.complete(Unit)
            withTimeout(5000) { story.state.first { it?.audioUrl != null } }
            assertEquals(listOf(answered), story.questions.value)
        }
    }

    @Test
    fun reopeningAnotherSceneClearsItsPendingQuestion() = runBlocking {
        val answerStarted = CompletableDeferred<Unit>()
        val allowAnswer = CompletableDeferred<Unit>()
        val transport = transport { path, method ->
            when {
                path == "/sessions/session" -> session(audioReady = true)
                path.endsWith("/questions") && method == "POST" -> """{"operationId":"answer"}"""
                path == "/operations/answer" -> {
                    answerStarted.complete(Unit)
                    allowAnswer.await()
                    """{"operation":{"status":"failed"}}"""
                }
                else -> error("Unexpected request $method $path")
            }
        }
        withStory(transport) { story ->
            withContext(Dispatchers.Main.immediate) { story.openSession("session") }
            withTimeout(5000) { story.state.first { it?.sceneId == "root" } }
            withContext(Dispatchers.Main.immediate) { story.askQuestion("Vì sao Bông dừng lại?") }
            withTimeout(5000) { answerStarted.await() }
            withContext(Dispatchers.Main.immediate) { story.openSavedScene("child") }
            withTimeout(5000) { story.state.first { it?.sceneId == "child" } }
            allowAnswer.complete(Unit)

            withContext(Dispatchers.Main.immediate) {
                assertTrue(story.questions.value.isEmpty())
                assertEquals(false, story.questionSubmitting.value)
            }
        }
    }

    @Test
    fun savedAudioFailureRetriesOnlyAudioAndFollowsNewOperation() = runBlocking {
        var ready = false
        val posts = mutableListOf<Pair<String?, String?>>()
        val http = object : AuthTransport {
            override suspend fun request(url: String, method: String, bodyJson: String?, headers: Map<String, String>): ApiResponse {
                val path = url.removePrefix("$baseUrl/api/v1")
                val json = when {
                    path == "/sessions/session" -> session(ready).replace("\"pending\"", "\"failed\"")
                    path == "/operations/audio" && method == "GET" ->
                        """{"operation":{"status":"failed","attempt":1,"error":{"message":"TTS failed","retryable":true}}}"""
                    path == "/operations/audio/retry" && method == "POST" -> {
                        posts += headers["Idempotency-Key"] to bodyJson
                        if (posts.size == 1) throw java.io.IOException("lost response")
                        """{"operationId":"replacement"}"""
                    }
                    path == "/operations/replacement" && method == "GET" -> {
                        ready = true
                        """{"operation":{"status":"succeeded"}}"""
                    }
                    else -> error("Unexpected request: $method $path")
                }
                return ApiResponse(200, JSONObject(json))
            }
        }
        withStory(http) { story ->
            withContext(Dispatchers.Main.immediate) { story.openSession("session") }
            val failed = withTimeout(5000) { story.state.first { it?.canRetry == true } }!!
            assertTrue(posts.isEmpty())
            withContext(Dispatchers.Main.immediate) { story.retry() }
            withTimeout(5000) { story.state.first { it?.canRetry == true && it.error != failed.error } }
            withContext(Dispatchers.Main.immediate) { story.retry() }
            val saved = withTimeout(5000) { story.state.first { it?.audioUrl != null } }!!
            assertEquals(failed.sceneId, saved.sceneId)
            assertEquals(failed.text, saved.text)
            assertEquals(2, posts.size)
            assertTrue(!posts.first().first.isNullOrBlank())
            assertEquals(1, JSONObject(posts.first().second!!).getInt("attempt"))
            assertEquals(posts.first(), posts.last())
        }
    }

    @Test
    fun exhaustedAudioFailureKeepsTextWithoutOfferingRetry() = runBlocking {
        val http = transport { path, method ->
            check(method == "GET")
            when (path) {
                "/sessions/session" -> session(audioReady = false)
                "/operations/audio" -> """{"operation":{"status":"failed","attempt":3,"error":{"retryable":false}}}"""
                else -> error("Unexpected request: $path")
            }
        }
        withStory(http) { story ->
            withContext(Dispatchers.Main.immediate) { story.openSession("session") }
            val failed = withTimeout(5000) { story.state.first { it?.error != null } }!!
            assertEquals(false, failed.canRetry)
            assertEquals("Bông nghe tiếng chim.", failed.text)
        }
    }

    @Test
    fun failedOpeningRetriesCurrentAttemptWithSameKeyAfterLostResponse() = runBlocking {
        var created = 0
        var ready = false
        val posts = mutableListOf<Pair<String?, String?>>()
        val http = object : AuthTransport {
            override suspend fun request(url: String, method: String, bodyJson: String?, headers: Map<String, String>): ApiResponse {
                val path = url.removePrefix("$baseUrl/api/v1")
                val json = when (method to path) {
                    "POST" to "/sessions" -> {
                        created++
                        """{"sessionId":"session","operationId":"opening"}"""
                    }
                    "GET" to "/operations/opening" -> if (!ready) {
                        """{"operation":{"status":"failed","attempt":2,"error":{"code":"STORY_FAILED","retryable":true}}}"""
                    } else {
                        """{"operation":{"status":"succeeded","result":{"sceneId":"root"}}}"""
                    }
                    "POST" to "/operations/opening/retry" -> {
                        posts += headers["Idempotency-Key"] to bodyJson
                        ready = true
                        if (posts.size == 1) throw java.io.IOException("lost response")
                        """{"operationId":"opening"}"""
                    }
                    "GET" to "/sessions/session" -> session(audioReady = true)
                    else -> error("Unexpected request: $method $path")
                }
                return ApiResponse(200, JSONObject(json))
            }
        }
        withStory(http) { story ->
            withContext(Dispatchers.Main.immediate) { story.create("Bông", "forest") }
            val failed = withTimeout(5000) { story.state.first { it?.error != null } }!!
            assertTrue(failed.canRetry)
            withContext(Dispatchers.Main.immediate) { story.retry() }
            val lostResponse = withTimeout(5000) { story.state.first { it?.error != null && it.error != failed.error } }!!
            assertTrue(lostResponse.canRetry)
            withContext(Dispatchers.Main.immediate) { story.retry() }
            val saved = withTimeout(5000) { story.state.first { it?.sceneId == "root" } }!!
            assertEquals("session", saved.sessionId)
            assertEquals(1, created)
            assertEquals(2, posts.size)
            assertTrue(!posts.first().first.isNullOrBlank())
            assertEquals(2, JSONObject(posts.first().second!!).getInt("attempt"))
            assertEquals(posts.first(), posts.last())
        }
    }

    @Test
    fun interruptedBranchKeepsParentAndAllowsDifferentChoiceWithoutRetry() = runBlocking {
        val http = transport { path, method ->
            when (method to path) {
                "GET" to "/sessions/session" -> session(audioReady = true).replaceFirst(
                    "\"choices\":[]", """"choices":[{"id":"first","label":"Gọi bạn"},{"id":"other","label":"Tìm cô giáo"}]""",
                )
                "POST" to "/sessions/session/scenes/root/choices/first" -> """{"operationId":"branch"}"""
                "GET" to "/operations/branch" ->
                    """{"operation":{"status":"interrupted","attempt":1,"error":{"code":"STORY_INTERRUPTED","retryable":false}}}"""
                "POST" to "/sessions/session/scenes/root/choices/other" -> """{"scene":{"id":"child"}}"""
                else -> error("Unexpected request: $method $path")
            }
        }
        withStory(http) { story ->
            withContext(Dispatchers.Main.immediate) { story.openSession("session") }
            withTimeout(5000) { story.state.first { it?.sceneId == "root" } }
            withContext(Dispatchers.Main.immediate) { story.choose("first") }
            val interrupted = withTimeout(5000) { story.state.first { it?.error != null } }!!
            assertEquals("root", interrupted.sceneId)
            assertEquals(false, interrupted.canRetry)
            assertEquals(false, interrupted.choicePending)
            assertTrue(interrupted.error!!.contains("Chọn nhánh khác"))
            withContext(Dispatchers.Main.immediate) {
                story.retry()
                story.choose("other")
            }
            withTimeout(5000) { story.state.first { it?.sceneId == "child" } }
        }
    }

    private suspend fun withStory(transport: AuthTransport, use: suspend (PilotStoryViewModel) -> Unit) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val store = AuthSessionStore(app.getSharedPreferences("story_view_model_test", Context.MODE_PRIVATE))
        store.save(AuthSession("owner", "owner@example.test", "Bông", "access", "refresh"))
        val repository = AuthRepository(store, baseUrl, transport)
        val story = PilotStoryViewModel(app, repository)
        try {
            use(story)
        } finally {
            withContext(Dispatchers.Main.immediate) { story.viewModelScope.cancel() }
            store.clear()
        }
    }

    private fun transport(response: suspend (String, String) -> String) = object : AuthTransport {
        override suspend fun request(
            url: String,
            method: String,
            bodyJson: String?,
            headers: Map<String, String>,
        ): ApiResponse = ApiResponse(200, JSONObject(response(url.removePrefix("$baseUrl/api/v1"), method)))
    }

    private fun session(audioReady: Boolean): String {
        val rootAudio = if (audioReady) {
            """{"status":"ready","url":"/api/v1/sessions/session/scenes/root/audio.mp3"}"""
        } else {
            """{"status":"pending","operationId":"audio"}"""
        }
        return """
            {"session":{"rootSceneId":"root","progress":{"sceneId":"root","revision":0}},
             "scenes":[
                 {"id":"root","depth":1,"text":"Bông nghe tiếng chim.","choices":[],"audio":$rootAudio},
                 {"id":"child","parentSceneId":"root","depth":2,"text":"Bông đi tiếp.","choices":[],
                  "audio":{"status":"ready","url":"/api/v1/sessions/session/scenes/child/audio.mp3"}}
             ]}
        """
    }

    private companion object {
        const val baseUrl = "http://127.0.0.1:3000"
    }
}
