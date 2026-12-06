package raito.domain.author

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TitleDedupeTest {

    @Test
    fun `same title across spelling and tags`() {
        titlesLikelySame("Solo Leveling", "solo-leveling") shouldBe true
        titlesLikelySame("Solo Leveling", "SoloLeveling") shouldBe true
        titlesLikelySame("Solo Leveling (Official)", "Solo Leveling [Uncensored]") shouldBe true
        titlesLikelySame("The Beginning After The End", "Beginning After The End") shouldBe true
    }

    @Test
    fun `different works stay apart`() {
        titlesLikelySame("Overlord", "Overlord Side Story") shouldBe false
        titlesLikelySame("Solo Leveling", "Solo Leveling Ragnarok") shouldBe false
    }

    @Test
    fun `groups keep first appearance order`() {
        val groups = dedupeByTitle(
            listOf("Office Worker Who Sees Fate", "Another Series", "office-worker who sees fate")
                .mapIndexed { i, t -> TitleCandidate(t, i) },
        )
        groups.map { g -> g.map { it.item } } shouldBe listOf(listOf(0, 2), listOf(1))
    }
}
