package explodingkittens.core.cards

import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.random.Random

class HandTest {

    @Test
    fun `remove takes one copy of the card`() {
        val hand = Hand(listOf(A, B, A))

        hand.remove(A)

        assertEquals(listOf(B, A), hand.toList())
        assertEquals(1, hand.count(A))
    }

    @Test
    fun `removing a card the player does not hold is an error and changes nothing`() {
        val hand = Hand(listOf(A))

        assertThrows<IllegalArgumentException> { hand.remove(B) }
        assertEquals(listOf(A), hand.toList())
    }

    @Test
    fun `R11f takeRandom can take the only card`() {
        val hand = Hand(listOf(A))

        assertEquals(A, hand.takeRandom(Random(0)))
        assertTrue(hand.isEmpty())
    }

    @Test
    fun `R11f takeRandom can take every card, including the last one`() {
        val taken = (0 until 100).map { seed -> Hand(listOf(A, B, C)).takeRandom(Random(seed)) }.toSet()

        assertEquals(setOf(A, B, C), taken)
    }

    @Test
    fun `takeRandom from an empty hand is an error`() {
        assertThrows<IllegalStateException> { Hand().takeRandom(Random(0)) }
    }

    @Test
    fun `removeAll empties the hand and returns its cards`() {
        val hand = Hand(listOf(A, B))

        assertEquals(listOf(A, B), hand.removeAll())
        assertTrue(hand.isEmpty())
        assertFalse(A in hand)
    }
}
