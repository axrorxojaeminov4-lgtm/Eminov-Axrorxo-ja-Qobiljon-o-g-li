package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CardStatus
import com.example.ui.AppStrings
import com.example.ui.LexiUiState
import com.example.ui.components.SetSummaryCard
import com.example.ui.components.SpeakButtonRow
import com.example.ui.components.StatMetricCard
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.LocalSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: LexiUiState,
    onNavigate: (String) -> Unit,
    onOpenSet: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onSelectDailyGoal: (Int) -> Unit,
    onToggleFavoriteSet: (String) -> Unit,
    onStartStudyWithSet: (String?) -> Unit,
    onSpeak: (String, Boolean) -> Unit = { _, _ -> }
) {
    val stats = state.stats
    val lang = state.settings.language
    val semantic = LocalSemanticColors.current
    val goal = state.settings.dailyGoal.coerceAtLeast(1)
    val goalProgress = (stats.todayStudiedCount.toFloat() / goal.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Greeting + Streak + Search trigger
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AppStrings.greeting(lang),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "LexiMaster • Learn words. Remember forever.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = semantic.warningContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Daily streak",
                                tint = semantic.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${stats.dailyStreak}d",
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.warning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSearch)
                        .testTag("dashboard_search_bar"),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = AppStrings.label(lang, "search_hint"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Daily Goal Progress Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Today's goal: $goal words",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = AppStrings.motivationalMessage(lang, stats.todayStudiedCount, goal),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${stats.todayStudiedCount} / $goal",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { goalProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = if (goalProgress >= 1f) semantic.success else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Goal:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf(10, 20, 30, 50, 100).forEach { opt ->
                                FilterChip(
                                    selected = state.settings.dailyGoal == opt,
                                    onClick = { onSelectDailyGoal(opt) },
                                    label = { Text("$opt") },
                                    modifier = Modifier.testTag("dashboard_goal_$opt")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onStartStudyWithSet(null) },
                                modifier = Modifier.testTag("btn_continue_studying")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(AppStrings.label(lang, "continue_study"))
                            }
                            OutlinedButton(
                                onClick = { onStartStudyWithSet(null) },
                                modifier = Modifier.testTag("btn_review_due")
                            ) {
                                Text("${AppStrings.label(lang, "review_due")} (${stats.dueForReviewCount})")
                            }
                            OutlinedButton(
                                onClick = { onNavigate("learn") },
                                modifier = Modifier.testTag("btn_learn_new")
                            ) {
                                Text("${AppStrings.label(lang, "learn_new")} (${stats.newWordsAvailable})")
                            }
                            if (stats.difficultWords > 0) {
                                OutlinedButton(
                                    onClick = { onStartStudyWithSet(null) },
                                    modifier = Modifier.testTag("btn_practice_difficult")
                                ) {
                                    Text("${AppStrings.label(lang, "practice_difficult")} (${stats.difficultWords})")
                                }
                            }
                        }
                    }
                }
            }

            // Word of the Day
            stats.wordOfTheDay?.let { wotd ->
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onOpenSet(wotd.setId) }
                            .testTag("dashboard_word_of_day"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = AppStrings.label(lang, "word_of_day"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                SpeakButtonRow(
                                    onSpeakNormal = { onSpeak(wotd.word, false) },
                                    onSpeakSlow = { onSpeak(wotd.word, true) },
                                    compact = true
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = wotd.word,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (wotd.partOfSpeech.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = wotd.partOfSpeech,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (wotd.pronunciation.isNotBlank()) {
                                Text(
                                    text = wotd.pronunciation,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = wotd.translation,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (wotd.example.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "\"${wotd.example}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 2x2 Key Metrics
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            title = AppStrings.label(lang, "total_learned"),
                            value = "${stats.masteredWords + stats.learningWords}",
                            subtitle = "${stats.masteredWords} mastered",
                            icon = Icons.Rounded.CheckCircle,
                            accentColor = semantic.success,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = AppStrings.label(lang, "due_review"),
                            value = "${stats.dueForReviewCount}",
                            subtitle = "SRS queue ready",
                            icon = Icons.Rounded.Schedule,
                            accentColor = semantic.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            title = AppStrings.label(lang, "new_words"),
                            value = "${stats.newWordsAvailable}",
                            subtitle = "Across ${state.sets.size} sets",
                            icon = Icons.Rounded.AutoAwesome,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = AppStrings.label(lang, "accuracy"),
                            value = "${stats.accuracyPercent}%",
                            subtitle = "${stats.totalReviewsCompleted} reviews",
                            icon = Icons.Rounded.School,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions (Study, Learn, Test, Match, Writing)
            item {
                Text(
                    text = AppStrings.label(lang, "practice_modes"),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val actions = listOf(
                        Triple("Study", "Flashcards + SRS", Icons.Rounded.Style to "study"),
                        Triple("Learn", "Adaptive Recall", Icons.Rounded.Psychology to "learn"),
                        Triple("Test", "Custom Quiz", Icons.Rounded.Quiz to "test"),
                        Triple("Match", "Speed Pairs", Icons.Rounded.Extension to "match"),
                        Triple("Writing", "Spell & Recall", Icons.Rounded.EditNote to "writing")
                    )
                    items(actions) { (title, sub, iconRoute) ->
                        QuickActionCard(
                            title = title,
                            subtitle = sub,
                            icon = iconRoute.first,
                            onClick = { onNavigate(iconRoute.second) },
                            tag = "quick_action_${iconRoute.second}"
                        )
                    }
                }
            }

            // Weekly Activity Chart
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = AppStrings.label(lang, "weekly_activity"),
                                style = MaterialTheme.typography.titleLarge
                            )
                            TextButton(onClick = { onNavigate("statistics") }) {
                                Text(AppStrings.label(lang, "full_stats"))
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        WeeklyBarChart(points = stats.weeklyActivity)
                    }
                }
            }

            // Recently Studied Sets
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppStrings.label(lang, "recent_sets"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = { onNavigate("sets") }) {
                        Text(AppStrings.label(lang, "all_sets"))
                    }
                }
            }

            val recentSets = state.sets.take(4)
            items(recentSets, key = { it.id }) { set ->
                val setCards = state.cards.filter { it.setId == set.id }
                val now = System.currentTimeMillis()
                SetSummaryCard(
                    set = set,
                    cardCount = setCards.size,
                    dueCount = setCards.count { it.status != CardStatus.NEW && it.nextReviewAt <= now },
                    masteredCount = setCards.count { it.status == CardStatus.MASTERED },
                    onClick = { onOpenSet(set.id) },
                    onToggleFavorite = { onToggleFavoriteSet(set.id) }
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    Card(
        modifier = Modifier
            .width(134.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
