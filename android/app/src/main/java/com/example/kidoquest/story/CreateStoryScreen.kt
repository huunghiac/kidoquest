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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoQuestTheme

private data class SetupOption(val title: Int, val image: Int)

@Composable
fun CreateStoryScreen(
    onBack: () -> Unit,
    onCreate: (String, Int, Int) -> Unit,
    onLibrary: () -> Unit,
    onAchievements: () -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    var childNickname by rememberSaveable { mutableStateOf("") }
    var selectedTopic by rememberSaveable { mutableStateOf(R.string.topic_forest) }
    var selectedGoal by rememberSaveable { mutableStateOf(R.string.story_goal_help_friends) }

    val topics = listOf(
        SetupOption(R.string.topic_forest, R.drawable.cover_squirrel_adventure),
        SetupOption(R.string.topic_ocean, R.drawable.cover_turtle_journey),
        SetupOption(R.string.topic_space, R.drawable.topic_space)
    )
    val goals = listOf(
        SetupOption(R.string.story_goal_help_friends, R.drawable.goal_help_friends),
        SetupOption(R.string.story_goal_courage, R.drawable.goal_courage_lion)
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column(modifier = Modifier.background(Color.White)) {
                Button(
                    onClick = { onCreate(childNickname.trim(), selectedTopic, selectedGoal) },
                    enabled = childNickname.isNotBlank() && childNickname.trim().length <= 40 && selectedTopic != 0 && selectedGoal != 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .height(46.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF50A873),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFB7D9C1),
                        disabledContentColor = Color.White
                    )
                ) {
                    Text(stringResource(R.string.create_journey))
                }
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = KidoGreen,
                    selectedTextColor = KidoGreen,
                    indicatorColor = KidoGreenLight,
                    unselectedIconColor = Color(0xFF8A929A),
                    unselectedTextColor = Color(0xFF8A929A)
                )
                NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                    NavigationBarItem(
                        selected = true,
                        onClick = onBack,
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_home),
                                contentDescription = "Trang chủ",
                                modifier = Modifier.size(24.dp),
                                tint = Color.Unspecified // Giữ nguyên màu gốc nếu ảnh tải về là icon nhiều màu (PNG/SVG màu)
                            )
                        },
                        label = { Text(stringResource(R.string.home)) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = onLibrary,
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_library),
                                contentDescription = stringResource(R.string.library),
                                modifier = Modifier.size(24.dp),
                                tint = Color.Unspecified
                            )
                        },
                        label = { Text(stringResource(R.string.library)) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = onAchievements,
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_achievement),
                                contentDescription = stringResource(R.string.achievements),
                                modifier = Modifier.size(24.dp),
                                tint = Color.Unspecified
                            )
                        },
                        label = { Text(stringResource(R.string.achievements)) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = onProfile,
                        icon = { Text(stringResource(R.string.settings_icon)) },
                        label = { Text(stringResource(R.string.home_nav_profile)) },
                        colors = navColors
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        OutlinedTextField(
                            value = childNickname,
                            onValueChange = { childNickname = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            placeholder = {
                                Text(stringResource(R.string.setup_nickname_hint))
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
                                onSelect = { selectedTopic = option.title },
                                imageHeight = 68.dp,
                                cardWidth = 108.dp
                            )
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
                                selected = selectedGoal == option.title,
                                onSelect = { selectedGoal = option.title },
                                imageHeight = 72.dp,
                                cardWidth = 142.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF62C6EC), Color(0xFFB8EAF8))
                )
            )
            .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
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
            stringResource(R.string.create_story_title),
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
            color = KidoInk,
            style = MaterialTheme.typography.titleMedium
        )
        TextButton(onClick = onBack, contentPadding = PaddingValues(8.dp)) {
            Text(stringResource(R.string.setup_close))
        }
    }
}

@Composable
private fun SetupSectionTitle(title: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(title),
        modifier = modifier,
        color = KidoInk,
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
                onClick = onSelect,
                role = Role.RadioButton
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) KidoGreen else Color(0xFFE2E5E8)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 3.dp else 1.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(option.image),
                contentDescription = stringResource(
                    R.string.setup_option_image_description,
                    stringResource(option.title)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(imageHeight),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(if (selected) KidoGreenLight else Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(option.title),
                    modifier = Modifier.padding(horizontal = 4.dp),
                    color = KidoInk,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateStoryScreenPreview() {
    KidoQuestTheme {
        CreateStoryScreen(
            onBack = {},
            onCreate = { _, _, _ -> },
            onLibrary = {},
            onAchievements = {},
            onProfile = {}
        )
    }
}
