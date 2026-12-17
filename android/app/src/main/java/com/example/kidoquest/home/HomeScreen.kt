package com.example.kidoquest.home

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.library.LibraryStory
import com.example.kidoquest.profile.AvatarPresets
import com.example.kidoquest.profile.AvatarSelection
import com.example.kidoquest.profile.UserAvatarImage
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoJourneyPeach
import com.example.kidoquest.theme.KidoJourneyPeachBorder
import com.example.kidoquest.theme.KidoOutlineMuted
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.theme.KidoPageBrush
import com.example.kidoquest.story.StoryPlaybackMiniPlayer
import com.example.kidoquest.story.StoryIdea
import com.example.kidoquest.story.StoryIdeas
import com.example.kidoquest.story.StoryTemplates
import com.example.kidoquest.ui.KidoBottomNavBar
import com.example.kidoquest.ui.KidoNavTab
import com.example.kidoquest.ui.StoryCoverCard
import com.example.kidoquest.ui.StoryCoverArtwork

private val HOME_STORY_CARD_WIDTH = 156.dp

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun HomeScreen(
    displayName: String,
    onProfile: () -> Unit,
    onCreateStory: () -> Unit,
    onContinueJourney: (String) -> Unit,
    onLibrary: () -> Unit,
    onStartSampleStory: (String) -> Unit,
    onExploreStoryIdeas: () -> Unit = {},
    onStartStoryIdea: (String) -> Unit = { onExploreStoryIdeas() },
    modifier: Modifier = Modifier,
    journeys: List<LibraryStory> = emptyList(),
    avatar: AvatarSelection = AvatarPresets.default,
) {
    val profileDescription = stringResource(R.string.open_profile)
    var storyQuery by rememberSaveable { mutableStateOf("") }
    var selectedTheme by rememberSaveable { mutableStateOf("all") }
    var selectedGoal by rememberSaveable { mutableStateOf("all") }
    var showGoalFilters by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column {
                StoryPlaybackMiniPlayer()
                KidoBottomNavBar(
                    selected = KidoNavTab.HOME,
                    onHome = {},
                    onLibrary = onLibrary,
                    onProfile = onProfile
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HomeHeroHeader(
                    displayName = displayName,
                    profileDescription = profileDescription,
                    avatar = avatar,
                    onProfile = onProfile,
                )
            }
            stickyHeader {
                HomeStorySearchBar(
                    query = storyQuery,
                    onQueryChange = { storyQuery = it },
                    selectedGoal = selectedGoal,
                    showGoalFilters = showGoalFilters,
                    onToggleGoalFilters = { showGoalFilters = !showGoalFilters },
                )
            }
            item {
                HomeStoryFilters(
                    selectedTheme = selectedTheme,
                    onThemeChange = { selectedTheme = it },
                    selectedGoal = selectedGoal,
                    onGoalChange = { selectedGoal = it },
                    showGoalFilters = showGoalFilters,
                )
            }
            item {
                MyJourneysSection(
                    journeys = journeys,
                    onCreateStory = onCreateStory,
                    onContinue = onContinueJourney,
                )
            }
            item {
                DiscoverStoriesSection(
                    query = storyQuery,
                    selectedTheme = selectedTheme,
                    selectedGoal = selectedGoal,
                    onStartSampleStory = onStartSampleStory,
                )
            }
            item {
                StoryIdeasSection(
                    query = storyQuery,
                    selectedTheme = selectedTheme,
                    selectedGoal = selectedGoal,
                    onExplore = onExploreStoryIdeas,
                    onStartIdea = onStartStoryIdea,
                )
            }
        }
    }
}

@Composable
private fun HomeHeroHeader(
    displayName: String,
    profileDescription: String,
    avatar: AvatarSelection,
    onProfile: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                KidoPageBrush()
            )
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.TextButton(
                    onClick = onProfile,
                    modifier = Modifier.fillMaxSize().semantics {
                        contentDescription = profileDescription
                    },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    UserAvatarImage(
                        avatar = avatar,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(
                        R.string.home_greeting_short,
                        displayName.ifBlank { stringResource(R.string.default_home_name) }
                    ) + " 👋",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Cùng đọc và sáng tạo truyện nhé!",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun MyJourneysSection(
    journeys: List<LibraryStory>,
    onCreateStory: () -> Unit,
    onContinue: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.home_my_journeys),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "create_journey") { CreateJourneyCard(onCreateStory) }
            items(journeys, key = { it.id }) { story ->
                ContinueCard(story, Modifier.width(250.dp)) { onContinue(story.id) }
            }
        }
    }
}

@Composable
private fun CreateJourneyCard(onCreateStory: () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Card(
        onClick = onCreateStory,
        modifier = Modifier.width(164.dp).height(218.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFF59402F) else KidoJourneyPeach),
        border = BorderStroke(1.dp, if (dark) Color(0xFF8A6145) else KidoJourneyPeachBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            RabbitJourneyIcon(
                dark = dark,
                modifier = Modifier.size(width = 92.dp, height = 102.dp),
            )
            Text("Tạo hành trình", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Bắt đầu truyện mới", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ContinueCard(story: LibraryStory, modifier: Modifier = Modifier, onContinue: () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().height(218.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
            ) {
                StoryCoverArtwork(
                    themeId = story.themeId,
                    goalId = story.goalId,
                    contentDescription = stringResource(R.string.home_cover_description, story.title),
                    modifier = Modifier.size(88.dp),
                    title = story.title,
                    overrideCoverRes = story.coverRes,
                )
                Text(story.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 2)
            }
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KidoGreen,
                    contentColor = Color.White
                )
            ) {
                Text(stringResource(R.string.continue_journey))
            }
        }
    }
}

@Composable
private fun HomeStorySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedGoal: String,
    showGoalFilters: Boolean,
    onToggleGoalFilters: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).zIndex(1f).padding(top = 4.dp, bottom = 2.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 14.dp),
            placeholder = { Text("Tìm truyện theo tên hoặc chủ đề") },
            shape = RoundedCornerShape(32.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            singleLine = true,
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            trailingIcon = {
                IconButton(onClick = onToggleGoalFilters) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Lọc theo mục tiêu",
                        tint = if (showGoalFilters || selectedGoal != "all") KidoGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun HomeStoryFilters(
    selectedTheme: String,
    onThemeChange: (String) -> Unit,
    selectedGoal: String,
    onGoalChange: (String) -> Unit,
    showGoalFilters: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = selectedTheme == "all",
                onClick = { onThemeChange("all") },
                label = { Text("✓ Tất cả") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer, selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedTheme == "all", borderColor = KidoOutlineMuted, selectedBorderColor = MaterialTheme.colorScheme.secondaryContainer),
            )
            listOf("forest" to "🌳 Rừng", "fantasy" to "🪄 Kỳ ảo", "galaxy" to "🪐 Vũ trụ").forEach { (id, label) ->
                FilterChip(
                    selected = selectedTheme == id,
                    onClick = { onThemeChange(id) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer, selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer),
                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedTheme == id, borderColor = KidoOutlineMuted, selectedBorderColor = MaterialTheme.colorScheme.secondaryContainer),
                )
            }
        }
        if (showGoalFilters) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Mục tiêu", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                FilterChip(selected = selectedGoal == "all", onClick = { onGoalChange("all") }, label = { Text("Mọi mục tiêu") })
                listOf("help" to "Giúp đỡ", "sharing" to "Sẻ chia", "honesty" to "Trung thực", "ask_help" to "Nhờ giúp đỡ").forEach { (id, label) ->
                    FilterChip(selected = selectedGoal == id, onClick = { onGoalChange(id) }, label = { Text(label) })
                }
            }
        }
    }
}

@Composable
private fun DiscoverStoriesSection(
    query: String,
    selectedTheme: String,
    selectedGoal: String,
    onStartSampleStory: (String) -> Unit,
) {
    val titles = mapOf(
        "squirrel_forest" to stringResource(R.string.home_squirrel_story),
        "candy_kingdom" to stringResource(R.string.home_candy_story),
        "turtle_journey" to stringResource(R.string.journey_title),
    )
    val visibleStories = StoryTemplates.all.filter { story ->
        val themeLabel = when (story.themeId) { "fantasy" -> "kỳ ảo"; "galaxy" -> "vũ trụ"; else -> "rừng" }
        val goalLabel = storyGoalLabel(story.goalId)
        val matchesTheme = selectedTheme == "all" || selectedTheme == story.themeId
        val matchesGoal = selectedGoal == "all" || selectedGoal == story.goalId
        val matchesQuery = query.isBlank() ||
            "${titles[story.id]} ${story.characterName} $themeLabel $goalLabel".contains(query.trim(), ignoreCase = true)
        matchesTheme && matchesGoal && matchesQuery
    }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.discover_new_stories),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (visibleStories.isEmpty()) {
            Text("Không tìm thấy truyện phù hợp.", modifier = Modifier.padding(horizontal = 14.dp))
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(visibleStories, key = { it.id }) { story ->
                StoryPreviewCard(story = story, onStart = { onStartSampleStory(story.id) })
            }
        }
    }
}

@Composable
private fun StoryIdeasSection(
    query: String,
    selectedTheme: String,
    selectedGoal: String,
    onExplore: () -> Unit,
    onStartIdea: (String) -> Unit,
) {
    val ideas = StoryIdeas.all.filter { idea ->
        val matchesTheme = selectedTheme == "all" || selectedTheme == idea.themeId
        val matchesGoal = selectedGoal == "all" || selectedGoal == idea.goalId
        val matchesQuery = query.isBlank() ||
            "${idea.title} ${idea.premise} ${storyThemeLabel(idea.themeId)} ${storyGoalLabel(idea.goalId)}"
                .contains(query.trim(), ignoreCase = true)
        matchesTheme && matchesGoal && matchesQuery
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Ý tưởng dành cho bé",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("Chọn một ý tưởng để AI phát triển thành truyện riêng.", style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onExplore) { Text("Xem tất cả") }
        }
        if (ideas.isEmpty()) {
            Text("Không có ý tưởng phù hợp với bộ lọc này.", modifier = Modifier.padding(horizontal = 14.dp))
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ideas, key = { it.id }) { idea ->
                    StoryIdeaCard(idea, onStart = { onStartIdea(idea.id) })
                }
            }
        }
    }
}

@Composable
private fun StoryIdeaCard(idea: StoryIdea, onStart: () -> Unit) {
    Card(
        modifier = Modifier.width(HOME_STORY_CARD_WIDTH),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StoryCoverCard(
                title = idea.title,
                subtitle = idea.premise,
                themeId = idea.themeId,
                badgeText = "Ý tưởng AI",
                modifier = Modifier.fillMaxWidth(),
                overrideCoverRes = idea.coverRes,
                goalId = idea.goalId,
            )
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KidoGreen, contentColor = Color.White),
            ) { Text("Tạo từ ý tưởng") }
        }
    }
}

private fun storyThemeLabel(themeId: String): String = when (themeId) {
    "fantasy" -> "Kỳ ảo"
    "galaxy" -> "Vũ trụ"
    else -> "Rừng"
}

private fun storyGoalLabel(goalId: String): String = when (goalId) {
    "sharing" -> "Sẻ chia"
    "honesty" -> "Trung thực"
    "ask_help" -> "Nhờ giúp đỡ"
    else -> "Giúp đỡ"
}

@Composable
private fun StoryPreviewCard(story: com.example.kidoquest.story.StoryTemplate, onStart: () -> Unit) {
    val title = stringResource(story.titleRes)
    Card(
        modifier = Modifier.width(HOME_STORY_CARD_WIDTH),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StoryCoverCard(
                title = title,
                subtitle = stringResource(R.string.home_sample_subtitle, story.characterName),
                themeId = story.themeId,
                badgeText = stringResource(R.string.home_sample_badge),
                modifier = Modifier.fillMaxWidth(),
                overrideCoverRes = story.coverRes,
                goalId = story.goalId,
            )
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KidoGreen,
                    contentColor = Color.White
                )
            ) {
                Text(
                    stringResource(R.string.home_story_start),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
@Preview(showBackground = true)
internal fun HomeScreenPreview() {
    KidoQuestTheme {
        HomeScreen(
            displayName = "Bông",
            journeys = listOf(LibraryStory("session-demo", "Chiếc đèn trong rừng", "forest")),
            onProfile = {},
            onCreateStory = {},
            onContinueJourney = {},
            onLibrary = {},
            onStartSampleStory = {},
        )
    }
}

@Composable
@Preview(name = "Trang chủ cỡ chữ lớn", showBackground = true, fontScale = 1.5f)
private fun HomeScreenLargeFontPreview() {
    KidoQuestTheme {
        HomeScreen(
            displayName = "Nguyễn Ngọc An An",
            onProfile = {},
            onCreateStory = {},
            onContinueJourney = {},
            onLibrary = {},
            onStartSampleStory = {},
        )
    }
}
