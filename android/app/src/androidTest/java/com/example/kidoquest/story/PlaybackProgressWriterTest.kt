package com.example.kidoquest.story

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.kidoquest.auth.ApiResponse
import com.example.kidoquest.auth.AuthRepository
import com.example.kidoquest.auth.AuthSession
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.auth.AuthTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackProgressWriterTest {
    @Test
    fun conflictRefreshesRevisionWithoutReplayingStaleScene() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        val store = AuthSessionStore(preferences)
        store.save(AuthSession("user-a", "a@example.com", "A", "token-a", "refresh-a"))
        val patchRevisions = mutableListOf<Int>()
        var patchCount = 0
        var sessionReadCount = 0
        val repository = AuthRepository(
            store,
            baseUrl = "http://127.0.0.1:3000",
            transport = object : AuthTransport {
                override suspend fun request(
                    url: String,
                    method: String,
                    bodyJson: String?,
                    headers: Map<String, String>,
                ): ApiResponse = when (method) {
                    "PATCH" -> {
                        patchCount++
                        patchRevisions += JSONObject(checkNotNull(bodyJson)).optInt("revision")
                        when (patchCount) {
                            1 -> ApiResponse(
                                code = 200,
                                json = JSONObject("""{"progress":{"revision":2}}"""),
                            )
                            2 -> ApiResponse(code = 409, json = null)
                            else -> ApiResponse(
                                code = 200,
                                json = JSONObject("""{"progress":{"revision":4}}"""),
                            )
                        }
                    }
                    else -> {
                        sessionReadCount++
                        ApiResponse(
                            code = 200,
                            json = JSONObject(
                                """{"session":{"progress":{"revision":3,"sceneId":"scene-2"}}}""",
                            ),
                        )
                    }
                }
            },
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val writer = PlaybackProgressWriter(repository, scope)
            writer.writeSnapshot(
                PlaybackProgressSnapshot("user-a", "session-1", "scene-1", 1_000L, 1),
            )
            writer.writeSnapshot(
                PlaybackProgressSnapshot("user-a", "session-1", "scene-1", 2_000L, 1),
            )
            writer.writeSnapshot(
                PlaybackProgressSnapshot("user-a", "session-1", "scene-1", 3_000L, 2),
            )
            writer.writeSnapshot(
                PlaybackProgressSnapshot(
                    "user-a",
                    "session-1",
                    "scene-2",
                    500L,
                    3,
                    isSceneTransition = true,
                ),
            )
        } finally {
            scope.cancel()
            store.clear()
        }

        assertEquals(listOf(1, 2, 3), patchRevisions)
        assertEquals(3, patchCount)
        assertEquals(1, sessionReadCount)
    }

    private companion object {
        const val PREFERENCES_NAME = "kidoquest_progress_writer_test"
    }
}
