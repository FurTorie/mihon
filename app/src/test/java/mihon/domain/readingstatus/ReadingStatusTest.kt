package mihon.domain.readingstatus

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import mihon.domain.readingstatus.interactor.AdoptMyAnimeListStatus
import mihon.domain.readingstatus.model.ReadingStatus
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.track.model.Track

class ReadingStatusTest {

    // Reading mode and orientation, all bits set
    private val readerFlags = 0x3FL

    @Test
    fun `a status leaves the reader settings alone and survives a backup's Int`() {
        ReadingStatus.entries.forEach { status ->
            listOf(true, false).forEach { isPending ->
                val flags = status.applyTo(readerFlags, isPending)

                ReadingStatus.fromViewerFlags(flags) shouldBe status
                ReadingStatus.isPending(flags) shouldBe isPending
                flags and ReadingStatus.MASK.inv() shouldBe readerFlags
                flags.toInt().toLong() shouldBe flags
            }
        }
    }

    @Test
    fun `an entry nobody sorted has no chosen status`() {
        ReadingStatus.fromViewerFlags(readerFlags) shouldBe null
    }

    @Test
    fun `a new status replaces the previous one`() {
        val flags = ReadingStatus.Dropped.applyTo(ReadingStatus.Rereading.applyTo(0, isPending = true))

        ReadingStatus.fromViewerFlags(flags) shouldBe ReadingStatus.Dropped
        ReadingStatus.isPending(flags) shouldBe false
    }

    @Test
    fun `a guess follows the progress`() {
        ReadingStatus.guess(hasStarted = false, hasUnread = true, isPublished = true) shouldBe ReadingStatus.PlanToRead
        ReadingStatus.guess(hasStarted = true, hasUnread = true, isPublished = true) shouldBe ReadingStatus.Reading
        ReadingStatus.guess(hasStarted = true, hasUnread = false, isPublished = false) shouldBe ReadingStatus.Reading
        ReadingStatus.guess(hasStarted = true, hasUnread = false, isPublished = true) shouldBe ReadingStatus.Completed
    }

    @Test
    fun `an entry takes the status MyAnimeList has`() = runTest {
        adopt(flags = readerFlags, remote = ReadingStatus.OnHold) shouldBe ReadingStatus.OnHold.applyTo(readerFlags)
    }

    @Test
    fun `a status still to be sent isn't undone by an older one`() = runTest {
        val flags = ReadingStatus.OnHold.applyTo(0, isPending = true)

        adopt(flags, remote = ReadingStatus.Reading) shouldBe null
    }

    @Test
    fun `a status MyAnimeList received is no longer pending`() = runTest {
        val flags = ReadingStatus.OnHold.applyTo(0, isPending = true)

        adopt(flags, remote = ReadingStatus.OnHold) shouldBe ReadingStatus.OnHold.applyTo(0)
    }

    /** The flags written, or null when nothing was. */
    private suspend fun adopt(flags: Long, remote: ReadingStatus): Long? {
        val repository = mockk<MangaRepository>()
        val update = slot<MangaUpdate>()
        coEvery { repository.getMangaById(1) } returns Manga.create().copy(id = 1, viewerFlags = flags)
        coEvery { repository.update(capture(update)) } returns true
        val track = mockk<Track>()
        every { track.trackerId } returns 1
        every { track.mangaId } returns 1
        every { track.status } returns remote.myAnimeListId

        AdoptMyAnimeListStatus(repository).await(track)

        if (!update.isCaptured) coVerify(exactly = 0) { val _ = repository.update(any()) }
        return if (update.isCaptured) update.captured.viewerFlags else null
    }
}
