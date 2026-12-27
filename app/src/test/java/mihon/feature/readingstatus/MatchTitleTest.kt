package mihon.feature.readingstatus

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MatchTitleTest {

    private val soloLeveling = listOf("Na Honjaman Level Up", "Solo Leveling")
    private val ragnarok = listOf("Na Honjaman Level Up: Ragnarok", "Solo Leveling: Ragnarok")

    @Test
    fun `finds a title by its English name, whatever the punctuation`() {
        match("Solo Leveling", soloLeveling, ragnarok) shouldBe soloLeveling
        match("Solo leveling - Ragnarok!", soloLeveling, ragnarok) shouldBe ragnarok
    }

    @Test
    fun `doesn't settle for a similar title`() {
        match("Solo Leveling 2", soloLeveling, ragnarok) shouldBe null
    }

    @Test
    fun `doesn't choose between two entries of the same name`() {
        match("Orange", listOf("Orange"), listOf("orange")) shouldBe null
    }

    @Test
    fun `titles without any letter don't match each other`() {
        match("!!!", listOf("???")) shouldBe null
    }

    private fun match(title: String, vararg candidates: List<String>) =
        matchTitle(listOf(title), candidates.toList()) { it }
}
