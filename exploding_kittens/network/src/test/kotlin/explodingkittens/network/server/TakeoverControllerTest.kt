package explodingkittens.network.server

import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.network.ConnectionClosed
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TakeoverControllerTest {

    private val play = PlayOption(listOf(A), "A")
    private val pass = PlayOption(emptyList(), "Pass")
    private val view = PlayerView(2, listOf(A), emptyList(), deckSize = 4, turnsLeft = 1, options = listOf(play, pass))
    private val nope = NopeRequest(play, nopedBy = emptyList())

    /** Answers [answers] questions, then behaves like a lost connection. */
    private class Remote(private var answers: Int) : PlayerController {
        var asked = 0

        private fun <T> answer(value: T): T {
            asked++
            if (answers-- <= 0) throw ConnectionClosed()
            return value
        }

        override suspend fun chooseTurnAction(view: PlayerView) = answer(view.options[0])

        override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>) = answer(0)

        override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange) = answer(range.first)

        override suspend fun wantsToNope(view: PlayerView, request: NopeRequest) = answer(true)
    }

    private val bot = object : PlayerController {
        override suspend fun chooseTurnAction(view: PlayerView) = view.options[1]

        override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>) = choices.lastIndex

        override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange) = range.last

        override suspend fun wantsToNope(view: PlayerView, request: NopeRequest) = false
    }

    private val announced = mutableListOf<GameEvent>()

    private fun seat(remote: Remote) = TakeoverController(2, remote, bot, GameEventListener { announced += it })

    @Test
    fun `while connected, the remote player answers`() = runTest {
        val remote = Remote(answers = 2)
        val seat = seat(remote)

        assertEquals(play, seat.chooseTurnAction(view))
        assertEquals(true, seat.wantsToNope(view, nope))
        assertEquals(emptyList<GameEvent>(), announced)
    }

    @Test
    fun `R16 when the connection is lost, the bot answers the open question and everyone is told once`() = runTest {
        val remote = Remote(answers = 0)
        val seat = seat(remote)

        assertEquals(pass, seat.chooseTurnAction(view))
        assertEquals(false, seat.wantsToNope(view, nope))
        assertEquals(4, seat.chooseNumber(view, CardQuestion("test.question", "Where?"), 0..4))
        assertEquals(1, seat.chooseOne(view, CardQuestion("test.question", "Which?"), listOf("A", "B")))

        assertEquals(listOf(PlayerLeft(2)), announced)
        assertEquals("Player 2 left, a bot takes over", announced.single().text)
        assertEquals(1, remote.asked)
    }
}