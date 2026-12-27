package mihon.feature.readingstatus

import dev.zacsweers.metro.Inject
import eu.kanade.domain.chapter.interactor.SetReadStatus
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import kotlin.time.Instant

/**
 * Marks as read the chapters read in another app, going by the progress a tracker reports.
 */
@Inject
class AdoptRemoteProgress(
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val setReadStatus: SetReadStatus,
) {

    /**
     * @param knownProgress what this device last knew the tracker to say.
     * @param checkedAt when it was last asked, for chapters that arrived since; null to leave those out.
     */
    suspend fun await(mangaId: Long, knownProgress: Double, remoteProgress: Double, checkedAt: Instant? = null) {
        if (remoteProgress <= 0) return
        val chapters = getChaptersByMangaId.await(mangaId)
            .readElsewhere(knownProgress, remoteProgress, checkedAt)
        if (chapters.isEmpty()) return
        val _ = setReadStatus.await(read = true, chapters = chapters.toTypedArray())
    }
}

/**
 * Only what the tracker moved past since [knownProgress], so older chapters the user skipped or marked unread
 * stay as they are. A chapter the source listed after the tracker had already passed it counts too.
 */
internal fun List<Chapter>.readElsewhere(
    knownProgress: Double,
    remoteProgress: Double,
    checkedAt: Instant?,
): List<Chapter> = filter { chapter ->
    val isNew = checkedAt != null && chapter.dateFetch > checkedAt
    !chapter.read &&
        chapter.isRecognizedNumber &&
        chapter.chapterNumber <= remoteProgress &&
        (chapter.chapterNumber > knownProgress || isNew)
}
