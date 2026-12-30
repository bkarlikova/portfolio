package explodingkittens.core.cards

import explodingkittens.core.fakes.TestCard
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import explodingkittens.core.fakes.TestCard.D
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.random.Random

class DeckTest {

    @Test
    fun `draw takes the top card`() {
        val deck = Deck(listOf(A, B, C))

        assertEquals(A, deck.draw())
        assertEquals(listOf(B, C), deck.toList())
    }

    @Test
    fun `draw from an empty deck is an error`() {
        assertThrows<IllegalStateException> { Deck().draw() }
    }

    @Test
    fun `R10a insertAt 0 puts the card on top and insertAt size at the bottom`() {
        val deck = Deck(listOf(A, B))

        deck.insertAt(0, C)
        deck.insertAt(deck.size, D)

        assertEquals(listOf(C, A, B, D), deck.toList())
    }

    @Test
    fun `R10a insertAt rejects a position outside the deck and leaves the deck unchanged`() {
        val deck = Deck(listOf(A, B))

        assertThrows<IllegalArgumentException> { deck.insertAt(-1, C) }
        assertThrows<IllegalArgumentException> { deck.insertAt(3, C) }
        assertEquals(listOf(A, B), deck.toList())
    }

    @Test
    fun `R11e peek shows the top 3 cards without removing them`() {
        val deck = Deck(listOf(A, B, C, D))

        assertEquals(listOf(A, B, C), deck.peek(3))
        assertEquals(4, deck.size)
    }

    @Test
    fun `R11e peek shows only the cards left when fewer than 3 remain`() {
        val deck = Deck(listOf(A, B))

        assertEquals(listOf(A, B), deck.peek(3))
    }

    @Test
    fun `addAll puts the cards at the bottom`() {
        val deck = Deck(listOf(A))

        deck.addAll(listOf(B, C))

        assertEquals(listOf(A, B, C), deck.toList())
    }

    @Test
    fun `R4 shuffle keeps the same cards`() {
        val cards = TestCard.entries
        val deck = Deck(cards)

        deck.shuffle(Random(seed = 1))

        assertEquals(cards.sortedBy { it.id }, deck.toList().sortedBy { it.id })
    }

    @Test
    fun `R4 shuffle uses the given random source, so the same seed gives the same order`() {
        val first = Deck(TestCard.entries)
        val second = Deck(TestCard.entries)

        first.shuffle(Random(seed = 1))
        second.shuffle(Random(seed = 1))

        assertEquals(first.toList(), second.toList())
        assertNotEquals(TestCard.entries, first.toList())
    }

    @Test
    fun `toList returns a copy that cannot change the deck`() {
        val deck = Deck(listOf(A, B))

        // A read-only List can still be cast back to MutableList; the copy makes that harmless.
        (deck.toList() as MutableList<Card>).clear()

        assertEquals(2, deck.size)
    }
}
