package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.data.model.UserSettings
import com.example.ui.AppStrings
import com.example.ui.LexiUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SpeakButtonRow
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: LexiUiState,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onExportFullBackup: suspend () -> String,
    onRestoreBackup: (rawJson: String, replaceExisting: Boolean) -> Unit,
    onResetProgress: () -> Unit,
    onResetApp: () -> Unit,
    onSpeakSample: (String, Boolean) -> Unit,
    onToast: (String) -> Unit
) {
    val s = state.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showResetProgressConfirm by remember { mutableStateOf(false) }
    var showResetAppConfirm by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    var learningStepsInput by remember(s.learningStepsMinutes) { mutableStateOf(s.learningStepsMinutes) }
    var maxReviewsInput by remember(s.maxReviewsPerDay) {
        mutableStateOf(if (s.maxReviewsPerDay <= 0) "" else s.maxReviewsPerDay.toString())
    }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportFullBackup()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray())
                }
                onToast("Full library backup saved")
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                pendingRestoreJson = content
            } else {
                onToast("Could not read backup file")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(AppStrings.label(s.language, "settings_title"), style = MaterialTheme.typography.headlineLarge)
            }

            // Appearance & Language
            item {
                SettingsSectionCard("Appearance & Language") {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = s.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.name.lowercase().replaceFirstChar { c -> c.uppercase() }) },
                                modifier = Modifier.testTag("theme_${mode.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Interface Language", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = s.language == lang,
                                onClick = { onUpdateSettings { it.copy(language = lang) } },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sound & Pronunciation", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = s.soundEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(soundEnabled = v) } }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Animations", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = s.animationsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(animationsEnabled = v) } }
                        )
                    }
                }
            }

            // Learning & Spaced Repetition
            item {
                SettingsSectionCard("Daily Goal & Spaced Repetition (SM-2)") {
                    Text("Daily Word Goal", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(10, 20, 30, 50, 100).forEach { goal ->
                            FilterChip(
                                selected = s.dailyGoal == goal,
                                onClick = {
                                    onUpdateSettings { it.copy(dailyGoal = goal, newCardsPerDay = goal) }
                                },
                                label = { Text("$goal words") }
                            )
                        }
                    }

                    Text("New Cards per Day (${s.newCardsPerDay})", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(10, 20, 30, 50, 100).forEach { n ->
                            FilterChip(
                                selected = s.newCardsPerDay == n,
                                onClick = { onUpdateSettings { it.copy(newCardsPerDay = n) } },
                                label = { Text("$n") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = maxReviewsInput,
                        onValueChange = { txt ->
                            maxReviewsInput = txt.filter { it.isDigit() }
                            val num = maxReviewsInput.toIntOrNull() ?: 0
                            onUpdateSettings { it.copy(maxReviewsPerDay = num) }
                        },
                        label = { Text("Max Reviews / Day (blank = Unlimited)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = learningStepsInput,
                        onValueChange = { txt ->
                            learningStepsInput = txt
                            onUpdateSettings { it.copy(learningStepsMinutes = txt) }
                        },
                        label = { Text("Learning Steps in minutes (e.g. 1,10)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Initial / Easy Intervals", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { d ->
                            FilterChip(
                                selected = s.initialIntervalDays == d,
                                onClick = { onUpdateSettings { it.copy(initialIntervalDays = d) } },
                                label = { Text("Good: ${d}d") }
                            )
                        }
                        listOf(4, 5, 7).forEach { d ->
                            FilterChip(
                                selected = s.easyIntervalDays == d,
                                onClick = { onUpdateSettings { it.copy(easyIntervalDays = d) } },
                                label = { Text("Easy: ${d}d") }
                            )
                        }
                    }
                }
            }

            // Pronunciation & Voice
            item {
                SettingsSectionCard("Pronunciation (Offline Text-to-Speech)") {
                    Text("Speed", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.65f to "Slow", 1.0f to "Normal", 1.2f to "Fast").forEach { (spd, lbl) ->
                            FilterChip(
                                selected = s.ttsSpeed == spd,
                                onClick = { onUpdateSettings { it.copy(ttsSpeed = spd) } },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    if (state.ttsState.availableEnglishVoices.isNotEmpty()) {
                        Text("English Voices (${state.ttsState.availableEnglishVoices.size})", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.ttsState.availableEnglishVoices.take(8).forEach { voice ->
                                FilterChip(
                                    selected = s.ttsVoiceName == voice,
                                    onClick = { onUpdateSettings { it.copy(ttsVoiceName = voice) } },
                                    label = { Text(voice.take(18)) }
                                )
                            }
                        }
                    }
                    OutlinedButton(onClick = { onSpeakSample("Nevertheless, practice builds mastery.", false) }) {
                        Text("Test Voice Pronunciation")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-Speak Flashcards in Study", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = s.autoSpeakInStudy,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(autoSpeakInStudy = v) } },
                            modifier = Modifier.testTag("settings_autospeak_switch")
                        )
                    }
                }
            }

            // Backup, Restore & Data Management
            item {
                SettingsSectionCard("Backup, Restore & Data") {
                    Text(
                        text = "All vocabulary sets, SRS schedules, and statistics are stored locally offline. Create a JSON backup anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { backupLauncher.launch("leximaster_backup.json") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_backup_btn")
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Full Backup (JSON)")
                    }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_restore_btn")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore From Backup File")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showResetProgressConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_reset_progress_btn")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reset Learning Progress")
                    }
                    Button(
                        onClick = { showResetAppConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_reset_app_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reset Entire Application")
                    }
                }
            }
        }
    }

    pendingRestoreJson?.let { rawJson ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("Restore Backup") },
            text = { Text("Merge backup items into your current library, or replace everything with the backup?") },
            confirmButton = {
                Button(onClick = {
                    onRestoreBackup(rawJson, false)
                    pendingRestoreJson = null
                }) { Text("Merge") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { pendingRestoreJson = null }) { Text("Cancel") }
                    TextButton(onClick = {
                        onRestoreBackup(rawJson, true)
                        pendingRestoreJson = null
                    }) { Text("Replace All", color = MaterialTheme.colorScheme.error) }
                }
            }
        )
    }

    if (showResetProgressConfirm) {
        AlertDialog(
            onDismissRequest = { showResetProgressConfirm = false },
            title = { Text("Reset Learning Progress?") },
            text = { Text("This resets all SRS intervals, review history, and streaks back to zero while keeping your vocabulary sets.") },
            confirmButton = {
                Button(onClick = {
                    onResetProgress()
                    showResetProgressConfirm = false
                }) { Text("Reset Progress") }
            },
            dismissButton = {
                TextButton(onClick = { showResetProgressConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetAppConfirm) {
        AlertDialog(
            onDismissRequest = { showResetAppConfirm = false },
            title = { Text("Reset Entire Application?") },
            text = { Text("This deletes all custom sets, cards, folders, and logs and restores factory sample sets. This cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onResetApp()
                        showResetAppConfirm = false
                    }
                ) { Text("Reset App") }
            },
            dismissButton = {
                TextButton(onClick = { showResetAppConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    state: LexiUiState,
    onBack: () -> Unit,
    onOpenSet: (String) -> Unit,
    onSpeak: (String, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    val setMap = remember(state.sets) { state.sets.associateBy { it.id } }

    val matchingSets = remember(state.sets, query) {
        if (query.isBlank()) emptyList()
        else state.sets.filter {
            it.title.contains(query, true) ||
                it.category.contains(query, true) ||
                it.tags.any { tag -> tag.contains(query, true) }
        }
    }

    val matchingCards = remember(state.cards, query) {
        if (query.isBlank()) emptyList()
        else state.cards.filter {
            it.word.contains(query, true) ||
                it.translation.contains(query, true) ||
                it.definition.contains(query, true) ||
                it.example.contains(query, true) ||
                it.tags.any { tag -> tag.contains(query, true) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Global Search") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search words, translations, definitions, examples, sets, tags...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_search_input")
                    )
                }

                if (query.isBlank()) {
                    item {
                        EmptyStateView(
                            title = "Search your entire LexiMaster library",
                            subtitle = "Instantly find any English word, Uzbek translation, example sentence, tag, or set.",
                            showIllustration = false
                        )
                    }
                } else if (matchingSets.isEmpty() && matchingCards.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "No results for \"$query\"",
                            subtitle = "Try another keyword, tag, or Uzbek translation.",
                            showIllustration = false
                        )
                    }
                } else {
                    if (matchingSets.isNotEmpty()) {
                        item {
                            Text("Matching Sets (${matchingSets.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(matchingSets, key = { "s_${it.id}" }) { set ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenSet(set.id) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(set.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${set.category} • ${set.tags.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (matchingCards.isNotEmpty()) {
                        item {
                            Text("Matching Words (${matchingCards.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(matchingCards, key = { "c_${it.id}" }) { card ->
                            val parentTitle = setMap[card.setId]?.title ?: "Set"
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenSet(card.setId) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = card.word,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = parentTitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = card.translation,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (card.example.isNotBlank()) {
                                            Text(
                                                text = card.example,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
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
