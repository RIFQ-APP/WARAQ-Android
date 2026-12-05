package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.onGoogleSignInClicked
import com.example.core.firebase.signOutFromGoogle
import com.example.core.i18n.AppLanguage
import com.example.core.settings.PageViewMode
import com.example.core.settings.ReaderBackground
import com.example.core.settings.ThemeMode
import com.example.core.settings.WaraqSettings
import com.example.ui.components.WaraqBrandMark
import com.example.ui.components.WaraqIconBadge
import com.example.ui.theme.LocalWaraqLanguage
import com.example.ui.theme.LocalWaraqStrings
import com.example.ui.viewmodel.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: WorkspaceViewModel,
    settings: WaraqSettings,
    modifier: Modifier = Modifier
) {
    val strings = LocalWaraqStrings.current
    val isAr = LocalWaraqLanguage.current.code == "ar"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    var showWipeConfirm by remember { mutableStateOf(false) }
    var editShortcutAction by remember { mutableStateOf<String?>(null) }

    val importSettingsFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                viewModel.settingsStore.importSettingsJson(json)
                    .onSuccess { Toast.makeText(context, "Settings imported", Toast.LENGTH_SHORT).show() }
                    .onFailure { Toast.makeText(context, "Invalid JSON settings file", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.navSettings,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Brand Identity Card
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WaraqBrandMark(size = 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (isAr) "مساحة عمل احترافية للمستندات" else "WARAQ Pro Workspace",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // Language & Appearance
        item {
            SettingsCard(
                title = strings.languageLabel,
                icon = Icons.Rounded.Language,
                accent = Color(0xFF1D4ED8)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text(lang.displayName) },
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(strings.themeLabel, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                        label = { Text(strings.themeSystem) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                        label = { Text(strings.themeLight) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                        label = { Text(strings.themeDark) }
                    )
                }
            }
        }

        // Reading, Auto-save & Pen Palette
        item {
            SettingsCard(
                title = strings.pagesManager,
                icon = Icons.Rounded.Palette,
                accent = Color(0xFFE85D3F)
            ) {
                Text(if (isAr) "وضع العرض" else "View Mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = settings.pageViewMode == PageViewMode.CONTINUOUS,
                        onClick = { viewModel.setDefaultPageViewMode(PageViewMode.CONTINUOUS) },
                        label = { Text(strings.continuousMode) }
                    )
                    FilterChip(
                        selected = settings.pageViewMode == PageViewMode.SINGLE,
                        onClick = { viewModel.setDefaultPageViewMode(PageViewMode.SINGLE) },
                        label = { Text(strings.singlePageMode) }
                    )
                    FilterChip(
                        selected = settings.pageViewMode == PageViewMode.TWO_PAGE,
                        onClick = { viewModel.setDefaultPageViewMode(PageViewMode.TWO_PAGE) },
                        label = { Text(strings.twoPageMode) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(if (isAr) "خلفية القراءة" else "Reader Background", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReaderBackground.entries.forEach { bg ->
                        FilterChip(
                            selected = settings.readerBackground == bg,
                            onClick = { viewModel.setReaderBackground(bg) },
                            label = { Text(bg.name.replace("_", " ")) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isAr) "الحفظ التلقائي: كل ${settings.autoSaveIntervalSec} ث" else "Auto-save interval: ${settings.autoSaveIntervalSec}s",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = settings.autoSaveIntervalSec.toFloat(),
                    onValueChange = { viewModel.setAutoSaveSec(it.toInt()) },
                    valueRange = 2f..30f
                )
                Text(
                    text = if (isAr) "جودة تصدير الصور: ${settings.imageExportQuality}%" else "Export Image Quality: ${settings.imageExportQuality}%",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = settings.imageExportQuality.toFloat(),
                    onValueChange = { viewModel.setImageQuality(it.toInt()) },
                    valueRange = 50f..100f
                )
                Text(
                    text = "${strings.stylusPressureLabel}: ${(settings.stylusPressureSensitivity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = settings.stylusPressureSensitivity,
                    onValueChange = { viewModel.setStylusPressureSensitivity(it) },
                    valueRange = 0.4f..1.6f
                )
                Spacer(Modifier.height(6.dp))
                Text(if (isAr) "ألوان القلم" else "Pen Palette", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    settings.penColors.forEachIndexed { idx, argb ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    // Rotate hue preset on tap to allow customization
                                    val cycle = listOf(0xFF171D2EL, 0xFF1E3A8AL, 0xFFB45309L, 0xFFBE123CL, 0xFF047857L, 0xFF7C3AEDL, 0xFFFACC15L, 0xFF0284C7L)
                                    val next = cycle[(cycle.indexOf(argb) + 1) % cycle.size]
                                    val mutable = settings.penColors.toMutableList()
                                    mutable[idx] = next
                                    viewModel.setPenColors(mutable)
                                }
                        )
                    }
                }
            }
        }

        // Keyboard Shortcuts
        item {
            SettingsCard(
                title = if (isAr) "اختصارات لوحة المفاتيح" else "Keyboard Shortcuts",
                icon = Icons.Rounded.Keyboard,
                accent = Color(0xFF4338CA)
            ) {
                settings.keyboardShortcuts.forEach { (action, binding) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editShortcutAction = action }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(action, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            binding,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // AI & Privacy
        item {
            SettingsCard(
                title = strings.enableAiLabel,
                icon = Icons.Rounded.Psychology,
                accent = Color(0xFF0F766E)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.enableAiLabel, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = settings.aiEnabled,
                        onCheckedChange = viewModel::setAiEnabled,
                        modifier = Modifier.testTag("toggle_ai_enabled")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isAr) "إزالة البيانات الوصفية عند المشاركة" else "Strip metadata when sharing",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = settings.redactMetadataOnShare, onCheckedChange = viewModel::setRedactMetadata)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = strings.privacyNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Optional Cloud Sync (Auth-gated strictly behind Google Sign-In)
        item {
            SettingsCard(
                title = strings.cloudSyncTitle,
                icon = Icons.Rounded.CloudSync,
                accent = Color(0xFF0284C7)
            ) {
                val user = currentUser
                val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isOnline) strings.onlineSyncedStatus else strings.offlineReadyStatus,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (user == null) {
                    Text(
                        text = strings.privacyNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    GoogleSignInActionButton(
                        label = strings.signInWithGoogle,
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                            viewModel.setCloudSyncEnabled(true)
                        },
                        onAuthError = { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    )
                } else {
                    key(user.uid) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Spacer(Modifier.width(8.dp))
                            Text(user.email ?: user.uid, style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.cloudSyncTitle, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = settings.cloudSyncEnabled, onCheckedChange = viewModel::setCloudSyncEnabled)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { viewModel.syncWorkspaceToCloud() }) {
                                Text(strings.syncNow)
                            }
                            OutlinedButton(onClick = {
                                val cm = CredentialManager.create(context)
                                signOutFromGoogle(cm, scope) {
                                    currentUser = null
                                    viewModel.setCloudSyncEnabled(false)
                                }
                            }) {
                                Text(strings.signOut)
                            }
                        }
                    }
                }
            }
        }

        // Backup & Data Wipe
        item {
            SettingsCard(
                title = strings.backupExportSettings,
                icon = Icons.Rounded.Lock,
                accent = Color(0xFFBE123C)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            val json = viewModel.settingsStore.exportSettingsJson()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, strings.backupExportSettings))
                        }
                    }) {
                        Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.backupExportSettings)
                    }
                    OutlinedButton(onClick = { importSettingsFileLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.backupImportSettings)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showWipeConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Rounded.DeleteForever, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.clearAllLocalData)
                }
            }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text(strings.clearAllLocalData) },
            text = { Text("This permanently deletes all local documents, annotations, notes, flashcards, and recordings.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.wipeAllLocalData(); showWipeConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text(strings.cancel) } }
        )
    }

    editShortcutAction?.let { action ->
        var binding by remember(action) { mutableStateOf(settings.keyboardShortcuts[action].orEmpty()) }
        AlertDialog(
            onDismissRequest = { editShortcutAction = null },
            title = { Text("Shortcut: $action") },
            text = {
                OutlinedTextField(value = binding, onValueChange = { binding = it }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = { viewModel.updateShortcut(action, binding); editShortcutAction = null }) {
                    Text(strings.confirm)
                }
            },
            dismissButton = { TextButton(onClick = { editShortcutAction = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WaraqIconBadge(
                    icon = icon,
                    contentDescription = null,
                    tint = accent,
                    size = 40.dp,
                    iconSize = 20.dp,
                    cornerRadius = 12.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
            )
            content()
        }
    }
}

@Composable
private fun GoogleSignInActionButton(
    label: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { isLoading = false; onAuthSuccess() },
                onAuthError = { msg -> isLoading = false; onAuthError(msg) },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        modifier = Modifier.testTag("google_signin_btn")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Text(label)
        }
    }
}
