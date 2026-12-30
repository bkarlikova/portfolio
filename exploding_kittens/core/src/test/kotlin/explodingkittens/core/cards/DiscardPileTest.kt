package explodingkittens.core.cards

import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DiscardPileTest {

    @Test
    fun `add keeps the cards in the order they were discarded`() {
        val pile = DiscardPile()

        pile.add(listOf(A))
        pile.add(listOf(B, C))

        assertEquals(listOf(A, B, C), pile.toList())
    }
}
