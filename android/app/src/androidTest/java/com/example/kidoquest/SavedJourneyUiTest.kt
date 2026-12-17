package com.example.kidoquest

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.kidoquest.story.JourneyScene
import com.example.kidoquest.story.SavedJourneyScreen
import com.example.kidoquest.story.StoryChoice
import com.example.kidoquest.theme.KidoQuestTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SavedJourneyUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun missingRootShowsEmptyStateWithoutSceneActions() {
        val root = JourneyScene("root", null, null, 1, "Bé đi vào rừng.", true, emptyList())
        composeRule.setContent {
            KidoQuestTheme {
                SavedJourneyScreen("Thỏ Bông", "forest", "missing", root.id, listOf(root),
                    onBack = {}, onOpenScene = {}, onTryChoice = { _, _ -> }, onBackHome = {})
            }
        }

        composeRule.onNodeWithText("Chưa có cảnh để hiển thị trong hành trình này.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nghe lại").assertDoesNotExist()
    }

    @Test
    fun savedSceneAndNewChoiceUseSeparateCallbacksWithStableIds() {
        val root = JourneyScene("root", null, null, 1, "Bé đi vào rừng.", false,
            listOf(StoryChoice("left", "Rẽ trái"), StoryChoice("right", "Rẽ phải")))
        val child = JourneyScene("child", "root", "left", 2, "Bé tìm thấy Sóc.", true, emptyList())
        val opened = mutableListOf<String>()
        val tried = mutableListOf<Pair<String, String>>()
        composeRule.setContent {
            KidoQuestTheme {
                SavedJourneyScreen("Thỏ Bông", "forest", root.id, child.id, listOf(child, root),
                    onBack = {}, onOpenScene = { opened += it }, onTryChoice = { scene, choice -> tried += scene to choice },
                    onBackHome = {})
            }
        }

        composeRule.onAllNodesWithText("Nghe lại")[0].performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(root.id), opened)
            assertEquals(emptyList<Pair<String, String>>(), tried)
        }
        composeRule.onNodeWithText("Thử lựa chọn khác").performScrollTo().performClick()
        composeRule.onNodeWithText("Rẽ phải", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Thử nhách này").performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(root.id), opened)
            assertEquals(listOf(root.id to "right"), tried)
        }
    }
}
