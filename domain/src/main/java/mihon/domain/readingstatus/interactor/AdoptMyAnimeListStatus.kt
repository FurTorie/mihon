package mihon.domain.readingstatus.interactor

import dev.zacsweers.metro.Inject
import mihon.domain.readingstatus.model.ReadingStatus
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.track.model.Track

/**
 * Gives an entry the status its MyAnimeList track has.
 */
@Inject
class AdoptMyAnimeListStatus(
    private val mangaRepository: MangaRepository,
) {

    suspend fun await(track: Track) {
        if (track.trackerId != MY_ANIME_LIST_ID) return
        val status = ReadingStatus.fromMyAnimeList(track.status) ?: return

        val flags = mangaRepository.getMangaById(track.mangaId).viewerFlags
        // A status chosen here that MyAnimeList hasn't received yet is the newer one
        if (ReadingStatus.isPending(flags) && ReadingStatus.fromViewerFlags(flags) != status) return

        val updatedFlags = status.applyTo(flags)
        if (updatedFlags == flags) return
        val _ = mangaRepository.update(MangaUpdate(track.mangaId) { viewerFlags = updatedFlags })
    }

    companion object {
        const val MY_ANIME_LIST_ID = 1L
    }
}
