package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CardStatus
import com.example.data.model.DefaultLibraryCategories
import com.example.data.model.FolderEntity
import com.example.data.model.VocabSetEntity
import com.example.ui.LexiUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SetSummaryCard
import com.example.ui.theme.CoverColors
import com.example.ui.theme.parseHexColor

private enum class SetSortOption(val label: String) {
    RECENT("Recent"),
    NAME("Name A-Z"),
    CARDS("Most Cards"),
    DUE("Due First")
}

@Composable
fun SetsScreen(
    state: LexiUiState,
    onOpenSet: (String) -> Unit,
    onCreateSet: (String, String, String, String, List<String>, String?, String, (VocabSetEntity) -> Unit) -> Unit,
    onUpdateSet: (VocabSetEntity) -> Unit,
    onDeleteSet: (String) -> Unit,
    onDuplicateSet: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onMoveToFolder: (String, String?) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(SetSortOption.RECENT) }
    var selectedFolderFilter by remember { mutableStateOf<String?>(null) }

    var showSetEditor by remember { mutableStateOf(false) }
    var editingSet by remember { mutableStateOf<VocabSetEntity?>(null) }
    var deletingSet by remember { mutableStateOf<VocabSetEntity?>(null) }
    var movingSet by remember { mutableStateOf<VocabSetEntity?>(null) }

    val now = System.currentTimeMillis()
    val cardsBySet = remember(state.cards) { state.cards.groupBy { it.setId } }

    val filteredSets = remember(state.sets, searchQuery, favoritesOnly, sortOption, selectedFolderFilter, cardsBySet) {
        state.sets
            .filter { set ->
                val matchesQuery = searchQuery.isBlank() ||
                    set.title.contains(searchQuery, ignoreCase = true) ||
                    set.description.contains(searchQuery, ignoreCase = true) ||
                    set.category.contains(searchQuery, ignoreCase = true) ||
                    set.tags.any { it.contains(searchQuery, ignoreCase = true) }
                val matchesFav = !favoritesOnly || set.isFavorite
                val matchesFolder = selectedFolderFilter == null || set.folderId == selectedFolderFilter
                matchesQuery && matchesFav && matchesFolder
            }
            .let { list ->
                when (sortOption) {
                    SetSortOption.RECENT -> list.sortedByDescending { it.lastStudiedAt ?: it.createdAt }
                    SetSortOption.NAME -> list.sortedBy { it.title.lowercase() }
                    SetSortOption.CARDS -> list.sortedByDescending { cardsBySet[it.id]?.size ?: 0 }
                    SetSortOption.DUE -> list.sortedByDescending {
                        cardsBySet[it.id]?.count { c -> c.status != CardStatus.NEW && c.nextReviewAt <= now } ?: 0
                    }
                }
            }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSet = null
                    showSetEditor = true
                },
                modifier = Modifier.testTag("fab_create_set")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create new flashcard set")
            }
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
                    .widthIn(max = 900.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search sets, categories, or tags...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sets_search_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text("Favorites") },
                            leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("sets_filter_favorites")
                        )
                        SetSortOption.entries.forEach { opt ->
                            FilterChip(
                                selected = sortOption == opt,
                                onClick = { sortOption = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                    if (state.folders.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedFolderFilter == null,
                                onClick = { selectedFolderFilter = null },
                                label = { Text("All Folders") }
                            )
                            state.folders.forEach { folder ->
                                FilterChip(
                                    selected = selectedFolderFilter == folder.id,
                                    onClick = {
                                        selectedFolderFilter = if (selectedFolderFilter == folder.id) null else folder.id
                                    },
                                    label = { Text(folder.name) }
                                )
                            }
                        }
                    }
                }

                if (filteredSets.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "No flashcard sets found",
                            subtitle = "Create a custom English–Uzbek vocabulary set or adjust your search filters.",
                            action = {
                                Button(onClick = {
                                    editingSet = null
                                    showSetEditor = true
                                }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Create Set")
                                }
                            }
                        )
                    }
                } else {
                    items(filteredSets, key = { it.id }) { set ->
                        val setCards = cardsBySet[set.id].orEmpty()
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            SetSummaryCard(
                                set = set,
                                cardCount = setCards.size,
                                dueCount = setCards.count { it.status != CardStatus.NEW && it.nextReviewAt <= now },
                                masteredCount = setCards.count { it.status == CardStatus.MASTERED },
                                onClick = { onOpenSet(set.id) },
                                onToggleFavorite = { onToggleFavorite(set.id) }
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 44.dp)
                            ) {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.testTag("set_menu_${set.id}")
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Set options")
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit / Rename") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            editingSet = set
                                            showSetEditor = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            onDuplicateSet(set.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move to Folder") },
                                        leadingIcon = { Icon(Icons.Rounded.DriveFileMove, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            movingSet = set
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            deletingSet = set
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSetEditor) {
        val allCats = (DefaultLibraryCategories + state.settings.customCategories).distinct()
        SetEditorDialog(
            initial = editingSet,
            categories = allCats,
            folders = state.folders,
            onDismiss = { showSetEditor = false },
            onSave = { title, desc, cat, color, tags, folderId, diff ->
                val cur = editingSet
                if (cur == null) {
                    onCreateSet(title, desc, cat, color, tags, folderId, diff) { created ->
                        onOpenSet(created.id)
                    }
                } else {
                    onUpdateSet(
                        cur.copy(
                            title = title,
                            description = desc,
                            category = cat,
                            coverColorHex = color,
                            tags = tags,
                            folderId = folderId,
                            difficulty = diff
                        )
                    )
                }
                showSetEditor = false
            }
        )
    }

    deletingSet?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSet = null },
            title = { Text("Delete Set?") },
            text = { Text("Delete \"${target.title}\" and all its flashcards permanently?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteSet(target.id)
                    deletingSet = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingSet = null }) { Text("Cancel") }
            }
        )
    }

    movingSet?.let { target ->
        AlertDialog(
            onDismissRequest = { movingSet = null },
            title = { Text("Move \"${target.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = target.folderId == null,
                        onClick = {
                            onMoveToFolder(target.id, null)
                            movingSet = null
                        },
                        label = { Text("No Folder (Root)") }
                    )
                    state.folders.forEach { f ->
                        FilterChip(
                            selected = target.folderId == f.id,
                            onClick = {
                                onMoveToFolder(target.id, f.id)
                                movingSet = null
                            },
                            label = { Text(f.name) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingSet = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetEditorDialog(
    initial: VocabSetEntity?,
    categories: List<String>,
    folders: List<FolderEntity>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        category: String,
        coverColorHex: String,
        tags: List<String>,
        folderId: String?,
        difficulty: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "General English") }
    var colorHex by remember { mutableStateOf(initial?.coverColorHex ?: CoverColors.first()) }
    var tagsRaw by remember { mutableStateOf(initial?.tags?.joinToString(", ").orEmpty()) }
    var folderId by remember { mutableStateOf(initial?.folderId) }
    var difficulty by remember { mutableStateOf(initial?.difficulty ?: "Intermediate") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Flashcard Set" else "Edit Flashcard Set") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Set Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("set_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it },
                    label = { Text("Tags (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Beginner", "Intermediate", "Advanced").forEach { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = d },
                            label = { Text(d) }
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                if (folders.isNotEmpty()) {
                    Text("Folder", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = folderId == null,
                            onClick = { folderId = null },
                            label = { Text("None") }
                        )
                        folders.forEach { f ->
                            FilterChip(
                                selected = folderId == f.id,
                                onClick = { folderId = f.id },
                                label = { Text(f.name) }
                            )
                        }
                    }
                }

                Text("Cover Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CoverColors.forEach { hex ->
                        val col = parseHexColor(hex)
                        val selected = hex.equals(colorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(col)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onSave(title.trim(), description.trim(), category, colorHex, tags, folderId, difficulty)
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_set_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
