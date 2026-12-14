package com.example.kidoquest.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoFantasy
import com.example.kidoquest.theme.KidoFantasyLight
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoNavUnselected
import java.text.Normalizer
import java.util.Locale

data class StoryThemeVisual(
    val id: String,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val coverRes: Int,
    val accent: Color,
    val softContainer: Color,
    val scrimBottom: Color,
)

fun storyThemeVisual(themeId: String?): StoryThemeVisual = when (themeId) {
    "fantasy" -> StoryThemeVisual(
        id = "fantasy",
        labelRes = R.string.topic_fantasy,
        coverRes = R.drawable.cover_candy_kingdom,
        accent = KidoFantasy,
        softContainer = KidoFantasyLight,
        scrimBottom = Color(0xCC3B2047),
    )
    "galaxy" -> StoryThemeVisual(
        id = "galaxy",
        labelRes = R.string.topic_galaxy,
        coverRes = R.drawable.topic_space,
        accent = KidoBlueDark,
        softContainer = KidoBlueLight,
        scrimBottom = Color(0xCC13273B),
    )
    "forest" -> StoryThemeVisual(
        id = "forest",
        labelRes = R.string.topic_forest,
        coverRes = R.drawable.cover_squirrel_adventure,
        accent = KidoGreen,
        softContainer = KidoGreenLight,
        scrimBottom = Color(0xCC183A28),
    )
    else -> StoryThemeVisual(
        id = "sample",
        labelRes = R.string.topic_adventure,
        coverRes = R.drawable.cover_turtle_journey,
        accent = KidoBlue,
        softContainer = KidoBlueLight,
        scrimBottom = Color(0xCC172A3A),
    )
}

@DrawableRes
fun storyCoverResource(
    themeId: String?,
    title: String?,
    @DrawableRes fallbackCoverRes: Int? = null,
): Int {
    val normalized = Normalizer.normalize(title.orEmpty().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace("\\p{M}+".toRegex(), "")
    fun hasAnyPhrase(vararg phrases: String): Boolean = phrases.any { phrase ->
        Regex("(?<![a-z0-9])${Regex.escape(phrase)}(?![a-z0-9])").containsMatchIn(normalized)
    }

    val titleMatches = buildList {
        if (hasAnyPhrase("rua", "turtle")) add(R.drawable.cover_turtle_journey)
        if (hasAnyPhrase("keo", "rong", "long dai", "phep thuat", "co tich", "ky thu", "vuong quoc")) {
            add(R.drawable.cover_candy_kingdom)
        }
        if (hasAnyPhrase("ngan ha", "vu tru", "hanh tinh", "phi hanh gia", "khong gian")) {
            add(R.drawable.topic_space)
        }
        if (hasAnyPhrase("rung", "soc", "nhim", "hat de", "duong mon")) {
            add(R.drawable.cover_squirrel_adventure)
        }
    }
    return titleMatches.singleOrNull() ?: fallbackCoverRes ?: storyThemeVisual(themeId).coverRes
}

@Composable
fun StoryCoverCard(
    title: String,
    subtitle: String,
    themeId: String?,
    badgeText: String,
    modifier: Modifier = Modifier,
    @DrawableRes overrideCoverRes: Int? = null,
    goalId: String? = "help",
) {
    val visual = storyThemeVisual(themeId)
    Card(
        modifier = modifier.aspectRatio(0.78f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoryCoverArtwork(
                themeId = themeId,
                goalId = goalId,
                contentDescription = stringResource(R.string.home_cover_description, title),
                modifier = Modifier.fillMaxSize(),
                title = title,
                overrideCoverRes = overrideCoverRes,
            )
            // Subtle book-spine depth on the left edge
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(10.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent),
                        ),
                    ),
            )
            // Scrim for readable typography over any illustration
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.56f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, visual.scrimBottom),
                        ),
                    ),
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.94f),
            ) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    color = visual.accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Locally composes a story cover from bundled topic art and a goal illustration. */
@Composable
fun StoryCoverArtwork(
    themeId: String?,
    goalId: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
    @DrawableRes overrideCoverRes: Int? = null,
) {
    val visual = storyThemeVisual(themeId)
    val coverRes = storyCoverResource(themeId, title, overrideCoverRes)
    val goalRes = when (goalId) {
        "sharing" -> R.drawable.goal_sharing
        "honesty" -> R.drawable.goal_honesty
        "ask_help" -> R.drawable.goal_ask_help
        "courage" -> R.drawable.goal_admit_mistake
        "help", null, "" -> R.drawable.goal_help_friends
        else -> R.drawable.goal_help_friends
    }
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(visual.softContainer),
    ) {
        // Keep the goal art and topic art in separate panes so neither obscures the other.
        if (maxWidth >= maxHeight) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Image(
                    painter = painterResource(goalRes),
                    contentDescription = null,
                    modifier = Modifier.weight(0.9f).fillMaxHeight().clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
                Image(
                    painter = painterResource(coverRes),
                    contentDescription = contentDescription,
                    modifier = Modifier.weight(1.1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Image(
                    painter = painterResource(goalRes),
                    contentDescription = null,
                    modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
                Image(
                    painter = painterResource(coverRes),
                    contentDescription = contentDescription,
                    modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

@Composable
fun StorySceneBanner(
    title: String,
    themeId: String?,
    progressLabel: String,
    goalLabel: String,
    modifier: Modifier = Modifier,
    @DrawableRes overrideCoverRes: Int? = null,
    goalId: String? = "help",
) {
    val visual = storyThemeVisual(themeId)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(MaterialTheme.shapes.large)
            .background(visual.softContainer),
    ) {
        StoryCoverArtwork(
            themeId = themeId,
            goalId = goalId,
            contentDescription = stringResource(R.string.home_cover_description, title),
            modifier = Modifier.fillMaxSize(),
            title = title,
            overrideCoverRes = overrideCoverRes,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, visual.scrimBottom),
                    ),
                ),
        )
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.94f),
        ) {
            Text(
                text = "${stringResource(visual.labelRes)} · $goalLabel",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                color = visual.accent,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            ) {
                Text(
                    text = progressLabel,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

enum class KidoNavTab { HOME, LIBRARY, PROFILE }

@Composable
fun KidoBottomNavBar(
    selected: KidoNavTab,
    onHome: () -> Unit,
    onLibrary: () -> Unit,
    onProfile: () -> Unit,
) {
    val navColors = NavigationBarItemDefaults.colors(
        selectedIconColor = KidoGreen,
        selectedTextColor = KidoGreen,
        indicatorColor = MaterialTheme.colorScheme.tertiaryContainer,
        unselectedIconColor = KidoNavUnselected,
        unselectedTextColor = KidoNavUnselected,
    )
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        NavigationBarItem(
            selected = selected == KidoNavTab.HOME,
            onClick = onHome,
            alwaysShowLabel = true,
            icon = {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = stringResource(R.string.nav_home_label),
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            label = {
                Text(
                    text = stringResource(R.string.nav_home_label),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = navColors,
        )
        NavigationBarItem(
            selected = selected == KidoNavTab.LIBRARY,
            onClick = onLibrary,
            alwaysShowLabel = true,
            icon = {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_library),
                        contentDescription = stringResource(R.string.library),
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            label = {
                Text(
                    text = stringResource(R.string.library),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = navColors,
        )
        NavigationBarItem(
            selected = selected == KidoNavTab.PROFILE,
            onClick = onProfile,
            alwaysShowLabel = true,
            icon = {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = stringResource(R.string.home_nav_profile),
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            label = {
                Text(
                    text = stringResource(R.string.home_nav_profile),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = navColors,
        )
    }
}
