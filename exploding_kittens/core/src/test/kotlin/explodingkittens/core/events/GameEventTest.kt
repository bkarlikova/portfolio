package explodingkittens.core.events

import explodingkittens.core.fakes.TestCard.A
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GameEventTest {

    private val pairOn0 = CardsPlayed(2, "Two A", target = 0)

    @Test
    fun `a play names its target, and the player it concerns reads YOU`() {
        assertEquals("Player 2 played Two A on Player 0", pairOn0.text)
        assertEquals("Player 2 played Two A on YOU", pairOn0.textFor(0))
        assertEquals("YOU played Two A on Player 0", pairOn0.textFor(2))
        assertEquals("Player 2 played Two A on Player 0", pairOn0.textFor(1))
    }

    @Test
    fun `a triple names its card after the target`() {
        val triple = CardsPlayed(1, "Three A", target = 2, namedCard = A)

        assertEquals("Player 1 played Three A on YOU, naming A", triple.textFor(2))
    }

    @Test
    fun `a Noped play is named as it was played, from the reader's side`() {
        val cancelled = PlayCancelled(2, "Favor", target = 0)

        assertEquals("Player 2's Favor on YOU was Noped", cancelled.textFor(0))
        assertEquals("YOUR Favor on Player 0 was Noped", cancelled.textFor(2))
    }

    @Test
    fun `a turn's start says whose turn it is and how many turns are left`() {
        assertEquals("Player 0's turn, 1 turn to take", TurnStarted(0, 1).textFor(1))
        assertEquals("Player 0's turn, 2 turns to take", TurnStarted(0, 2).textFor(1))
    }

    @Test
    fun `a turn's start is not shown to its player, whose own console already opens the turn`() {
        assertFalse(TurnStarted(0, 1).isShownTo(0))
        assertTrue(TurnStarted(0, 1).isShownTo(1))
    }

    @Test
    fun `the end of a turn is shown only to the player who took it`() {
        assertTrue(TurnEnded(0).isShownTo(0))
        assertFalse(TurnEnded(0).isShownTo(1))
    }

    @Test
    fun `R13 the winner reads YOU won, everyone else who won`() {
        assertEquals("YOU won the game", GameWon(1).textFor(1))
        assertEquals("Player 1 won the game", GameWon(1).textFor(0))
    }

    @Test
    fun `a card only its player sees is told in short, without repeating who`() {
        assertEquals("Drew A", YouDrew(0, A).text)
    }
}