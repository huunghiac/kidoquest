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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.storyThemeVisual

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
internal fun JourneyTreeScreen(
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
    pathSceneCount: Int = 0,
    pathIsComplete: Boolean = false,
    playbackConnected: Boolean = false,
    playback: StoryPlaybackSnapshot = StoryPlaybackSnapshot(),
    onPlaybackToggle: () -> Unit = {},
    onPlaybackRewind: () -> Unit = {},
    onPlaybackSeek: (Long) -> Unit = {},
    onPlaybackSpeed: (Float) -> Unit = {},
) {
    val capReached = totalScenes >= sceneCap
    val visual = storyThemeVisual(themeId)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_button),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hành trình", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                    Text("Những lựa chọn của bé", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        bottomBar = {
            Surface(modifier = Modifier.navigationBarsPadding(), color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Column {
                    if (playback.mediaId != null || (pathSceneCount > 0 && playbackConnected)) {
                        PilotAudioCard(
                            playing = playback.playWhenReady,
                            positionMs = playback.positionMs,
                            durationMs = playback.durationMs,
                            speedLabel = StoryPlaybackSpeed.options.firstOrNull { it.value == playback.speed }?.label ?: "1×",
                            playerAvailable = playbackConnected,
                            isBuffering = playback.isBuffering,
                            error = playback.error,
                            progressError = playback.progressError,
                            onPlayPause = onPlaybackToggle,
                            onRewind = onPlaybackRewind,
                            onSeek = onPlaybackSeek,
                            onSpeed = onPlaybackSpeed,
                            mediaId = playback.mediaId,
                        )
                    }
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
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                JourneyStoryHeader(storyTitle, visual)
            }
            if (pathSceneCount > 0) {
                item {
                    Text(
                        if (pathIsComplete) "Nhánh đã chọn có $pathSceneCount cảnh. Dùng nút ▶ bên dưới để nghe lại toàn bộ."
                        else "Nhánh đã chọn có $pathSceneCount cảnh. Dùng nút ▶ bên dưới để nghe từ đầu đến hiện tại.",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (nodes.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.saved_journey_empty),
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (capReached) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Đã khám phá đủ $sceneCap cảnh",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Bé vẫn có thể nghe lại các nhánh đã lưu. Những lựa chọn mới sẽ mở lại khi bắt đầu một hành trình khác.",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            items(nodes, key = { it.sceneId }) { node ->
                var showAlternativeDetails by remember(node.sceneId) { mutableStateOf(false) }
                val indentDp = ((node.depth - 1).coerceAtLeast(0) * 14).dp
                Card(
                    modifier = Modifier.fillMaxWidth().padding(start = indentDp),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        width = if (node.isCurrentPath) 1.5.dp else 1.dp,
                        color = if (node.isCurrentPath) visual.accent else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                color = if (node.isCurrentPath) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        node.depth.toString(),
                                        color = if (node.isCurrentPath) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                            Text(
                                text = node.title,
                                modifier = Modifier.weight(1f).semantics { heading() },
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        when {
                            node.isCurrentScene -> JourneyStatusChip("Đang xem", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                            node.isCurrentPath -> JourneyStatusChip("Trên nhánh đang xem", visual.softContainer, visual.accent)
                        }
                        if (node.isEnding) {
                            JourneyStatusChip(stringResource(R.string.journey_complete_badge), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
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
                        Text(node.summary, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
                                Text("Nghe lại", color = MaterialTheme.colorScheme.onSurface)
                            }
                            node.unexploredChoiceLabel?.let { altLabel ->
                                Button(
                                    onClick = { showAlternativeDetails = true },
                                    enabled = !capReached,
                                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KidoOrange,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                ) {
                                    Text("Thử lựa chọn khác")
                                }
                                if (showAlternativeDetails) {
                                    AlertDialog(
                                        onDismissRequest = { showAlternativeDetails = false },
                                        title = { Text("Thử lựa chọn khác") },
                                        text = {
                                            Text("Nếu bé chọn “$altLabel”, câu chuyện sẽ mở một hướng mới từ cảnh này.")
                                        },
                                        confirmButton = {
                                            TextButton(
                                                onClick = {
                                                    showAlternativeDetails = false
                                                    onTryAlternative(node.sceneId)
                                                },
                                                enabled = !capReached,
                                            ) {
                                                Text("Thử nhách này")
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { showAlternativeDetails = false }) {
                                                Text("Để sau")
                                            }
                                        },
                                    )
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
