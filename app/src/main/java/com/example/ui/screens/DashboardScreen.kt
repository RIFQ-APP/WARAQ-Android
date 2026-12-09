package com.example.ui.screens

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DocumentEntity
import com.example.data.local.FolderEntity
import com.example.data.local.StorageStats
import com.example.engine.formats.BlankPdfTemplate
import com.example.engine.pdf.PdfEngine
import com.example.ui.components.DocumentCoverPreview
import com.example.ui.components.DocumentFormatThumb
import com.example.ui.components.PaperTemplateThumbnail
import com.example.ui.components.WaraqBrandMark
import com.example.ui.components.WaraqVectors
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.DocumentTypeFilter
import com.example.ui.viewmodel.SortOrder
import com.example.ui.viewmodel.WorkspaceFilter
import com.example.ui.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: WorkspaceViewModel,
    documents: List<DocumentEntity>,
    recentDocuments: List<DocumentEntity> = emptyList(),
    folders: List<FolderEntity>,
    selectedFilter: WorkspaceFilter,
    selectedFolderId: String?,
    typeFilter: DocumentTypeFilter = DocumentTypeFilter.ALL,
    selectedTagFilter: String? = null,
    sortOrder: SortOrder,
    searchQuery: String,
    storageStats: StorageStats,
    isWideScreen: Boolean,
    onOpenDocument: (DocumentEntity) -> Unit,
    onShareDocument: (DocumentEntity) -> Unit,
    onOpenScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var isGridView by remember { mutableStateOf(true) }
    var fabExpanded by remember { mutableStateOf(false) }
    var showNewPdfDialog by remember { mutableStateOf(false) }
    var showNewDocDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showAdvancedFilterSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    var renameTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var moveTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var tagsTarget by remember { mutableStateOf<DocumentEntity?>(null) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importExternalUri(uri) { opened -> onOpenDocument(opened) }
        }
    }

    val importDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        uris.forEach { uri -> viewModel.importExternalUri(uri) }
    }

    val supportedMimeTypes = remember {
        arrayOf(
            "application/pdf",
            "application/epub+zip",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/vnd.ms-powerpoint",
            "application/rtf",
            "text/plain",
            "image/*"
        )
    }

    val activeTitle = when (selectedFilter) {
        WorkspaceFilter.ALL -> strings.appName
        WorkspaceFilter.RECENT -> strings.recentFiles
        WorkspaceFilter.FAVORITES -> strings.favorites
        WorkspaceFilter.RECENTLY_MODIFIED -> strings.recentlyModified
        WorkspaceFilter.SHARED -> strings.sharedFiles
        WorkspaceFilter.TRASH -> strings.trash
        WorkspaceFilter.FOLDER -> folders.firstOrNull { it.id == selectedFolderId }?.name ?: strings.folders
    }

    val allTags = remember(documents) {
        documents.flatMap { it.tagsList() }.distinct().take(12)
    }

    val hasActiveAdvancedFilter = typeFilter != DocumentTypeFilter.ALL || selectedTagFilter != null

    val drawerSheetContent: @Composable () -> Unit = {
        WaraqDrawerContent(
            folders = folders,
            selectedFilter = selectedFilter,
            selectedFolderId = selectedFolderId,
            storageStats = storageStats,
            docCount = documents.size,
            onSelectFilter = { filter, folderId ->
                viewModel.setFilter(filter, folderId)
                scope.launch { drawerState.close() }
            },
            onCreateFolder = {
                scope.launch { drawerState.close() }
                showNewFolderDialog = true
            },
            onDeleteFolder = { viewModel.deleteFolder(it) }
        )
    }

    val mainBody: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(8.dp))

                // Clean Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!isWideScreen) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("drawer_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = strings.folders,
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        WaraqBrandMark(size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = activeTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${documents.size} ${if (isAr) "ملف" else "docs"} • ${Formatter.formatShortFileSize(context, storageStats.usedBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { isGridView = !isGridView }) {
                            Icon(
                                imageVector = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = if (isAr) "تبديل العرض" else "Switch View",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.testTag("sort_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = strings.sortByDate,
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(strings.sortByDate) },
                                    onClick = { viewModel.setSortOrder(SortOrder.DATE_DESC); showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortByName) },
                                    onClick = { viewModel.setSortOrder(SortOrder.NAME_ASC); showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortBySize) },
                                    onClick = { viewModel.setSortOrder(SortOrder.SIZE_DESC); showSortMenu = false }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Fixed Top Search Bar with Advanced Filter Button
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    placeholder = {
                        Text(
                            text = strings.searchPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                                }
                            }
                            IconButton(
                                onClick = { showAdvancedFilterSheet = true },
                                modifier = Modifier.testTag("advanced_filter_button")
                            ) {
                                Box {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = strings.advancedFilter,
                                        tint = if (hasActiveAdvancedFilter) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (hasActiveAdvancedFilter) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.secondary)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_input")
                )

                Spacer(Modifier.height(10.dp))

                // Modern Scrollable Segmented Tabs / Pills
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val filters = listOf(
                            WorkspaceFilter.ALL to strings.allDocuments,
                            WorkspaceFilter.RECENT to strings.recentFiles,
                            WorkspaceFilter.FAVORITES to strings.favorites,
                            WorkspaceFilter.RECENTLY_MODIFIED to strings.recentlyModified,
                            WorkspaceFilter.SHARED to strings.sharedFiles,
                            WorkspaceFilter.TRASH to strings.trash
                        )
                        filters.forEach { (f, label) ->
                            val isSelected = selectedFilter == f
                            Surface(
                                onClick = { viewModel.setFilter(f) },
                                shape = RoundedCornerShape(13.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isSelected) 2.dp else 0.dp,
                                modifier = Modifier.testTag("filter_${f.name.lowercase()}")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                )
                            }
                        }
                        folders.forEach { folder ->
                            val isSelected = selectedFilter == WorkspaceFilter.FOLDER && selectedFolderId == folder.id
                            val folderColor = runCatching { Color(android.graphics.Color.parseColor(folder.colorHex)) }
                                .getOrDefault(MaterialTheme.colorScheme.primary)
                            Surface(
                                onClick = { viewModel.setFilter(WorkspaceFilter.FOLDER, folder.id) },
                                shape = RoundedCornerShape(13.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isSelected) 2.dp else 0.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = folderColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedFilter == WorkspaceFilter.TRASH && documents.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { viewModel.emptyTrash() }) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.emptyTrash)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Main Content Area (Empty state ONLY when documents.isEmpty())
                if (documents.isEmpty()) {
                    EmptyWorkspaceState(
                        title = strings.emptyWorkspaceTitle,
                        subtitle = strings.emptyWorkspaceSubtitle,
                        importLabel = strings.importFile,
                        newPdfLabel = strings.newPdf,
                        onImport = { openDocLauncher.launch(supportedMimeTypes) },
                        onNewPdf = { showNewPdfDialog = true }
                    )
                } else if (isGridView) {
                    LazyVerticalGrid(
                        columns = if (isWideScreen) GridCells.Adaptive(minSize = 175.dp) else GridCells.Fixed(2),
                        contentPadding = PaddingValues(bottom = 110.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (selectedFilter == WorkspaceFilter.ALL && searchQuery.isBlank()) {
                            val pinnedDocs = documents.filter { it.favorite }
                            if (pinnedDocs.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    RecentCarouselSection(
                                        recentDocs = pinnedDocs,
                                        pdfEngine = viewModel.pdfEngine,
                                        onOpenDocument = onOpenDocument,
                                        sectionTitle = strings.favorites
                                    )
                                }
                            }
                        }
                        if (recentDocuments.isNotEmpty() && selectedFilter == WorkspaceFilter.ALL && searchQuery.isBlank()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                RecentCarouselSection(
                                    recentDocs = recentDocuments,
                                    pdfEngine = viewModel.pdfEngine,
                                    onOpenDocument = onOpenDocument
                                )
                            }
                        }
                        items(documents, key = { it.id }) { doc ->
                            SamsungNoteGridCard(
                                doc = doc,
                                pdfEngine = viewModel.pdfEngine,
                                folders = folders,
                                isTrash = selectedFilter == WorkspaceFilter.TRASH,
                                onClick = { onOpenDocument(doc) },
                                onFavorite = { viewModel.toggleFavorite(doc.id) },
                                onRename = { renameTarget = doc },
                                onMove = { moveTarget = doc },
                                onDuplicate = { viewModel.duplicateDocument(doc.id) },
                                onTags = { tagsTarget = doc },
                                onConvertToPdf = { viewModel.convertDocumentToPdf(doc) },
                                onShare = { onShareDocument(doc) },
                                onTrash = { viewModel.moveToTrash(doc.id) },
                                onRestore = { viewModel.restoreFromTrash(doc.id) },
                                onDeleteForever = { viewModel.deletePermanently(doc.id) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 110.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (selectedFilter == WorkspaceFilter.ALL && searchQuery.isBlank()) {
                            val pinnedDocs = documents.filter { it.favorite }
                            if (pinnedDocs.isNotEmpty()) {
                                item(key = "pinned_carousel_header") {
                                    RecentCarouselSection(
                                        recentDocs = pinnedDocs,
                                        pdfEngine = viewModel.pdfEngine,
                                        onOpenDocument = onOpenDocument,
                                        sectionTitle = strings.favorites
                                    )
                                }
                            }
                        }
                        if (recentDocuments.isNotEmpty() && selectedFilter == WorkspaceFilter.ALL && searchQuery.isBlank()) {
                            item(key = "recent_carousel_header") {
                                RecentCarouselSection(
                                    recentDocs = recentDocuments,
                                    pdfEngine = viewModel.pdfEngine,
                                    onOpenDocument = onOpenDocument
                                )
                            }
                        }
                        items(documents, key = { it.id }) { doc ->
                            DocumentCardItem(
                                doc = doc,
                                folders = folders,
                                isTrash = selectedFilter == WorkspaceFilter.TRASH,
                                onClick = { onOpenDocument(doc) },
                                onFavorite = { viewModel.toggleFavorite(doc.id) },
                                onRename = { renameTarget = doc },
                                onMove = { moveTarget = doc },
                                onDuplicate = { viewModel.duplicateDocument(doc.id) },
                                onTags = { tagsTarget = doc },
                                onConvertToPdf = { viewModel.convertDocumentToPdf(doc) },
                                onShare = { onShareDocument(doc) },
                                onTrash = { viewModel.moveToTrash(doc.id) },
                                onRestore = { viewModel.restoreFromTrash(doc.id) },
                                onDeleteForever = { viewModel.deletePermanently(doc.id) }
                            )
                        }
                    }
                }
            }

            // Scrim behind Speed-Dial FAB
            AnimatedVisibility(
                visible = fabExpanded,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { fabExpanded = false }
                )
            }

            // Samsung Notes Style Expandable Speed-Dial FAB
            val fabRotation by animateFloatAsState(
                targetValue = if (fabExpanded) 45f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "fab_rotation"
            )
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
            ) {
                AnimatedVisibility(
                    visible = fabExpanded,
                    enter = fadeIn() + slideInVertically { it / 2 } + scaleIn(initialScale = 0.9f),
                    exit = fadeOut() + slideOutVertically { it / 2 } + scaleOut(targetScale = 0.9f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        SpeedDialActionItem(
                            icon = WaraqVectors.FountainNib,
                            label = strings.newPdf,
                            accent = MaterialTheme.colorScheme.secondary,
                            tag = "action_new_pdf"
                        ) {
                            fabExpanded = false
                            showNewPdfDialog = true
                        }
                        SpeedDialActionItem(
                            icon = Icons.Rounded.FileOpen,
                            label = strings.openFile,
                            accent = MaterialTheme.colorScheme.primary,
                            tag = "action_open_file"
                        ) {
                            fabExpanded = false
                            openDocLauncher.launch(supportedMimeTypes)
                        }
                        SpeedDialActionItem(
                            icon = Icons.Rounded.UploadFile,
                            label = strings.importFile,
                            accent = Color(0xFF0D9488),
                            tag = "action_import_file"
                        ) {
                            fabExpanded = false
                            importDocLauncher.launch(supportedMimeTypes)
                        }
                        SpeedDialActionItem(
                            icon = Icons.Rounded.DocumentScanner,
                            label = strings.scanCamera,
                            accent = Color(0xFFF59E0B),
                            tag = "action_scan_camera"
                        ) {
                            fabExpanded = false
                            onOpenScanner()
                        }
                        SpeedDialActionItem(
                            icon = Icons.AutoMirrored.Rounded.NoteAdd,
                            label = strings.newDocument,
                            accent = Color(0xFF3B82F6),
                            tag = "action_new_doc"
                        ) {
                            fabExpanded = false
                            showNewDocDialog = true
                        }
                        SpeedDialActionItem(
                            icon = Icons.Rounded.CreateNewFolder,
                            label = strings.newFolder,
                            accent = Color(0xFF8B5CF6),
                            tag = "action_new_folder"
                        ) {
                            fabExpanded = false
                            showNewFolderDialog = true
                        }
                    }
                }

                FloatingActionButton(
                    onClick = { fabExpanded = !fabExpanded },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .size(60.dp)
                        .testTag("home_create_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.newPdf,
                        modifier = Modifier
                            .size(28.dp)
                            .rotate(fabRotation)
                    )
                }
            }
        }
    }

    if (isWideScreen) {
        Row(modifier = modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .width(260.dp)
                    .fillMaxHeight()
            ) {
                drawerSheetContent()
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                mainBody()
            }
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.width(300.dp)
                ) {
                    drawerSheetContent()
                }
            },
            modifier = modifier
        ) {
            mainBody()
        }
    }

    // Advanced Filter Bottom Sheet
    if (showAdvancedFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAdvancedFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.advancedFilter,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        viewModel.setTypeFilter(DocumentTypeFilter.ALL)
                        viewModel.setTagFilter(null)
                        viewModel.setSortOrder(SortOrder.DATE_DESC)
                    }) {
                        Text(if (isAr) "إعادة تعيين" else "Reset")
                    }
                }

                Text(
                    text = if (isAr) "نوع الملف" else "Document Format",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val types = listOf(
                        DocumentTypeFilter.ALL to strings.filterAllTypes,
                        DocumentTypeFilter.PDF to strings.filterPdfOnly,
                        DocumentTypeFilter.OFFICE_BOOKS to strings.filterOfficeOnly,
                        DocumentTypeFilter.IMAGES to strings.filterImagesOnly
                    )
                    types.forEach { (tf, label) ->
                        FilterChip(
                            selected = typeFilter == tf,
                            onClick = { viewModel.setTypeFilter(tf) },
                            label = { Text(label) }
                        )
                    }
                }

                Text(
                    text = if (isAr) "الترتيب حسب" else "Sort By",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sortOrder == SortOrder.DATE_DESC,
                        onClick = { viewModel.setSortOrder(SortOrder.DATE_DESC) },
                        label = { Text(strings.sortByDate) }
                    )
                    FilterChip(
                        selected = sortOrder == SortOrder.NAME_ASC,
                        onClick = { viewModel.setSortOrder(SortOrder.NAME_ASC) },
                        label = { Text(strings.sortByName) }
                    )
                    FilterChip(
                        selected = sortOrder == SortOrder.SIZE_DESC,
                        onClick = { viewModel.setSortOrder(SortOrder.SIZE_DESC) },
                        label = { Text(strings.sortBySize) }
                    )
                }

                if (allTags.isNotEmpty()) {
                    Text(strings.manageTags, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        allTags.forEach { tag ->
                            FilterChip(
                                selected = selectedTagFilter == tag,
                                onClick = {
                                    viewModel.setTagFilter(if (selectedTagFilter == tag) null else tag)
                                },
                                label = { Text("#$tag") }
                            )
                        }
                    }
                }

                Button(
                    onClick = { showAdvancedFilterSheet = false },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.confirm)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Creation & Management Dialogs
    if (showNewPdfDialog) {
        NewPdfDialog(
            onDismiss = { showNewPdfDialog = false },
            onCreate = { title, template, pages ->
                showNewPdfDialog = false
                viewModel.createNewPdf(title, template, pages, selectedFolderId) { onOpenDocument(it) }
            }
        )
    }

    if (showNewDocDialog) {
        NewTextDocDialog(
            onDismiss = { showNewDocDialog = false },
            onCreate = { title, body, asPdf ->
                showNewDocDialog = false
                viewModel.createNewTextDocument(title, body, asPdf, selectedFolderId) { onOpenDocument(it) }
            }
        )
    }

    if (showNewFolderDialog) {
        NewFolderDialog(
            onDismiss = { showNewFolderDialog = false },
            onCreate = { name, colorHex ->
                showNewFolderDialog = false
                viewModel.createFolder(name, colorHex)
            }
        )
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(strings.rename) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameDocument(target.id, text)
                    renameTarget = null
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) } }
        )
    }

    moveTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text(strings.moveToFolder) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        viewModel.moveToFolder(target.id, null)
                        moveTarget = null
                    }) { Text("— / Root") }
                    folders.forEach { folder ->
                        TextButton(onClick = {
                            viewModel.moveToFolder(target.id, folder.id)
                            moveTarget = null
                        }) {
                            Icon(Icons.Rounded.Folder, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moveTarget = null }) { Text(strings.close) } }
        )
    }

    tagsTarget?.let { target ->
        var csv by remember(target.id) { mutableStateOf(target.tagsCsv) }
        AlertDialog(
            onDismissRequest = { tagsTarget = null },
            title = { Text(strings.manageTags) },
            text = {
                OutlinedTextField(
                    value = csv,
                    onValueChange = { csv = it },
                    placeholder = { Text("exam, physics, notes") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateTags(target.id, csv.split(","))
                    tagsTarget = null
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { tagsTarget = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun RecentCarouselSection(
    recentDocs: List<DocumentEntity>,
    pdfEngine: PdfEngine,
    onOpenDocument: (DocumentEntity) -> Unit,
    sectionTitle: String = LocalWaraqStrings.current.recentFiles
) {
    val strings = LocalWaraqStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(recentDocs, key = { "recent_${it.id}" }) { doc ->
                Surface(
                    onClick = { onOpenDocument(doc) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .width(126.dp)
                        .testTag("recent_card_${doc.id}")
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        DocumentCoverPreview(
                            doc = doc,
                            pdfEngine = pdfEngine,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "P.${doc.lastReadPage + 1}/${doc.pageCount.coerceAtLeast(1)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SpeedDialActionItem(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = accent,
            contentColor = Color.White,
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun WaraqDrawerContent(
    folders: List<FolderEntity>,
    selectedFilter: WorkspaceFilter,
    selectedFolderId: String?,
    storageStats: StorageStats,
    docCount: Int,
    onSelectFilter: (WorkspaceFilter, String?) -> Unit,
    onCreateFolder: () -> Unit,
    onDeleteFolder: (String) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            WaraqBrandMark(size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(strings.appName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isAr) "مساحة المستندات" else "Notes & PDF Workspace",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        val navItemColors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.secondary,
            selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer
        )

        val primaryEntries = listOf(
            Triple(WorkspaceFilter.ALL, strings.allDocuments, Icons.Rounded.Description),
            Triple(WorkspaceFilter.RECENT, strings.recentFiles, Icons.Rounded.History),
            Triple(WorkspaceFilter.FAVORITES, strings.favorites, Icons.Rounded.Star),
            Triple(WorkspaceFilter.RECENTLY_MODIFIED, strings.recentlyModified, Icons.Rounded.Schedule),
            Triple(WorkspaceFilter.SHARED, strings.sharedFiles, Icons.Rounded.Share),
            Triple(WorkspaceFilter.TRASH, strings.trash, Icons.Rounded.Delete)
        )
        primaryEntries.forEach { (filter, label, icon) ->
            NavigationDrawerItem(
                label = { Text(label, fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium) },
                icon = { Icon(icon, contentDescription = null) },
                badge = if (selectedFilter == filter) {
                    { Text("$docCount", style = MaterialTheme.typography.labelSmall) }
                } else null,
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter, null) },
                colors = navItemColors,
                shape = RoundedCornerShape(16.dp)
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.folders,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onCreateFolder, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = strings.newFolder, tint = MaterialTheme.colorScheme.secondary)
            }
        }

        Spacer(Modifier.height(4.dp))

        folders.forEach { folder ->
            val folderColor = runCatching { Color(android.graphics.Color.parseColor(folder.colorHex)) }
                .getOrDefault(MaterialTheme.colorScheme.primary)
            NavigationDrawerItem(
                label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                icon = { Icon(Icons.Rounded.Folder, contentDescription = null, tint = folderColor) },
                badge = {
                    IconButton(onClick = { onDeleteFolder(folder.id) }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.deletePermanently, modifier = Modifier.size(15.dp))
                    }
                },
                selected = selectedFilter == WorkspaceFilter.FOLDER && selectedFolderId == folder.id,
                onClick = { onSelectFilter(WorkspaceFilter.FOLDER, folder.id) },
                colors = navItemColors,
                shape = RoundedCornerShape(16.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "${strings.storageUsed}: ${Formatter.formatShortFileSize(context, storageStats.usedBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${strings.storageAvailable}: ${Formatter.formatShortFileSize(context, storageStats.availableBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SamsungNoteGridCard(
    doc: DocumentEntity,
    pdfEngine: PdfEngine,
    folders: List<FolderEntity>,
    isTrash: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDuplicate: () -> Unit,
    onTags: () -> Unit,
    onConvertToPdf: () -> Unit,
    onShare: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val strings = LocalWaraqStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val folderName = remember(doc.folderId, folders) {
        folders.firstOrNull { it.id == doc.folderId }?.name
    }
    val dateStr = DateFormat.getDateInstance(DateFormat.SHORT).format(Date(doc.modifiedAt))

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !isTrash, onClick = onClick)
            .testTag("doc_card_${doc.id}")
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box {
                DocumentCoverPreview(doc = doc, pdfEngine = pdfEngine)
                if (!isTrash) {
                    IconButton(
                        onClick = onFavorite,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (doc.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = strings.toggleFavorite,
                            tint = if (doc.favorite) Color(0xFFF59E0B) else Color.Gray.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (folderName != null) "$dateStr • $folderName" else dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = strings.moreOptions, modifier = Modifier.size(18.dp))
                    }
                    DocumentOverflowDropdown(
                        expanded = menuExpanded,
                        isTrash = isTrash,
                        isPdf = doc.extension == "pdf",
                        onDismiss = { menuExpanded = false },
                        onRename = onRename,
                        onMove = onMove,
                        onTags = onTags,
                        onDuplicate = onDuplicate,
                        onConvertToPdf = onConvertToPdf,
                        onShare = onShare,
                        onTrash = onTrash,
                        onRestore = onRestore,
                        onDeleteForever = onDeleteForever
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentCardItem(
    doc: DocumentEntity,
    folders: List<FolderEntity>,
    isTrash: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDuplicate: () -> Unit,
    onTags: () -> Unit,
    onConvertToPdf: () -> Unit,
    onShare: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val strings = LocalWaraqStrings.current
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    val folderName = remember(doc.folderId, folders) {
        folders.firstOrNull { it.id == doc.folderId }?.name
    }
    val progress = if (doc.pageCount > 0) {
        ((doc.lastReadPage + 1).toFloat() / doc.pageCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isTrash, onClick = onClick)
            .testTag("doc_card_${doc.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DocumentFormatThumb(doc = doc)

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val sizeStr = Formatter.formatShortFileSize(context, doc.fileSizeBytes)
                val dateStr = DateFormat.getDateInstance(DateFormat.SHORT).format(Date(doc.modifiedAt))
                Text(
                    text = "${doc.extension.uppercase()} • ${doc.pageCount} p • $sizeStr • $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (folderName != null || doc.tagsList().isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        folderName?.let {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        doc.tagsList().take(2).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
            }

            if (!isTrash) {
                IconButton(onClick = onFavorite) {
                    Icon(
                        imageVector = if (doc.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = strings.toggleFavorite,
                        tint = if (doc.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = strings.moreOptions)
                }
                DocumentOverflowDropdown(
                    expanded = menuExpanded,
                    isTrash = isTrash,
                    isPdf = doc.extension == "pdf",
                    onDismiss = { menuExpanded = false },
                    onRename = onRename,
                    onMove = onMove,
                    onTags = onTags,
                    onDuplicate = onDuplicate,
                    onConvertToPdf = onConvertToPdf,
                    onShare = onShare,
                    onTrash = onTrash,
                    onRestore = onRestore,
                    onDeleteForever = onDeleteForever
                )
            }
        }
    }
}

@Composable
private fun DocumentOverflowDropdown(
    expanded: Boolean,
    isTrash: Boolean,
    isPdf: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onTags: () -> Unit,
    onDuplicate: () -> Unit,
    onConvertToPdf: () -> Unit,
    onShare: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val strings = LocalWaraqStrings.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (isTrash) {
            DropdownMenuItem(
                text = { Text(strings.restore) },
                leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, null) },
                onClick = { onDismiss(); onRestore() }
            )
            DropdownMenuItem(
                text = { Text(strings.deletePermanently) },
                leadingIcon = { Icon(Icons.Rounded.DeleteForever, null) },
                onClick = { onDismiss(); onDeleteForever() }
            )
        } else {
            DropdownMenuItem(
                text = { Text(strings.rename) },
                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                onClick = { onDismiss(); onRename() }
            )
            DropdownMenuItem(
                text = { Text(strings.moveToFolder) },
                leadingIcon = { Icon(Icons.Rounded.DriveFileMove, null) },
                onClick = { onDismiss(); onMove() }
            )
            DropdownMenuItem(
                text = { Text(strings.manageTags) },
                leadingIcon = { Icon(Icons.Rounded.Label, null) },
                onClick = { onDismiss(); onTags() }
            )
            DropdownMenuItem(
                text = { Text(strings.copyDocument) },
                leadingIcon = { Icon(Icons.Rounded.FileCopy, null) },
                onClick = { onDismiss(); onDuplicate() }
            )
            if (!isPdf) {
                DropdownMenuItem(
                    text = { Text(strings.convertToPdf) },
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                    onClick = { onDismiss(); onConvertToPdf() }
                )
            }
            DropdownMenuItem(
                text = { Text(strings.share) },
                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                onClick = { onDismiss(); onShare() }
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(strings.moveToTrash) },
                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                onClick = { onDismiss(); onTrash() }
            )
        }
    }
}

@Composable
private fun EmptyWorkspaceState(
    title: String,
    subtitle: String,
    importLabel: String,
    newPdfLabel: String,
    onImport: () -> Unit,
    onNewPdf: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_workspace_1796213389739),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(190.dp)
                .height(108.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
        )
        Spacer(Modifier.height(14.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onImport,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("empty_import_btn")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(importLabel)
            }
            OutlinedButton(
                onClick = onNewPdf,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("empty_new_pdf_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(newPdfLabel)
            }
        }
    }
}

@Composable
private fun NewPdfDialog(
    onDismiss: () -> Unit,
    onCreate: (String, BlankPdfTemplate, Int) -> Unit
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    var title by remember { mutableStateOf("") }
    var template by remember { mutableStateOf(BlankPdfTemplate.LINED) }
    var pages by remember { mutableIntStateOf(3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newPdf) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text(if (isAr) "عنوان الدفتر أو الملاحظة" else "Notebook / Note Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (isAr) "اختر قالب الصفحة" else "Page Template",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BlankPdfTemplate.entries.forEach { t ->
                        val label = when (t) {
                            BlankPdfTemplate.BLANK -> if (isAr) "فارغ" else "Blank"
                            BlankPdfTemplate.LINED -> if (isAr) "مسطر" else "Lined"
                            BlankPdfTemplate.GRID -> if (isAr) "مربعات" else "Grid"
                            BlankPdfTemplate.DOTTED -> if (isAr) "منقط" else "Dotted"
                            BlankPdfTemplate.CORNELL_NOTES -> if (isAr) "كورنيل" else "Cornell"
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { template = t }
                                .padding(4.dp)
                        ) {
                            PaperTemplateThumbnail(template = t, selected = template == t)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (template == t) FontWeight.Bold else FontWeight.Normal,
                                color = if (template == t) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isAr) "الصفحات: $pages" else "Pages: $pages", style = MaterialTheme.typography.labelLarge)
                    AssistChip(onClick = { if (pages > 1) pages-- }, label = { Text("-1") })
                    AssistChip(onClick = { if (pages < 30) pages++ }, label = { Text("+1") })
                    AssistChip(onClick = { pages = 10 }, label = { Text("10") })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(title, template, pages) }) { Text(strings.create) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
private fun NewTextDocDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, Boolean) -> Unit
) {
    val strings = LocalWaraqStrings.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var exportAsPdf by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newDocument) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Title / العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = { Text("Write your Arabic or English content here...") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = exportAsPdf, onClick = { exportAsPdf = true }, label = { Text("PDF") })
                    FilterChip(selected = !exportAsPdf, onClick = { exportAsPdf = false }, label = { Text("TXT") })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(title, body, exportAsPdf) }) { Text(strings.create) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
private fun NewFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    val strings = LocalWaraqStrings.current
    var name by remember { mutableStateOf("") }
    val palette = listOf("#2563EB", "#F97316", "#0D9488", "#6366F1", "#8B5CF6", "#D97706")
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newFolder) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Folder name / اسم المجلد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(if (selectedColor == hex) 34.dp else 28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name, selectedColor) }) { Text(strings.create) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
