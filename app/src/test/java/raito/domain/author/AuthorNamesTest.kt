package raito.domain.author

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AuthorNamesTest {

    @Test
    fun `splits a comma credit line`() {
        splitAuthorNames("yeong wan , im seongwook") shouldBe listOf("yeong wan", "im seongwook")
    }

    @Test
    fun `splits on slash ampersand semicolon and the word and`() {
        splitAuthorNames("A / B") shouldBe listOf("A", "B")
        splitAuthorNames("A & B; C and D") shouldBe listOf("A", "B", "C", "D")
    }

    @Test
    fun `drops role tags placeholders and repeats`() {
        splitAuthorNames("Kim (Story), Lee (Art)") shouldBe listOf("Kim", "Lee")
        splitAuthorNames("Unknown") shouldBe emptyList()
        splitAuthorNames("Kim, kim") shouldBe listOf("Kim")
        splitAuthorNames(null) shouldBe emptyList()
    }

    @Test
    fun `keeps a katakana middle dot inside one name`() {
        splitAuthorNames("ジョン・スミス") shouldBe listOf("ジョン・スミス")
    }

    @Test
    fun `matches spacing case accents and word order`() {
        authorNamesMatch("Seong Wook", "seongwook") shouldBe true
        authorNamesMatch("Im Seongwook", "Seongwook Im") shouldBe true
        authorNamesMatch("Émile", "emile") shouldBe true
        authorNamesMatch("Im Seongwook", "Yeong Wan") shouldBe false
    }

    @Test
    fun `credit mentions finds one person among several`() {
        creditMentions("Yeong Wan, Im Seongwook", "im seongwook") shouldBe true
        creditMentions("Yeong Wan", "im seongwook") shouldBe false
    }

    @Test
    fun `credited names joins author then artist once each`() {
        creditedNames("A, B", "B / C") shouldBe listOf("A", "B", "C")
    }
}
