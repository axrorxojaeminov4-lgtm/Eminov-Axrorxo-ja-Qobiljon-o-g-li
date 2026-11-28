package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CardStatus
import com.example.data.model.DefaultLibraryCategories
import com.example.data.model.FolderEntity
import com.example.data.model.VocabSetEntity
import com.example.ui.LexiUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SetSummaryCard
import com.example.ui.theme.CoverColors
import com.example.ui.theme.parseHexColor

@Composable
fun LibraryScreen(
    state: LexiUiState,
    onOpenSet: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddCustomCategory: (String) -> Unit,
    onImportRawIntoSet: (title: String, category: String, raw: String, (VocabSetEntity?) -> Unit) -> Unit
) {
    val allCategories = remember(state.settings.customCategories) {
        (DefaultLibraryCategories + state.settings.customCategories).distinct()
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedDifficulty by remember { mutableStateOf<String?>(null) }
    var minCardsFilter by remember { mutableStateOf(0) }
    var recentOnly by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }

    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    val cardsBySet = remember(state.cards) { state.cards.groupBy { it.setId } }
    val now = System.currentTimeMillis()

    val filteredSets = remember(
        state.sets,
        searchQuery,
        selectedCategory,
        selectedDifficulty,
        minCardsFilter,
        recentOnly,
        favoritesOnly,
        cardsBySet
    ) {
        state.sets.filter { set ->
            val count = cardsBySet[set.id]?.size ?: 0
            val matchesQ = searchQuery.isBlank() ||
                set.title.contains(searchQuery, true) ||
                set.category.contains(searchQuery, true) ||
                set.description.contains(searchQuery, true) ||
                set.tags.any { it.contains(searchQuery, true) }
            val matchesCat = selectedCategory == null || set.category.equals(selectedCategory, true)
            val matchesDiff = selectedDifficulty == null || set.difficulty.equals(selectedDifficulty, true)
            val matchesCount = count >= minCardsFilter
            val matchesRecent = !recentOnly || set.lastStudiedAt != null
            val matchesFav = !favoritesOnly || set.isFavorite
            matchesQ && matchesCat && matchesDiff && matchesCount && matchesRecent && matchesFav
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        Image(
                            painter = painterResource(id = R.drawable.img_leximaster_hero),
                            contentDescription = "Vocabulary Library",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Vocabulary Library", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = "Curated IELTS, Academic, Medical & Essential starter sets plus your imports.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { showImportDialog = true },
                                    modifier = Modifier.testTag("library_import_btn")
                                ) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import")
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search library categories, titles, tags...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Categories row + Add Category
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All Categories") }
                    )
                    allCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat) }
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddCategoryDialog = true },
                        modifier = Modifier.testTag("library_add_category_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Category")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                // Difficulty / Count / Recent / Favorites filters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Beginner", "Intermediate", "Advanced").forEach { d ->
                        FilterChip(
                            selected = selectedDifficulty == d,
                            onClick = { selectedDifficulty = if (selectedDifficulty == d) null else d },
                            label = { Text(d) }
                        )
                    }
                    FilterChip(
                        selected = minCardsFilter >= 5,
                        onClick = { minCardsFilter = if (minCardsFilter >= 5) 0 else 5 },
                        label = { Text("5+ cards") }
                    )
                    FilterChip(
                        selected = recentOnly,
                        onClick = { recentOnly = !recentOnly },
                        label = { Text("Recently Studied") }
                    )
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Favorites") }
                    )
                }
            }

            if (filteredSets.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No sets match these filters",
                        subtitle = "Clear filters or import your own vocabulary list from textbook notes, CSV, TSV, or JSON.",
                        action = {
                            OutlinedButton(onClick = {
                                selectedCategory = null
                                selectedDifficulty = null
                                minCardsFilter = 0
                                recentOnly = false
                                favoritesOnly = false
                                searchQuery = ""
                            }) {
                                Text("Reset Filters")
                            }
                        }
                    )
                }
            } else {
                items(filteredSets, key = { it.id }) { set ->
                    val setCards = cardsBySet[set.id].orEmpty()
                    SetSummaryCard(
                        set = set,
                        cardCount = setCards.size,
                        dueCount = setCards.count { it.status != CardStatus.NEW && it.nextReviewAt <= now },
                        masteredCount = setCards.count { it.status == CardStatus.MASTERED },
                        onClick = { onOpenSet(set.id) },
                        onToggleFavorite = { onToggleFavorite(set.id) }
                    )
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        var newCat by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Create Custom Category") },
            text = {
                OutlinedTextField(
                    value = newCat,
                    onValueChange = { newCat = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomCategory(newCat)
                        selectedCategory = newCat.trim()
                        showAddCategoryDialog = false
                    },
                    enabled = newCat.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showImportDialog) {
        ImportVocabularyDialog(
            categories = allCategories,
            onDismiss = { showImportDialog = false },
            onImport = { title, cat, raw ->
                onImportRawIntoSet(title, cat, raw) { created ->
                    showImportDialog = false
                    if (created != null) onOpenSet(created.id)
                }
            }
        )
    }
}

@Composable
fun ImportVocabularyDialog(
    categories: List<String>,
    onDismiss: () -> Unit,
    onImport: (title: String, category: String, raw: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("Imported Vocabulary") }
    var category by remember { mutableStateOf(categories.firstOrNull() ?: "General English") }
    var rawText by remember { mutableStateOf("") }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                rawText = content
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Vocabulary (CSV / TSV / TXT / JSON)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { openFileLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick File (.csv, .tsv, .txt, .json)")
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("New Set Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(10).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Or paste TSV / CSV / 'word — translation' / JSON") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_raw_text_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(title, category, rawText) },
                enabled = rawText.isNotBlank(),
                modifier = Modifier.testTag("import_confirm_btn")
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoldersScreen(
    state: LexiUiState,
    onOpenSet: (String) -> Unit,
    onCreateFolder: (name: String, colorHex: String, parentFolderId: String?) -> Unit,
    onRenameFolder: (FolderEntity, String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onMoveSetToFolder: (String, String?) -> Unit,
    onToggleFavoriteSet: (String) -> Unit
) {
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var showFolderEditor by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var deletingFolder by remember { mutableStateOf<FolderEntity?>(null) }

    val cardsBySet = remember(state.cards) { state.cards.groupBy { it.setId } }
    val now = System.currentTimeMillis()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingFolder = null
                    showFolderEditor = true
                },
                modifier = Modifier.testTag("fab_create_folder")
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Create folder")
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
                    Text("Folders", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Organize vocabulary sets into colored & nested study folders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (state.folders.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "No folders yet",
                            subtitle = "Create folders for IELTS, Medical English, University courses, or personal topics."
                        )
                    }
                } else {
                    items(state.folders, key = { it.id }) { folder ->
                        val folderSets = state.sets.filter { it.folderId == folder.id }
                        val folderCards = folderSets.flatMap { cardsBySet[it.id].orEmpty() }
                        val dueCount = folderCards.count { it.status != CardStatus.NEW && it.nextReviewAt <= now }
                        val parentName = folder.parentFolderId?.let { pid ->
                            state.folders.firstOrNull { it.id == pid }?.name
                        }
                        val color = parseHexColor(folder.colorHex)
                        val isExpanded = selectedFolderId == folder.id

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { selectedFolderId = if (isExpanded) null else folder.id }
                                .testTag("folder_card_${folder.id}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(color.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = color)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (parentName != null) "$parentName / ${folder.name}" else folder.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${folderSets.size} sets • ${folderCards.size} words • $dueCount due",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingFolder = folder
                                        showFolderEditor = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Rename folder")
                                    }
                                    IconButton(onClick = { deletingFolder = folder }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete folder", tint = MaterialTheme.colorScheme.error)
                                    }
                                }

                                if (isExpanded) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    if (folderSets.isEmpty()) {
                                        Text(
                                            text = "No sets inside this folder yet. Move sets here from My Sets.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        folderSets.forEach { s ->
                                            val sc = cardsBySet[s.id].orEmpty()
                                            Spacer(modifier = Modifier.height(6.dp))
                                            SetSummaryCard(
                                                set = s,
                                                cardCount = sc.size,
                                                dueCount = sc.count { it.status != CardStatus.NEW && it.nextReviewAt <= now },
                                                masteredCount = sc.count { it.status == CardStatus.MASTERED },
                                                onClick = { onOpenSet(s.id) },
                                                onToggleFavorite = { onToggleFavoriteSet(s.id) }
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

    if (showFolderEditor) {
        var name by remember { mutableStateOf(editingFolder?.name.orEmpty()) }
        var colorHex by remember { mutableStateOf(editingFolder?.colorHex ?: CoverColors.first()) }
        var parentId by remember { mutableStateOf(editingFolder?.parentFolderId) }

        AlertDialog(
            onDismissRequest = { showFolderEditor = false },
            title = { Text(if (editingFolder == null) "New Folder" else "Edit Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Folder Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("folder_name_input")
                    )
                    if (editingFolder == null && state.folders.isNotEmpty()) {
                        Text("Parent Folder (Optional)", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = parentId == null,
                                onClick = { parentId = null },
                                label = { Text("Root") }
                            )
                            state.folders.forEach { f ->
                                FilterChip(
                                    selected = parentId == f.id,
                                    onClick = { parentId = f.id },
                                    label = { Text(f.name) }
                                )
                            }
                        }
                    }
                    Text("Color", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoverColors.forEach { hex ->
                            val c = parseHexColor(hex)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .then(
                                        if (hex.equals(colorHex, true)) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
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
                        val cur = editingFolder
                        if (cur == null) onCreateFolder(name, colorHex, parentId)
                        else onRenameFolder(cur, name, colorHex)
                        showFolderEditor = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("save_folder_btn")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showFolderEditor = false }) { Text("Cancel") }
            }
        )
    }

    deletingFolder?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("Delete Folder?") },
            text = { Text("Delete folder \"${target.name}\"? Sets inside will remain safely in My Sets.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteFolder(target.id)
                    deletingFolder = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) { Text("Cancel") }
            }
        )
    }
}
