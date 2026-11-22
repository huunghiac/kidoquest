package com.example.kidoquest.home

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoInkSoft
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoQuestTheme

@Composable
fun HomeScreen(
    displayName: String,
    onProfile: () -> Unit,
    onCreateStory: () -> Unit,
    onContinueJourney: () -> Unit,
    onLibrary: () -> Unit,
    onAchievements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileDescription = stringResource(R.string.open_profile)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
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
                    onClick = {},
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_home),
                            contentDescription = stringResource(R.string.nav_home_label),
                            modifier = Modifier.size(24.dp),
                            tint = Color.Unspecified
                        )
                    },
                    label = { Text(stringResource(R.string.nav_home_label)) },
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
                    onContinue = onContinueJourney
                )
            }
            item {
                DiscoverStoriesSection(onStartStory = onContinueJourney)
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
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF62C6EC), Color(0xFFB8EAF8), KidoCream)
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
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .semantics { contentDescription = profileDescription },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.TextButton(
                    onClick = onProfile,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(stringResource(R.string.home_avatar_illustration))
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
        ContinueCard(onContinue = onContinue)
    }
}

@Composable
private fun ContinueCard(onContinue: () -> Unit) {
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
            CheckpointMapIllustration()
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF50A873),
                    contentColor = Color.White
                )
            ) {
                Text(stringResource(R.string.continue_journey))
            }
        }
    }
}

@Composable
private fun CheckpointMapIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(14.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFB9E6EE), Color(0xFF9BCB7D))))
        ) {
            val w = size.width
            val h = size.height
            val hill = Path().apply {
                moveTo(0f, h * 0.58f)
                cubicTo(w * 0.18f, h * 0.28f, w * 0.32f, h * 0.52f, w * 0.48f, h * 0.36f)
                cubicTo(w * 0.70f, h * 0.18f, w * 0.83f, h * 0.55f, w, h * 0.34f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(hill, Color(0xFF8BBE72))
            drawCircle(Color(0xFF6FAE65), radius = h * 0.2f, center = androidx.compose.ui.geometry.Offset(w * 0.15f, h * 0.55f))
            drawCircle(Color(0xFFA8CE78), radius = h * 0.18f, center = androidx.compose.ui.geometry.Offset(w * 0.90f, h * 0.72f))
            val route = Path().apply {
                moveTo(w * 0.08f, h * 0.86f)
                cubicTo(w * 0.24f, h * 0.62f, w * 0.32f, h * 0.90f, w * 0.43f, h * 0.62f)
                cubicTo(w * 0.55f, h * 0.32f, w * 0.60f, h * 0.74f, w * 0.75f, h * 0.48f)
                cubicTo(w * 0.86f, h * 0.28f, w * 0.88f, h * 0.42f, w * 0.92f, h * 0.27f)
            }
            drawPath(
                route,
                color = Color(0xFFF9E6A7),
                style = Stroke(width = h * 0.13f, cap = StrokeCap.Round)
            )
            drawPath(
                route,
                color = Color(0xFFFFF3CC),
                style = Stroke(width = h * 0.035f, cap = StrokeCap.Round)
            )
            drawLine(
                color = Color.White,
                start = androidx.compose.ui.geometry.Offset(w * 0.82f, h * 0.18f),
                end = androidx.compose.ui.geometry.Offset(w * 0.82f, h * 0.48f),
                strokeWidth = h * 0.025f
            )
            val flag = Path().apply {
                moveTo(w * 0.82f, h * 0.18f)
                lineTo(w * 0.94f, h * 0.21f)
                lineTo(w * 0.82f, h * 0.31f)
                close()
            }
            drawPath(flag, Color(0xFFD95645))
        }
        Text(
            text = stringResource(R.string.home_checkpoint_label),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.9f))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            color = KidoInk,
            style = MaterialTheme.typography.labelSmall
        )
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                listOf(
                    HomeStory(R.string.home_squirrel_story, R.drawable.cover_squirrel_adventure),
                    HomeStory(R.string.home_candy_story, R.drawable.cover_candy_kingdom)
                )
            ) { story ->
                StoryPreviewCard(story = story, onStart = onStartStory)
            }
        }
    }
}

private data class HomeStory(val title: Int, val cover: Int)

@Composable
private fun StoryPreviewCard(story: HomeStory, onStart: () -> Unit) {
    Card(
        modifier = Modifier.width(150.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(138.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFFFE6D8))
            ) {
                Image(
                    painter = painterResource(story.cover),
                    contentDescription = stringResource(
                        R.string.home_cover_description,
                        stringResource(story.title)
                    ),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Text(
                    stringResource(story.title),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.85f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 5.dp, vertical = 6.dp),
                    color = Color(0xFF75412F),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF50A873),
                    contentColor = Color.White
                )
            ) {
                Text(
                    stringResource(R.string.home_story_start),
                    style = MaterialTheme.typography.labelMedium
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
private fun HomeScreenPreview() {
    KidoQuestTheme {
        HomeScreen(
            displayName = "",
            onProfile = {},
            onCreateStory = {},
            onContinueJourney = {},
            onLibrary = {},
            onAchievements = {}
        )
    }
}
