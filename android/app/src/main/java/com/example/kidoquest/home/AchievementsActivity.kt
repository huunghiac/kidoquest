package com.example.kidoquest.home

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.auth.AuthBackdrop
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoCreamDark
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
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
    AuthBackdrop {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back_button), color = KidoBlueDark)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = KidoCream.copy(alpha = 0.97f),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            stringResource(R.string.achievements),
                            color = KidoInk,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(R.string.achievements_description),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Surface(
                        modifier = Modifier.size(76.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = KidoGreenLight,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                                tint = KidoBlue,
                            )
                        }
                    }
                }

                AchievementCard(
                    title = R.string.achievement_first_story,
                    detail = R.string.achievement_first_story_detail,
                    unlocked = true,
                )
                AchievementCard(
                    title = R.string.achievement_daily_reader,
                    detail = R.string.achievement_locked_detail,
                    unlocked = false,
                )
                Text(
                    stringResource(R.string.achievements_demo_notice),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun AchievementCard(
    title: Int,
    detail: Int,
    unlocked: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(76.dp),
                shape = RoundedCornerShape(18.dp),
                color = if (unlocked) KidoGreenLight else KidoCreamDark,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (unlocked) Icons.Default.Star else Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = if (unlocked) KidoBlueDark else KidoBlue,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (unlocked) KidoGreenLight else KidoCreamDark,
                ) {
                    Text(
                        text = stringResource(
                            if (unlocked) R.string.achievement_unlocked_status
                            else R.string.achievement_locked_status,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        color = if (unlocked) KidoBlueDark else KidoBlue,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    stringResource(title),
                    color = KidoInk,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
internal fun AchievementsPreview() {
    KidoQuestTheme {
        AchievementsScreen(onBack = {})
    }
}
