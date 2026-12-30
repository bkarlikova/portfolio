package explodingkittens.app.console

import explodingkittens.core.cards.Card
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.OpponentInfo
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerView
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class ConsoleControllerTest {

    private data class NotedCard(override val id: String, override val note: String) : Card

    private val single = PlayOption(listOf(A), "A")
    private val onPlayer1 = PlayOption(listOf(B), "B on player 1", target = 1)
    private val onPlayer2 = PlayOption(listOf(B), "B on player 2", target = 2)
    private val pass = PlayOption(emptyList(), "Pass")
    private val view = PlayerView(
        playerId = 0,
        hand = listOf(A, B, B),
        opponents = listOf(OpponentInfo(1, 5), OpponentInfo(2, 3)),
        deckSize = 7,
        turnsLeft = 1,
        options = listOf(single, onPlayer1, onPlayer2, pass),
    )

    @Test
    fun `the player sees their hand and opponents, and picks a play by its number`() = runTest {
        val terminal = FakeTerminal("1")

        val chosen = ConsoleController(terminal).chooseTurnAction(view)

        assertEquals(single, chosen)
        assertTrue("Your hand: A, 2 × B" in terminal.printed)
        assertTrue("Opponents: player 1 (5 cards), player 2 (3 cards)" in terminal.printed)
    }

    @Test
    fun `a card's note is shown next to it in the hand, but not in the plays`() = runTest {
        val terminal = FakeTerminal("1")
        val cat = NotedCard("TacoCat", "no effect")
        val pair = PlayOption(listOf(cat, cat), "Two TacoCat on player 1", target = 1)

        ConsoleController(terminal).chooseTurnAction(view.copy(hand = listOf(A, cat, cat), options = listOf(pair, pass)))

        assertTrue("Your hand: A, 2 × TacoCat (no effect)" in terminal.printed)
        assertEquals(1, terminal.printed.count { "(no effect)" in it })
    }

    @Test
    fun `the player's turn starts with a divider, so it stands out from the other players' turns`() = runTest {
        val terminal = FakeTerminal("1")

        ConsoleController(terminal).chooseTurnAction(view.copy(turnsLeft = 2))

        assertEquals("", terminal.printed[0])
        assertEquals("━━━━━━━━━━ Your turn, player 0 (2 to take) ━━━━━━━━━━", terminal.printed[1])
    }

    @Test
    fun `a typo or a number that is not listed is asked again and costs nothing`() = runTest {
        val terminal = FakeTerminal("abc", "0", "9", "", " 3 ")

        val chosen = ConsoleController(terminal).chooseTurnAction(view)

        assertEquals(pass, chosen)
        assertEquals(4, terminal.printed.count { it == "Please enter a number from 1 to 3" })
    }

    @Test
    fun `a target is chosen in a second step, and 0 goes back to the first`() = runTest {
        val terminal = FakeTerminal("2", "0", "2", "2")

        val chosen = ConsoleController(terminal).chooseTurnAction(view)

        assertEquals(onPlayer2, chosen)
        assertEquals(2, terminal.printed.count { it == "  0. Back" })
        assertEquals(2, terminal.printed.count { it == "What do you want to do?" })
    }

    @Test
    fun `an Enter pressed too late for a Nope is thrown away, not taken as the next answer`() = runTest {
        val terminal = FakeTerminal("1")
        terminal.typeEarly("")

        val chosen = ConsoleController(terminal).chooseTurnAction(view)

        assertEquals(single, chosen)
        assertTrue(terminal.printed.none { it.startsWith("Please enter") })
    }

    @Test
    fun `a card's question lists its choices by number, and the answer is the choice's index`() = runTest {
        val terminal = FakeTerminal("2")

        val chosen = ConsoleController(terminal).chooseOne(view, CardQuestion("test.question", "Which card do you give?"), listOf("A", "B"))

        assertEquals(1, chosen)
        assertEquals(listOf("Which card do you give?", "  1. A", "  2. B"), terminal.printed)
    }

    @Test
    fun `a number outside the range is asked again, such as a place outside the deck`() = runTest {
        val terminal = FakeTerminal("8", "-1", "7")

        val position = ConsoleController(terminal).chooseNumber(view, CardQuestion("test.question", "Where?"), 0..7)

        assertEquals(7, position)
        assertEquals(2, terminal.printed.count { it == "Please enter a number from 0 to 7" })
    }

    @Test
    fun `R12 pressing Enter plays Nope, asked in a few words so it can be read in time`() = runTest {
        val terminal = FakeTerminal("")
        val request = NopeRequest(onPlayer1, nopedBy = emptyList())

        assertTrue(ConsoleController(terminal).wantsToNope(view, request))
        assertEquals(listOf("Nope? (press Enter)"), terminal.printed)
    }

    @Test
    fun `R12a a Nope against a Noped play is offered as a Nope back`() = runTest {
        val terminal = FakeTerminal("")
        val request = NopeRequest(single, nopedBy = listOf(2))

        ConsoleController(terminal).wantsToNope(view, request)

        assertEquals(listOf("Nope back? (press Enter)"), terminal.printed)
    }

    @Test
    fun `R12 the Nope question stops when the Nope window closes`() = runTest {
        val terminal = FakeTerminal()
        val request = NopeRequest(single, nopedBy = emptyList())

        // The window cancels the question this way, after its timeout.
        assertNull(withTimeoutOrNull(5.seconds) { ConsoleController(terminal).wantsToNope(view, request) })
        assertEquals("Too late", terminal.printed.last())
    }
}