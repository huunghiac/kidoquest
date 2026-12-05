package com.example.kidoquest.home

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.library.LibraryStory
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoInkSoft
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.theme.KidoSkyBottom
import com.example.kidoquest.theme.KidoSkyTop
import com.example.kidoquest.story.StoryPlaybackMiniPlayer
import com.example.kidoquest.ui.KidoBottomNavBar
import com.example.kidoquest.ui.KidoNavTab
import com.example.kidoquest.ui.StoryCoverCard
import com.example.kidoquest.ui.storyThemeVisual

@Composable
fun HomeScreen(
    displayName: String,
    onProfile: () -> Unit,
    onCreateStory: () -> Unit,
    onContinueJourney: (String) -> Unit,
    onLibrary: () -> Unit,
    onAchievements: () -> Unit,
    modifier: Modifier = Modifier,
    latestStory: LibraryStory? = null,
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
                    onAchievements = onAchievements,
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
                    onProfile = onProfile,
                    latestStory = latestStory,
                    onContinue = onContinueJourney
                )
            }
            item {
                DiscoverStoriesSection(onStartStory = onCreateStory)
            }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DailyChallengeCard()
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
    onProfile: () -> Unit,
    latestStory: LibraryStory?,
    onContinue: (String) -> Unit,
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
                    Icon(Icons.Default.Person, contentDescription = null, tint = KidoInk)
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
        if (latestStory != null) ContinueCard(latestStory) { onContinue(latestStory.id) }
    }
}

@Composable
private fun ContinueCard(story: LibraryStory, onContinue: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                stringResource(R.string.home_continue_journey),
                modifier = Modifier.padding(horizontal = 3.dp),
                color = KidoInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 3.dp),
            ) {
                Image(
                    painter = painterResource(storyThemeVisual(story.themeId).coverRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.small),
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
private fun DiscoverStoriesSection(onStartStory: () -> Unit) {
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
            TextButton(
                onClick = onStartStory,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Text(stringResource(R.string.home_discover_action), color = KidoInkSoft)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                listOf(
                    HomeStory(R.string.home_squirrel_story, "forest", "Sóc Nâu"),
                    HomeStory(R.string.home_candy_story, "fantasy", "Mây Nhỏ"),
                    HomeStory(R.string.journey_title, "galaxy", "Rùa Con", R.drawable.cover_turtle_journey)
                )
            ) { story ->
                StoryPreviewCard(story = story, onStart = onStartStory)
            }
        }
    }
}

private data class HomeStory(
    val title: Int,
    val themeId: String,
    val characterName: String,
    val overrideCover: Int? = null
)

@Composable
private fun StoryPreviewCard(story: HomeStory, onStart: () -> Unit) {
    val title = stringResource(story.title)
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
                overrideCoverRes = story.overrideCover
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
private fun DailyChallengeCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = KidoGreenLight)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.challenge_icon),
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.daily_challenge_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.daily_challenge_detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                stringResource(R.string.daily_challenge_progress),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
@Preview(showBackground = true)
internal fun HomeScreenPreview() {
    KidoQuestTheme {
        HomeScreen(
            displayName = "Bông",
            latestStory = LibraryStory("session-demo", "Chiếc đèn trong rừng", "forest"),
            onProfile = {},
            onCreateStory = {},
            onContinueJourney = {},
            onLibrary = {},
            onAchievements = {}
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
            onAchievements = {}
        )
    }
}
