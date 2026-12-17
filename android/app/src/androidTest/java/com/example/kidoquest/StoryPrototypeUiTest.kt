package com.example.kidoquest

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import com.example.kidoquest.story.JourneyBranchNode
import com.example.kidoquest.story.JourneyTreeScreen
import com.example.kidoquest.story.PrototypeAudioStatus
import com.example.kidoquest.story.PrototypeChoice
import com.example.kidoquest.story.StoryScenePrototypeScreen
import com.example.kidoquest.story.StoryScenePrototypeState
import com.example.kidoquest.story.WhyAnswerStatus
import com.example.kidoquest.story.WhyQuestionItem
import com.example.kidoquest.story.WhyQuestionSheetContent
import com.example.kidoquest.story.CreateStoryScreen
import com.example.kidoquest.theme.KidoQuestTheme
import org.junit.Rule
import org.junit.Test

class StoryPrototypeUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun audioFailurePreservesStoryTextAndBothChoices() {
        composeRule.setContent {
            KidoQuestTheme {
                StoryScenePrototypeScreen(
                    state = StoryScenePrototypeState(
                        title = "Chiếc đèn trong rừng",
                        themeId = "forest",
                        goalLabel = "Giúp đỡ bạn bè",
                        depth = 2,
                        maxDepth = 3,
                        text = "Thỏ Bông dừng lại bên bờ suối để nghĩ cách giúp bạn.",
                        choices = listOf(
                            PrototypeChoice("c1", "Hỏi Sóc đang đứng ở đâu"),
                            PrototypeChoice("c2", "Tìm bác Nhím cùng giúp Sóc"),
                        ),
                        audioStatus = PrototypeAudioStatus.FAILED,
                        audioError = "Không tạo được giọng đọc.",
                    ),
                    onBack = {},
                    onOpenJourney = {},
                    onOpenWhySheet = {},
                    onSelectChoice = {},
                    onRetryText = {},
                    onRetryAudio = {},
                    onTogglePlay = {},
                    onRewind10 = {},
                    onCycleSpeed = {},
                )
            }
        }

        composeRule.onNodeWithText("Thỏ Bông dừng lại bên bờ suối để nghĩ cách giúp bạn.").assertIsDisplayed()
        composeRule.onNodeWithText("Hỏi Sóc đang đứng ở đâu").assertIsDisplayed()
        composeRule.onNodeWithText("Tìm bác Nhím cùng giúp Sóc").assertIsDisplayed()
        composeRule.onNodeWithText("Thử lại giọng đọc").assertIsDisplayed()
    }

    @Test
    fun sceneCapBlocksNewChoicesWhileKeepingPlayback() {
        composeRule.setContent {
            KidoQuestTheme {
                StoryScenePrototypeScreen(
                    state = StoryScenePrototypeState(
                        title = "Chiếc đèn trong rừng",
                        themeId = "forest",
                        goalLabel = "Giúp đỡ bạn bè",
                        depth = 2,
                        maxDepth = 3,
                        totalScenesGenerated = 15,
                        sceneCap = 15,
                        text = "Đoạn truyện đã lưu.",
                        choices = listOf(
                            PrototypeChoice("c1", "Đi tiếp"),
                            PrototypeChoice("c2", "Quay lại"),
                        ),
                        audioStatus = PrototypeAudioStatus.READY,
                    ),
                    onBack = {},
                    onOpenJourney = {},
                    onOpenWhySheet = {},
                    onSelectChoice = {},
                    onRetryText = {},
                    onRetryAudio = {},
                    onTogglePlay = {},
                    onRewind10 = {},
                    onCycleSpeed = {},
                )
            }
        }

        composeRule.onNodeWithText("Đã đạt giới hạn 15 cảnh cho câu chuyện này").assertIsDisplayed()
        composeRule.onNodeWithText("Đi tiếp").assertIsNotEnabled()
        composeRule.onNodeWithText("Phát").assertIsDisplayed()
    }

    @Test
    fun whySheetDisplaysEvidenceAndInsufficientContext() {
        composeRule.setContent {
            KidoQuestTheme {
                WhyQuestionSheetContent(
                    items = listOf(
                        WhyQuestionItem(
                            question = "Vì sao Bông dừng lại?",
                            status = WhyAnswerStatus.ANSWERED,
                            answer = "Vì cây cầu trơn sau mưa.",
                            evidenceSceneLabel = "Trích từ Cảnh 1",
                            evidenceQuote = "cây cầu hẹp và trơn sau cơn mưa.",
                        ),
                        WhyQuestionItem(
                            question = "Sóc mặc áo màu gì?",
                            status = WhyAnswerStatus.INSUFFICIENT_CONTEXT,
                            answer = "Truyện chưa nhắc đến màu áo của Sóc.",
                        ),
                    ),
                    isSubmitting = false,
                    onClose = {},
                    onSubmitQuestion = {},
                )
            }
        }

        composeRule.onNodeWithText("Vì cây cầu trơn sau mưa.").assertIsDisplayed()
        composeRule.onNodeWithText("Truyện chưa nhắc đến màu áo của Sóc.").assertIsDisplayed()
    }

    @Test
    fun whySheetKeepsQuestionInputVisibleWithLongHistory() {
        composeRule.setContent {
            KidoQuestTheme {
                WhyQuestionSheetContent(
                    items = (1..12).map { index ->
                        WhyQuestionItem(
                            question = "Câu hỏi $index",
                            status = WhyAnswerStatus.ANSWERED,
                            answer = "Câu trả lời $index",
                        )
                    },
                    isSubmitting = false,
                    onClose = {},
                    onSubmitQuestion = {},
                )
            }
        }

        composeRule.onNodeWithText("Bạn muốn hỏi gì?").assertIsDisplayed()
    }

    @Test
    fun voiceTranscriptStaysEditableAndDoesNotSendItself() {
        val sent = mutableListOf<String>()
        composeRule.setContent {
            KidoQuestTheme {
                WhyQuestionSheetContent(
                    items = emptyList(), isSubmitting = false, onClose = {}, onSubmitQuestion = { sent += it },
                    voiceAvailable = true, voiceDraft = "Vì sao Sóc đi?",
                )
            }
        }
        composeRule.onNodeWithContentDescription("Hỏi bằng giọng nói").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(emptyList<String>(), sent) }
        composeRule.onNode(hasSetTextAction()).performTextReplacement("Vì sao Sóc đi về nhà?")
        composeRule.onNodeWithContentDescription("Gửi câu hỏi").performClick()
        composeRule.runOnIdle { assertEquals(listOf("Vì sao Sóc đi về nhà?"), sent) }
    }

    @Test
    fun supportedStoryGoalIsVisibleAndEnabled() {
        composeRule.setContent {
            KidoQuestTheme {
                CreateStoryScreen(
                    onBack = {},
                    onCreate = { _, _, _, _, _, _, _ -> },
                    onLibrary = {},
                    onProfile = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Trung thực").performScrollTo().assertIsEnabled()
    }

    @Test
    fun journeyTreeDisablesAlternativeWhenCapReached() {
        composeRule.setContent {
            KidoQuestTheme {
                JourneyTreeScreen(
                    storyTitle = "Chiếc đèn trong rừng",
                    totalScenes = 15,
                    sceneCap = 15,
                    nodes = listOf(
                        JourneyBranchNode(
                            sceneId = "s1",
                            depth = 1,
                            title = "Cảnh 1",
                            choiceLabel = null,
                            summary = "Tóm tắt",
                            isCurrentPath = true,
                            isEnding = false,
                            unexploredChoiceLabel = "Nhánh mới",
                        ),
                    ),
                    onBack = {},
                    onOpenScene = {},
                    onTryAlternative = {},
                    onBackHome = {},
                )
            }
        }

        composeRule.onNodeWithText("Thử lựa chọn khác").assertIsNotEnabled()
    }
}
