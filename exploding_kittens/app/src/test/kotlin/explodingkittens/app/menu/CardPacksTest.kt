package explodingkittens.app.menu

import explodingkittens.core.cards.Card
import explodingkittens.core.fakes.TestCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CardPacksTest {

    // A card from another pack that happens to use the id of TestCard.A.
    private data class OtherCard(override val id: String) : Card

    @Test
    fun `R15 the app finds the base game without naming it in code`() {
        assertEquals("base", findCardPacks().base.id)
    }

    @Test
    fun `the check tells the base game from the expansions, and orders them as the game does`() {
        val packs = checkedCardPacks(listOf(FakePack("zebra"), FakePack("apple"), FakePack("base", isBaseGame = true)))

        assertEquals("base", packs.base.id)
        assertEquals(listOf("apple", "zebra"), packs.expansions.map { it.id })
        assertEquals(listOf("base", "apple", "zebra"), packs.all.map { it.id })
    }

    @Test
    fun `R14 expansions without a base game are refused at start`() {
        val error = assertThrows<InvalidCardPacks> { checkedCardPacks(listOf(FakePack("imploding"))) }

        assertEquals("No base game found; is base-game on the classpath?", error.message)
    }

    @Test
    fun `two base games are refused at start`() {
        val error = assertThrows<InvalidCardPacks> {
            checkedCardPacks(listOf(FakePack("base", isBaseGame = true), FakePack("other", isBaseGame = true)))
        }

        assertEquals("More than one base game: [base, other]", error.message)
    }

    @Test
    fun `two packs with the same id are refused at start`() {
        val error = assertThrows<InvalidCardPacks> { checkedCardPacks(listOf(FakePack("base"), FakePack("base"))) }

        assertEquals("More than one card pack has the id [base]", error.message)
    }

    @Test
    fun `finding no pack at all is refused at start`() {
        assertThrows<InvalidCardPacks> { checkedCardPacks(emptyList()) }
    }

    @Test
    fun `R14 two different cards with the same id are refused at start`() {
        val packs = listOf(FakePack("base", cards = listOf(TestCard.A)), FakePack("extra", cards = listOf(OtherCard("A"))))

        val error = assertThrows<InvalidCardPacks> { checkedCardPacks(packs) }

        assertEquals("Different cards share the id [A]", error.message)
    }

    @Test
    fun `R14 packs may share the same card, such as Nope`() {
        val packs = listOf(
            FakePack("base", isBaseGame = true, cards = listOf(TestCard.A)),
            FakePack("extra", cards = listOf(TestCard.A, TestCard.B)),
        )

        assertEquals(2, checkedCardPacks(packs).all.size)
    }
}