package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.AppStrings
import com.example.ui.LexiUiState
import com.example.ui.components.MasteryDistributionBar
import com.example.ui.components.MonthlyActivityChart
import com.example.ui.components.SpeakButtonRow
import com.example.ui.components.StatMetricCard
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.LocalSemanticColors
import java.util.Locale

@Composable
fun StatisticsScreen(
    state: LexiUiState,
    onOpenSet: (String) -> Unit = {},
    onSpeak: (String, Boolean) -> Unit = { _, _ -> }
) {
    val stats = state.stats
    val semantic = LocalSemanticColors.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = AppStrings.label(state.settings.language, "stats_title"),
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "Local offline analytics across all study modes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Insights Banner
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Learning Insights", style = MaterialTheme.typography.titleMedium)
                        }
                        stats.insights.forEach { line ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Metrics grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            title = "Total Words",
                            value = "${stats.totalWords}",
                            subtitle = "${stats.newWordsAvailable} new remaining",
                            icon = Icons.Rounded.AutoGraph,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Mastered",
                            value = "${stats.masteredWords}",
                            subtitle = "${stats.learningWords} in learning",
                            icon = Icons.Rounded.CheckCircle,
                            accentColor = semantic.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            title = "Difficult Words",
                            value = "${stats.difficultWords}",
                            subtitle = "Lapses or low ease",
                            icon = Icons.Rounded.Warning,
                            accentColor = semantic.warning,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Reviews Done",
                            value = "${stats.totalReviewsCompleted}",
                            subtitle = "All modes combined",
                            icon = Icons.Rounded.Psychology,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            title = "Daily Streak",
                            value = "${stats.dailyStreak}d",
                            subtitle = "Longest: ${stats.longestStreak}d",
                            icon = Icons.Rounded.LocalFireDepartment,
                            accentColor = semantic.warning,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Retention Rate",
                            value = "${stats.retentionRatePercent}%",
                            subtitle = "Accuracy: ${stats.accuracyPercent}%",
                            icon = Icons.Rounded.EmojiEvents,
                            accentColor = semantic.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            title = "Avg Response",
                            value = if (stats.avgResponseSeconds > 0) String.format(Locale.US, "%.1fs", stats.avgResponseSeconds) else "—",
                            subtitle = "Per flashcard",
                            icon = Icons.Rounded.Speed,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Upcoming Due",
                            value = "${stats.dueTomorrowCount}",
                            subtitle = "${stats.dueThisWeekCount} due this week",
                            icon = Icons.Rounded.Schedule,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Mastery Progress Bar
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Vocabulary Mastery Progress", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        MasteryDistributionBar(
                            mastered = stats.masteredWords,
                            learning = stats.learningWords,
                            newCount = stats.newWordsAvailable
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
                        Text("Weekly Activity (Last 7 Days)", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        WeeklyBarChart(points = stats.weeklyActivity)
                    }
                }
            }

            // Monthly Activity Chart
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Monthly Activity (Last 30 Days)", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        MonthlyActivityChart(points = stats.monthlyActivity)
                    }
                }
            }

            // Performance by Mode
            val activeModes = stats.modeBreakdown.entries.filter { it.value.first > 0 }
            if (activeModes.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Performance by Mode", style = MaterialTheme.typography.titleLarge)
                            activeModes.forEach { (mode, counts) ->
                                val total = counts.first.coerceAtLeast(1)
                                val correct = counts.second
                                val pct = (correct * 100) / total
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "$pct% ($correct / $total)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { correct.toFloat() / total.toFloat() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Weakest Words
            if (stats.weakestCards.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Weakest Words to Review", style = MaterialTheme.typography.titleLarge)
                            stats.weakestCards.forEach { card ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenSet(card.setId) },
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${card.word} — ${card.translation}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Lapses: ${card.lapses} • Ease: ${String.format(Locale.US, "%.2f", card.easeFactor)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = semantic.warning
                                            )
                                        }
                                        SpeakButtonRow(
                                            onSpeakNormal = { onSpeak(card.word, false) },
                                            onSpeakSlow = { onSpeak(card.word, true) },
                                            compact = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
