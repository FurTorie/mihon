package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.source.model.Source

data class LibraryItem(
    val libraryManga: LibraryManga,
    val downloadCount: Int,
    val unreadCount: Long,
    val isLocal: Boolean,
    val sourceName: String,
    val sourceLanguage: String,
    val badges: Badges,
) {
    val id: Long = libraryManga.id

    data class Badges(
        val downloadCount: Int,
        val unreadCount: Long,
        val isLocal: Boolean,
        val sourceLanguage: String,
        /** Null when it isn't shown, or when the entry has no chapters. */
        val progress: Progress?,
    )

    data class Progress(
        val read: Long,
        val total: Long,
        val isOnMyAnimeList: Boolean = false,
        val source: Source? = null,
    ) {
        val unread: Long = total - read
        val fraction: Float = if (total > 0) read.toFloat() / total else 0f
    }
}
