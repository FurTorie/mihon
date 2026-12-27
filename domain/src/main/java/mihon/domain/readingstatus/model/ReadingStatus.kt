package mihon.domain.readingstatus.model

import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus

/**
 * Where the user is with an entry, in MyAnimeList's terms.
 *
 * The chosen one lives in the high bits of [Manga.viewerFlags], which backups and the sync already carry.
 */
enum class ReadingStatus(private val code: Long, val myAnimeListId: Long) {
    Reading(1, 1),
    PlanToRead(5, 6),
    OnHold(3, 3),
    Completed(2, 2),
    Dropped(4, 4),
    Rereading(6, 7),
    ;

    /**
     * @param isPending whether MyAnimeList still has to be told.
     */
    fun applyTo(viewerFlags: Long, isPending: Boolean = false): Long {
        val pendingFlag = if (isPending) PENDING_FLAG else 0L
        return (viewerFlags and MASK.inv()) or (code shl SHIFT) or pendingFlag
    }

    companion object {
        private const val SHIFT = 24
        private const val PENDING_FLAG = 0x8L shl SHIFT

        /** Every bit of the viewer flags that belongs to the reading status. */
        const val MASK = 0xFL shl SHIFT

        fun fromViewerFlags(viewerFlags: Long): ReadingStatus? {
            val code = (viewerFlags shr SHIFT) and 0x7L
            return entries.find { it.code == code }
        }

        fun isPending(viewerFlags: Long): Boolean = viewerFlags and PENDING_FLAG != 0L

        fun fromMyAnimeList(id: Long): ReadingStatus? = entries.find { it.myAnimeListId == id }

        /** The status an entry shows before the user picks one. */
        fun guess(hasStarted: Boolean, hasUnread: Boolean, isPublished: Boolean): ReadingStatus = when {
            !hasStarted -> PlanToRead
            isPublished && !hasUnread -> Completed
            else -> Reading
        }
    }
}

val Manga.chosenReadingStatus: ReadingStatus?
    get() = ReadingStatus.fromViewerFlags(viewerFlags)

val LibraryManga.readingStatus: ReadingStatus
    get() = manga.chosenReadingStatus ?: ReadingStatus.guess(
        hasStarted = hasStarted,
        hasUnread = unreadCount > 0,
        isPublished = manga.status == MangaStatus.Completed,
    )
