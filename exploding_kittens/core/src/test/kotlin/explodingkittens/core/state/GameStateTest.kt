package explodingkittens.core.state

import explodingkittens.core.cards.Deck
import explodingkittens.core.cards.Hand
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class GameStateTest {

    private val alice = Player(0, Hand(listOf(A, B)))
    private val bob = Player(1, Hand(listOf(C)))
    private val carol = Player(2)
    private val state = GameState(listOf(alice, bob, carol), Deck(), firstPlayer = 1)

    @Test
    fun `the turn order follows the players and starts at the first player`() {
        assertEquals(bob, state.currentPlayer)
        assertEquals(listOf(alice, bob, carol), state.activePlayers)
    }

    @Test
    fun `player looks up by id and rejects an unknown id`() {
        assertEquals(carol, state.player(2))
        assertThrows<IllegalArgumentException> { state.player(9) }
    }

    @Test
    fun `R10b an eliminated player discards their hand and leaves the turn order`() {
        state.eliminate(alice)

        assertTrue(state.isEliminated(alice))
        assertTrue(alice.hand.isEmpty())
        assertEquals(listOf(A, B), state.discardPile.toList())
        assertEquals(listOf(bob, carol), state.activePlayers)
    }

    @Test
    fun `R10b eliminating the current player passes the turn on`() {
        state.eliminate(bob)

        assertEquals(carol, state.currentPlayer)
    }

    @Test
    fun `a player who cannot be eliminated keeps their hand`() {
        state.eliminate(alice)
        state.eliminate(bob)

        assertThrows<IllegalStateException> { state.eliminate(carol) }
        assertFalse(state.isEliminated(carol))
    }

    @Test
    fun `R13 there is no winner while two or more players are left`() {
        state.eliminate(alice)

        assertNull(state.winner)
    }

    @Test
    fun `R13 the last player left is the winner`() {
        state.eliminate(alice)
        state.eliminate(carol)

        assertEquals(bob, state.winner)
    }
}
