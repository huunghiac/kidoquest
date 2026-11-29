package com.example.kidoquest

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.kidoquest.story.PilotStoryScreen
import com.example.kidoquest.story.PilotStoryState
import com.example.kidoquest.story.StoryChoice
import com.example.kidoquest.theme.KidoQuestTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ProductStoryUiTest {
    @get:Rule
    val composeRule = createComposeRule()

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
        composeRule.onNodeWithText("2. Tìm bác Cú").performScrollTo().assertIsNotEnabled()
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

        composeRule.onNodeWithText("Cảnh 3 / 3").assertIsDisplayed()
        composeRule.onNodeWithText("Bông đã giúp bạn về nhà.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hành trình đã kết thúc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Chưa tạo được giọng đọc.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("1. Gọi bạn Sóc").assertDoesNotExist()
        composeRule.onNodeWithText("Về cảnh trước").performClick()
        composeRule.runOnIdle { assertEquals(1, openedParent) }
    }

    private fun scene() = PilotStoryState(
        name = "Bông", themeId = "forest", sceneId = "root", usesAccount = true,
        text = "Bông đã giúp bạn về nhà.",
        choices = listOf(StoryChoice("call-squirrel", "Gọi bạn Sóc"), StoryChoice("find-owl", "Tìm bác Cú")),
    )
}
