package com.example.kidoquest.story

import android.util.Log
import com.example.kidoquest.auth.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

internal data class PlaybackProgressSnapshot(
    val accountId: String,
    val sessionId: String,
    val sceneId: String,
    val positionMs: Long,
    val revision: Int,
    val isSceneTransition: Boolean = false,
)

internal object PlaybackSyncStatus {
    val progressError = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val sessionExpired = kotlinx.coroutines.flow.MutableStateFlow(false)
}

internal class PlaybackProgressWriter(
    private val authRepository: AuthRepository,
    scope: CoroutineScope,
) {
    private val pending = Channel<PlaybackProgressSnapshot>(Channel.UNLIMITED)
    private val revisions = mutableMapOf<String, Int>()
    private val blockedScenes = mutableMapOf<String, String>()

    init {
        scope.launch(Dispatchers.IO) {
            for (snapshot in pending) {
                try {
                    writeSnapshot(snapshot)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: IOException) {
                    Log.w(TAG, "Could not save listening progress", error)
                    PlaybackSyncStatus.progressError.value =
                        "Chưa đồng bộ được tiến độ nghe."
                }
            }
        }
    }

    fun enqueue(snapshot: PlaybackProgressSnapshot) {
        if (pending.trySend(snapshot).isFailure) {
            PlaybackSyncStatus.progressError.value = "Không thể lưu tiến độ nghe lúc này."
        }
    }

    internal suspend fun writeSnapshot(snapshot: PlaybackProgressSnapshot) {
        if (authRepository.currentSession()?.userId != snapshot.accountId) return
        val blockedSceneId = blockedScenes[snapshot.sessionId]
        if (blockedSceneId == snapshot.sceneId && !snapshot.isSceneTransition) return
        if (snapshot.isSceneTransition && blockedSceneId != null && blockedSceneId != snapshot.sceneId) {
            blockedScenes.remove(snapshot.sessionId)
        }

        val revision = maxOf(revisions[snapshot.sessionId] ?: 0, snapshot.revision)
        val body = JSONObject()
            .put("sceneId", snapshot.sceneId)
            .put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
            .put("revision", revision)
        val response = authRepository.authorizedRequest(
            path = "/api/v1/sessions/${snapshot.sessionId}/progress",
            method = "PATCH",
            bodyJson = body.toString(),
            expectedUserId = snapshot.accountId,
        )
        if (authRepository.currentSession()?.userId != snapshot.accountId) return
        when {
            response.code in 200..299 -> {
                val progress = response.json?.optJSONObject("progress")
                if (progress != null) {
                    revisions[snapshot.sessionId] = progress.optInt("revision", revision)
                    PlaybackSyncStatus.progressError.value = null
                }
            }
            response.code == 409 -> refreshAfterConflict(snapshot)
            response.code == 401 -> {
                PlaybackSyncStatus.sessionExpired.value = true
                PlaybackSyncStatus.progressError.value = "Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại."
            }
            else -> {
                PlaybackSyncStatus.progressError.value =
                    response.errorMessage ?: "Chưa đồng bộ được tiến độ nghe."
            }
        }
    }

    private suspend fun refreshAfterConflict(snapshot: PlaybackProgressSnapshot) {
        val response = authRepository.authorizedRequest(
            path = "/api/v1/sessions/${snapshot.sessionId}",
            expectedUserId = snapshot.accountId,
        )
        if (authRepository.currentSession()?.userId != snapshot.accountId) return
        if (response.code == 401) {
            PlaybackSyncStatus.sessionExpired.value = true
            PlaybackSyncStatus.progressError.value = "Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại."
            return
        }
        val progress = response.json?.optJSONObject("session")?.optJSONObject("progress")
        if (response.code !in 200..299 || progress == null) {
            PlaybackSyncStatus.progressError.value =
                response.errorMessage ?: "Không đọc được tiến độ mới nhất."
            return
        }

        revisions[snapshot.sessionId] = progress.optInt("revision", 0)
        val latestSceneId = progress.optString("sceneId")
        if (latestSceneId != snapshot.sceneId) {
            blockedScenes[snapshot.sessionId] = snapshot.sceneId
            PlaybackSyncStatus.progressError.value =
                "Tiến độ đã đổi ở nơi khác. Mở lại hành trình để tải vị trí mới."
        } else {
            PlaybackSyncStatus.progressError.value = null
        }
    }

    private companion object {
        const val TAG = "KidoQuestProgress"
    }
}
