package com.example.kidoquest.story

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoInkSoft
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoQuestTheme
import kotlinx.coroutines.delay

private const val PLAYER = "player"
private const val CHOICE = "choice"
private const val JOURNEY = "journey"

@Composable
fun StoryPlaybackHost(
    displayName: String,
    onHome: () -> Unit,
    onLibrary: () -> Unit,
    onAchievements: () -> Unit,
    onProfile: () -> Unit
) {
    var screen by rememberSaveable { mutableStateOf(PLAYER) }
    var storyText by rememberSaveable { mutableIntStateOf(R.string.story_player_body) }
    BackHandler(enabled = screen != PLAYER) {
        screen = PLAYER
    }

    when (screen) {
        PLAYER -> StoryPlayerScreen(
            storyText = storyText,
            onHome = onHome,
            onShowChoice = { screen = CHOICE },
            onShowJourney = { screen = JOURNEY }
        )
        CHOICE -> StoryChoiceScreen(
            storyText = storyText,
            onBack = { screen = PLAYER },
            onChoose = { choice ->
                storyText = choice
                screen = PLAYER
            },
            onShowJourney = { screen = JOURNEY },
            onHome = onHome,
            onLibrary = onLibrary,
            onAchievements = onAchievements,
            onProfile = onProfile
        )
        JOURNEY -> StoryJourneyScreen(
            displayName = displayName,
            onHome = onHome,
            onTryAlternative = { screen = CHOICE },
            onLibrary = onLibrary,
            onAchievements = onAchievements,
            onProfile = onProfile
        )
    }
}

@Composable
private fun StoryPlayerScreen(
    storyText: Int,
    onHome: () -> Unit,
    onShowChoice: () -> Unit,
    onShowJourney: () -> Unit
) {
    var showWhy by rememberSaveable { mutableStateOf(false) }
    var playing by rememberSaveable { mutableStateOf(false) }
    var progress by rememberSaveable { mutableFloatStateOf(0.26f) }
    var speedIndex by rememberSaveable { mutableIntStateOf(1) }
    val speeds = listOf("0.8x", "1.0x", "1.2x")
    val narrative = stringResource(storyText)
    val words = remember(narrative) { Regex("\\S+").findAll(narrative).toList() }

    LaunchedEffect(playing) {
        while (playing && progress < 1f) {
            delay(700)
            progress = (progress + 0.015f).coerceAtMost(1f)
        }
        if (progress >= 1f) playing = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KidoCream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        StoryTopBar(
            onBack = onHome,
            onShowWhy = { showWhy = true },
            onShowJourney = onShowJourney
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp)
        ) {
            StoryIllustration()
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                words.forEachIndexed { index, word ->
                                    if (index == (progress * words.size).toInt().coerceAtMost(words.lastIndex)) {
                                        withStyle(
                                            SpanStyle(
                                                background = com.example.kidoquest.theme.KidoOrange.copy(alpha = 0.55f),
                                                fontWeight = FontWeight.Bold
                                            )
                                        ) {
                                            append(word.value)
                                        }
                                    } else {
                                        append(word.value)
                                    }
                                    append(' ')
                                }
                            },
                            modifier = Modifier.padding(18.dp),
                            color = KidoInk,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 30.sp)
                        )
                    }
                }
                item {
                    Button(
                        onClick = onShowChoice,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFE6B8),
                            contentColor = KidoInk
                        )
                    ) {
                        Text(stringResource(R.string.story_demo_show_choices))
                    }
                }
            }
        }
        MiniPlayer(
            playing = playing,
            progress = progress,
            speed = speeds[speedIndex],
            onPlayPause = { playing = !playing && progress < 1f },
            onRewind = { progress = (progress - 0.1f).coerceAtLeast(0f) },
            onSeek = { progress = it },
            onSpeed = { speedIndex = (speedIndex + 1) % speeds.size }
        )
    }
    if (showWhy) {
        WhySheet(onDismiss = { showWhy = false })
    }
}

@Composable
private fun StoryChoiceScreen(
    storyText: Int,
    onBack: () -> Unit,
    onChoose: (Int) -> Unit,
    onShowJourney: () -> Unit,
    onHome: () -> Unit,
    onLibrary: () -> Unit,
    onAchievements: () -> Unit,
    onProfile: () -> Unit
) {
    var showWhy by rememberSaveable { mutableStateOf(false) }
    val narrative = stringResource(storyText)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            StoryChoiceNavigationBar(
                onHome = onHome,
                onLibrary = onLibrary,
                onAchievements = onAchievements,
                onProfile = onProfile
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(KidoBlueLight)
            ) {
                Image(
                    painter = painterResource(R.drawable.cover_squirrel_adventure),
                    contentDescription = stringResource(
                        R.string.home_cover_description,
                        stringResource(R.string.home_squirrel_story)
                    ),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    Color.Transparent,
                                    Color.Transparent
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryImageAction(
                        text = stringResource(R.string.back_button),
                        onClick = onBack
                    )
                    Spacer(Modifier.weight(1f))
                    StoryImageAction(
                        text = stringResource(R.string.story_journey_short),
                        onClick = onShowJourney
                    )
                    StoryImageAction(
                        text = stringResource(R.string.story_why_button),
                        onClick = { showWhy = true },
                        highlighted = true
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .offset(y = (-26).dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            narrative,
                            color = KidoInk,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp)
                        )
                        Text(
                            stringResource(R.string.story_choose_action_prompt),
                            color = KidoGreen,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, top = 4.dp, end = 14.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChoiceOptionButton(
                        text = stringResource(R.string.story_choice_help_squirrel),
                        onClick = { onChoose(R.string.story_scene_help_squirrel) },
                        modifier = Modifier.weight(1f),
                        containerColor = Color(0xFF50A873),
                        contentColor = Color.White
                    )
                    ChoiceOptionButton(
                        text = stringResource(R.string.story_choice_continue_party),
                        onClick = { onChoose(R.string.story_scene_continue_party) },
                        modifier = Modifier.weight(1f),
                        containerColor = KidoOrange,
                        contentColor = KidoInk
                    )
                }
            }
        }
    }
    if (showWhy) {
        WhySheet(onDismiss = { showWhy = false })
    }
}

@Composable
private fun StoryChoiceNavigationBar(
    onHome: () -> Unit,
    onLibrary: () -> Unit,
    onAchievements: () -> Unit,
    onProfile: () -> Unit
) {
    val colors = NavigationBarItemDefaults.colors(
        selectedIconColor = KidoGreen,
        selectedTextColor = KidoGreen,
        indicatorColor = KidoGreenLight,
        unselectedIconColor = Color(0xFF8A929A),
        unselectedTextColor = Color(0xFF8A929A)
    )
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
        NavigationBarItem(
            selected = true,
            onClick = onHome,
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_home),
                    contentDescription = stringResource(R.string.nav_home_label),
                    tint = Color.Unspecified
                )
            },
            label = { Text(stringResource(R.string.nav_home_label)) },
            colors = colors
        )
        NavigationBarItem(
            selected = false,
            onClick = onLibrary,
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_library),
                    contentDescription = stringResource(R.string.library),
                    tint = Color.Unspecified
                )
            },
            label = { Text(stringResource(R.string.library)) },
            colors = colors
        )
        NavigationBarItem(
            selected = false,
            onClick = onAchievements,
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_achievement),
                    contentDescription = stringResource(R.string.achievements),
                    tint = Color.Unspecified
                )
            },
            label = { Text(stringResource(R.string.achievements)) },
            colors = colors
        )
        NavigationBarItem(
            selected = false,
            onClick = onProfile,
            icon = { Text(stringResource(R.string.settings_icon)) },
            label = { Text(stringResource(R.string.home_nav_profile)) },
            colors = colors
        )
    }
}

@Composable
private fun StoryImageAction(
    text: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (highlighted) KidoOrange else Color.White.copy(alpha = 0.9f),
            contentColor = KidoInk
        )
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ChoiceOptionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    containerColor: Color,
    contentColor: Color
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 76.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StoryTopBar(
    onBack: () -> Unit,
    onShowWhy: () -> Unit,
    onShowJourney: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF42BDEB), Color(0xFF9BE6EF), Color(0xFF62C56F))
                )
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onBack,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White.copy(alpha = 0.88f),
                contentColor = KidoInk
            )
        ) {
            Text(stringResource(R.string.back_button), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onShowJourney,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White.copy(alpha = 0.88f),
                contentColor = KidoInk
            )
        ) {
            Text(stringResource(R.string.story_journey_short), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.size(6.dp))
        Button(
            onClick = onShowWhy,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFFE6B8),
                contentColor = KidoInk
            )
        ) {
            Text(stringResource(R.string.story_why_button), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StoryIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(KidoBlueLight, KidoGreenLight)))
    ) {
        Image(
            painter = painterResource(R.drawable.cover_turtle_journey),
            contentDescription = stringResource(R.string.journey_title),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f))
                    )
                )
        )
        Text(
            text = stringResource(R.string.story_sample_scene_label),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 12.dp, end = 12.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.story_illustration_demo_label),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.85f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun MiniPlayer(
    playing: Boolean,
    progress: Float,
    speed: String,
    onPlayPause: () -> Unit,
    onRewind: () -> Unit,
    onSeek: (Float) -> Unit,
    onSpeed: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    stringResource(R.string.story_audio_demo_notice),
                    color = KidoBlue,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = progress,
                    onValueChange = onSeek,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = KidoGreen,
                        activeTrackColor = KidoGreen,
                        inactiveTrackColor = KidoGreenLight
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onRewind) {
                        Text(stringResource(R.string.story_rewind_10), color = KidoBlue)
                    }
                    Button(
                        onClick = onPlayPause,
                        modifier = Modifier.size(52.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = KidoGreen)
                    ) {
                        Text(
                            stringResource(if (playing) R.string.story_pause_icon else R.string.story_play_icon),
                            color = Color.White
                        )
                    }
                    TextButton(onClick = onSpeed) {
                        Text(stringResource(R.string.story_speed_label, speed), color = KidoBlue)
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun WhySheet(onDismiss: () -> Unit) {
    var question by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val hasEvidence = listOf("sóc", "hạt dẻ", "giúp", "bữa tiệc")
        .any { question.contains(it, ignoreCase = true) }
    val showSampleAnswer = question.isBlank() && !submitted
    val showAnswer = showSampleAnswer || (submitted && hasEvidence)
    val askDescription = stringResource(R.string.story_why_ask)
    val evidenceLabel = stringResource(R.string.story_why_evidence_label)
    val sampleEvidence = stringResource(R.string.story_why_sample_evidence)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFFF4F9FC),
        scrimColor = Color.Black.copy(alpha = 0.3f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.story_why_title),
                modifier = Modifier.fillMaxWidth(),
                color = KidoInk,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Surface(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                shape = RoundedCornerShape(50),
                color = Color(0xFFE2F1FA)
            ) {
                Text(
                    stringResource(R.string.story_why_demo_notice),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    color = KidoBlue,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            OutlinedTextField(
                value = question,
                onValueChange = {
                    question = it
                    submitted = false
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.story_why_question_hint)) },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = { submitted = true },
                        enabled = question.isNotBlank(),
                        modifier = Modifier.semantics {
                            contentDescription = askDescription
                        }
                    ) {
                        Text(
                            text = "➤",
                            color = if (question.isNotBlank()) KidoGreen else Color.Gray,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KidoBlue,
                    unfocusedBorderColor = Color(0xFFD4E0E8),
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    cursorColor = KidoBlue
                )
            )
            Text(
                stringResource(R.string.story_why_answer_label),
                modifier = Modifier.padding(top = 2.dp),
                color = KidoInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (showAnswer) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE5F2FA)),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            stringResource(R.string.story_why_sample_answer),
                            color = KidoInk,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(evidenceLabel)
                                    append(' ')
                                }
                                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                                    append(sampleEvidence)
                                }
                            },
                            color = KidoBlue,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else if (submitted) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFEAF0F4)
                ) {
                    Text(
                        stringResource(R.string.story_why_no_evidence),
                        modifier = Modifier.padding(14.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

private data class JourneyNode(
    val id: Int,
    val title: Int,
    val detail: Int? = null,
    val visited: Boolean,
    val illustration: String
)

@Composable
fun StoryJourneyScreen(
    displayName: String,
    onHome: () -> Unit,
    onTryAlternative: () -> Unit,
    onLibrary: () -> Unit,
    onAchievements: () -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nodes = remember {
        listOf(
            JourneyNode(
                id = 1,
                title = R.string.journey_scene_one_label,
                detail = R.string.journey_scene_start,
                visited = true,
                illustration = "🐢"
            ),
            JourneyNode(
                id = 2,
                title = R.string.journey_scene_two_a_label,
                detail = R.string.journey_scene_helped,
                visited = true,
                illustration = "🐿️"
            ),
            JourneyNode(
                id = 3,
                title = R.string.journey_scene_two_b_label,
                detail = R.string.journey_scene_party_detail,
                visited = false,
                illustration = "🎈"
            ),
            JourneyNode(
                id = 4,
                title = R.string.journey_ending_friendship,
                visited = true,
                illustration = "🎉"
            ),
            JourneyNode(
                id = 5,
                title = R.string.journey_ending_late,
                visited = false,
                illustration = "🌫️"
            )
        )
    }
    var selectedNode by rememberSaveable { mutableIntStateOf(2) }
    val selectedIsVisited = nodes.firstOrNull { it.id == selectedNode }?.visited == true
    val tryAlternativeDescription = stringResource(R.string.journey_try_alternative)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            StoryChoiceNavigationBar(
                onHome = onHome,
                onLibrary = onLibrary,
                onAchievements = onAchievements,
                onProfile = onProfile
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(KidoCream)
        ) {
            JourneyHeader(displayName = displayName)
            Text(
                stringResource(R.string.journey_tree_heading),
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 2.dp),
                color = KidoInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                item {
                    JourneyStartMarker()
                }
                item {
                    JourneyArrowRow(leftVisited = true, rightVisited = true, single = true)
                }
                item {
                    JourneyMapCard(
                        node = nodes[0],
                        selected = selectedNode == nodes[0].id,
                        modifier = Modifier.fillMaxWidth(),
                        onSelect = { selectedNode = nodes[0].id }
                    )
                }
                item {
                    JourneyArrowRow(leftVisited = true, rightVisited = false, fork = true)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        JourneyMapCard(
                            node = nodes[1],
                            selected = selectedNode == nodes[1].id,
                            modifier = Modifier.weight(1f),
                            onSelect = { selectedNode = nodes[1].id }
                        )
                        JourneyMapCard(
                            node = nodes[2],
                            selected = selectedNode == nodes[2].id,
                            modifier = Modifier.weight(1f),
                            onSelect = { selectedNode = nodes[2].id }
                        )
                    }
                }
                item {
                    JourneyArrowRow(leftVisited = true, rightVisited = false)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        JourneyMapCard(
                            node = nodes[3],
                            selected = selectedNode == nodes[3].id,
                            modifier = Modifier.weight(1f),
                            onSelect = { selectedNode = nodes[3].id }
                        )
                        JourneyMapCard(
                            node = nodes[4],
                            selected = selectedNode == nodes[4].id,
                            modifier = Modifier.weight(1f),
                            onSelect = { selectedNode = nodes[4].id }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 6.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTryAlternative,
                    enabled = selectedIsVisited,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .semantics { contentDescription = tryAlternativeDescription },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF50A873),
                        disabledContainerColor = Color(0xFF50A873).copy(alpha = 0.45f)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        stringResource(R.string.journey_explore_again),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = onHome,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KidoOrange,
                        contentColor = KidoInk
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        stringResource(R.string.journey_back_home),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun JourneyHeader(displayName: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF62C6EC), Color(0xFFB8EAF8), KidoCream)
                )
            )
            .padding(start = 12.dp, top = 6.dp, end = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.home_avatar_illustration))
            }
            Text(
                text = stringResource(
                    R.string.home_greeting_short,
                    displayName.ifBlank { stringResource(R.string.default_home_name) }
                ),
                modifier = Modifier.padding(start = 8.dp),
                color = KidoInk,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.92f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.cover_turtle_journey),
                    contentDescription = stringResource(R.string.journey_title),
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        stringResource(R.string.journey_title),
                        color = KidoInk,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        stringResource(R.string.journey_complete_badge),
                        color = KidoGreen,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun JourneyStartMarker() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFF50A873)),
            contentAlignment = Alignment.Center
        ) {
            Text("▶", color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        Text(
            stringResource(R.string.journey_start_label),
            modifier = Modifier.padding(start = 8.dp),
            color = KidoInk,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun JourneyArrowRow(
    leftVisited: Boolean,
    rightVisited: Boolean,
    fork: Boolean = false,
    single: Boolean = false
) {
    if (single) {
        Text(
            "↓",
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            color = KidoGreen,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold
        )
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (fork) "↙" else "↓",
                modifier = Modifier.weight(1f),
                color = if (leftVisited) KidoGreen else KidoInk.copy(alpha = 0.24f),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (fork) "↘" else "↓",
                modifier = Modifier.weight(1f),
                color = if (rightVisited) KidoGreen else KidoInk.copy(alpha = 0.24f),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun JourneyMapCard(
    node: JourneyNode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val backgroundColor = when {
        !node.visited -> Color(0xFFEAE7DE).copy(alpha = 0.72f)
        selected -> Color(0xFFD8EBDD)
        node.visited -> KidoGreenLight
        else -> Color.White
    }

    Column(
        modifier = modifier
            .heightIn(min = if (node.detail == null) 68.dp else 92.dp)
            .clip(shape)
            .background(backgroundColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (node.visited) KidoGreen.copy(alpha = if (selected) 1f else 0.6f)
                else Color(0xFFD8D4CC),
                shape = shape
            )
            .clickable(enabled = node.visited, onClick = onSelect)
            .padding(horizontal = 7.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            node.illustration,
            modifier = Modifier.alpha(if (node.visited) 1f else 0.35f),
            style = MaterialTheme.typography.titleMedium,
            color = if (node.visited) KidoInk else KidoInk.copy(alpha = 0.35f)
        )
        Text(
            text = stringResource(node.title),
            color = if (node.visited) KidoInk else KidoInk.copy(alpha = 0.48f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
        )
        node.detail?.let { detail ->
            Text(
                stringResource(detail),
                color = if (node.visited) KidoInkSoft else KidoInk.copy(alpha = 0.4f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StoryPlaybackPreview() {
    KidoQuestTheme {
        StoryPlayerScreen(
            storyText = R.string.story_player_body,
            onHome = {},
            onShowChoice = {},
            onShowJourney = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, widthDp = 393, heightDp = 852)
@Composable
private fun StoryChoicePreview() {
    KidoQuestTheme {
        StoryChoiceScreen(
            storyText = R.string.story_player_body,
            onBack = {},
            onChoose = {},
            onShowJourney = {},
            onHome = {},
            onLibrary = {},
            onAchievements = {},
            onProfile = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, widthDp = 393, heightDp = 852)
@Composable
private fun StoryJourneyPreview() {
    KidoQuestTheme {
        StoryJourneyScreen(
            displayName = "An An",
            onHome = {},
            onTryAlternative = {},
            onLibrary = {},
            onAchievements = {},
            onProfile = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, widthDp = 393, heightDp = 852)
@Composable
private fun WhySheetPreview() {
    KidoQuestTheme {
        Box(Modifier.fillMaxSize()) {
            StoryPlayerScreen(
                storyText = R.string.story_player_body,
                onHome = {},
                onShowChoice = {},
                onShowJourney = {}
            )
            WhySheet(onDismiss = {})
        }
    }
}
