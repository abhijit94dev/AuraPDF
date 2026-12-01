package com.one94.aurapdf.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.one94.aurapdf.data.PdfRepository
import com.one94.aurapdf.ui.components.AesEncryptionToggleSection
import com.one94.aurapdf.ui.components.AuraCard
import com.one94.aurapdf.ui.components.AuraFilterChip
import com.one94.aurapdf.ui.components.PasswordPromptDialog
import com.one94.aurapdf.ui.components.auraOutlinedButtonColors
import com.one94.aurapdf.ui.components.auraTextFieldColors
import com.one94.aurapdf.ui.icons.AuraIcons
import com.one94.aurapdf.ui.theme.AuraColors
import kotlinx.coroutines.launch
import uniffi.aurapdf_core.AuraException
import uniffi.aurapdf_core.PageSizePreset
import java.io.File

enum class CreateTool {
    IMAGES_TO_PDF,
    MERGE_PDFS,
    SPLIT_PDF,
    QUICK_NOTE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateScreen(
    repository: PdfRepository,
    requestedTool: CreateTool?,
    onClearRequestedTool: () -> Unit,
    onOpenCreatedPdf: (Uri) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSheetTool by remember { mutableStateOf<CreateTool?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastSavedUri by remember { mutableStateOf<Uri?>(null) }
    var pendingSaveBytes by remember { mutableStateOf<ByteArray?>(null) }

    // AES-256 output protection
    var encryptOutput by remember { mutableStateOf(false) }
    var outputPassword by remember { mutableStateOf("") }

    // Images to PDF
    val selectedImages = remember { mutableStateListOf<Uri>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Merge PDFs
    val mergeEntries = remember { mutableStateListOf<Pair<Uri, String?>>() }
    var passwordTargetUri by remember { mutableStateOf<Uri?>(null) }

    // Split PDF
    var splitUri by remember { mutableStateOf<Uri?>(null) }
    var splitInputPassword by remember { mutableStateOf<String?>(null) }
    var splitTotalPages by remember { mutableStateOf<Int?>(null) }
    var splitRangeSpec by remember { mutableStateOf("1") }
    var askSplitPassword by remember { mutableStateOf(false) }
    var passwordPromptError by remember { mutableStateOf<String?>(null) }

    // Quick Note
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var notePageSize by remember { mutableStateOf(PageSizePreset.A4) }
    var noteFontSize by remember { mutableFloatStateOf(13f) }

    LaunchedEffect(requestedTool) {
        if (requestedTool != null) {
            activeSheetTool = requestedTool
            errorMessage = null
            onClearRequestedTool()
        }
    }

    val saveSafLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { destUri ->
        val bytes = pendingSaveBytes
        pendingSaveBytes = null
        if (destUri != null && bytes != null) {
            scope.launch {
                isBusy = true
                errorMessage = null
                runCatching {
                    repository.writePdfToSafUri(destUri, bytes)
                }.onSuccess {
                    lastSavedUri = destUri
                    statusMessage = "PDF saved via Storage Access Framework."
                    activeSheetTool = null
                }.onFailure { err ->
                    errorMessage = err.message ?: "Failed to save PDF."
                }
                isBusy = false
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedImages.addAll(uris)
            errorMessage = null
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { captured ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (captured && uri != null) {
            selectedImages.add(uri)
            errorMessage = null
        }
    }

    val mergePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        uris.forEach { uri ->
            if (mergeEntries.none { it.first == uri }) {
                mergeEntries.add(uri to null)
            }
        }
        errorMessage = null
    }

    val splitPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            splitUri = uri
            splitInputPassword = null
            splitTotalPages = null
            scope.launch {
                isBusy = true
                errorMessage = null
                try {
                    val session = repository.openFromUri(uri, null)
                    splitTotalPages = session.meta.pageCount.toInt()
                    splitRangeSpec = if (session.meta.pageCount > 1u) "1-${session.meta.pageCount}" else "1"
                    session.document.close()
                } catch (_: AuraException.NeedsPassword) {
                    askSplitPassword = true
                } catch (e: Exception) {
                    errorMessage = e.message ?: "Unable to read PDF."
                }
                isBusy = false
            }
        }
    }

    fun startSafExport(suggestedName: String, producer: suspend () -> ByteArray) {
        if (encryptOutput && outputPassword.isEmpty()) {
            errorMessage = "Enter an encryption password or disable AES-256 protection."
            return
        }
        scope.launch {
            isBusy = true
            errorMessage = null
            statusMessage = null
            lastSavedUri = null
            try {
                pendingSaveBytes = producer()
                saveSafLauncher.launch(suggestedName)
            } catch (_: AuraException.NeedsPassword) {
                errorMessage = "One of the selected PDFs requires a password."
            } catch (_: AuraException.WrongPassword) {
                errorMessage = "Incorrect password for the selected PDF."
            } catch (e: Exception) {
                errorMessage = e.message ?: "PDF creation failed."
            } finally {
                isBusy = false
            }
        }
    }

    if (askSplitPassword && splitUri != null) {
        PasswordPromptDialog(
            title = "Unlock Source PDF",
            subtitle = "Enter the password for ${repository.resolveDisplayName(splitUri!!)} to inspect pages and split.",
            errorText = passwordPromptError,
            onConfirm = { pw ->
                scope.launch {
                    try {
                        val session = repository.openFromUri(splitUri!!, pw)
                        splitInputPassword = pw
                        splitTotalPages = session.meta.pageCount.toInt()
                        splitRangeSpec = if (session.meta.pageCount > 1u) "1-${session.meta.pageCount}" else "1"
                        session.document.close()
                        passwordPromptError = null
                        askSplitPassword = false
                    } catch (_: AuraException.WrongPassword) {
                        passwordPromptError = "Incorrect password."
                    } catch (e: Exception) {
                        passwordPromptError = e.message ?: "Failed to unlock."
                    }
                }
            },
            onDismiss = {
                askSplitPassword = false
                passwordPromptError = null
            },
        )
    }

    if (passwordTargetUri != null) {
        val target = passwordTargetUri!!
        PasswordPromptDialog(
            title = "PDF Password",
            subtitle = "Enter password for ${repository.resolveDisplayName(target)}",
            onConfirm = { pw ->
                val idx = mergeEntries.indexOfFirst { it.first == target }
                if (idx >= 0) {
                    mergeEntries[idx] = target to pw
                }
                passwordTargetUri = null
            },
            onDismiss = { passwordTargetUri = null },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Adobe Acrobat-style Clean Top App Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AuraColors.NavBarSurface)
                .statusBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text("Tools", style = MaterialTheme.typography.headlineMedium, color = AuraColors.TextPrimary)
                Text("Create, combine & protect PDFs offline", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
            }
            HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 18.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    AdobeToolGridCard(
                        title = "Images to PDF",
                        subtitle = "Gallery & camera scans",
                        icon = AuraIcons.Images,
                        accent = AuraColors.Primary,
                        accentBg = AuraColors.PrimaryMuted,
                        onClick = { activeSheetTool = CreateTool.IMAGES_TO_PDF; errorMessage = null },
                        modifier = Modifier.weight(1f),
                    )
                    AdobeToolGridCard(
                        title = "Merge PDFs",
                        subtitle = "Combine multiple files",
                        icon = AuraIcons.Merge,
                        accent = AuraColors.Indigo,
                        accentBg = AuraColors.IndigoBg,
                        onClick = { activeSheetTool = CreateTool.MERGE_PDFS; errorMessage = null },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    AdobeToolGridCard(
                        title = "Split PDF",
                        subtitle = "Extract page ranges",
                        icon = AuraIcons.Split,
                        accent = AuraColors.Amber,
                        accentBg = AuraColors.AmberBg,
                        onClick = { activeSheetTool = CreateTool.SPLIT_PDF; errorMessage = null },
                        modifier = Modifier.weight(1f),
                    )
                    AdobeToolGridCard(
                        title = "Quick Note",
                        subtitle = "English & Bengali PDF",
                        icon = AuraIcons.Note,
                        accent = AuraColors.Emerald,
                        accentBg = AuraColors.EmeraldBg,
                        onClick = { activeSheetTool = CreateTool.QUICK_NOTE; errorMessage = null },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                item {
                    AuraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                statusMessage!!,
                                color = AuraColors.Emerald,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            lastSavedUri?.let { uri ->
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { onOpenCreatedPdf(uri) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AuraColors.Primary,
                                        contentColor = AuraColors.Background,
                                    ),
                                ) {
                                    Text("Open")
                                }
                            }
                        }
                    }
                }
            }

            item {
                AuraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(AuraIcons.ShieldOffline, null, tint = AuraColors.Emerald, modifier = Modifier.size(20.dp))
                        Column {
                            Text("On-Device Engine + AES-256", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                            Text(
                                "All PDF conversions run locally in Rust and save atomically through Android Storage Access Framework.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AuraColors.TextMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    // Tool Workspace ModalBottomSheet (zero overlap with Bottom Navigation Bar)
    activeSheetTool?.let { tool ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheetTool = null },
            sheetState = sheetState,
            containerColor = AuraColors.Surface,
            contentColor = AuraColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (tool) {
                    CreateTool.IMAGES_TO_PDF -> {
                        Text("Images to PDF", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                        Text("Compile gallery photos or camera scans into a clean PDF.", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    galleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = auraOutlinedButtonColors(),
                                border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(AuraIcons.Images, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery")
                            }
                            OutlinedButton(
                                onClick = {
                                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                                    val photoFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
                                    val photoUri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        photoFile,
                                    )
                                    pendingCameraUri = photoUri
                                    cameraLauncher.launch(photoUri)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = auraOutlinedButtonColors(),
                                border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(AuraIcons.Camera, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Camera")
                            }
                        }
                        if (selectedImages.isNotEmpty()) {
                            Text("${selectedImages.size} image(s) queued", style = MaterialTheme.typography.labelMedium, color = AuraColors.Primary)
                            selectedImages.forEachIndexed { idx, uri ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("${idx + 1}. ${repository.resolveDisplayName(uri)}", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextPrimary, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { selectedImages.removeAt(idx) }) {
                                        Icon(AuraIcons.Trash, "Remove", tint = AuraColors.TextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        AesEncryptionToggleSection(
                            enabled = encryptOutput,
                            onEnabledChange = { encryptOutput = it },
                            password = outputPassword,
                            onPasswordChange = { outputPassword = it },
                        )
                        Button(
                            onClick = {
                                startSafExport("AuraPDF_Images.pdf") {
                                    repository.compileImagesToPdf(
                                        selectedImages.toList(),
                                        outputPassword.takeIf { encryptOutput },
                                    )
                                }
                            },
                            enabled = selectedImages.isNotEmpty() && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AuraColors.Primary,
                                contentColor = AuraColors.Background,
                                disabledContainerColor = AuraColors.PrimaryMuted,
                                disabledContentColor = AuraColors.TextMuted,
                            ),
                        ) {
                            Text("Compile & Save PDF")
                        }
                    }

                    CreateTool.MERGE_PDFS -> {
                        Text("Merge PDFs", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                        Text("Combine multiple documents while preserving structure.", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                        OutlinedButton(
                            onClick = { mergePicker.launch(arrayOf("application/pdf")) },
                            shape = RoundedCornerShape(12.dp),
                            colors = auraOutlinedButtonColors(),
                            border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(AuraIcons.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add PDF Files")
                        }
                        mergeEntries.forEachIndexed { idx, (uri, pw) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${idx + 1}. ${repository.resolveDisplayName(uri)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { passwordTargetUri = uri }) {
                                    Icon(
                                        AuraIcons.Lock,
                                        "Set Password",
                                        tint = if (pw != null) AuraColors.Emerald else AuraColors.TextMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(onClick = { mergeEntries.removeAt(idx) }) {
                                    Icon(AuraIcons.Trash, "Remove", tint = AuraColors.TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        AesEncryptionToggleSection(
                            enabled = encryptOutput,
                            onEnabledChange = { encryptOutput = it },
                            password = outputPassword,
                            onPasswordChange = { outputPassword = it },
                        )
                        Button(
                            onClick = {
                                startSafExport("AuraPDF_Merged.pdf") {
                                    repository.mergePdfUris(
                                        mergeEntries.toList(),
                                        outputPassword.takeIf { encryptOutput },
                                    )
                                }
                            },
                            enabled = mergeEntries.size >= 2 && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AuraColors.Primary,
                                contentColor = AuraColors.Background,
                                disabledContainerColor = AuraColors.PrimaryMuted,
                                disabledContentColor = AuraColors.TextMuted,
                            ),
                        ) {
                            Text("Merge & Save PDF (${mergeEntries.size})")
                        }
                    }

                    CreateTool.SPLIT_PDF -> {
                        Text("Split / Extract Pages", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                        Text("Extract specific pages or ranges into a standalone PDF.", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                        OutlinedButton(
                            onClick = { splitPicker.launch(arrayOf("application/pdf")) },
                            shape = RoundedCornerShape(12.dp),
                            colors = auraOutlinedButtonColors(),
                            border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(AuraIcons.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(splitUri?.let { repository.resolveDisplayName(it) } ?: "Choose Source PDF")
                        }
                        if (splitTotalPages != null) {
                            Text("Total pages: $splitTotalPages", style = MaterialTheme.typography.labelMedium, color = AuraColors.Primary)
                        }
                        OutlinedTextField(
                            value = splitRangeSpec,
                            onValueChange = { splitRangeSpec = it },
                            label = { Text("Page Ranges (e.g. 1-3, 5, 7-9)") },
                            singleLine = true,
                            colors = auraTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AesEncryptionToggleSection(
                            enabled = encryptOutput,
                            onEnabledChange = { encryptOutput = it },
                            password = outputPassword,
                            onPasswordChange = { outputPassword = it },
                        )
                        Button(
                            onClick = {
                                val source = splitUri ?: return@Button
                                startSafExport("AuraPDF_Extracted.pdf") {
                                    repository.splitPdfUri(
                                        source,
                                        splitInputPassword,
                                        splitRangeSpec,
                                        outputPassword.takeIf { encryptOutput },
                                    )
                                }
                            },
                            enabled = splitUri != null && splitRangeSpec.isNotBlank() && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AuraColors.Primary,
                                contentColor = AuraColors.Background,
                                disabledContainerColor = AuraColors.PrimaryMuted,
                                disabledContentColor = AuraColors.TextMuted,
                            ),
                        ) {
                            Text("Extract & Save PDF")
                        }
                    }

                    CreateTool.QUICK_NOTE -> {
                        Text("Quick Note to PDF", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                        Text("Supports English, Bengali, and Unicode text shaping offline.", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                        OutlinedTextField(
                            value = noteTitle,
                            onValueChange = { noteTitle = it },
                            label = { Text("Document Title (Optional)") },
                            singleLine = true,
                            colors = auraTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = noteBody,
                            onValueChange = { noteBody = it },
                            label = { Text("Note Content") },
                            minLines = 4,
                            maxLines = 8,
                            colors = auraTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Page Size:", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextPrimary)
                            AuraFilterChip(
                                label = "A4",
                                selected = notePageSize == PageSizePreset.A4,
                                onClick = { notePageSize = PageSizePreset.A4 },
                            )
                            AuraFilterChip(
                                label = "Letter",
                                selected = notePageSize == PageSizePreset.LETTER,
                                onClick = { notePageSize = PageSizePreset.LETTER },
                            )
                        }
                        Column {
                            Text("Font Size: ${noteFontSize.toInt()} pt", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextPrimary)
                            Slider(
                                value = noteFontSize,
                                onValueChange = { noteFontSize = it },
                                valueRange = 10f..20f,
                                colors = SliderDefaults.colors(
                                    thumbColor = AuraColors.Primary,
                                    activeTrackColor = AuraColors.Primary,
                                    inactiveTrackColor = AuraColors.Divider,
                                ),
                            )
                        }
                        AesEncryptionToggleSection(
                            enabled = encryptOutput,
                            onEnabledChange = { encryptOutput = it },
                            password = outputPassword,
                            onPasswordChange = { outputPassword = it },
                        )
                        Button(
                            onClick = {
                                val fileName = (noteTitle.trim().ifEmpty { "AuraPDF_Note" })
                                    .replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".pdf"
                                startSafExport(fileName) {
                                    repository.createNotePdf(
                                        noteTitle,
                                        noteBody,
                                        notePageSize,
                                        noteFontSize,
                                        outputPassword.takeIf { encryptOutput },
                                    )
                                }
                            },
                            enabled = (noteBody.isNotBlank() || noteTitle.isNotBlank()) && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AuraColors.Primary,
                                contentColor = AuraColors.Background,
                                disabledContainerColor = AuraColors.PrimaryMuted,
                                disabledContentColor = AuraColors.TextMuted,
                            ),
                        ) {
                            Text("Generate & Save PDF")
                        }
                    }
                }

                if (isBusy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(color = AuraColors.Primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Processing PDF...", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage!!, color = AuraColors.Error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun AdobeToolGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuraCard(
        modifier = modifier.height(142.dp),
        cornerRadius = 16.dp,
        elevated = true,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
            }
        }
    }
}
