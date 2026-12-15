package com.example.kidoquest.library

import android.app.Application
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kidoquest.auth.AuthRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONException

data class LibraryStory(
    val id: String,
    val title: String,
    val themeId: String?,
    val goalId: String? = "help",
    @param:DrawableRes val coverRes: Int? = null,
    val customTheme: String? = null,
    val customGoal: String? = null,
)

internal data class LibraryState(
    val stories: List<LibraryStory> = emptyList(),
    val archived: Boolean = false,
    val nextCursor: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

internal class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val authRepository = AuthRepository(application)
    private val accountId = authRepository.currentSession()?.userId
    private val mutableState = MutableStateFlow(LibraryState())
    val state = mutableState.asStateFlow()

    fun load(archived: Boolean = state.value.archived, more: Boolean = false) {
        val previous = state.value
        if (previous.loading) return
        val cursor = if (more) previous.nextCursor ?: return else null
        val current = if (archived == previous.archived) previous else LibraryState(archived = archived)
        mutableState.value = current.copy(loading = true, error = null)
        viewModelScope.launch { fetchPage(current, cursor) }
    }

    fun setArchived(id: String, archived: Boolean) {
        val current = state.value
        if (current.loading) return
        mutableState.value = current.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val response = authRepository.authorizedRequest(
                    path = "/api/v1/sessions/$id",
                    method = "PATCH",
                    bodyJson = """{"archived":$archived}""",
                    expectedUserId = accountId,
                )
                if (response.code in 200..299) {
                    fetchPage(current.copy(stories = current.stories.filterNot { it.id == id }), null)
                } else {
                    mutableState.value = current.copy(error = response.errorMessage ?: "Chưa đổi được trạng thái hành trình.")
                }
            } catch (_: IOException) {
                mutableState.value = current.copy(error = "Mất kết nối. Hãy thử lại.")
            }
        }
    }

    private suspend fun fetchPage(current: LibraryState, cursor: String?) {
        try {
            val nextPage = cursor?.let { "&cursor=${Uri.encode(it)}" }.orEmpty()
            val response = authRepository.authorizedRequest(
                path = "/api/v1/sessions?limit=20&archived=${current.archived}$nextPage",
                expectedUserId = accountId,
            )
            val payload = response.json
            if (response.code !in 200..299 || payload == null) {
                val visible = if (response.code == 401) LibraryState(archived = current.archived) else current
                mutableState.value = visible.copy(error = response.errorMessage ?: "Không tải được thư viện.")
                return
            }
            val items = payload.getJSONArray("items")
            val page = (0 until items.length()).map { index ->
                val item = items.getJSONObject(index)
                LibraryStory(
                    id = item.getString("id"),
                    title = item.optString("title").ifBlank {
                        "Chuyến phiêu lưu của ${item.optString("characterName").ifBlank { "bé" }}"
                    },
                    themeId = item.optString("themeId").takeIf { it.isNotBlank() },
                    goalId = item.optString("goalId").takeIf { it.isNotBlank() },
                    customTheme = item.optString("customTheme").takeIf { !item.isNull("customTheme") && it.isNotBlank() },
                    customGoal = item.optString("customGoal").takeIf { !item.isNull("customGoal") && it.isNotBlank() },
                )
            }
            val stories = if (cursor == null) page else (current.stories + page).distinctBy { it.id }
            mutableState.value = current.copy(
                stories = stories,
                nextCursor = payload.optString("nextCursor").takeIf { !payload.isNull("nextCursor") && it.isNotBlank() },
            )
        } catch (_: IOException) {
            mutableState.value = current.copy(error = "Mất kết nối hoặc không tải được thư viện.")
        } catch (_: JSONException) {
            mutableState.value = current.copy(error = "Dữ liệu thư viện không hợp lệ. Hãy tải lại.")
        }
    }
}
