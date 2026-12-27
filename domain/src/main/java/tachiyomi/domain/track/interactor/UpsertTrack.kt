package tachiyomi.domain.track.interactor

import dev.zacsweers.metro.Inject
import logcat.LogPriority
import mihon.domain.readingstatus.interactor.AdoptMyAnimeListStatus
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.track.model.Track
import tachiyomi.domain.track.repository.TrackRepository

@Inject
class UpsertTrack(
    private val trackRepository: TrackRepository,
    private val adoptMyAnimeListStatus: AdoptMyAnimeListStatus,
) {

    suspend fun await(track: Track) {
        try {
            trackRepository.upsert(track)
            adoptMyAnimeListStatus.await(track)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
        }
    }

    suspend fun awaitAll(tracks: List<Track>) {
        try {
            trackRepository.upsertAll(tracks)
            tracks.forEach { adoptMyAnimeListStatus.await(it) }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
        }
    }
}
