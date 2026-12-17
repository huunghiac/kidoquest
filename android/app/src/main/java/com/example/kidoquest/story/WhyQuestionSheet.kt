package com.example.kidoquest.story

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoError
import com.example.kidoquest.theme.KidoErrorLight
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoOrangeLight
import com.example.kidoquest.theme.KidoQuestTheme

enum class WhyAnswerStatus { IDLE, LOADING, ANSWERED, INSUFFICIENT_CONTEXT, ERROR }

enum class AnswerAudioStatus { NONE, PENDING, READY, FAILED }

data class WhyQuestionItem(
    val question: String,
    val status: WhyAnswerStatus,
    val answer: String? = null,
    val evidenceSceneLabel: String? = null,
    val evidenceQuote: String? = null,
    val errorMessage: String? = null,
    val questionId: String? = null,
    val audioStatus: AnswerAudioStatus = AnswerAudioStatus.NONE,
    val audioUrl: String? = null,
    val audioAttempt: Int = 0,
    val audioCanRetry: Boolean = false,
)

@Composable
fun WhyQuestionSheetContent(
    items: List<WhyQuestionItem>,
    isSubmitting: Boolean,
    onClose: () -> Unit,
    onSubmitQuestion: (String) -> Unit,
    modifier: Modifier = Modifier,
    voiceAvailable: Boolean = false,
    voiceListening: Boolean = false,
    voiceProcessing: Boolean = false,
    voiceMessage: Int? = null,
    voiceDraft: String? = null,
    onVoiceDraftApplied: () -> Unit = {},
    onVoiceClick: () -> Unit = {},
    activeAnswerId: String? = null,
    failedAnswerId: String? = null,
    onAnswerAudio: (WhyQuestionItem) -> Unit = {},
    onRetryAnswerAudio: (WhyQuestionItem) -> Unit = {},
) {
    val voiceBusy = voiceListening || voiceProcessing
    var draft by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(voiceDraft, voiceBusy) {
        if (!voiceDraft.isNullOrBlank()) {
            draft = voiceDraft.take(300)
            if (!voiceBusy) onVoiceDraftApplied()
        }
    }
    var expandedEvidence by rememberSaveable { mutableStateOf(setOf<String>()) }
    Surface(
        modifier = modifier.fillMaxWidth().imePadding(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.story_why_title),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "Trả lời chỉ dựa trên các cảnh của nhánh hiện tại",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = onClose, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.setup_close), color = MaterialTheme.colorScheme.primary)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items.forEach { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Hỏi: ${item.question}",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            when (item.status) {
                                WhyAnswerStatus.LOADING -> {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text("Đang tìm căn cứ trong truyện…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                WhyAnswerStatus.ANSWERED -> {
                                    Text(item.answer.orEmpty(), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                                    AnswerAudioControls(item, activeAnswerId, failedAnswerId, voiceBusy, onAnswerAudio, onRetryAnswerAudio)
                                    if (!item.evidenceQuote.isNullOrBlank()) {
                                        val evidenceKey = item.questionId ?: item.question
                                        TextButton(
                                            onClick = {
                                                expandedEvidence = if (evidenceKey in expandedEvidence) expandedEvidence - evidenceKey
                                                else expandedEvidence + evidenceKey
                                            },
                                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                        ) {
                                            Text(if (evidenceKey in expandedEvidence) "Ẩn câu trích làm căn cứ" else "Xem câu trích làm căn cứ")
                                        }
                                        if (evidenceKey in expandedEvidence) {
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = MaterialTheme.shapes.small,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text(
                                                        text = item.evidenceSceneLabel ?: stringResource(R.string.story_why_evidence_label),
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = "“${item.evidenceQuote}”",
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontStyle = FontStyle.Italic,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                WhyAnswerStatus.INSUFFICIENT_CONTEXT -> {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                    ) {
                                        Text(
                                            text = item.answer ?: stringResource(R.string.story_why_no_evidence),
                                            modifier = Modifier.padding(10.dp),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                                WhyAnswerStatus.ERROR -> {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.small,
                                        color = KidoErrorLight,
                                    ) {
                                        Text(
                                            text = item.errorMessage ?: "Không thể gửi câu hỏi. Bạn có thể hỏi lại.",
                                            modifier = Modifier.padding(10.dp),
                                            color = KidoError,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                                WhyAnswerStatus.IDLE -> Unit
                            }
                        }
                    }
                }
            }

            voiceMessage?.let {
                Text(stringResource(it), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    readOnly = voiceBusy,
                    onValueChange = { draft = it.take(300) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.story_why_question_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (voiceAvailable) {
                    IconButton(onClick = onVoiceClick, enabled = !isSubmitting && !voiceProcessing, modifier = Modifier.size(48.dp)) {
                        Icon(if (voiceListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = stringResource(if (voiceListening) R.string.story_voice_stop else R.string.story_voice_start))
                    }
                }
                Button(
                    onClick = {
                        val question = draft.trim()
                        if (question.isNotEmpty() && !isSubmitting) {
                            draft = ""
                            onSubmitQuestion(question)
                        }
                    },
                    enabled = !isSubmitting && !voiceBusy && draft.isNotBlank(),
                    modifier = Modifier.size(52.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KidoGreen, contentColor = Color.White),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.story_why_ask),
                    )
                }
            }
        }
    }
}

@Composable
private fun AnswerAudioControls(
    item: WhyQuestionItem,
    activeAnswerId: String?,
    failedAnswerId: String?,
    voiceBusy: Boolean,
    onAnswerAudio: (WhyQuestionItem) -> Unit,
    onRetry: (WhyQuestionItem) -> Unit,
) {
    val id = item.questionId ?: return
    when (item.audioStatus) {
        AnswerAudioStatus.PENDING -> Text(stringResource(R.string.story_answer_audio_pending),
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        AnswerAudioStatus.READY -> {
            if (failedAnswerId == id) Text(stringResource(R.string.story_answer_audio_failed), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { onAnswerAudio(item) }, enabled = !voiceBusy) {
                Text(stringResource(when (id) {
                    activeAnswerId -> R.string.story_answer_stop
                    failedAnswerId -> R.string.story_answer_audio_retry
                    else -> R.string.story_answer_listen
                }))
            }
        }
        AnswerAudioStatus.FAILED, AnswerAudioStatus.NONE -> {
            if (item.audioStatus == AnswerAudioStatus.FAILED) Text(stringResource(R.string.story_answer_audio_failed),
                style = MaterialTheme.typography.bodySmall)
            if (item.audioCanRetry) TextButton(onClick = { onRetry(item) }, enabled = !voiceBusy) {
                Text(stringResource(if (item.audioStatus == AnswerAudioStatus.NONE) R.string.story_answer_listen else R.string.story_answer_audio_retry))
            }
        }
    }
}

@Preview(name = "Sheet Hỏi và đáp · đủ trạng thái", showBackground = true)
@Composable
fun WhyQuestionSheetPreview() {
    KidoQuestTheme {
        WhyQuestionSheetContent(
            items = listOf(
                WhyQuestionItem(
                    question = "Vì sao Thỏ Bông chưa qua cầu ngay?",
                    status = WhyAnswerStatus.ANSWERED,
                    answer = "Vì cây cầu gỗ vừa hẹp vừa trơn sau cơn mưa, Bông cần tìm cách an toàn để giúp bạn Sóc.",
                    evidenceSceneLabel = "Trích từ Cảnh 1",
                    evidenceQuote = "cây cầu gỗ bắc qua suối vừa hẹp vừa trơn sau cơn mưa rào.",
                ),
                WhyQuestionItem(
                    question = "Trong giỏ của Sóc có mấy quả dâu?",
                    status = WhyAnswerStatus.INSUFFICIENT_CONTEXT,
                    answer = "Trong các cảnh đã đọc chưa nhắc đến giỏ dâu hay số lượng quả dâu.",
                ),
            ),
            isSubmitting = false,
            onClose = {},
            onSubmitQuestion = {},
        )
    }
}

@Preview(name = "Sheet Hỏi và đáp · đang tìm và lỗi", showBackground = true, fontScale = 1.5f)
@Composable
private fun WhyQuestionSheetLoadingErrorPreview() {
    KidoQuestTheme {
        WhyQuestionSheetContent(
            items = listOf(
                WhyQuestionItem(
                    question = "Bác Nhím đang ở đâu trong rừng?",
                    status = WhyAnswerStatus.LOADING,
                ),
                WhyQuestionItem(
                    question = "Vì sao trời đổ mưa?",
                    status = WhyAnswerStatus.ERROR,
                    errorMessage = "Mất kết nối khi hỏi đáp. Bấm để thử lại.",
                ),
            ),
            isSubmitting = true,
            onClose = {},
            onSubmitQuestion = {},
        )
    }
}
