package mihon.feature.readingstatus

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import mihon.core.common.extensions.toInstantOrNull
import mihon.domain.readingstatus.model.ReadingStatus
import mihon.domain.readingstatus.model.chosenReadingStatus
import mihon.sync.job.SyncJob
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaTracker
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/**
 * Changes the reading status of entries, here and on MyAnimeList when an account is linked.
 */
@Inject
@SingleIn(AppScope::class)
class SetReadingStatus(
    private val context: Context,
    private val getManga: GetManga,
    private val getFavorites: GetFavorites,
    private val updateManga: UpdateManga,
    private val getTracks: GetTracks,
    private val upsertTrack: UpsertTrack,
    private val trackerManager: TrackerManager,
    private val adoptRemoteProgress: AdoptRemoteProgress,
    private val trackPreferences: TrackPreferences,
) {

    enum class Result {
        /** There is no account to tell. */
        SavedHere,
        SavedOnMyAnimeList,

        /** MyAnimeList couldn't be reached; it's told with the next [refreshFromMyAnimeList]. */
        Pending,

        /** No title there is surely the same one, so the user has to pick it. */
        NotFound,
    }

    private val myAnimeList get() = trackerManager.myAnimeList

    private val refreshMutex = Mutex()

    /** Titles not found since the app started, not to search for them on every refresh. */
    private val unmatchedIds = ConcurrentHashMap.newKeySet<Long>()

    private var lastRefresh: TimeSource.Monotonic.ValueTimeMark? = null

    suspend fun await(mangaId: Long, status: ReadingStatus): Result {
        save(mangaId, status)
        SyncJob.onUserAction(context)
        return publish(mangaId, status)
    }

    /**
     * Saves them all first, so the library shows the change without waiting for MyAnimeList.
     *
     * @return how many entries had each result.
     */
    suspend fun awaitAll(mangaIds: List<Long>, status: ReadingStatus): Map<Result, Int> {
        mangaIds.forEach { save(it, status) }
        SyncJob.onUserAction(context)
        return mangaIds.map { publish(it, status) }.groupingBy { it }.eachCount()
    }

    /**
     * An entry that was waiting is being read again. MyAnimeList decides for the entries it tracks.
     */
    suspend fun onChapterRead(mangaId: Long) {
        val manga = getManga.await(mangaId) ?: return
        val isWaiting = when (manga.chosenReadingStatus) {
            ReadingStatus.PlanToRead, ReadingStatus.OnHold, ReadingStatus.Dropped -> true
            else -> false
        }
        if (!isWaiting || findTrack(mangaId) != null) return
        updateManga.await(MangaUpdate(mangaId) { viewerFlags = ReadingStatus.Reading.applyTo(manga.viewerFlags) })
    }

    /**
     * Takes what changed on MyAnimeList, from its site or another app, and sends what it still has to be told.
     *
     * @param force whether to ask even if it was asked moments ago.
     */
    suspend fun refreshFromMyAnimeList(force: Boolean = false) = refreshMutex.withLock {
        if (!myAnimeList.isLoggedIn) return@withLock
        if (!force && lastRefresh?.let { it.elapsedNow() < REFRESH_INTERVAL } == true) return@withLock

        try {
            val favorites = getFavorites.await()
            favorites.filter { ReadingStatus.isPending(it.viewerFlags) }.forEach { manga ->
                if (manga.id in unmatchedIds && findTrack(manga.id) == null) return@forEach
                val _ = manga.chosenReadingStatus?.let { publish(manga.id, it) }
            }

            val tracks = favorites.mapNotNull { findTrack(it.id) }
            if (tracks.isNotEmpty()) {
                val checkedAt = trackPreferences.myAnimeListCheckedAt.get().toInstantOrNull()
                val now = Clock.System.now()
                val list = myAnimeList.getList()
                tracks.forEach { track ->
                    val entry = list[track.remoteId] ?: return@forEach
                    val updated = track.copy(
                        status = entry.status,
                        score = entry.score,
                        lastChapterRead = entry.lastChapterRead,
                    )
                    // Before the track, whose progress is what tells the next check where this one got to
                    adoptRemoteProgress.await(track.mangaId, track.lastChapterRead, entry.lastChapterRead, checkedAt)
                    // Even an unchanged track may have a status this entry never took
                    upsertTrack.await(updated)
                }
                trackPreferences.myAnimeListCheckedAt.set(now.toEpochMilliseconds())
            }
            lastRefresh = TimeSource.Monotonic.markNow()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not refresh the reading statuses from MyAnimeList" }
        }
    }

    private suspend fun save(mangaId: Long, status: ReadingStatus) {
        val manga = getManga.await(mangaId) ?: return
        val flags = status.applyTo(manga.viewerFlags, isPending = myAnimeList.isLoggedIn)
        updateManga.await(MangaUpdate(mangaId) { viewerFlags = flags })
    }

    private suspend fun publish(mangaId: Long, status: ReadingStatus): Result {
        if (!myAnimeList.isLoggedIn) return Result.SavedHere
        return try {
            val track = findTrack(mangaId) ?: link(mangaId)
            // Stays pending, so it's sent once the user links the title by hand
            if (track == null) {
                unmatchedIds += mangaId
                return Result.NotFound
            }
            // Its progress may be ahead of what this device knows, and an update sends that along
            val remoteTrack = myAnimeList.refresh(track.toDbTrack())
            adoptRemoteProgress.await(mangaId, track.lastChapterRead, remoteTrack.last_chapter_read)
            // Reports a failure itself, and only stores the track once MyAnimeList has it
            myAnimeList.setRemoteStatus(remoteTrack, status.myAnimeListId)
            val isStored = findTrack(mangaId)?.status == status.myAnimeListId
            if (isStored) Result.SavedOnMyAnimeList else Result.Pending
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not send a reading status to MyAnimeList" }
            Result.Pending
        }
    }

    private suspend fun link(mangaId: Long): Track? {
        val manga = getManga.await(mangaId) ?: return null
        val match = findMatch(manga) ?: return null
        myAnimeList.register(match, mangaId)
        return findTrack(mangaId)?.also {
            adoptRemoteProgress.await(mangaId, knownProgress = 0.0, remoteProgress = it.lastChapterRead)
        }
    }

    private suspend fun findMatch(manga: Manga) = manga.trackers[MangaTracker.MyAnimeList]
        ?.toLongOrNull()
        ?.let { id -> myAnimeList.search("id:$id").firstOrNull() }
        ?: matchTitle(listOf(manga.title) + manga.altTitles, myAnimeList.search(manga.title)) {
            listOf(it.title) + it.alternative_titles
        }

    private suspend fun findTrack(mangaId: Long): Track? =
        getTracks.await(mangaId).find { it.trackerId == myAnimeList.id }

    private companion object {
        val REFRESH_INTERVAL = 2.minutes
    }
}

/**
 * The only candidate that goes by one of [titles], or null when none or several do: linking the wrong title
 * would change the wrong entry of the user's list.
 */
internal fun <T> matchTitle(titles: List<String>, candidates: List<T>, titlesOf: (T) -> List<String>): T? {
    val wanted = titles.mapNotNullTo(HashSet(), ::normalizeTitle)
    return candidates.singleOrNull { candidate -> titlesOf(candidate).any { normalizeTitle(it) in wanted } }
}

private fun normalizeTitle(title: String): String? =
    title.lowercase().filter(Char::isLetterOrDigit).ifEmpty { null }
