package com.one94.aurapdf.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.aurapdf_core.DocumentMeta
import uniffi.aurapdf_core.EncryptionOptions
import uniffi.aurapdf_core.ImageInput
import uniffi.aurapdf_core.PageSizePreset
import uniffi.aurapdf_core.PdfDocument
import uniffi.aurapdf_core.ReadingTheme
import uniffi.aurapdf_core.RenderedBitmap
import uniffi.aurapdf_core.TileRect
import uniffi.aurapdf_core.atomicWriteFile
import uniffi.aurapdf_core.createPdfFromImages
import uniffi.aurapdf_core.createPdfFromNote
import uniffi.aurapdf_core.mergePdfs
import uniffi.aurapdf_core.splitPdfByRanges
import java.io.File
import java.nio.ByteBuffer

data class OpenedPdfSession(
    val uriString: String,
    val displayName: String,
    val document: PdfDocument,
    val meta: DocumentMeta,
)

class PdfRepository(private val context: Context) {
    // Cache decoded page bitmaps up to 48 MiB to keep mobile scrolling & swipe silky-smooth.
    private val bitmapCache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun clearRenderCache() {
        bitmapCache.evictAll()
    }

    suspend fun readBytes(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected file")
    }

    fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Document.pdf"
    }

    suspend fun openFromUri(uri: Uri, password: String?): OpenedPdfSession = withContext(Dispatchers.IO) {
        val bytes = readBytes(uri)
        val doc = PdfDocument.open(bytes, password)
        val meta = doc.metadata()
        val name = resolveDisplayName(uri)
        OpenedPdfSession(
            uriString = uri.toString(),
            displayName = name,
            document = doc,
            meta = meta,
        )
    }

    suspend fun renderPageBitmap(
        docId: String,
        document: PdfDocument,
        pageIndex: Int,
        scale: Float,
        theme: ReadingTheme,
        preview: Boolean = false,
    ): Bitmap = withContext(Dispatchers.Default) {
        val key = "$docId:$pageIndex:${(scale * 100).toInt()}:${theme.name}:$preview"
        bitmapCache.get(key)?.let { return@withContext it }

        val rendered = document.renderPage(pageIndex.toUInt(), scale, theme, preview)
        val bitmap = rendered.toAndroidBitmap()
        if (bitmap.byteCount <= 16 * 1024 * 1024) {
            bitmapCache.put(key, bitmap)
        }
        bitmap
    }

    suspend fun renderTileBitmap(
        document: PdfDocument,
        pageIndex: Int,
        scale: Float,
        tile: TileRect,
        theme: ReadingTheme,
    ): Bitmap = withContext(Dispatchers.Default) {
        document.renderTile(pageIndex.toUInt(), scale, tile, theme).toAndroidBitmap()
    }

    suspend fun extractPageText(document: PdfDocument, pageIndex: Int): String =
        withContext(Dispatchers.Default) {
            document.extractPageText(pageIndex.toUInt())
        }

    suspend fun saveEncryptedCopy(document: PdfDocument, password: String): ByteArray =
        withContext(Dispatchers.Default) {
            document.saveEncrypted(EncryptionOptions(userPassword = password, ownerPassword = null))
        }

    suspend fun compileImagesToPdf(
        imageUris: List<Uri>,
        password: String?,
    ): ByteArray = withContext(Dispatchers.IO) {
        val inputs = imageUris.mapIndexed { idx, uri ->
            val name = resolveDisplayName(uri).ifBlank { "image_${idx + 1}.jpg" }
            ImageInput(name = name, bytes = readBytes(uri))
        }
        val enc = password?.takeIf { it.isNotEmpty() }?.let {
            EncryptionOptions(userPassword = it, ownerPassword = null)
        }
        createPdfFromImages(inputs, enc)
    }

    suspend fun mergePdfUris(
        entries: List<Pair<Uri, String?>>,
        password: String?,
    ): ByteArray = withContext(Dispatchers.IO) {
        val bytesList = entries.map { readBytes(it.first) }
        val passwords = entries.map { it.second }
        val enc = password?.takeIf { it.isNotEmpty() }?.let {
            EncryptionOptions(userPassword = it, ownerPassword = null)
        }
        mergePdfs(bytesList, passwords, enc)
    }

    suspend fun splitPdfUri(
        uri: Uri,
        inputPassword: String?,
        rangesSpec: String,
        outputPassword: String?,
    ): ByteArray = withContext(Dispatchers.IO) {
        val bytes = readBytes(uri)
        val enc = outputPassword?.takeIf { it.isNotEmpty() }?.let {
            EncryptionOptions(userPassword = it, ownerPassword = null)
        }
        splitPdfByRanges(bytes, inputPassword, rangesSpec, enc)
    }

    suspend fun createNotePdf(
        title: String,
        body: String,
        pageSize: PageSizePreset,
        fontSize: Float,
        password: String?,
    ): ByteArray = withContext(Dispatchers.Default) {
        val enc = password?.takeIf { it.isNotEmpty() }?.let {
            EncryptionOptions(userPassword = it, ownerPassword = null)
        }
        createPdfFromNote(title, body, pageSize, fontSize, null, enc)
    }

    /**
     * Stages the output bytes atomically in app-private storage (write + fsync + rename via Rust)
     * before streaming them to the user-chosen SAF destination URI.
     */
    suspend fun writePdfToSafUri(destinationUri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val stagedDir = File(context.filesDir, "staged")
        val stagedFile = File(stagedDir, "export_${System.currentTimeMillis()}.pdf")
        try {
            atomicWriteFile(stagedFile.absolutePath, bytes)
            context.contentResolver.openOutputStream(destinationUri, "wt")?.use { out ->
                stagedFile.inputStream().use { input ->
                    input.copyTo(out)
                }
                out.flush()
            } ?: error("Unable to open destination file")
        } finally {
            stagedFile.delete()
        }
    }

    private fun RenderedBitmap.toAndroidBitmap(): Bitmap {
        val w = width.toInt().coerceAtLeast(1)
        val h = height.toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(rgbaBytes))
        return bitmap
    }
}
