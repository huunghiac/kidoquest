package com.example.kidoquest.home

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoQuestTheme

class AchievementsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                AchievementsScreen(onBack = { finish() })
            }
        }
    }
}

@Composable
private fun AchievementsScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KidoCream)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back_button))
        }
        Text(
            stringResource(R.string.achievements),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            stringResource(R.string.achievements_description),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AchievementCard(
            icon = R.string.achievement_book_icon,
            title = R.string.achievement_first_story,
            detail = R.string.achievement_first_story_detail
        )
        AchievementCard(
            icon = R.string.achievement_star_icon,
            title = R.string.achievement_daily_reader,
            detail = R.string.achievement_locked_detail
        )
        Text(
            stringResource(R.string.achievements_demo_notice),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun AchievementCard(icon: Int, title: Int, detail: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(icon),
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(KidoBlueLight)
                    .wrapContentSize(Alignment.Center),
                style = MaterialTheme.typography.headlineMedium
            )
            Column(
                modifier = Modifier.padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(detail), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AchievementsPreview() {
    KidoQuestTheme {
        AchievementsScreen(onBack = {})
    }
}
