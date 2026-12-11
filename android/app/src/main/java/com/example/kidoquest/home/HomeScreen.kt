package com.example.kidoquest.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.theme.KidoSkyBottom
import com.example.kidoquest.theme.KidoSkyTop
import com.example.kidoquest.story.StoryPlaybackMiniPlayer
import com.example.kidoquest.story.StoryTemplates
import com.example.kidoquest.ui.KidoBottomNavBar
import com.example.kidoquest.ui.KidoNavTab
import com.example.kidoquest.ui.StoryCoverCard
import com.example.kidoquest.ui.StoryCoverArtwork

@Composable
fun HomeScreen(
    displayName: String,
    onProfile: () -> Unit,
    onCreateStory: () -> Unit,
    onContinueJourney: (String) -> Unit,
    onLibrary: () -> Unit,
    onStartSampleStory: (String) -> Unit,
    modifier: Modifier = Modifier,
    journeys: List<LibraryStory> = emptyList(),
    avatar: AvatarSelection = AvatarPresets.default,
) {
    val profileDescription = stringResource(R.string.open_profile)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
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
                .background(KidoCream)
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
            if (journeys.isNotEmpty()) {
                item {
                    MyJourneysSection(journeys = journeys, onContinue = onContinueJourney)
                }
            }
            item {
                DiscoverStoriesSection(onStartSampleStory = onStartSampleStory)
            }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onCreateStory,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KidoOrange,
                            contentColor = KidoInk
                        )
                    ) {
                        Text(stringResource(R.string.create_new_story))
                    }
                }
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
                Brush.verticalGradient(
                    listOf(KidoSkyTop, KidoSkyBottom, KidoCream)
                )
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
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White),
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
            Text(
                text = stringResource(
                    R.string.home_greeting_short,
                    displayName.ifBlank { stringResource(R.string.default_home_name) }
                ),
                modifier = Modifier.padding(start = 8.dp),
                color = KidoInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MyJourneysSection(journeys: List<LibraryStory>, onContinue: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = stringResource(R.string.home_my_journeys),
            modifier = Modifier.padding(horizontal = 14.dp),
            color = KidoInk,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(journeys, key = { it.id }) { story ->
                ContinueCard(story, Modifier.width(250.dp)) { onContinue(story.id) }
            }
        }
    }
}

@Composable
private fun ContinueCard(story: LibraryStory, modifier: Modifier = Modifier, onContinue: () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 3.dp),
            ) {
                StoryCoverArtwork(
                    themeId = story.themeId,
                    goalId = story.goalId,
                    contentDescription = stringResource(R.string.home_cover_description, story.title),
                    modifier = Modifier.size(64.dp),
                    title = story.title,
                    overrideCoverRes = story.coverRes,
                )
                Text(story.title, style = MaterialTheme.typography.titleSmall, color = KidoInk)
            }
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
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
private fun DiscoverStoriesSection(onStartSampleStory: (String) -> Unit) {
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
                color = KidoInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(StoryTemplates.all, key = { it.id }) { story ->
                StoryPreviewCard(story = story, onStart = { onStartSampleStory(story.id) })
            }
        }
    }
}

@Composable
private fun StoryPreviewCard(story: com.example.kidoquest.story.StoryTemplate, onStart: () -> Unit) {
    val title = stringResource(story.titleRes)
    Card(
        modifier = Modifier.width(156.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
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
