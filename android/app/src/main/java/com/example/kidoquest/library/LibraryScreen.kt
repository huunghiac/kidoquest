package com.example.kidoquest.library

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoPageBrush
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.story.StoryPlaybackMiniPlayer
import com.example.kidoquest.ui.KidoBottomNavBar
import com.example.kidoquest.ui.KidoNavTab
import com.example.kidoquest.ui.StoryCoverArtwork

@Composable
fun LibraryScreen(
    onHome: () -> Unit,
    onOpenStory: (String) -> Unit,
    onProfile: () -> Unit,
    stories: List<LibraryStory>? = null,
    isLoading: Boolean = false,
    loadError: String? = null,
    archived: Boolean = false,
    onSetArchived: (String) -> Unit = {},
    onLoadMore: (() -> Unit)? = null,
    onReload: () -> Unit = {},
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val displayStories = stories ?: sampleLibraryStories()
    var searchText by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("all") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val searchQuery = searchText.trim()
    val visibleStories = displayStories.filter { story ->
        val themeLabel = when (story.themeId) { "forest" -> "rừng"; "fantasy" -> "kỳ ảo"; "galaxy" -> "vũ trụ"; else -> "" }
        val goalLabel = when (story.goalId) {
            "help" -> "giúp đỡ bạn bè"
            "sharing" -> "sẻ chia"
            "honesty" -> "trung thực"
            "ask_help" -> "nhờ giúp đỡ"
            else -> ""
        }
        val filterMatches = when {
            selectedFilter == "all" -> true
            selectedFilter.startsWith("theme:") -> story.themeId == selectedFilter.removePrefix("theme:")
            selectedFilter.startsWith("goal:") -> story.goalId == selectedFilter.removePrefix("goal:")
            selectedFilter.startsWith("custom:") -> {
                val value = selectedFilter.removePrefix("custom:")
                story.customTheme.equals(value, ignoreCase = true) || story.customGoal.equals(value, ignoreCase = true)
            }
            else -> true
        }
        filterMatches &&
            (!favoritesOnly || story.id in favoriteIds) &&
            (searchQuery.isBlank() || "${story.title} $themeLabel $goalLabel ${story.customTheme.orEmpty()} ${story.customGoal.orEmpty()}"
                .contains(searchQuery, ignoreCase = true))
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column {
                StoryPlaybackMiniPlayer()
                KidoBottomNavBar(
                    selected = KidoNavTab.LIBRARY,
                    onHome = onHome,
                    onLibrary = {},
                    onProfile = onProfile
                )
            }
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
            TextButton(
                onClick = { favoritesOnly = !favoritesOnly },
                enabled = !isLoading,
                modifier = Modifier.align(Alignment.Start).padding(horizontal = 14.dp),
            ) {
                Icon(
                    imageVector = if (favoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = if (favoritesOnly) MaterialTheme.colorScheme.error else KidoGreen,
                )
                Spacer(Modifier.width(6.dp))
                Text(if (favoritesOnly) "Yêu thích" else "Yêu thích")
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val builtInFilters = listOf(
                    "all" to "Tất cả",
                    "theme:forest" to "Rừng",
                    "theme:fantasy" to "Kỳ ảo",
                    "theme:galaxy" to "Vũ trụ",
                    "goal:help" to "Giúp đỡ bạn bè",
                    "goal:sharing" to "Sẻ chia",
                    "goal:honesty" to "Trung thực",
                    "goal:ask_help" to "Nhờ giúp đỡ",
                )
                val customFilters = displayStories
                    .flatMap { listOfNotNull(it.customTheme, it.customGoal) }
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .distinctBy { it.lowercase() }
                    .map { "custom:${it.lowercase()}" to it }
                val filters = builtInFilters + customFilters
                filters.forEach { (id, label) ->
                    FilterChip(selected = selectedFilter == id, onClick = { selectedFilter = id }, label = { Text(label) })
                }
            }
            loadError?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = onReload, modifier = Modifier.padding(horizontal = 14.dp)) {
                    Text("Tải lại")
                }
            }
            if (isLoading && displayStories.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(color = KidoGreen)
                }
            } else if (visibleStories.isEmpty() &&
                (onLoadMore == null || (favoritesOnly && favoriteIds.isEmpty()))
            ) {
                LibraryEmptyState(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    isSearchEmpty = searchQuery.isNotEmpty(),
                    archived = archived,
                    favoritesEmpty = favoritesOnly && favoriteIds.isEmpty() && searchQuery.isBlank(),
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
                            onOpen = { onOpenStory(story.id) },
                            archived = archived,
                            onSetArchived = { onSetArchived(story.id) },
                            isFavorite = story.id in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(story.id) },
                        )
                    }
                    if (onLoadMore != null) {
                        item {
                            TextButton(onClick = onLoadMore, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                                Text(if (isLoading) "Đang tải…" else "Tải thêm hành trình")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sampleLibraryStories(): List<LibraryStory> = listOf(
    LibraryStory(
        "sample-1",
        "Hành trình của Rùa con",
        "forest",
        coverRes = R.drawable.cover_turtle_journey,
    ),
    LibraryStory("sample-2", "Cuộc phiêu lưu của Sóc", "forest"),
    LibraryStory("sample-3", "Vương quốc kẹo ngọt", "fantasy"),
)

@Composable
private fun LibraryHeader(
    searchText: String,
    onSearchTextChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                KidoPageBrush()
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
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                stringResource(R.string.library_title_for_child),
                color = MaterialTheme.colorScheme.onSurface,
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
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            shape = RoundedCornerShape(15.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.outline,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                cursorColor = KidoBlue
            )
        )
    }
}

@Composable
private fun LibraryEmptyState(
    modifier: Modifier,
    isSearchEmpty: Boolean,
    archived: Boolean = false,
    favoritesEmpty: Boolean = false,
) {
    Box(modifier.padding(20.dp), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                    if (favoritesEmpty) "Chưa có truyện yêu thích" else if (archived && !isSearchEmpty) "Chưa có hành trình đã ẩn" else stringResource(
                        if (isSearchEmpty) R.string.library_no_search_results_title
                        else R.string.library_empty_title
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (!archived || isSearchEmpty || favoritesEmpty) Text(
                    if (favoritesEmpty) "Chạm biểu tượng trái tim trên một hành trình để lưu truyện yêu thích trên thiết bị này." else stringResource(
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
    archived: Boolean,
    onSetArchived: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val optionsDescription = stringResource(R.string.library_options_description)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                StoryCoverArtwork(
                    themeId = story.themeId,
                    goalId = story.goalId,
                    contentDescription = stringResource(
                        R.string.home_cover_description,
                        story.title
                    ),
                    modifier = Modifier.size(56.dp),
                    title = story.title,
                    overrideCoverRes = story.coverRes,
                )
                Spacer(Modifier.width(8.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = story.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(R.string.library_saved_session),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavorite) "Bỏ khỏi yêu thích" else "Thêm vào yêu thích",
                        tint = KidoGreen,
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = optionsDescription }
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (archived) "Hiện lại" else stringResource(R.string.library_hide)) },
                            onClick = {
                                menuExpanded = false
                                onSetArchived()
                            }
                        )
                    }
                }
            }
            Button(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KidoGreen,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 0.dp)
            ) {
                Text(
                    stringResource(R.string.library_resume),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
internal fun LibraryScreenPreview() {
    KidoQuestTheme {
        LibraryScreen(
            onHome = {},
            onOpenStory = { _ -> },
            onProfile = {},
            onLoadMore = {},
        )
    }
}

@Preview(name = "Thư viện rỗng", showBackground = true)
@Composable
private fun LibraryEmptyPreview() {
    KidoQuestTheme {
        LibraryEmptyState(
            modifier = Modifier.fillMaxSize(),
            isSearchEmpty = false
        )
    }
}

@Preview(name = "Tìm kiếm không có kết quả (1.5x)", showBackground = true, fontScale = 1.5f)
@Composable
private fun LibrarySearchEmptyPreview() {
    KidoQuestTheme {
        LibraryEmptyState(
            modifier = Modifier.fillMaxSize(),
            isSearchEmpty = true
        )
    }
}
