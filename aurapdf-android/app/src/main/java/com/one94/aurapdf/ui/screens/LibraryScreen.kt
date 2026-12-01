package com.one94.aurapdf.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.one94.aurapdf.data.LibraryDocument
import com.one94.aurapdf.ui.components.AuraCard
import com.one94.aurapdf.ui.icons.AuraIcons
import com.one94.aurapdf.ui.theme.AuraColors

@Composable
fun LibraryScreen(
    documents: List<LibraryDocument>,
    onPickPdf: () -> Unit,
    onOpenDocument: (LibraryDocument) -> Unit,
    onToggleBookmarkCurrentPage: (LibraryDocument) -> Unit,
    onExportEncrypted: (LibraryDocument) -> Unit,
    onRemoveDocument: (LibraryDocument) -> Unit,
    contentPadding: PaddingValues,
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(documents, searchQuery) {
        if (searchQuery.isBlank()) {
            documents
        } else {
            documents.filter { it.displayName.contains(searchQuery.trim(), ignoreCase = true) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Adobe Acrobat-style Clean Top App Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AuraColors.NavBarSurface)
                .statusBarsPadding(),
        ) {
            if (searchExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        searchExpanded = false
                        searchQuery = ""
                    }) {
                        Icon(AuraIcons.Back, "Close search", tint = AuraColors.TextPrimary)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text("Search recent PDFs...", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextMuted)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = AuraColors.TextPrimary,
                                fontSize = 16.sp,
                            ),
                            cursorBrush = SolidColor(AuraColors.Primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(AuraIcons.Close, "Clear", tint = AuraColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(start = 18.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AuraPDF", style = MaterialTheme.typography.headlineMedium, color = AuraColors.TextPrimary)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(AuraColors.EmeraldBg)
                                .border(1.dp, Color(0x4010B981), RoundedCornerShape(50.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = AuraIcons.ShieldOffline,
                                contentDescription = null,
                                tint = AuraColors.Emerald,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                "Offline",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraColors.Emerald,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { searchExpanded = true }) {
                            Icon(AuraIcons.Search, "Search PDFs", tint = AuraColors.TextPrimary, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onPickPdf) {
                            Icon(AuraIcons.FolderOpen, "Open PDF File", tint = AuraColors.TextPrimary, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
            HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)
        }

        if (documents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = contentPadding.calculateBottomPadding() + 80.dp, start = 24.dp, end = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                AuraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AuraColors.PdfCoralBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(AuraIcons.PdfDoc, null, tint = AuraColors.PdfCoral, modifier = Modifier.size(28.dp))
                        }
                        Text("No Recent Files", style = MaterialTheme.typography.titleLarge, color = AuraColors.TextPrimary)
                        Text(
                            "Open any PDF from your device via Storage Access Framework, or tap + to create a PDF from images or notes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraColors.TextSecondary,
                        )
                        Button(
                            onClick = onPickPdf,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AuraColors.Primary,
                                contentColor = AuraColors.Background,
                            ),
                        ) {
                            Text("Open PDF")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 88.dp,
                ),
            ) {
                item {
                    Text(
                        text = if (searchQuery.isBlank()) "RECENT FILES" else "RESULTS (${filtered.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.TextMuted,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }

                items(filtered, key = { it.uriString }) { doc ->
                    AdobeRecentFileRow(
                        doc = doc,
                        onOpen = { onOpenDocument(doc) },
                        onToggleBookmark = { onToggleBookmarkCurrentPage(doc) },
                        onExportEncrypted = { onExportEncrypted(doc) },
                        onRemove = { onRemoveDocument(doc) },
                    )
                    HorizontalDivider(
                        color = AuraColors.Divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AdobeRecentFileRow(
    doc: LibraryDocument,
    onOpen: () -> Unit,
    onToggleBookmark: () -> Unit,
    onExportEncrypted: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val totalPages = doc.pageCount.coerceAtLeast(1)
    val currentPage = (doc.lastPage + 1).coerceIn(1, totalPages)
    val progress = currentPage.toFloat() / totalPages.toFloat()
    val isCurrentBookmarked = doc.lastPage in doc.bookmarks

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Crisp red/coral PDF document thumbnail badge
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 50.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(AuraColors.PdfCoralBg)
                .border(1.dp, Color(0x55E5484D), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "PDF",
                    color = AuraColors.PdfCoral,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                )
                if (doc.isEncrypted) {
                    Spacer(Modifier.height(2.dp))
                    Icon(AuraIcons.Lock, null, tint = AuraColors.Amber, modifier = Modifier.size(11.dp))
                }
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = doc.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = AuraColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Page $currentPage of $totalPages",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraColors.TextMuted,
                )
                if (doc.bookmarks.isNotEmpty()) {
                    Text(
                        text = "• ${doc.bookmarks.size} bookmarked",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.Primary,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = AuraColors.Primary,
                trackColor = AuraColors.Divider,
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(AuraIcons.MoreVert, "Document actions", tint = AuraColors.TextSecondary, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = AuraColors.SurfaceElevated,
            ) {
                DropdownMenuItem(
                    text = { Text("Open", color = AuraColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onOpen()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            if (isCurrentBookmarked) "Remove Page $currentPage Bookmark" else "Bookmark Page $currentPage",
                            color = AuraColors.TextPrimary,
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleBookmark()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Export Encrypted (AES-256)", color = AuraColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onExportEncrypted()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Remove from Recents", color = AuraColors.Error) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    },
                )
            }
        }
    }
}
