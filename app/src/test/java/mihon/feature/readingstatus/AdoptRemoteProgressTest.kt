package mihon.feature.readingstatus

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import kotlin.time.Instant

class AdoptRemoteProgressTest {

    private val lastCheck = Instant.fromEpochMilliseconds(1_000)

    @Test
    fun `marks what was read since, and nothing past it`() {
        val chapters = listOf(chapter("40", read = true), chapter("41"), chapter("42.5"), chapter("43"), chapter("44"))

        chapters.readElsewhere(40.0, 43.0, null).map { it.number } shouldBe listOf("41", "42.5", "43")
    }

    @Test
    fun `leaves older chapters the user skipped or marked unread`() {
        val chapters = listOf(chapter("5"), chapter("40"), chapter("41"))

        chapters.readElsewhere(40.0, 41.0, lastCheck).map { it.number } shouldBe listOf("41")
        chapters.readElsewhere(41.0, 41.0, lastCheck) shouldBe emptyList()
    }

    @Test
    fun `marks a chapter the source listed after it was read elsewhere`() {
        val chapters = listOf(chapter("41", fetchedAt = 2_000), chapter("42", fetchedAt = 2_000))

        chapters.readElsewhere(41.0, 41.0, lastCheck).map { it.number } shouldBe listOf("41")
    }

    @Test
    fun `leaves chapters without a number and a progress that went down`() {
        listOf(chapter(null), chapter("30")).readElsewhere(40.0, 35.0, lastCheck) shouldBe emptyList()
    }

    private fun chapter(number: String?, read: Boolean = false, fetchedAt: Long = 0) = Chapter.create().copy(
        number = number,
        read = read,
        dateFetch = Instant.fromEpochMilliseconds(fetchedAt),
    )
}
