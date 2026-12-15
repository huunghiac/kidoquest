package com.example.kidoquest.story

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars

class StoryIdeasActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureKidoSystemBars()
        val userId = AuthSessionStore(this).read()?.userId ?: "guest"
        val prefs = getSharedPreferences("story_idea_favorites", MODE_PRIVATE)
        val favoriteKey = "user_$userId"
        setContent {
            KidoQuestTheme {
                var favorites by remember { mutableStateOf(prefs.getStringSet(favoriteKey, emptySet()).orEmpty()) }
                StoryIdeasScreen(
                    favorites = favorites,
                    onBack = ::finish,
                    onToggleFavorite = { id ->
                        val updated = favorites.toMutableSet()
                        if (!updated.add(id)) updated.remove(id)
                        favorites = updated
                        prefs.edit().putStringSet(favoriteKey, favorites.toSet()).apply()
                    },
                    onSelect = { idea ->
                        startActivity(Intent(this, CreateStoryActivity::class.java).putExtra(CreateStoryActivity.EXTRA_STORY_IDEA_ID, idea.id))
                        finish()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StoryIdeasScreen(
    favorites: Set<String>, onBack: () -> Unit, onToggleFavorite: (String) -> Unit, onSelect: (StoryIdea) -> Unit,
    initialQuery: String = "",
) {
    var query by remember { mutableStateOf(initialQuery) }
    var theme by remember { mutableStateOf("all") }
    var onlyFavorites by remember { mutableStateOf(false) }
    val ideas = StoryIdeas.all.filter { idea ->
        (theme == "all" || idea.themeId == theme) && (!onlyFavorites || idea.id in favorites) &&
            (query.isBlank() || "${idea.title} ${idea.premise}".contains(query.trim(), ignoreCase = true))
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(title = { Text("Ý tưởng truyện") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Text("Chọn một hạt giống để AI phát triển thành truyện riêng của bạn.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Tìm ý tưởng") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                listOf("all" to "Tất cả", "forest" to "Rừng", "fantasy" to "Kỳ ảo", "galaxy" to "Vũ trụ").forEach { (id, label) ->
                    FilterChip(selected = theme == id, onClick = { theme = id }, label = { Text(label) })
                }
            }
            FilterChip(selected = onlyFavorites, onClick = { onlyFavorites = !onlyFavorites }, label = { Text("Chỉ yêu thích") })
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ideas, key = { it.id }) { idea ->
                    Card(onClick = { onSelect(idea) }) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(painterResource(idea.coverRes), contentDescription = null, modifier = Modifier.size(76.dp))
                            Column(Modifier.weight(1f)) {
                                Text(idea.title, style = MaterialTheme.typography.titleMedium)
                                Text(idea.premise, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onSelect(idea) }) { Text("Dùng ý tưởng") }
                            }
                            IconButton(onClick = { onToggleFavorite(idea.id) }) {
                                Icon(if (idea.id in favorites) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = if (idea.id in favorites) "Bỏ yêu thích" else "Yêu thích")
                            }
                        }
                    }
                }
                if (ideas.isEmpty()) item { Text("Chưa có ý tưởng phù hợp.", Modifier.padding(12.dp)) }
            }
        }
    }
}

@Preview(name = "Danh sách ý tưởng", showBackground = true, heightDp = 820)
@Composable
private fun StoryIdeasScreenPreview() {
    KidoQuestTheme {
        StoryIdeasScreen(
            favorites = setOf("forest_glow_seed", "galaxy_rover"),
            onBack = {},
            onToggleFavorite = {},
            onSelect = {},
        )
    }
}

@Preview(name = "Ý tưởng không có kết quả", showBackground = true, heightDp = 820)
@Composable
private fun StoryIdeasEmptyPreview() {
    KidoQuestTheme {
        StoryIdeasScreen(
            favorites = emptySet(),
            onBack = {},
            onToggleFavorite = {},
            onSelect = {},
            initialQuery = "không có ý tưởng phù hợp",
        )
    }
}
