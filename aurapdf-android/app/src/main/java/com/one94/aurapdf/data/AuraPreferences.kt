package com.one94.aurapdf.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import uniffi.aurapdf_core.ReadingTheme

data class LibraryDocument(
    val uriString: String,
    val displayName: String,
    val pageCount: Int,
    val isEncrypted: Boolean,
    val lastOpenedMs: Long,
    val lastPage: Int = 0,
    val bookmarks: Set<Int> = emptySet(),
)

data class AuraSettings(
    val readingTheme: ReadingTheme = ReadingTheme.PURE_DARK,
    val isBookSwipeMode: Boolean = true,
    val biometricLockEnabled: Boolean = false,
)

class AuraPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("aurapdf_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): AuraSettings {
        val themeName = prefs.getString(KEY_THEME, ReadingTheme.PURE_DARK.name) ?: ReadingTheme.PURE_DARK.name
        val theme = runCatching { ReadingTheme.valueOf(themeName) }.getOrDefault(ReadingTheme.PURE_DARK)
        return AuraSettings(
            readingTheme = theme,
            isBookSwipeMode = prefs.getBoolean(KEY_BOOK_SWIPE, true),
            biometricLockEnabled = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false),
        )
    }

    fun saveSettings(settings: AuraSettings) {
        prefs.edit()
            .putString(KEY_THEME, settings.readingTheme.name)
            .putBoolean(KEY_BOOK_SWIPE, settings.isBookSwipeMode)
            .putBoolean(KEY_BIOMETRIC_LOCK, settings.biometricLockEnabled)
            .apply()
    }

    fun loadLibrary(): List<LibraryDocument> {
        val raw = prefs.getString(KEY_LIBRARY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val bmArr = obj.optJSONArray("bookmarks")
                    val bookmarks = buildSet {
                        if (bmArr != null) {
                            for (j in 0 until bmArr.length()) {
                                add(bmArr.getInt(j))
                            }
                        }
                    }
                    add(
                        LibraryDocument(
                            uriString = obj.getString("uri"),
                            displayName = obj.getString("name"),
                            pageCount = obj.optInt("pages", 1),
                            isEncrypted = obj.optBoolean("encrypted", false),
                            lastOpenedMs = obj.optLong("lastOpened", 0L),
                            lastPage = obj.optInt("lastPage", 0),
                            bookmarks = bookmarks,
                        ),
                    )
                }
            }.sortedByDescending { it.lastOpenedMs }
        }.getOrDefault(emptyList())
    }

    fun upsertDocument(entry: LibraryDocument): List<LibraryDocument> {
        val current = loadLibrary().toMutableList()
        val existingIdx = current.indexOfFirst { it.uriString == entry.uriString }
        val merged = if (existingIdx >= 0) {
            val prev = current[existingIdx]
            current.removeAt(existingIdx)
            entry.copy(
                lastPage = if (entry.lastPage > 0) entry.lastPage else prev.lastPage,
                bookmarks = if (entry.bookmarks.isNotEmpty()) entry.bookmarks else prev.bookmarks,
            )
        } else {
            entry
        }
        current.add(0, merged)
        val trimmed = current.take(40)
        persistLibrary(trimmed)
        return trimmed
    }

    fun updateReadingProgress(uriString: String, lastPage: Int, bookmarks: Set<Int>): List<LibraryDocument> {
        val updated = loadLibrary().map { item ->
            if (item.uriString == uriString) {
                item.copy(
                    lastPage = lastPage,
                    bookmarks = bookmarks,
                    lastOpenedMs = System.currentTimeMillis(),
                )
            } else {
                item
            }
        }
        persistLibrary(updated)
        return updated
    }

    fun removeDocument(uriString: String): List<LibraryDocument> {
        val filtered = loadLibrary().filterNot { it.uriString == uriString }
        persistLibrary(filtered)
        return filtered
    }

    private fun persistLibrary(items: List<LibraryDocument>) {
        val arr = JSONArray()
        for (doc in items) {
            val obj = JSONObject()
                .put("uri", doc.uriString)
                .put("name", doc.displayName)
                .put("pages", doc.pageCount)
                .put("encrypted", doc.isEncrypted)
                .put("lastOpened", doc.lastOpenedMs)
                .put("lastPage", doc.lastPage)
                .put("bookmarks", JSONArray(doc.bookmarks.sorted()))
            arr.put(obj)
        }
        prefs.edit().putString(KEY_LIBRARY, arr.toString()).apply()
    }

    companion object {
        private const val KEY_THEME = "reading_theme"
        private const val KEY_BOOK_SWIPE = "book_swipe_mode"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock"
        private const val KEY_LIBRARY = "library_docs_v1"
    }
}
