package com.one94.aurapdf.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.one94.aurapdf.data.OpenedPdfSession
import com.one94.aurapdf.data.PdfRepository
import com.one94.aurapdf.ui.components.AuraCard
import com.one94.aurapdf.ui.components.AuraFilterChip
import com.one94.aurapdf.ui.components.auraOutlinedButtonColors
import com.one94.aurapdf.ui.components.auraTextFieldColors
import com.one94.aurapdf.ui.icons.AuraIcons
import com.one94.aurapdf.ui.theme.AuraColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.aurapdf_core.OutlineNode
import uniffi.aurapdf_core.PageDimension
import uniffi.aurapdf_core.PdfDocument
import uniffi.aurapdf_core.ReadingTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    session: OpenedPdfSession,
    repository: PdfRepository,
    initialPage: Int,
    initialBookmarks: Set<Int>,
    initialTheme: ReadingTheme,
    initialBookSwipeMode: Boolean,
    onProgressChanged: (lastPage: Int, bookmarks: Set<Int>) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val totalPages = session.meta.pageCount.toInt().coerceAtLeast(1)

    var currentPage by remember { mutableIntStateOf(initialPage.coerceIn(0, totalPages - 1)) }
    var bookmarks by remember { mutableStateOf(initialBookmarks) }
    var activeTheme by remember { mutableStateOf(initialTheme) }
    var isBookSwipeMode by remember { mutableStateOf(initialBookSwipeMode) }
    var showHud by remember { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showNavSheet by remember { mutableStateOf(false) }
    var showEncryptDialog by remember { mutableStateOf(false) }
    var extractedTextDialog by remember { mutableStateOf<String?>(null) }
    var pendingEncryptedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val pagerState = rememberPagerState(
        initialPage = currentPage,
        pageCount = { totalPages },
    )
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)

    val saveEncryptedSaf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { destUri: Uri? ->
        val bytes = pendingEncryptedBytes
        pendingEncryptedBytes = null
        if (destUri != null && bytes != null) {
            scope.launch {
                runCatching { repository.writePdfToSafUri(destUri, bytes) }
                    .onSuccess { statusBanner = "Encrypted PDF saved securely." }
                    .onFailure { statusBanner = it.message ?: "Failed to save encrypted PDF." }
            }
        }
    }

    LaunchedEffect(pagerState.currentPage, isBookSwipeMode) {
        if (isBookSwipeMode) {
            currentPage = pagerState.currentPage
            onProgressChanged(currentPage, bookmarks)
        }
    }

    val firstVisiblePage by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }
    LaunchedEffect(firstVisiblePage, isBookSwipeMode) {
        if (!isBookSwipeMode) {
            currentPage = firstVisiblePage.coerceIn(0, totalPages - 1)
            onProgressChanged(currentPage, bookmarks)
        }
    }

    fun jumpToPage(target: Int) {
        val clamped = target.coerceIn(0, totalPages - 1)
        currentPage = clamped
        onProgressChanged(clamped, bookmarks)
        scope.launch {
            if (isBookSwipeMode) {
                pagerState.scrollToPage(clamped)
            } else {
                listState.scrollToItem(clamped)
            }
        }
    }

    fun toggleBookmark(page: Int) {
        bookmarks = if (page in bookmarks) bookmarks - page else bookmarks + page
        onProgressChanged(currentPage, bookmarks)
    }

    BackHandler {
        onProgressChanged(currentPage, bookmarks)
        onBack()
    }

    val canvasColor = when (activeTheme) {
        ReadingTheme.PURE_DARK -> Color.Black
        ReadingTheme.WARM_SEPIA -> Color(0xFF1F1912)
        ReadingTheme.LIGHT -> Color(0xFF121621)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor),
    ) {
        if (isBookSwipeMode) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { pageIdx ->
                val dim = session.meta.pages.getOrElse(pageIdx) {
                    PageDimension(612f, 792f, 0u)
                }
                ZoomablePdfPage(
                    docId = session.uriString,
                    document = session.document,
                    repository = repository,
                    pageIndex = pageIdx,
                    dimension = dim,
                    theme = activeTheme,
                    fillHeight = true,
                    onTapCenter = { showHud = !showHud },
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(top = 74.dp, bottom = 92.dp, start = 8.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(session.meta.pages) { pageIdx, dim ->
                    ZoomablePdfPage(
                        docId = session.uriString,
                        document = session.document,
                        repository = repository,
                        pageIndex = pageIdx,
                        dimension = dim,
                        theme = activeTheme,
                        fillHeight = false,
                        onTapCenter = { showHud = !showHud },
                    )
                }
            }
        }

        // Adobe Acrobat-style Auto-Hiding Top Bar
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xE6111620))
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        onProgressChanged(currentPage, bookmarks)
                        onBack()
                    }) {
                        Icon(AuraIcons.Back, "Back", tint = AuraColors.TextPrimary)
                    }
                    Text(
                        text = session.meta.title?.takeIf { it.isNotBlank() } ?: session.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = AuraColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { toggleBookmark(currentPage) }) {
                        val bookmarked = currentPage in bookmarks
                        Icon(
                            imageVector = if (bookmarked) AuraIcons.BookmarkFilled else AuraIcons.BookmarkOutline,
                            contentDescription = "Bookmark",
                            tint = if (bookmarked) AuraColors.Primary else AuraColors.TextPrimary,
                        )
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(AuraIcons.MoreVert, "More Options", tint = AuraColors.TextPrimary)
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = AuraColors.SurfaceElevated,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Bookmarks & Contents", color = AuraColors.TextPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    showNavSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Read Page Text", color = AuraColors.TextPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    scope.launch {
                                        extractedTextDialog = runCatching {
                                            repository.extractPageText(session.document, currentPage)
                                        }.getOrElse { "Unable to extract text: ${it.message}" }
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Export Encrypted (AES-256)", color = AuraColors.TextPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    showEncryptDialog = true
                                },
                            )
                        }
                    }
                }
                HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)
            }
        }

        // Adobe-style Auto-Hiding Bottom Floating Pill Bar (Scrubber + Scroll Toggle + Theme Switcher)
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            val pillShape = RoundedCornerShape(28.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(Color(0xEA141A26))
                    .border(1.dp, AuraColors.BorderSubtle, pillShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${currentPage + 1} / $totalPages",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraColors.TextPrimary,
                )
                Spacer(Modifier.width(8.dp))
                if (totalPages > 1) {
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { jumpToPage(it.toInt()) },
                        valueRange = 0f..(totalPages - 1).toFloat(),
                        steps = (totalPages - 2).coerceAtLeast(0),
                        colors = SliderDefaults.colors(
                            thumbColor = AuraColors.Primary,
                            activeTrackColor = AuraColors.Primary,
                            inactiveTrackColor = AuraColors.Divider,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButton(onClick = {
                    val targetPage = currentPage
                    isBookSwipeMode = !isBookSwipeMode
                    scope.launch {
                        if (isBookSwipeMode) {
                            pagerState.scrollToPage(targetPage)
                        } else {
                            listState.scrollToItem(targetPage)
                        }
                    }
                }) {
                    Icon(
                        imageVector = if (isBookSwipeMode) AuraIcons.VerticalScroll else AuraIcons.BookSwipe,
                        contentDescription = "Toggle Page Swipe vs Continuous Scroll",
                        tint = AuraColors.Primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = { showThemeSheet = true }) {
                    Icon(
                        imageVector = AuraIcons.ThemePalette,
                        contentDescription = "Reading Theme",
                        tint = AuraColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        statusBanner?.let { msg ->
            AuraCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp, start = 18.dp, end = 18.dp),
                cornerRadius = 12.dp,
                elevated = true,
                onClick = { statusBanner = null },
            ) {
                Text(msg, modifier = Modifier.padding(14.dp), color = AuraColors.Emerald)
            }
        }
    }

    if (showThemeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            containerColor = AuraColors.Surface,
            contentColor = AuraColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Reading Theme", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AuraFilterChip("Dark", activeTheme == ReadingTheme.PURE_DARK, {
                        activeTheme = ReadingTheme.PURE_DARK
                        showThemeSheet = false
                    })
                    AuraFilterChip("Sepia", activeTheme == ReadingTheme.WARM_SEPIA, {
                        activeTheme = ReadingTheme.WARM_SEPIA
                        showThemeSheet = false
                    })
                    AuraFilterChip("Light", activeTheme == ReadingTheme.LIGHT, {
                        activeTheme = ReadingTheme.LIGHT
                        showThemeSheet = false
                    })
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showNavSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNavSheet = false },
            containerColor = AuraColors.Surface,
            contentColor = AuraColors.TextPrimary,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                item {
                    Text("Bookmarks & Table of Contents", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                showNavSheet = false
                                scope.launch {
                                    extractedTextDialog = runCatching {
                                        repository.extractPageText(session.document, currentPage)
                                    }.getOrElse { "Unable to extract text: ${it.message}" }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = auraOutlinedButtonColors(),
                            border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Read Page Text")
                        }
                        OutlinedButton(
                            onClick = {
                                showNavSheet = false
                                showEncryptDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = auraOutlinedButtonColors(),
                            border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("AES-256 Copy")
                        }
                    }
                }
                item {
                    Text("Bookmarks (${bookmarks.size})", style = MaterialTheme.typography.titleMedium, color = AuraColors.Primary)
                }
                if (bookmarks.isEmpty()) {
                    item {
                        Text(
                            "No bookmarks yet. Tap the bookmark icon in the top bar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraColors.TextSecondary,
                        )
                    }
                } else {
                    itemsIndexed(bookmarks.sorted()) { _, page ->
                        AuraCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 12.dp,
                            elevated = true,
                            onClick = {
                                jumpToPage(page)
                                showNavSheet = false
                            },
                        ) {
                            Text(
                                "Page ${page + 1}",
                                modifier = Modifier.padding(14.dp),
                                color = AuraColors.TextPrimary,
                            )
                        }
                    }
                }

                if (session.meta.outline.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("Table of Contents", style = MaterialTheme.typography.titleMedium, color = AuraColors.Indigo)
                    }
                    val flattened = flattenOutline(session.meta.outline, 0)
                    itemsIndexed(flattened) { _, (depth, node) ->
                        AuraCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (depth * 14).dp),
                            cornerRadius = 12.dp,
                            elevated = true,
                            onClick = {
                                node.page?.let { p -> jumpToPage(p.toInt()) }
                                showNavSheet = false
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(node.title, modifier = Modifier.weight(1f), color = AuraColors.TextPrimary)
                                node.page?.let { p ->
                                    Text("${p + 1u}", color = AuraColors.Primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEncryptDialog) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEncryptDialog = false },
            containerColor = AuraColors.Surface,
            title = { Text("Save AES-256 Encrypted Copy", color = AuraColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it },
                    label = { Text("New PDF Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = auraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEncryptDialog = false
                        scope.launch {
                            runCatching {
                                repository.saveEncryptedCopy(session.document, pw)
                            }.onSuccess { bytes ->
                                pendingEncryptedBytes = bytes
                                saveEncryptedSaf.launch("Protected_${session.displayName}")
                            }.onFailure {
                                statusBanner = it.message ?: "Encryption failed."
                            }
                        }
                    },
                    enabled = pw.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuraColors.Primary,
                        contentColor = AuraColors.Background,
                    ),
                ) {
                    Text("Encrypt & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptDialog = false }) {
                    Text("Cancel", color = AuraColors.TextSecondary)
                }
            },
        )
    }

    extractedTextDialog?.let { content ->
        AlertDialog(
            onDismissRequest = { extractedTextDialog = null },
            containerColor = AuraColors.Surface,
            title = { Text("Page ${currentPage + 1} Text", color = AuraColors.TextPrimary) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    item {
                        Text(content.ifBlank { "No extractable text on this page." }, color = AuraColors.TextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { extractedTextDialog = null }) {
                    Text("Done", color = AuraColors.Primary)
                }
            },
        )
    }
}

@Composable
private fun ZoomablePdfPage(
    docId: String,
    document: PdfDocument,
    repository: PdfRepository,
    pageIndex: Int,
    dimension: PageDimension,
    theme: ReadingTheme,
    fillHeight: Boolean,
    onTapCenter: () -> Unit,
) {
    val density = LocalDensity.current
    var zoom by remember(pageIndex) { mutableFloatStateOf(1f) }
    var pan by remember(pageIndex) { mutableStateOf(Offset.Zero) }
    var bitmap by remember(docId, pageIndex, theme) { mutableStateOf<Bitmap?>(null) }

    val pageAspect = (dimension.widthPt / dimension.heightPt.coerceAtLeast(1f)).coerceIn(0.25f, 4f)

    BoxWithConstraints(
        modifier = if (fillHeight) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(pageAspect)
        },
        contentAlignment = Alignment.Center,
    ) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(360f)
        val baseScale = (widthPx / dimension.widthPt.coerceAtLeast(1f)).coerceIn(0.5f, 3.5f)
        val renderMultiplier = if (zoom > 1.3f) zoom.coerceAtMost(3.2f) else 1.25f

        LaunchedEffect(docId, pageIndex, theme, renderMultiplier) {
            if (zoom > 1.3f) {
                delay(140)
            }
            val targetScale = (baseScale * renderMultiplier).coerceIn(0.6f, 5.5f)
            runCatching {
                repository.renderPageBitmap(docId, document, pageIndex, targetScale, theme)
            }.onSuccess { bmp ->
                bitmap = bmp
            }
        }

        val gestureMod = Modifier
            .pointerInput(pageIndex) {
                detectTapGestures(
                    onTap = { onTapCenter() },
                    onDoubleTap = {
                        if (zoom > 1.15f) {
                            zoom = 1f
                            pan = Offset.Zero
                        } else {
                            zoom = 2.4f
                        }
                    },
                )
            }
            .pointerInput(pageIndex) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || zoom > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newZoom = (zoom * zoomChange).coerceIn(1f, 4.5f)
                            zoom = newZoom
                            pan = if (newZoom <= 1.02f) Offset.Zero else pan + panChange
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }

        val currentBitmap = bitmap
        if (currentBitmap == null) {
            CircularProgressIndicator(color = AuraColors.Primary, modifier = Modifier.size(28.dp))
        } else {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(4.dp))
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = pan.x
                        translationY = pan.y
                    }
                    .then(gestureMod),
            )
        }
    }
}

private fun flattenOutline(nodes: List<OutlineNode>, depth: Int): List<Pair<Int, OutlineNode>> = buildList {
    for (node in nodes) {
        add(depth to node)
        if (node.children.isNotEmpty()) {
            addAll(flattenOutline(node.children, depth + 1))
        }
    }
}
