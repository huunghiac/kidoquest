package com.example.kidoquest

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.example.kidoquest.story.PilotStoryScreen
import com.example.kidoquest.story.PilotStoryState
import com.example.kidoquest.story.StoryChoice
import com.example.kidoquest.story.StorySeekBar
import com.example.kidoquest.theme.KidoQuestTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProductStoryUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun draggingTheSeekBarCommitsOnePosition() {
        val committed = mutableListOf<Long>()
        composeRule.setContent {
            KidoQuestTheme {
                StorySeekBar(
                    mediaId = "story",
                    positionMs = 2_000L,
                    durationMs = 10_000L,
                    onSeek = committed::add,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Vị trí phát truyện").performTouchInput {
            swipe(percentOffset(0.2f, 0.5f), percentOffset(0.8f, 0.5f), durationMillis = 500)
        }
        composeRule.runOnIdle {
            assertEquals(1, committed.size)
            assertTrue(committed.single() in 7_000L..9_000L)
        }
    }

    @Test
    fun choicesSendTheirIdAndAreDisabledUntilNavigationFinishes() {
        val state = mutableStateOf(scene())
        val chosen = mutableListOf<String>()
        composeRule.setContent {
            KidoQuestTheme {
                PilotStoryScreen(state.value, onBack = {}, onRetry = {}, onChoose = {
                    chosen += it
                    state.value = state.value.copy(choicePending = true)
                })
            }
        }

        composeRule.onNodeWithText("1. Gọi bạn Sóc").performScrollTo().performClick()
        composeRule.onNodeWithText("Tùy chọn của cảnh").assertIsNotEnabled()
        composeRule.onNodeWithText("Đang mở cảnh…").performScrollTo().assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf("call-squirrel"), chosen) }
    }

    @Test
    fun endingHidesChoicesAndCanOpenParentEvenWhenTtsFails() {
        val current = scene().copy(
            sceneId = "leaf", parentSceneId = "parent", depth = 3, isEnding = true,
            error = "Chưa tạo được giọng đọc.",
        )
        var openedParent = 0
        composeRule.setContent {
            KidoQuestTheme {
                PilotStoryScreen(current, onBack = {}, onRetry = {}, onOpenParent = { openedParent++ })
            }
        }

        composeRule.onNodeWithText("Đã nghe hết hành trình").assertIsDisplayed()
        composeRule.onNodeWithText("Về trang chủ").assertIsDisplayed()
        composeRule.onNodeWithText("Đóng").performClick()
        composeRule.onNodeWithText("Cảnh 3 / 3").assertIsDisplayed()
        composeRule.onNodeWithText("Bông đã giúp bạn về nhà.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hành trình đã kết thúc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Chưa tạo được giọng đọc.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("1. Gọi bạn Sóc").assertDoesNotExist()
        composeRule.onNodeWithText("Tùy chọn của cảnh").performClick()
        composeRule.onNodeWithText("Về cảnh trước").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(1, openedParent) }
    }

    @Test
    fun quickActionsCanOpenQuestionAndJourneyWithoutScrolling() {
        var questions = 0
        var journeys = 0
        composeRule.setContent {
            KidoQuestTheme {
                PilotStoryScreen(scene(), onBack = {}, onRetry = {},
                    onOpenWhy = { questions++ }, onOpenJourney = { journeys++ })
            }
        }
        composeRule.onNodeWithText("Bé muốn làm gì tiếp theo?").assertIsDisplayed()
        composeRule.onNodeWithText("Đóng").performClick()
        composeRule.onNodeWithText("Bé muốn làm gì tiếp theo?").assertDoesNotExist()
        composeRule.onNodeWithText("Tùy chọn của cảnh").performClick()
        composeRule.onNodeWithText("Hỏi và đáp").performClick()
        composeRule.onNodeWithText("Tùy chọn của cảnh").performClick()
        composeRule.onNodeWithText("Xem hành trình").performClick()
        composeRule.runOnIdle {
            assertEquals(1, questions)
            assertEquals(1, journeys)
        }
    }

    private fun scene() = PilotStoryState(
        name = "Bông", themeId = "forest", sceneId = "root", usesAccount = true,
        text = "Bông đã giúp bạn về nhà.",
        choices = listOf(StoryChoice("call-squirrel", "Gọi bạn Sóc"), StoryChoice("find-owl", "Tìm bác Cú")),
    )
}
