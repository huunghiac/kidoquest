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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoOutlineMuted
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.theme.KidoPageBrush
import com.example.kidoquest.ui.KidoBottomNavBar
import com.example.kidoquest.ui.KidoNavTab
import com.example.kidoquest.ui.storyThemeVisual

private data class SetupOption(val title: Int, val image: Int, val enabled: Boolean = true)
private val SetupChoiceLabelHeight = 64.dp

@Composable
fun CreateStoryScreen(
    onBack: () -> Unit,
    onCreate: (String, Int, Int, Int, String?, String?, String?) -> Unit,
    onLibrary: () -> Unit,
    onProfile: () -> Unit,
    initialIdeaId: String? = null,
    modifier: Modifier = Modifier
) {
    var childNickname by rememberSaveable { mutableStateOf("") }
    val initialIdea = StoryIdeas.byId(initialIdeaId)
    var selectedTopic by rememberSaveable(initialIdeaId) { mutableStateOf(when (initialIdea?.themeId) {
        "fantasy" -> R.string.topic_fantasy
        "galaxy" -> R.string.topic_galaxy
        else -> R.string.topic_forest
    }) }
    var selectedGoal by rememberSaveable(initialIdeaId) { mutableStateOf(when (initialIdea?.goalId) {
        "help" -> R.string.story_goal_help_friends
        "sharing" -> R.string.story_goal_sharing
        "honesty" -> R.string.story_goal_honesty
        "ask_help" -> R.string.story_goal_ask_help
        else -> R.string.story_goal_ask_help
    }) }
    var selectedLength by rememberSaveable { mutableStateOf(3) }
    var customTopic by rememberSaveable { mutableStateOf("") }
    var customGoal by rememberSaveable { mutableStateOf("") }
    var useCustomTopic by rememberSaveable { mutableStateOf(false) }
    var useCustomGoal by rememberSaveable { mutableStateOf(false) }
    var editingCustomField by rememberSaveable { mutableStateOf("") }
    var customDraft by rememberSaveable { mutableStateOf("") }

    val topics = listOf(
        SetupOption(R.string.topic_forest, storyThemeVisual("forest").coverRes),
        SetupOption(R.string.topic_fantasy, storyThemeVisual("fantasy").coverRes),
        SetupOption(R.string.topic_galaxy, storyThemeVisual("galaxy").coverRes)
    )
    val goals = listOf(
        SetupOption(R.string.story_goal_help_friends, R.drawable.goal_ask_help),
        SetupOption(R.string.story_goal_sharing, R.drawable.goal_sharing),
        SetupOption(R.string.story_goal_honesty, R.drawable.goal_honesty),
        SetupOption(R.string.story_goal_ask_help, R.drawable.goal_ask_help),
    )
    val activeGoal = goals.firstOrNull { it.enabled && it.title == selectedGoal }?.title
        ?: R.string.story_goal_ask_help

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                Button(
                    onClick = {
                        onCreate(
                            childNickname.trim(), selectedTopic, activeGoal, selectedLength,
                            customTopic.takeIf { useCustomTopic },
                            customGoal.takeIf { useCustomGoal },
                            initialIdea?.takeIf { idea ->
                                !useCustomTopic && !useCustomGoal &&
                                    selectedTopic == when (idea.themeId) {
                                        "fantasy" -> R.string.topic_fantasy
                                        "galaxy" -> R.string.topic_galaxy
                                        else -> R.string.topic_forest
                                    } && activeGoal == when (idea.goalId) {
                                        "help" -> R.string.story_goal_help_friends
                                        "sharing" -> R.string.story_goal_sharing
                                        "honesty" -> R.string.story_goal_honesty
                                        "ask_help" -> R.string.story_goal_ask_help
                                        else -> 0
                                    }
                            }?.id,
                        )
                    },
                    enabled = childNickname.isNotBlank() && childNickname.trim().length <= 40 && selectedTopic != 0 &&
                        (!useCustomTopic || customTopic.trim().length >= 2) && (!useCustomGoal || customGoal.trim().length >= 2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KidoGreen,
                        contentColor = Color.White,
                        disabledContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        disabledContentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(stringResource(R.string.create_journey))
                }
                KidoBottomNavBar(
                    selected = KidoNavTab.HOME,
                    onHome = onBack,
                    onLibrary = onLibrary,
                    onProfile = onProfile
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SetupHeader(onBack = onBack)
            }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SetupSectionTitle(R.string.setup_child_heading)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(17.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        val trimmedLength = childNickname.trim().length
                        val nameTooLong = trimmedLength > 40
                        OutlinedTextField(
                            value = childNickname,
                            onValueChange = { childNickname = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            placeholder = {
                                Text(stringResource(R.string.setup_nickname_hint))
                            },
                            isError = nameTooLong,
                            supportingText = {
                                Text(
                                    text = if (nameTooLong) {
                                        "Biệt danh tối đa 40 ký tự ($trimmedLength/40)"
                                    } else {
                                        "Tối đa 40 ký tự ($trimmedLength/40)"
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    SetupSectionTitle(
                        title = R.string.story_topic_prompt,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(topics, key = { it.title }) { option ->
                            SetupImageChoice(
                                option = option,
                                selected = selectedTopic == option.title,
                                onSelect = { selectedTopic = option.title; useCustomTopic = false },
                                imageHeight = 68.dp,
                                cardWidth = 108.dp
                            )
                        }
                        item {
                            SetupCreateOption("Tạo chủ đề", useCustomTopic, 68.dp) {
                                customDraft = customTopic
                                editingCustomField = "topic"
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    SetupSectionTitle(
                        title = R.string.story_goal_prompt,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(goals, key = { it.title }) { option ->
                            SetupImageChoice(
                                option = option,
                                selected = activeGoal == option.title,
                                onSelect = { if (option.enabled) { selectedGoal = option.title; useCustomGoal = false } },
                                imageHeight = 72.dp,
                                cardWidth = 108.dp
                            )
                        }
                        item {
                            SetupCreateOption("Tạo mục tiêu", useCustomGoal, 72.dp) {
                                customDraft = customGoal
                                editingCustomField = "goal"
                            }
                        }
                    }
                }
            }
            if (initialIdeaId != null || useCustomTopic || useCustomGoal) item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Bản nháp ý tưởng", style = MaterialTheme.typography.titleSmall)
                        StoryIdeas.byId(initialIdeaId)?.let { Text("• ${it.title}: ${it.premise}", style = MaterialTheme.typography.bodySmall) }
                        if (useCustomTopic) Text("• Chủ đề: $customTopic", style = MaterialTheme.typography.bodySmall)
                        if (useCustomGoal) Text("• Mục tiêu: $customGoal", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SetupSectionTitle(R.string.story_length_prompt)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            3 to R.string.story_length_short,
                            5 to R.string.story_length_full
                        ).forEach { (length, labelRes) ->
                            val isSelected = selectedLength == length
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .selectable(
                                        selected = isSelected,
                                        onClick = { selectedLength = length },
                                        role = Role.RadioButton
                                    ),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) KidoGreen else KidoOutlineMuted
                                )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (editingCustomField.isNotEmpty()) {
        val isTopic = editingCustomField == "topic"
        AlertDialog(
            onDismissRequest = { editingCustomField = "" },
            title = { Text(if (isTopic) "Tạo chủ đề truyện" else "Tạo mục tiêu truyện") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isTopic) "Bé muốn câu chuyện diễn ra ở đâu hoặc có thế giới như thế nào?" else "Bé muốn nhân vật học hoặc làm được điều gì?")
                    OutlinedTextField(
                        value = customDraft,
                        onValueChange = { customDraft = it.take(100) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(if (isTopic) "Ví dụ: thành phố dưới đại dương" else "Ví dụ: kiên nhẫn khi học điều mới") },
                        supportingText = { Text("${customDraft.length}/100 ký tự") },
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = customDraft.isNotBlank(),
                    onClick = {
                        if (isTopic) { customTopic = customDraft.trim(); useCustomTopic = true }
                        else { customGoal = customDraft.trim(); useCustomGoal = true }
                        editingCustomField = ""
                    },
                ) { Text("Lưu bản nháp") }
            },
            dismissButton = { TextButton(onClick = { editingCustomField = "" }) { Text("Hủy") } },
        )
    }
}

@Composable
private fun SetupCreateOption(label: String, selected: Boolean, imageHeight: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(108.dp).selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) KidoGreen else KidoOutlineMuted),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.fillMaxWidth().height(imageHeight).background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) { Text("+", color = KidoGreen, style = MaterialTheme.typography.headlineMedium) }
            Box(
                modifier = Modifier.fillMaxWidth().height(SetupChoiceLabelHeight)
                    .background(if (selected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface).padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 2) }
        }
    }
}

@Composable
private fun SetupHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                KidoPageBrush()
            )
            .padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back_button),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            stringResource(R.string.create_story_title),
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun SetupSectionTitle(title: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(title),
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
private fun SetupImageChoice(
    option: SetupOption,
    selected: Boolean,
    onSelect: () -> Unit,
    imageHeight: androidx.compose.ui.unit.Dp,
    cardWidth: androidx.compose.ui.unit.Dp
) {
    Card(
        modifier = Modifier
            .width(cardWidth)
            .selectable(
                selected = selected,
                enabled = option.enabled,
                onClick = onSelect,
                role = Role.RadioButton
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) KidoGreen else KidoOutlineMuted
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 3.dp else 1.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.fillMaxWidth().height(imageHeight),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(option.image),
                    contentDescription = stringResource(
                        R.string.setup_option_image_description,
                        stringResource(option.title)
                    ),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (!option.enabled) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.setup_option_coming_soon),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SetupChoiceLabelHeight)
                    .background(if (selected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(option.title),
                    color = if (option.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
internal fun CreateStoryScreenPreview() {
    KidoQuestTheme {
        CreateStoryScreen(
            onBack = {},
            onCreate = { _, _, _, _, _, _, _ -> },
            onLibrary = {},
            onProfile = {}
        )
    }
}

@Preview(name = "Thiết lập cỡ chữ lớn & màn nhỏ", showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
private fun CreateStoryLargeFontPreview() {
    KidoQuestTheme {
        CreateStoryScreen(
            onBack = {},
            onCreate = { _, _, _, _, _, _, _ -> },
            onLibrary = {},
            onProfile = {}
        )
    }
}
