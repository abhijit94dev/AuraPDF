package com.one94.aurapdf

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.one94.aurapdf.data.AuraPreferences
import com.one94.aurapdf.data.LibraryDocument
import com.one94.aurapdf.data.OpenedPdfSession
import com.one94.aurapdf.data.PdfRepository
import com.one94.aurapdf.security.BiometricLockGate
import com.one94.aurapdf.ui.components.AuraAmbientBackground
import com.one94.aurapdf.ui.components.AuraCard
import com.one94.aurapdf.ui.components.PasswordPromptDialog
import com.one94.aurapdf.ui.components.auraTextFieldColors
import com.one94.aurapdf.ui.icons.AuraIcons
import com.one94.aurapdf.ui.screens.CreateScreen
import com.one94.aurapdf.ui.screens.CreateTool
import com.one94.aurapdf.ui.screens.LibraryScreen
import com.one94.aurapdf.ui.screens.ReaderScreen
import com.one94.aurapdf.ui.screens.SettingsScreen
import com.one94.aurapdf.ui.theme.AuraColors
import com.one94.aurapdf.ui.theme.AuraPDFTheme
import kotlinx.coroutines.launch
import uniffi.aurapdf_core.AuraException
import uniffi.aurapdf_core.PdfDocument

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", AuraIcons.Home),
    TOOLS("Tools", AuraIcons.ToolsGrid),
    SETTINGS("Settings", AuraIcons.Settings),
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialIntentUri = extractPdfUri(intent)

        setContent {
            AuraPDFTheme {
                AuraPdfApp(
                    activity = this,
                    initialPdfUri = initialIntentUri,
                )
            }
        }
    }

    private fun extractPdfUri(intent: Intent?): Uri? {
        if (intent?.action == Intent.ACTION_VIEW) {
            return intent.data
        }
        return null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuraPdfApp(
    activity: FragmentActivity,
    initialPdfUri: Uri?,
) {
    val prefs = remember { AuraPreferences(activity.applicationContext) }
    val repository = remember { PdfRepository(activity.applicationContext) }
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(prefs.loadSettings()) }
    var libraryDocs by remember { mutableStateOf(prefs.loadLibrary()) }
    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var requestedCreateTool by remember { mutableStateOf<CreateTool?>(null) }
    var showFabActions by remember { mutableStateOf(false) }
    var openSession by remember { mutableStateOf<OpenedPdfSession?>(null) }

    // Password prompt for opening
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var askPassword by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var openErrorMessage by remember { mutableStateOf<String?>(null) }

    // Export Encrypted flow from Home 3-dot menu
    var exportSourceDoc by remember { mutableStateOf<LibraryDocument?>(null) }
    var exportOpenedDoc by remember { mutableStateOf<PdfDocument?>(null) }
    var askUnlockForExport by remember { mutableStateOf(false) }
    var unlockExportError by remember { mutableStateOf<String?>(null) }
    var askNewExportPassword by remember { mutableStateOf(false) }
    var pendingEncryptedExportBytes by remember { mutableStateOf<ByteArray?>(null) }

    var isLocked by remember { mutableStateOf(settings.biometricLockEnabled) }
    var lockError by remember { mutableStateOf<String?>(null) }

    fun triggerBiometricUnlock() {
        if (!BiometricLockGate.canAuthenticate(activity)) {
            isLocked = false
            return
        }
        BiometricLockGate.authenticate(
            activity = activity,
            onSuccess = {
                isLocked = false
                lockError = null
            },
            onError = { err -> lockError = err },
        )
    }

    LaunchedEffect(Unit) {
        if (isLocked) {
            triggerBiometricUnlock()
        }
    }

    val saveEncryptedExportSaf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { destUri ->
        val bytes = pendingEncryptedExportBytes
        pendingEncryptedExportBytes = null
        if (destUri != null && bytes != null) {
            scope.launch {
                runCatching { repository.writePdfToSafUri(destUri, bytes) }
                    .onSuccess {
                        Toast.makeText(activity, "Encrypted PDF saved securely.", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        openErrorMessage = it.message ?: "Failed to save encrypted PDF."
                    }
            }
        }
    }

    fun startExportEncryptedFromHome(doc: LibraryDocument, password: String? = null) {
        scope.launch {
            runCatching {
                repository.openFromUri(Uri.parse(doc.uriString), password)
            }.onSuccess { opened ->
                askUnlockForExport = false
                unlockExportError = null
                exportSourceDoc = doc
                exportOpenedDoc?.close()
                exportOpenedDoc = opened.document
                askNewExportPassword = true
            }.onFailure { err ->
                when (err) {
                    is AuraException.NeedsPassword -> {
                        exportSourceDoc = doc
                        unlockExportError = null
                        askUnlockForExport = true
                    }
                    is AuraException.WrongPassword -> {
                        exportSourceDoc = doc
                        unlockExportError = "Incorrect password."
                        askUnlockForExport = true
                    }
                    else -> {
                        openErrorMessage = err.message ?: "Unable to read PDF."
                    }
                }
            }
        }
    }

    fun openPdfUri(uri: Uri, password: String? = null) {
        scope.launch {
            runCatching {
                try {
                    activity.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: SecurityException) {
                    // Non-persistable content URIs still work for the session.
                }
                repository.openFromUri(uri, password)
            }.onSuccess { session ->
                askPassword = false
                passwordError = null
                pendingUri = null
                val newEntry = LibraryDocument(
                    uriString = session.uriString,
                    displayName = session.displayName,
                    pageCount = session.meta.pageCount.toInt(),
                    isEncrypted = session.meta.isEncrypted,
                    lastOpenedMs = System.currentTimeMillis(),
                )
                libraryDocs = prefs.upsertDocument(newEntry)
                openSession?.document?.close()
                openSession = session
            }.onFailure { err ->
                when (err) {
                    is AuraException.NeedsPassword -> {
                        pendingUri = uri
                        passwordError = null
                        askPassword = true
                    }
                    is AuraException.WrongPassword -> {
                        pendingUri = uri
                        passwordError = "Incorrect password. Please try again."
                        askPassword = true
                    }
                    else -> {
                        openErrorMessage = err.message ?: "Unable to open PDF file."
                    }
                }
            }
        }
    }

    LaunchedEffect(initialPdfUri) {
        if (initialPdfUri != null) {
            openPdfUri(initialPdfUri)
        }
    }

    val openPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            openPdfUri(uri)
        }
    }

    AuraAmbientBackground {
        val currentSession = openSession
        if (isLocked) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AuraCard(modifier = Modifier.padding(24.dp), elevated = true) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(AuraIcons.Lock, null, tint = AuraColors.Primary, modifier = Modifier.size(44.dp))
                        Text("AuraPDF Locked", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            lockError ?: "Authenticate with fingerprint or device PIN to continue.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { triggerBiometricUnlock() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AuraColors.Primary,
                                contentColor = AuraColors.Background,
                            ),
                        ) {
                            Text("Unlock Now")
                        }
                    }
                }
            }
        } else if (currentSession != null) {
            val savedDoc = libraryDocs.find { it.uriString == currentSession.uriString }
            ReaderScreen(
                session = currentSession,
                repository = repository,
                initialPage = savedDoc?.lastPage ?: 0,
                initialBookmarks = savedDoc?.bookmarks ?: emptySet(),
                initialTheme = settings.readingTheme,
                initialBookSwipeMode = settings.isBookSwipeMode,
                onProgressChanged = { page, marks ->
                    libraryDocs = prefs.updateReadingProgress(currentSession.uriString, page, marks)
                },
                onBack = {
                    currentSession.document.close()
                    openSession = null
                },
            )
        } else {
            Scaffold(
                containerColor = AuraColors.Background,
                contentColor = AuraColors.TextPrimary,
                floatingActionButton = {
                    if (activeTab == MainTab.HOME) {
                        FloatingActionButton(
                            onClick = { showFabActions = true },
                            shape = CircleShape,
                            containerColor = AuraColors.Primary,
                            contentColor = AuraColors.Background,
                        ) {
                            Icon(AuraIcons.Plus, contentDescription = "Open or Create PDF", modifier = Modifier.size(24.dp))
                        }
                    }
                },
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)
                        NavigationBar(
                            containerColor = AuraColors.NavBarSurface,
                            tonalElevation = 0.dp,
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    },
                                    label = {
                                        Text(tab.label, style = MaterialTheme.typography.labelMedium)
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AuraColors.Primary,
                                        selectedTextColor = AuraColors.Primary,
                                        unselectedIconColor = AuraColors.TextMuted,
                                        unselectedTextColor = AuraColors.TextMuted,
                                        indicatorColor = AuraColors.PrimaryMuted,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding: PaddingValues ->
                when (activeTab) {
                    MainTab.HOME -> LibraryScreen(
                        documents = libraryDocs,
                        onPickPdf = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                        onOpenDocument = { doc -> openPdfUri(Uri.parse(doc.uriString)) },
                        onToggleBookmarkCurrentPage = { doc ->
                            val updatedMarks = if (doc.lastPage in doc.bookmarks) {
                                doc.bookmarks - doc.lastPage
                            } else {
                                doc.bookmarks + doc.lastPage
                            }
                            libraryDocs = prefs.updateReadingProgress(doc.uriString, doc.lastPage, updatedMarks)
                            Toast.makeText(
                                activity,
                                if (doc.lastPage in updatedMarks) "Page ${doc.lastPage + 1} bookmarked" else "Bookmark removed",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onExportEncrypted = { doc -> startExportEncryptedFromHome(doc) },
                        onRemoveDocument = { doc -> libraryDocs = prefs.removeDocument(doc.uriString) },
                        contentPadding = innerPadding,
                    )
                    MainTab.TOOLS -> CreateScreen(
                        repository = repository,
                        requestedTool = requestedCreateTool,
                        onClearRequestedTool = { requestedCreateTool = null },
                        onOpenCreatedPdf = { uri -> openPdfUri(uri) },
                        contentPadding = innerPadding,
                    )
                    MainTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        onUpdateSettings = { updated ->
                            settings = updated
                            prefs.saveSettings(updated)
                        },
                        contentPadding = innerPadding,
                    )
                }
            }
        }
    }

    if (showFabActions) {
        ModalBottomSheet(
            onDismissRequest = { showFabActions = false },
            containerColor = AuraColors.Surface,
            contentColor = AuraColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Quick Actions", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                Spacer(Modifier.height(4.dp))
                FabActionRow(
                    title = "Open PDF from Device",
                    subtitle = "Browse via Storage Access Framework",
                    icon = AuraIcons.FolderOpen,
                    tint = AuraColors.Primary,
                    bg = AuraColors.PrimaryMuted,
                    onClick = {
                        showFabActions = false
                        openPdfLauncher.launch(arrayOf("application/pdf"))
                    },
                )
                FabActionRow(
                    title = "Images to PDF",
                    subtitle = "Gallery photos or camera scan",
                    icon = AuraIcons.Images,
                    tint = AuraColors.Indigo,
                    bg = AuraColors.IndigoBg,
                    onClick = {
                        showFabActions = false
                        requestedCreateTool = CreateTool.IMAGES_TO_PDF
                        activeTab = MainTab.TOOLS
                    },
                )
                FabActionRow(
                    title = "Quick Note to PDF",
                    subtitle = "English & Bengali Unicode document",
                    icon = AuraIcons.Note,
                    tint = AuraColors.Emerald,
                    bg = AuraColors.EmeraldBg,
                    onClick = {
                        showFabActions = false
                        requestedCreateTool = CreateTool.QUICK_NOTE
                        activeTab = MainTab.TOOLS
                    },
                )
                FabActionRow(
                    title = "Merge PDFs",
                    subtitle = "Combine multiple files into one",
                    icon = AuraIcons.Merge,
                    tint = AuraColors.Amber,
                    bg = AuraColors.AmberBg,
                    onClick = {
                        showFabActions = false
                        requestedCreateTool = CreateTool.MERGE_PDFS
                        activeTab = MainTab.TOOLS
                    },
                )
            }
        }
    }

    if (askPassword && pendingUri != null) {
        PasswordPromptDialog(
            title = "Encrypted PDF",
            subtitle = "Enter the password to open ${repository.resolveDisplayName(pendingUri!!)}.",
            errorText = passwordError,
            onConfirm = { pw -> openPdfUri(pendingUri!!, pw) },
            onDismiss = {
                askPassword = false
                pendingUri = null
                passwordError = null
            },
        )
    }

    if (askUnlockForExport && exportSourceDoc != null) {
        PasswordPromptDialog(
            title = "Unlock PDF to Export",
            subtitle = "Enter the current password for ${exportSourceDoc!!.displayName}.",
            errorText = unlockExportError,
            onConfirm = { pw -> startExportEncryptedFromHome(exportSourceDoc!!, pw) },
            onDismiss = {
                askUnlockForExport = false
                exportSourceDoc = null
                unlockExportError = null
            },
        )
    }

    if (askNewExportPassword && exportOpenedDoc != null && exportSourceDoc != null) {
        var newPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                askNewExportPassword = false
                exportOpenedDoc?.close()
                exportOpenedDoc = null
                exportSourceDoc = null
            },
            containerColor = AuraColors.Surface,
            title = { Text("Export AES-256 Encrypted PDF", color = AuraColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newPw,
                    onValueChange = { newPw = it },
                    label = { Text("New Protection Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = auraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val docRef = exportOpenedDoc
                        val sourceName = exportSourceDoc?.displayName ?: "Document.pdf"
                        askNewExportPassword = false
                        exportOpenedDoc = null
                        exportSourceDoc = null
                        if (docRef != null) {
                            scope.launch {
                                runCatching { repository.saveEncryptedCopy(docRef, newPw) }
                                    .onSuccess { bytes ->
                                        docRef.close()
                                        pendingEncryptedExportBytes = bytes
                                        saveEncryptedExportSaf.launch("Protected_$sourceName")
                                    }
                                    .onFailure {
                                        docRef.close()
                                        openErrorMessage = it.message ?: "Encryption failed."
                                    }
                            }
                        }
                    },
                    enabled = newPw.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuraColors.Primary,
                        contentColor = AuraColors.Background,
                    ),
                ) {
                    Text("Encrypt & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    askNewExportPassword = false
                    exportOpenedDoc?.close()
                    exportOpenedDoc = null
                    exportSourceDoc = null
                }) {
                    Text("Cancel", color = AuraColors.TextSecondary)
                }
            },
        )
    }

    openErrorMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { openErrorMessage = null },
            containerColor = AuraColors.Surface,
            title = { Text("Cannot Open PDF", color = AuraColors.TextPrimary) },
            text = { Text(msg, color = AuraColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { openErrorMessage = null }) {
                    Text("OK", color = AuraColors.Primary)
                }
            },
        )
    }
}

@Composable
private fun FabActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AuraColors.SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
        }
    }
}
