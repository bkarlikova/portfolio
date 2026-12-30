package explodingkittens.app.console

import explodingkittens.core.events.GameWon
import explodingkittens.core.events.InvalidChoice
import explodingkittens.core.events.TurnEnded
import explodingkittens.core.events.TurnStarted
import explodingkittens.core.events.YouDrew
import explodingkittens.core.fakes.TestCard.A
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConsoleListenerTest {

    @Test
    fun `the player sees public events and their own private ones, never another player's`() {
        val terminal = FakeTerminal()
        val listener = ConsoleListener(playerId = 0, terminal)

        listOf(TurnStarted(1, 1), YouDrew(0, A), YouDrew(1, A), InvalidChoice(1)).forEach(listener::onEvent)

        assertEquals(listOf("Player 1's turn, 1 turn to take", "Drew A"), terminal.printed)
    }

    @Test
    fun `the player's own turn start is left out, and their turn's end is a long line`() {
        val terminal = FakeTerminal()
        val listener = ConsoleListener(playerId = 0, terminal)

        listOf(TurnStarted(0, 1), TurnEnded(0)).forEach(listener::onEvent)

        assertEquals(1, terminal.printed.size)
        assertTrue(terminal.printed.single().matches(Regex("━{20,} end of your turn ━{20,}")))
    }

    @Test
    fun `R13 the winner is told they won, the others who won`() {
        val winner = FakeTerminal()
        val other = FakeTerminal()

        ConsoleListener(playerId = 0, winner).onEvent(GameWon(0))
        ConsoleListener(playerId = 1, other).onEvent(GameWon(0))

        assertEquals(listOf("YOU won the game"), winner.printed)
        assertEquals(listOf("Player 0 won the game"), other.printed)
    }

    @Test
    fun `what everyone sees is bold, what only this player sees is plain`() {
        val terminal = FakeTerminal()
        val listener = ConsoleListener(playerId = 0, terminal)

        listOf(TurnStarted(1, 1), YouDrew(0, A)).forEach(listener::onEvent)

        assertEquals(listOf("Player 1's turn, 1 turn to take"), terminal.bold)
    }
}