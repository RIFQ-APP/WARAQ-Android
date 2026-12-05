package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.firebase.configureAppCheck
import com.example.data.local.DocumentEntity
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DualReaderScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyCenterScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.theme.WaraqTheme
import com.example.ui.viewmodel.WorkspaceViewModel
import java.io.File

private const val ROUTE_HOME = "home"
private const val ROUTE_STUDY = "study"
private const val ROUTE_TOOLS = "tools"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_SCANNER = "scanner"
private const val ROUTE_EDITOR = "editor/{docId}?page={page}"
private const val ROUTE_DUAL = "dual/{leftId}/{rightId}"

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {

    private val workspaceViewModel: WorkspaceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure App Check BEFORE any Firebase AI/Firestore calls or setContent
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val initialExternalUri = extractExternalUri(intent)

        setContent {
            val settings by workspaceViewModel.settings.collectAsStateWithLifecycle()

            WaraqTheme(
                language = settings.language,
                themeMode = settings.themeMode
            ) {
                WaraqAppRoot(
                    viewModel = workspaceViewModel,
                    initialExternalUri = initialExternalUri,
                    onShareDocument = { doc ->
                        workspaceViewModel.markShared(doc.id)
                        shareLocalFile(File(doc.filePath), doc.mimeType, doc.title)
                    },
                    onShareRawFiles = { files, mime ->
                        shareLocalFiles(files, mime, files.firstOrNull()?.name ?: "WARAQ Export")
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractExternalUri(intent)?.let { uri ->
            workspaceViewModel.importExternalUri(uri)
        }
    }

    private fun extractExternalUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            else -> null
        }
    }

    private fun shareLocalFile(file: File, mimeType: String, title: String) {
        shareLocalFiles(listOf(file), mimeType, title)
    }

    private fun shareLocalFiles(files: List<File>, mimeType: String, title: String) {
        val valid = files.filter { it.exists() }
        if (valid.isEmpty()) return
        val shareIntent = if (valid.size == 1) {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", valid.first())
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val uris = ArrayList(valid.map { FileProvider.getUriForFile(this, "$packageName.fileprovider", it) })
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        startActivity(Intent.createChooser(shareIntent, title))
    }
}

@Composable
private fun WaraqAppRoot(
    viewModel: WorkspaceViewModel,
    initialExternalUri: Uri?,
    onShareDocument: (DocumentEntity) -> Unit,
    onShareRawFiles: (List<File>, String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalWaraqStrings.current
    val navController = rememberNavController()
    val filePromptPreferences = remember {
        context.getSharedPreferences("waraq_file_access", Context.MODE_PRIVATE)
    }
    var showFileAccessPrompt by remember { mutableStateOf(false) }
    val initialFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        filePromptPreferences.edit().putBoolean("prompt_seen", true).apply()
        showFileAccessPrompt = false
        uris.forEach { uri -> viewModel.importExternalUri(uri) }
    }
    LaunchedEffect(initialExternalUri) {
        if (initialExternalUri == null &&
            !filePromptPreferences.getBoolean("prompt_seen", false)
        ) {
            showFileAccessPrompt = true
        }
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val filteredDocs by viewModel.filteredDocuments.collectAsStateWithLifecycle()
    val recentDocs by viewModel.recentDocuments.collectAsStateWithLifecycle()
    val activeDocs by viewModel.activeDocuments.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedFolderId by viewModel.selectedFolderId.collectAsStateWithLifecycle()
    val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
    val selectedTagFilter by viewModel.selectedTagFilter.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val allBookmarks by viewModel.allBookmarks.collectAsStateWithLifecycle()
    val allStudyNotes by viewModel.allStudyNotes.collectAsStateWithLifecycle()
    val allFlashcards by viewModel.allFlashcards.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    if (showFileAccessPrompt) {
        AlertDialog(
            onDismissRequest = {
                filePromptPreferences.edit().putBoolean("prompt_seen", true).apply()
                showFileAccessPrompt = false
            },
            title = { Text(if (settings.language.code == "ar") "الوصول إلى ملفاتك" else "Access your files") },
            text = {
                Text(
                    if (settings.language.code == "ar")
                        "اختر الملفات التي تريد فتحها أو إضافتها إلى مكتبة WARAQ. يمكنك تخطي هذه الخطوة واختيار الملفات لاحقًا."
                    else
                        "Choose the documents you want to open or add to your WARAQ library. You can skip now and select files later."
                )
            },
            confirmButton = {
                Button(onClick = {
                    filePromptPreferences.edit().putBoolean("prompt_seen", true).apply()
                    showFileAccessPrompt = false
                    initialFilesPicker.launch(arrayOf("*/*"))
                }) {
                    Text(if (settings.language.code == "ar") "اختيار الملفات" else "Choose files")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    filePromptPreferences.edit().putBoolean("prompt_seen", true).apply()
                    showFileAccessPrompt = false
                }) {
                    Text(if (settings.language.code == "ar") "لاحقًا" else "Not now")
                }
            }
        )
    }

    LaunchedEffect(initialExternalUri) {
        if (initialExternalUri != null) {
            viewModel.importExternalUri(initialExternalUri) { doc ->
                navController.navigate("editor/${doc.id}?page=0")
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val isTopLevel = currentRoute in setOf(ROUTE_HOME, ROUTE_STUDY, ROUTE_TOOLS, ROUTE_SETTINGS)

    fun openEditor(doc: DocumentEntity, page: Int = doc.lastReadPage) {
        navController.navigate("editor/${doc.id}?page=$page")
    }

    val navItems = listOf(
        NavTabItem(ROUTE_HOME, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
        NavTabItem(ROUTE_STUDY, strings.navStudy, Icons.Rounded.School, Icons.Outlined.School),
        NavTabItem(ROUTE_TOOLS, strings.navTools, Icons.Rounded.Handyman, Icons.Outlined.Handyman),
        NavTabItem(ROUTE_SETTINGS, strings.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (isTopLevel && !isWideScreen) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(item.route) {
                                            popUpTo(ROUTE_HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${item.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(ROUTE_HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_rail_${item.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() }
                    ) {
                        composable(ROUTE_HOME) {
                            DashboardScreen(
                                viewModel = viewModel,
                                documents = filteredDocs,
                                recentDocuments = recentDocs,
                                folders = folders,
                                selectedFilter = selectedFilter,
                                selectedFolderId = selectedFolderId,
                                typeFilter = typeFilter,
                                selectedTagFilter = selectedTagFilter,
                                sortOrder = sortOrder,
                                searchQuery = searchQuery,
                                storageStats = storageStats,
                                isWideScreen = isWideScreen,
                                onOpenDocument = { doc -> openEditor(doc) },
                                onShareDocument = onShareDocument,
                                onOpenScanner = { navController.navigate(ROUTE_SCANNER) }
                            )
                        }
                        composable(ROUTE_STUDY) {
                            StudyCenterScreen(
                                viewModel = viewModel,
                                documents = activeDocs,
                                flashcards = allFlashcards,
                                studyNotes = allStudyNotes,
                                bookmarks = allBookmarks,
                                onOpenDocumentAtPage = { doc, page -> openEditor(doc, page) },
                                onOpenDualReader = { left, right ->
                                    navController.navigate("dual/${left.id}/${right.id}")
                                }
                            )
                        }
                        composable(ROUTE_TOOLS) {
                            ToolsScreen(
                                viewModel = viewModel,
                                documents = activeDocs,
                                onOpenScanner = { navController.navigate(ROUTE_SCANNER) }
                            )
                        }
                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                settings = settings
                            )
                        }
                        composable(ROUTE_SCANNER) {
                            ScannerScreen(
                                viewModel = viewModel,
                                aiEnabled = settings.aiEnabled,
                                onClose = { navController.popBackStack() },
                                onPdfSaved = { doc ->
                                    navController.popBackStack()
                                    openEditor(doc, 0)
                                }
                            )
                        }
                        composable(
                            route = ROUTE_EDITOR,
                            arguments = listOf(
                                navArgument("docId") { type = NavType.StringType },
                                navArgument("page") { type = NavType.IntType; defaultValue = -1 }
                            )
                        ) { entry ->
                            val docId = entry.arguments?.getString("docId").orEmpty()
                            val pageArg = entry.arguments?.getInt("page")?.takeIf { it >= 0 }
                            EditorScreen(
                                documentId = docId,
                                initialPage = pageArg,
                                repository = viewModel.repository,
                                pdfEngine = viewModel.pdfEngine,
                                formatEngine = viewModel.formatEngine,
                                ocrEngine = viewModel.ocrEngine,
                                settingsStore = viewModel.settingsStore,
                                isWideScreen = isWideScreen,
                                onShareFiles = onShareRawFiles,
                                onConvertNonPdfToPdf = { nonPdf ->
                                    viewModel.convertDocumentToPdf(nonPdf) { converted ->
                                        openEditor(converted, 0)
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(
                            route = ROUTE_DUAL,
                            arguments = listOf(
                                navArgument("leftId") { type = NavType.StringType },
                                navArgument("rightId") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val leftId = entry.arguments?.getString("leftId").orEmpty()
                            val rightId = entry.arguments?.getString("rightId").orEmpty()
                            val leftDoc = activeDocs.firstOrNull { it.id == leftId } ?: activeDocs.firstOrNull()
                            val rightDoc = activeDocs.firstOrNull { it.id == rightId } ?: activeDocs.lastOrNull()
                            if (leftDoc != null && rightDoc != null) {
                                DualReaderScreen(
                                    allDocuments = activeDocs,
                                    initialLeftDoc = leftDoc,
                                    initialRightDoc = rightDoc,
                                    pdfEngine = viewModel.pdfEngine,
                                    formatEngine = viewModel.formatEngine,
                                    isWideScreen = isWideScreen,
                                    onClose = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    if (isBusy) {
                        Surface(
                            color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}
