package com.example.kidoquest.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoCreamDark
import com.example.kidoquest.theme.KidoError
import com.example.kidoquest.theme.KidoErrorLight
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoInkSoft
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoOrangeLight
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.StorySceneBanner
import com.example.kidoquest.ui.storyThemeVisual

enum class PrototypeAudioStatus { PENDING, READY, FAILED }

data class PrototypeChoice(
    val id: String,
    val label: String,
    val isSending: Boolean = false,
)

data class StoryScenePrototypeState(
    val title: String,
    val themeId: String,
    val goalLabel: String,
    val depth: Int,
    val maxDepth: Int,
    val totalScenesGenerated: Int = 2,
    val sceneCap: Int = 15,
    val text: String? = null,
    val isLoadingText: Boolean = false,
    val textError: String? = null,
    val textErrorRetryable: Boolean = false,
    val isEnding: Boolean = false,
    val choices: List<PrototypeChoice> = emptyList(),
    val audioStatus: PrototypeAudioStatus = PrototypeAudioStatus.READY,
    val isPlaying: Boolean = false,
    val positionMs: Long = 28_000L,
    val durationMs: Long = 96_000L,
    val speedLabel: String = "1.0x",
    val audioError: String? = null,
) {
    val isCapReached: Boolean get() = totalScenesGenerated >= sceneCap
}

@Composable
fun StoryScenePrototypeScreen(
    state: StoryScenePrototypeState,
    onBack: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenWhySheet: () -> Unit,
    onSelectChoice: (String) -> Unit,
    onRetryText: () -> Unit,
    onRetryAudio: () -> Unit,
    onTogglePlay: () -> Unit,
    onRewind10: () -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visual = storyThemeVisual(state.themeId)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_button),
                        tint = KidoInk,
                    )
                }
                Text(
                    text = stringResource(visual.labelRes),
                    modifier = Modifier.weight(1f),
                    color = KidoInk,
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedButton(
                    onClick = onOpenJourney,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, visual.accent),
                ) {
                    Text(
                        stringResource(R.string.story_journey_short),
                        color = visual.accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        bottomBar = {
            StoryAudioDock(
                state = state,
                onOpenWhySheet = onOpenWhySheet,
                onTogglePlay = onTogglePlay,
                onRewind10 = onRewind10,
                onCycleSpeed = onCycleSpeed,
                onRetryAudio = onRetryAudio,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StorySceneBanner(
                title = state.title,
                themeId = state.themeId,
                progressLabel = "Cảnh ${state.depth} / ${state.maxDepth}",
                goalLabel = state.goalLabel,
            )

            when {
                state.isLoadingText && state.text == null -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = visual.accent)
                            Text("Đang viết cảnh tiếp theo…", color = KidoInk)
                        }
                    }
                }
                state.textError != null && state.text == null -> {
                    PrototypeErrorBanner(
                        message = state.textError,
                        actionLabel = if (state.textErrorRetryable) "Thử lại" else "Về hành trình",
                        onAction = if (state.textErrorRetryable) onRetryText else onOpenJourney,
                    )
                }
            }

            state.text?.let { storyBody ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Text(
                        text = storyBody,
                        modifier = Modifier.padding(18.dp),
                        color = KidoInk,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            if (state.isCapReached && !state.isEnding) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = KidoOrangeLight,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Đã đạt giới hạn ${state.sceneCap} cảnh cho câu chuyện này",
                            color = KidoInk,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Bé vẫn có thể nghe lại các cảnh đã có và mở hành trình để khám phá lại các nhánh cũ.",
                            color = KidoInk,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            if (state.isEnding) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = KidoGreenLight,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Hoàn thành một nhánh truyện!",
                            color = KidoGreen,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Bé có thể xem lại toàn bộ đường đi hoặc quay lại một cảnh trước để thử lựa chọn khác.",
                            color = KidoInk,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenJourney,
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = KidoGreen, contentColor = Color.White),
                            ) {
                                Text(stringResource(R.string.story_view_journey))
                            }
                            OutlinedButton(
                                onClick = onOpenJourney,
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(stringResource(R.string.journey_try_alternative), color = KidoInk)
                            }
                        }
                    }
                }
            } else if (state.choices.isNotEmpty()) {
                Text(
                    text = "Bé chọn hành động nào tiếp theo?",
                    modifier = Modifier.semantics { heading() },
                    color = KidoInk,
                    style = MaterialTheme.typography.titleMedium,
                )
                state.choices.forEachIndexed { index, choice ->
                    val enabled = !state.isCapReached && !state.isLoadingText && state.choices.none { it.isSending }
                    OutlinedButton(
                        onClick = { onSelectChoice(choice.id) },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(14.dp),
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = if (choice.isSending || enabled) visual.accent else KidoCreamDark,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = KidoInk,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = CircleShape, color = visual.softContainer) {
                                Box(
                                    modifier = Modifier.size(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (choice.isSending) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = visual.accent)
                                    } else {
                                        Text(
                                            text = "${index + 1}",
                                            color = visual.accent,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = choice.label,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StoryAudioDock(
    state: StoryScenePrototypeState,
    onOpenWhySheet: () -> Unit,
    onTogglePlay: () -> Unit,
    onRewind10: () -> Unit,
    onCycleSpeed: () -> Unit,
    onRetryAudio: () -> Unit,
) {
    Surface(
        color = Color.White,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (state.audioStatus) {
                        PrototypeAudioStatus.PENDING -> "Đang tạo giọng đọc…"
                        PrototypeAudioStatus.READY -> "Giọng đọc sẵn sàng"
                        PrototypeAudioStatus.FAILED -> "Chưa tạo được giọng đọc"
                    },
                    color = if (state.audioStatus == PrototypeAudioStatus.FAILED) KidoError else KidoBlueDark,
                    style = MaterialTheme.typography.labelLarge,
                )
                Button(
                    onClick = onOpenWhySheet,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KidoOrange, contentColor = KidoInk),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_question_bubble),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.story_why_button))
                }
            }

            when (state.audioStatus) {
                PrototypeAudioStatus.PENDING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = KidoBlue)
                        Text(
                            text = "Bé vẫn có thể đọc truyện trong lúc chờ giọng kể.",
                            color = KidoInkSoft,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                PrototypeAudioStatus.FAILED -> {
                    PrototypeErrorBanner(
                        message = state.audioError ?: "Kết nối giọng đọc bị gián đoạn. Văn bản truyện vẫn được giữ nguyên.",
                        actionLabel = "Thử lại giọng đọc",
                        onAction = onRetryAudio,
                    )
                }
                PrototypeAudioStatus.READY -> {
                    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
                    Slider(
                        value = progress,
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth().height(28.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = KidoGreen,
                            activeTrackColor = KidoGreen,
                            inactiveTrackColor = KidoGreenLight,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onRewind10,
                            modifier = Modifier.height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_replay_10),
                                contentDescription = stringResource(R.string.story_rewind_10),
                                tint = KidoBlueDark,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("10 giây", color = KidoBlueDark, maxLines = 1)
                        }
                        Button(
                            onClick = onTogglePlay,
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = KidoGreen, contentColor = Color.White),
                        ) {
                            if (state.isPlaying) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_pause),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isPlaying) "Tạm dừng" else "Phát", maxLines = 1)
                        }
                        TextButton(
                            onClick = onCycleSpeed,
                            modifier = Modifier.height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text(state.speedLabel, color = KidoBlueDark, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrototypeErrorBanner(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = KidoErrorLight,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = KidoError)
                Text(message, color = KidoError, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = onAction,
                modifier = Modifier.height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KidoError, contentColor = Color.White),
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(actionLabel)
            }
        }
    }
}

enum class WhyAnswerStatus { IDLE, LOADING, ANSWERED, INSUFFICIENT_CONTEXT, ERROR }

data class WhyQuestionItem(
    val question: String,
    val status: WhyAnswerStatus,
    val answer: String? = null,
    val evidenceSceneLabel: String? = null,
    val evidenceQuote: String? = null,
    val errorMessage: String? = null,
)

@Composable
fun WhyQuestionSheetContent(
    items: List<WhyQuestionItem>,
    isSubmitting: Boolean,
    onClose: () -> Unit,
    onSubmitQuestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    Surface(
        modifier = modifier.fillMaxWidth().imePadding(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = KidoCream,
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
                        color = KidoInk,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "Trả lời chỉ dựa trên các cảnh của nhánh hiện tại",
                        color = KidoInkSoft,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = onClose, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.setup_close), color = KidoBlueDark)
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
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Hỏi: ${item.question}",
                                color = KidoBlueDark,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            when (item.status) {
                                WhyAnswerStatus.LOADING -> {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text("Đang tìm căn cứ trong truyện…", color = KidoInkSoft)
                                    }
                                }
                                WhyAnswerStatus.ANSWERED -> {
                                    Text(item.answer.orEmpty(), color = KidoInk, style = MaterialTheme.typography.bodyMedium)
                                    if (!item.evidenceQuote.isNullOrBlank()) {
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = MaterialTheme.shapes.small,
                                            color = KidoBlueLight,
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = item.evidenceSceneLabel ?: stringResource(R.string.story_why_evidence_label),
                                                    color = KidoBlueDark,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "“${item.evidenceQuote}”",
                                                    color = KidoInk,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontStyle = FontStyle.Italic,
                                                )
                                            }
                                        }
                                    }
                                }
                                WhyAnswerStatus.INSUFFICIENT_CONTEXT -> {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.small,
                                        color = KidoOrangeLight,
                                    ) {
                                        Text(
                                            text = item.answer ?: stringResource(R.string.story_why_no_evidence),
                                            modifier = Modifier.padding(10.dp),
                                            color = KidoInk,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(300) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.story_why_question_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                Button(
                    onClick = { onSubmitQuestion(draft.trim()) },
                    enabled = !isSubmitting && draft.isNotBlank(),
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

data class JourneyBranchNode(
    val sceneId: String,
    val depth: Int,
    val title: String,
    val choiceLabel: String?,
    val summary: String,
    val isCurrentPath: Boolean,
    val isEnding: Boolean,
    val unexploredChoiceLabel: String? = null,
    val isCurrentScene: Boolean = isCurrentPath,
)

@Composable
fun JourneyTreeScreen(
    storyTitle: String,
    totalScenes: Int,
    sceneCap: Int,
    nodes: List<JourneyBranchNode>,
    themeId: String? = "forest",
    onBack: () -> Unit,
    onOpenScene: (String) -> Unit,
    onTryAlternative: (String) -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val capReached = totalScenes >= sceneCap
    val visual = storyThemeVisual(themeId)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_button),
                        tint = KidoInk,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hành trình", color = KidoInk, style = MaterialTheme.typography.titleMedium)
                    Text("Những lựa chọn của bé", color = KidoInkSoft, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        bottomBar = {
            Surface(color = Color.White, shadowElevation = 6.dp) {
                Button(
                    onClick = onBackHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(48.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KidoGreen, contentColor = Color.White),
                ) {
                    Text(stringResource(R.string.journey_back_home))
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                JourneyStoryHeader(storyTitle, visual, totalScenes, sceneCap)
            }
            if (nodes.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.saved_journey_empty),
                        modifier = Modifier.padding(12.dp),
                        color = KidoInkSoft,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (capReached) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = KidoOrangeLight),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Đã khám phá đủ $sceneCap cảnh",
                                color = KidoInk,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Bé vẫn có thể nghe lại các nhánh đã lưu. Những lựa chọn mới sẽ mở lại khi bắt đầu một hành trình khác.",
                                color = KidoInk,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            items(nodes, key = { it.sceneId }) { node ->
                val indentDp = ((node.depth - 1).coerceAtLeast(0) * 14).dp
                Card(
                    modifier = Modifier.fillMaxWidth().padding(start = indentDp),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        width = if (node.isCurrentPath) 1.5.dp else 1.dp,
                        color = if (node.isCurrentPath) visual.accent else KidoCreamDark,
                    ),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (node.isCurrentPath) 2.dp else 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Surface(
                                modifier = Modifier.size(34.dp),
                                shape = CircleShape,
                                color = if (node.isCurrentPath) visual.softContainer else KidoBlueLight,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        node.depth.toString(),
                                        color = if (node.isCurrentPath) visual.accent else KidoBlueDark,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                            Text(
                                text = node.title,
                                modifier = Modifier.weight(1f).semantics { heading() },
                                color = KidoInk,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        when {
                            node.isCurrentScene -> JourneyStatusChip("Đang xem", visual.softContainer, visual.accent)
                            node.isCurrentPath -> JourneyStatusChip("Trên nhánh đang xem", visual.softContainer, visual.accent)
                        }
                        if (node.isEnding) {
                            JourneyStatusChip(stringResource(R.string.journey_complete_badge), KidoBlueLight, KidoBlueDark)
                        }
                        node.choiceLabel?.let { label ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = visual.softContainer.copy(alpha = 0.72f),
                            ) {
                                Text(
                                    text = "Bé đã chọn: $label",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    color = visual.accent,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        Text(node.summary, color = KidoInkSoft, style = MaterialTheme.typography.bodyMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { onOpenScene(node.sceneId) },
                                modifier = Modifier.weight(0.8f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = visual.accent)
                                Spacer(Modifier.width(2.dp))
                                Text("Nghe lại", color = KidoInk)
                            }
                            node.unexploredChoiceLabel?.let { altLabel ->
                                Button(
                                    onClick = { onTryAlternative(node.sceneId) },
                                    enabled = !capReached,
                                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KidoOrange,
                                        contentColor = KidoInk,
                                        disabledContainerColor = KidoCreamDark,
                                        disabledContentColor = KidoInkSoft,
                                    ),
                                ) {
                                    Text("Thử nhánh: $altLabel")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JourneyStoryHeader(
    storyTitle: String,
    visual: com.example.kidoquest.ui.StoryThemeVisual,
    totalScenes: Int,
    sceneCap: Int,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(MaterialTheme.shapes.large)
            .background(visual.softContainer),
    ) {
        Image(
            painter = painterResource(visual.coverRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x33172A3A),
                    0.38f to Color.Transparent,
                    1f to Color(0xD9172A3A),
                ),
            ),
        )
        Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.94f),
        ) {
            Text(
                text = "${stringResource(visual.labelRes)} · Hành trình",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                color = visual.accent,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = storyTitle,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "$totalScenes / $sceneCap cảnh đã khám phá",
                color = Color.White.copy(alpha = 0.94f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun JourneyStatusChip(label: String, background: Color, foreground: Color) {
    Surface(shape = RoundedCornerShape(50), color = background) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = foreground,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

private val SampleLongStoryText = """
    Thỏ Bông tìm thấy một chiếc đèn lồng nhỏ phát sáng dịu nhẹ dưới gốc cây cổ thụ. Bên kia con suối, bạn Sóc đang gọi khẽ vì màn sương chiều đã phủ kín lối mòn quen thuộc.

    Chiếc đèn vẫn còn đủ ấm để soi đường, nhưng cây cầu gỗ bắc qua suối vừa hẹp vừa trơn sau cơn mưa rào. Bông hít một hơi thật sâu, lắng nghe tiếng nước chảy và suy nghĩ cách giúp bạn an toàn nhất.
""".trimIndent()

private fun sampleReadyState(
    depth: Int = 2,
    isEnding: Boolean = false,
    totalScenes: Int = 4,
    audioStatus: PrototypeAudioStatus = PrototypeAudioStatus.READY,
    audioError: String? = null,
) = StoryScenePrototypeState(
    title = "Chiếc đèn trong rừng",
    themeId = "forest",
    goalLabel = "Giúp đỡ bạn bè",
    depth = depth,
    maxDepth = 3,
    totalScenesGenerated = totalScenes,
    text = SampleLongStoryText,
    isEnding = isEnding,
    choices = if (isEnding) emptyList() else listOf(
        PrototypeChoice("ask-squirrel", "Hỏi Sóc đang đứng ở gần gốc cây nào để soi đèn dẫn đường"),
        PrototypeChoice("find-help", "Chạy đi nhờ bác Nhím mang thêm dây thừng cùng qua cầu"),
    ),
    audioStatus = audioStatus,
    audioError = audioError,
)

@Preview(name = "Cảnh dài + Audio sẵn sàng", showBackground = true)
@Composable
private fun StorySceneLongReadyPreview() {
    KidoQuestTheme {
        StoryScenePrototypeScreen(
            state = sampleReadyState(),
            onBack = {}, onOpenJourney = {}, onOpenWhySheet = {},
            onSelectChoice = {}, onRetryText = {}, onRetryAudio = {},
            onTogglePlay = {}, onRewind10 = {}, onCycleSpeed = {},
        )
    }
}

@Preview(name = "Cỡ chữ lớn (1.5x) & màn nhỏ", showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
private fun StorySceneLargeFontSmallScreenPreview() {
    KidoQuestTheme {
        StoryScenePrototypeScreen(
            state = sampleReadyState(audioStatus = PrototypeAudioStatus.PENDING),
            onBack = {}, onOpenJourney = {}, onOpenWhySheet = {},
            onSelectChoice = {}, onRetryText = {}, onRetryAudio = {},
            onTogglePlay = {}, onRewind10 = {}, onCycleSpeed = {},
        )
    }
}

@Preview(name = "Đang viết cảnh mới", showBackground = true)
@Composable
private fun StorySceneLoadingTextPreview() {
    KidoQuestTheme {
        StoryScenePrototypeScreen(
            state = StoryScenePrototypeState(
                title = "Chiếc đèn trong rừng",
                themeId = "galaxy",
                goalLabel = "Dũng cảm",
                depth = 2,
                maxDepth = 3,
                isLoadingText = true,
                audioStatus = PrototypeAudioStatus.PENDING,
            ),
            onBack = {}, onOpenJourney = {}, onOpenWhySheet = {},
            onSelectChoice = {}, onRetryText = {}, onRetryAudio = {},
            onTogglePlay = {}, onRewind10 = {}, onCycleSpeed = {},
        )
    }
}

@Preview(name = "Lỗi tạo text & Lỗi TTS giữ chữ", showBackground = true)
@Composable
private fun StorySceneErrorsPreview() {
    KidoQuestTheme {
        StoryScenePrototypeScreen(
            state = sampleReadyState(
                audioStatus = PrototypeAudioStatus.FAILED,
                audioError = "Dịch vụ giọng đọc tạm thời bận. Chữ và lựa chọn vẫn được giữ nguyên.",
            ),
            onBack = {}, onOpenJourney = {}, onOpenWhySheet = {},
            onSelectChoice = {}, onRetryText = {}, onRetryAudio = {},
            onTogglePlay = {}, onRewind10 = {}, onCycleSpeed = {},
        )
    }
}

@Preview(name = "Lỗi trước khi có text", showBackground = true)
@Composable
private fun StorySceneTextErrorPreview() {
    KidoQuestTheme {
        StoryScenePrototypeScreen(
            state = StoryScenePrototypeState(
                title = "Chiếc đèn trong rừng",
                themeId = "fantasy",
                goalLabel = "Giúp đỡ bạn bè",
                depth = 1,
                maxDepth = 3,
                textError = "Mất kết nối khi viết cảnh mở đầu. Vui lòng thử lại.",
                textErrorRetryable = true,
                audioStatus = PrototypeAudioStatus.PENDING,
            ),
            onBack = {}, onOpenJourney = {}, onOpenWhySheet = {},
            onSelectChoice = {}, onRetryText = {}, onRetryAudio = {},
            onTogglePlay = {}, onRewind10 = {}, onCycleSpeed = {},
        )
    }
}

@Preview(name = "Kết thúc nhánh & Chạm trần 15 cảnh", showBackground = true)
@Composable
private fun StorySceneEndingAndCapPreview() {
    KidoQuestTheme {
        StoryScenePrototypeScreen(
            state = sampleReadyState(depth = 3, isEnding = true, totalScenes = 15),
            onBack = {}, onOpenJourney = {}, onOpenWhySheet = {},
            onSelectChoice = {}, onRetryText = {}, onRetryAudio = {},
            onTogglePlay = {}, onRewind10 = {}, onCycleSpeed = {},
        )
    }
}

@Preview(name = "Sheet Hỏi Vì sao? đủ trạng thái", showBackground = true)
@Composable
internal fun WhyQuestionSheetPreview() {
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

@Preview(name = "Đang gửi lựa chọn", showBackground = true)
@Composable
private fun StorySceneSendingChoicePreview() {
    KidoQuestTheme {
        StoryScenePrototypeScreen(
            state = sampleReadyState().copy(
                choices = listOf(
                    PrototypeChoice("ask-squirrel", "Hỏi Sóc đang đứng ở gần gốc cây nào để soi đèn dẫn đường", isSending = true),
                    PrototypeChoice("find-help", "Chạy đi nhờ bác Nhím mang thêm dây thừng cùng qua cầu", isSending = false),
                ),
            ),
            onBack = {}, onOpenJourney = {}, onOpenWhySheet = {},
            onSelectChoice = {}, onRetryText = {}, onRetryAudio = {},
            onTogglePlay = {}, onRewind10 = {}, onCycleSpeed = {},
        )
    }
}

@Preview(name = "Sheet Hỏi Vì sao? (đang tìm & lỗi)", showBackground = true, fontScale = 1.5f)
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

@Preview(name = "Hành trình phân nhánh", showBackground = true)
@Composable
private fun JourneyTreePreview() {
    KidoQuestTheme {
        JourneyTreeScreen(
            storyTitle = "Chiếc đèn trong rừng",
            totalScenes = 4,
            sceneCap = 15,
            nodes = listOf(
                JourneyBranchNode(
                    sceneId = "s1",
                    depth = 1,
                    title = "Cảnh 1: Ánh đèn bên bờ suối",
                    choiceLabel = null,
                    summary = "Thỏ Bông tìm thấy đèn lồng và nghe tiếng Sóc bên kia suối.",
                    isCurrentPath = true,
                    isEnding = false,
                ),
                JourneyBranchNode(
                    sceneId = "s2a",
                    depth = 2,
                    title = "Cảnh 2A: Nhờ bác Nhím giúp sức",
                    choiceLabel = "Chạy đi nhờ bác Nhím mang thêm dây thừng",
                    summary = "Bác Nhím buộc dây an toàn giúp cả hai qua cầu.",
                    isCurrentPath = true,
                    isEnding = false,
                    unexploredChoiceLabel = "Hỏi Sóc đứng ở đâu",
                ),
                JourneyBranchNode(
                    sceneId = "s3a",
                    depth = 3,
                    title = "Cảnh 3A: Đưa Sóc về nhà an toàn",
                    choiceLabel = "Cùng Sóc giăng đèn soi lối về",
                    summary = "Cả hai về đến nhà trước khi trời tối hẳn.",
                    isCurrentPath = true,
                    isEnding = true,
                ),
            ),
            onBack = {},
            onOpenScene = {},
            onTryAlternative = {},
            onBackHome = {},
        )
    }
}

@Preview(name = "Hành trình chạm trần 15 cảnh", showBackground = true)
@Composable
private fun JourneyTreeCapReachedPreview() {
    KidoQuestTheme {
        JourneyTreeScreen(
            storyTitle = "Chiếc đèn trong rừng",
            totalScenes = 15,
            sceneCap = 15,
            nodes = listOf(
                JourneyBranchNode(
                    sceneId = "s1",
                    depth = 1,
                    title = "Cảnh 1: Ánh đèn bên bờ suối",
                    choiceLabel = null,
                    summary = "Thỏ Bông tìm thấy đèn lồng và nghe tiếng Sóc bên kia suối.",
                    isCurrentPath = false,
                    isEnding = false,
                    unexploredChoiceLabel = "Hỏi Sóc đứng ở đâu",
                ),
                JourneyBranchNode(
                    sceneId = "s2a",
                    depth = 2,
                    title = "Cảnh 2A: Nhờ bác Nhím giúp sức",
                    choiceLabel = "Chạy đi nhờ bác Nhím mang thêm dây thừng",
                    summary = "Bác Nhím buộc dây an toàn giúp cả hai qua cầu.",
                    isCurrentPath = true,
                    isEnding = true,
                ),
            ),
            onBack = {},
            onOpenScene = {},
            onTryAlternative = {},
            onBackHome = {},
        )
    }
}

@Preview(name = "Hành trình chạm trần · chữ lớn 1.5x", showBackground = true, fontScale = 1.5f)
@Composable
private fun JourneyTreeCapReachedLargeFontPreview() {
    KidoQuestTheme {
        JourneyTreeScreen(
            storyTitle = "Chiếc đèn trong rừng",
            totalScenes = 15,
            sceneCap = 15,
            nodes = listOf(
                JourneyBranchNode(
                    sceneId = "s1",
                    depth = 1,
                    title = "Cảnh 1: Ánh đèn bên bờ suối",
                    choiceLabel = null,
                    summary = "Thỏ Bông tìm thấy đèn lồng và nghe tiếng Sóc bên kia suối.",
                    isCurrentPath = false,
                    isEnding = false,
                    unexploredChoiceLabel = "Hỏi Sóc đứng ở đâu",
                ),
                JourneyBranchNode(
                    sceneId = "s2a",
                    depth = 2,
                    title = "Cảnh 2A: Nhờ bác Nhím giúp sức",
                    choiceLabel = "Chạy đi nhờ bác Nhím mang thêm dây thừng",
                    summary = "Bác Nhím buộc dây an toàn giúp cả hai qua cầu.",
                    isCurrentPath = true,
                    isEnding = true,
                ),
            ),
            onBack = {},
            onOpenScene = {},
            onTryAlternative = {},
            onBackHome = {},
        )
    }
}
