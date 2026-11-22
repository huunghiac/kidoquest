package com.example.kidoquest.home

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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoOrangeLight
import com.example.kidoquest.theme.KidoQuestTheme

@Composable
fun HomeScreen(
    displayName: String,
    onProfile: () -> Unit,
    onCreateStory: () -> Unit,
    onLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileDescription = stringResource(R.string.open_profile)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(containerColor = KidoCream, tonalElevation = 0.dp) {
                NavigationBarItem(
                    selected = true,
                    onClick = {},
                    icon = { Text(stringResource(R.string.home_icon)) },
                    label = { Text(stringResource(R.string.nav_home_label)) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onCreateStory,
                    icon = { Text(stringResource(R.string.create_icon)) },
                    label = { Text(stringResource(R.string.create_story)) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onLibrary,
                    icon = { Text(stringResource(R.string.library_icon)) },
                    label = { Text(stringResource(R.string.library)) }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.morning_greeting),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(
                                R.string.home_greeting_user,
                                displayName.ifBlank { stringResource(R.string.default_greeting_name) }
                            ),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(KidoOrange)
                            .semantics {
                                contentDescription = profileDescription
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.TextButton(
                            onClick = onProfile,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = displayName.firstOrNull()?.uppercaseChar()?.toString()
                                    ?: stringResource(R.string.default_avatar_letter),
                                color = KidoInk,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            item { ContinueCard(onContinue = onCreateStory) }
            item {
                SectionTitle(stringResource(R.string.explore_topics))
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            R.string.topic_adventure,
                            R.string.topic_forest,
                            R.string.topic_galaxy,
                            R.string.topic_prehistory
                        )
                    ) { topic ->
                        FilterChip(
                            selected = false,
                            onClick = {},
                            label = { Text(stringResource(topic)) },
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }
            item {
                SectionTitle(stringResource(R.string.recent_journeys))
                Spacer(Modifier.height(12.dp))
                JourneyCard(
                    title = stringResource(R.string.sample_recent_story_title),
                    detail = stringResource(R.string.sample_recent_story_detail),
                    progress = 0.72f,
                    coverColor = KidoBlue
                )
            }
        }
    }
}

@Composable
private fun ContinueCard(onContinue: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = KidoBlueDark)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(Brush.verticalGradient(listOf(KidoBlueLight, KidoBlue))),
                contentAlignment = Alignment.BottomStart
            ) {
                Text(
                    text = stringResource(R.string.sparkle_icon),
                    color = KidoCream,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(24.dp)
                )
                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 88.dp)
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp))
                        .background(KidoOrangeLight)
                )
                Text(
                    text = stringResource(R.string.sample_scene_number),
                    color = KidoCream,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Column(Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(R.string.featured_story_title),
                    color = KidoCream,
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.featured_story_subtitle),
                    color = KidoBlueLight,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KidoOrange,
                            contentColor = KidoInk
                        )
                    ) {
                        Text(stringResource(R.string.continue_listening))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.sample_scene_progress),
                        color = KidoCream
                    )
                }
            }
        }
    }
}

@Composable
private fun JourneyCard(
    title: String,
    detail: String,
    progress: Float,
    coverColor: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(coverColor),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.star_icon), color = KidoCream)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = detail,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    trackColor = KidoBlueLight
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge)
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    KidoQuestTheme {
        HomeScreen(
            displayName = "",
            onProfile = {},
            onCreateStory = {},
            onLibrary = {}
        )
    }
}
