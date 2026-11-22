package com.example.kidoquest.library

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.kidoquest.theme.KidoQuestTheme

private data class LibraryStory(
    val id: Int,
    val title: Int,
    val cover: Int,
    val progressPercent: Int,
    val isComplete: Boolean
)

@Composable
fun LibraryScreen(
    onHome: () -> Unit,
    onOpenStory: () -> Unit,
    onAchievements: () -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stories = remember {
        listOf(
            LibraryStory(
                1,
                R.string.journey_title,
                R.drawable.cover_turtle_journey,
                60,
                false
            ),
            LibraryStory(
                2,
                R.string.home_squirrel_story,
                R.drawable.cover_squirrel_adventure,
                100,
                true
            ),
            LibraryStory(
                3,
                R.string.home_candy_story,
                R.drawable.cover_candy_kingdom,
                20,
                false
            )
        )
    }
    val hiddenStoryIds = remember { mutableStateListOf<Int>() }
    var searchText by rememberSaveable { mutableStateOf("") }
    val searchQuery = searchText.trim()
    val visibleStories = stories.filter { story ->
        story.id !in hiddenStoryIds &&
            stringResource(story.title).contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFFF0F8FA),
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            LibraryNavigationBar(
                onHome = onHome,
                onLibrary = {},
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
            LibraryHeader(
                searchText = searchText,
                onSearchTextChange = { searchText = it }
            )
            if (visibleStories.isEmpty()) {
                LibraryEmptyState(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    isSearchEmpty = searchQuery.isNotEmpty()
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 12.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleStories, key = { it.id }) { story ->
                        LibraryStoryCard(
                            story = story,
                            onOpen = onOpenStory,
                            onHide = { hiddenStoryIds.add(story.id) }
                        )
                    }
                    item {
                        Text(
                            text = stringResource(R.string.library_demo_notice),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    searchText: String,
    onSearchTextChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF72D2EC), KidoBlueLight)
                )
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.home_avatar_illustration),
                    fontSize = 21.sp
                )
            }
            Text(
                stringResource(R.string.library_title_for_child),
                color = KidoInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        OutlinedTextField(
            value = searchText,
            onValueChange = onSearchTextChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.library_search_hint)) },
            leadingIcon = {
                Text(
                    "⌕",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 26.sp
                )
            },
            shape = RoundedCornerShape(15.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.White,
                unfocusedBorderColor = Color.White,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                cursorColor = KidoBlue
            )
        )
    }
}

@Composable
private fun LibraryEmptyState(
    modifier: Modifier,
    isSearchEmpty: Boolean
) {
    Box(modifier.padding(20.dp), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (isSearchEmpty) "🔎" else "📚",
                    fontSize = 42.sp
                )
                Text(
                    stringResource(
                        if (isSearchEmpty) R.string.library_no_search_results_title
                        else R.string.library_empty_title
                    ),
                    color = KidoInk,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(
                        if (isSearchEmpty) R.string.library_no_search_results
                        else R.string.library_empty_state
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun LibraryStoryCard(
    story: LibraryStory,
    onOpen: () -> Unit,
    onHide: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val optionsDescription = stringResource(R.string.library_options_description)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(story.cover),
                    contentDescription = stringResource(
                        R.string.home_cover_description,
                        stringResource(story.title)
                    ),
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(KidoBlueLight),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(8.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = stringResource(story.title),
                        color = KidoInk,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LinearProgressIndicator(
                            progress = { story.progressPercent / 100f },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape),
                            color = if (story.isComplete) KidoBlue else KidoGreen,
                            trackColor = Color(0xFFE7E9ED)
                        )
                        Text(
                            stringResource(R.string.library_progress_percent, story.progressPercent),
                            modifier = Modifier.padding(start = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(40.dp)
                            .semantics { contentDescription = optionsDescription }
                    ) {
                        Text("⋯", color = KidoInk, style = MaterialTheme.typography.titleLarge)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.library_hide)) },
                            onClick = {
                                menuExpanded = false
                                onHide()
                            }
                        )
                    }
                }
            }
            Button(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF50A873),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 0.dp)
            ) {
                Text(
                    stringResource(
                        if (story.isComplete) R.string.library_completed
                        else R.string.continue_journey
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LibraryNavigationBar(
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
            selected = false,
            onClick = onHome,
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_home),
                    contentDescription = stringResource(R.string.nav_home_label),
                    modifier = Modifier.size(24.dp),
                    tint = Color.Unspecified
                )
            },
            label = { Text(stringResource(R.string.nav_home_label)) },
            colors = colors
        )
        NavigationBarItem(
            selected = true,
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
            colors = colors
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

@Preview(showBackground = true)
@Composable
private fun LibraryScreenPreview() {
    KidoQuestTheme {
        LibraryScreen(
            onHome = {},
            onOpenStory = {},
            onAchievements = {},
            onProfile = {}
        )
    }
}
