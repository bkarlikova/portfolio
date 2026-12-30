package explodingkittens.network.server

import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerView
import explodingkittens.network.Link
import explodingkittens.network.protocol.Answer
import explodingkittens.network.protocol.AskNope
import explodingkittens.network.protocol.CancelQuestion
import explodingkittens.network.protocol.ChooseNumber
import explodingkittens.network.protocol.ChooseOne
import explodingkittens.network.protocol.ChooseTurnAction
import explodingkittens.network.protocol.Event
import explodingkittens.network.protocol.toData
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

// The test plays the client by hand through the client end of the link.
class RemotePlayerControllerTest {

    private val options = listOf(
        PlayOption(listOf(A), "A"),
        PlayOption(listOf(B), "B on player 1", target = 1),
        PlayOption(emptyList(), "Pass"),
    )
    private val view = PlayerView(0, listOf(A, B), emptyList(), deckSize = 5, turnsLeft = 1, options = options)
    private val link = Link()
    private val remote = RemotePlayerController(link.server)

    @Test
    fun `the chosen number becomes the server's own option, rule included`() = runTest {
        val chosen = async { remote.chooseTurnAction(view) }

        val question = link.client.receive() as ChooseTurnAction
        assertEquals(view.toData(), question.view)
        link.client.send(Answer(question.questionId, 1))

        assertSame(options[1], chosen.await())
    }

    @Test
    fun `a number that was not listed is asked again with a new question`() = runTest {
        val chosen = async { remote.chooseTurnAction(view) }

        val first = link.client.receive() as ChooseTurnAction
        link.client.send(Answer(first.questionId, 7))
        assertEquals(Event("That was not one of the choices, choose again", onlyForYou = true), link.client.receive())
        val second = link.client.receive() as ChooseTurnAction
        link.client.send(Answer(second.questionId, 2))

        assertTrue(second.questionId != first.questionId)
        assertSame(options[2], chosen.await())
    }

    @Test
    fun `an unreadable message is asked again instead of stopping the game`() = runTest {
        val chosen = async { remote.chooseTurnAction(view) }

        link.client.receive()
        link.toServer.send("{not json")
        link.client.receive()
        val again = link.client.receive() as ChooseTurnAction
        link.client.send(Answer(again.questionId, 0))

        assertSame(options[0], chosen.await())
    }

    @Test
    fun `R12 when the Nope window closes the client is told, and its late answer is not taken for the next question`() = runTest {
        val request = NopeRequest(options[1], nopedBy = emptyList())

        assertNull(withTimeoutOrNull(5.seconds) { remote.wantsToNope(view, request) })
        val nope = link.client.receive() as AskNope
        assertEquals(CancelQuestion(nope.questionId), link.client.receive())

        val chosen = async { remote.chooseTurnAction(view) }
        val turn = link.client.receive() as ChooseTurnAction
        link.client.send(Answer(nope.questionId, Answer.YES))
        link.client.send(Answer(turn.questionId, 2))

        assertSame(options[2], chosen.await())
    }

    @Test
    fun `a card's questions travel with their key and wording, and the answer comes back by number`() = runTest {
        val choice = async { remote.chooseOne(view, CardQuestion("base.favor.give", "Which card do you give?"), listOf("A", "B")) }
        val listQuestion = link.client.receive() as ChooseOne
        assertEquals("base.favor.give", listQuestion.key)
        assertEquals("Which card do you give?" to listOf("A", "B"), listQuestion.question to listQuestion.choices)
        link.client.send(Answer(listQuestion.questionId, 1))
        assertEquals(1, choice.await())

        val position = async { remote.chooseNumber(view, CardQuestion("test.question", "Where?"), 0..5) }
        val numberQuestion = link.client.receive() as ChooseNumber
        assertEquals(0..5, numberQuestion.min..numberQuestion.max)
        link.client.send(Answer(numberQuestion.questionId, 5))
        assertEquals(5, position.await())
    }

    @Test
    fun `an answer outside a card's choices is asked again`() = runTest {
        val choice = async { remote.chooseOne(view, CardQuestion("test.question", "Which?"), listOf("A", "B")) }
        val first = link.client.receive() as ChooseOne
        link.client.send(Answer(first.questionId, 2))
        link.client.receive()
        val second = link.client.receive() as ChooseOne
        link.client.send(Answer(second.questionId, 0))

        assertEquals(0, choice.await())
    }
}