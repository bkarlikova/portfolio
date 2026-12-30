package explodingkittens.network.client

import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.network.Link
import explodingkittens.network.protocol.Answer
import explodingkittens.network.protocol.AskNope
import explodingkittens.network.protocol.CancelQuestion
import explodingkittens.network.protocol.ChooseNumber
import explodingkittens.network.protocol.ChooseOne
import explodingkittens.network.protocol.ChooseTurnAction
import explodingkittens.network.protocol.Event
import explodingkittens.network.protocol.GameOver
import explodingkittens.network.protocol.NopeData
import explodingkittens.network.protocol.OptionData
import explodingkittens.network.protocol.ViewData
import explodingkittens.network.protocol.Welcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// The test plays the server by hand through the server end of the link. runCurrent and isEmpty let it
// check what happened at a given moment.
@OptIn(ExperimentalCoroutinesApi::class)
class GameClientTest {

    private val pass = OptionData(emptyList(), "Pass")
    private val pair = OptionData(listOf("TacoCat", "TacoCat"), "Two TacoCat on player 1", target = 1)
    private val view = ViewData(0, listOf("Defuse", "TacoCat"), emptyList(), deckSize = 9, turnsLeft = 1, options = listOf(pass, pair))
    private val link = Link()
    private val shown = mutableListOf<String>()

    /** Plays the pair, gives the TacoCat, picks the highest number, and waits for Enter on a Nope that never comes. */
    private class Player(private val shown: MutableList<String>) : PlayerController {
        var seen: PlayerView? = null
        val asked = mutableListOf<CardQuestion>()
        var nopeCancelled = false

        override suspend fun chooseTurnAction(view: PlayerView): PlayOption {
            seen = view
            return view.options[1]
        }

        override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int {
            asked += question
            return choices.indexOf("TacoCat")
        }

        override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int {
            asked += question
            return range.last
        }

        override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean {
            try {
                awaitCancellation()
            } catch (e: CancellationException) {
                nopeCancelled = true
                shown += "Too late for Nope"
                throw e
            }
        }
    }

    private val player = Player(shown)
    private val received = mutableListOf<GameEvent>()
    private val client = GameClient(link.client, player, GameEventListener { shown += it.text; received += it })

    @Test
    fun `the client shows text and answers questions until the game is over`() = runTest {
        val winner = async { client.run() }

        link.server.send(Welcome(0))
        link.server.send(Event("Player 0's turn, 1 turn to take"))
        link.server.send(ChooseTurnAction(1, view))
        assertEquals(Answer(1, 1), link.server.receive())
        link.server.send(ChooseOne(2, view, "base.favor.give", "Which card do you give?", listOf("Defuse", "TacoCat")))
        assertEquals(Answer(2, 1), link.server.receive())
        link.server.send(ChooseNumber(3, view, "base.defuse.place", "Where?", min = 0, max = 9))
        assertEquals(Answer(3, 9), link.server.receive())
        link.server.send(GameOver(1))

        assertEquals(listOf(CardQuestion("base.favor.give", "Which card do you give?"), CardQuestion("base.defuse.place", "Where?")), player.asked)

        assertEquals(1, winner.await())
        assertEquals(listOf("You are player 0", "Player 0's turn, 1 turn to take"), shown)
    }

    @Test
    fun `the client's player gets the game objects back, with cards known by their id`() = runTest {
        val winner = async { client.run() }

        link.server.send(ChooseTurnAction(1, view))
        link.server.receive()
        link.server.send(GameOver(0))
        winner.await()

        val seen = player.seen!!
        assertEquals(listOf(RemoteCard("Defuse"), RemoteCard("TacoCat")), seen.hand)
        assertEquals(listOf(RemoteCard("TacoCat"), RemoteCard("TacoCat")), seen.options[1].cards)
        assertEquals(1, seen.options[1].target)
    }

    @Test
    fun `a card's note travels with the view, so the client shows it without the card pack`() = runTest {
        val winner = async { client.run() }

        link.server.send(ChooseTurnAction(1, view.copy(notes = mapOf("TacoCat" to "no effect"))))
        link.server.receive()
        link.server.send(GameOver(0))
        winner.await()

        val seen = player.seen!!
        assertEquals(listOf(null, "no effect"), seen.hand.map { it.note })
        assertEquals(seen.hand[1], seen.options[1].cards[0])
    }

    @Test
    fun `R12 a cancelled question stops the player waiting, and no answer is sent`() = runTest {
        val winner = async { client.run() }

        link.server.send(AskNope(1, view, NopeData(pair, nopedBy = emptyList())))
        // Lets the client start the question, so the cancel reaches a player who is already waiting.
        runCurrent()
        link.server.send(CancelQuestion(1))
        link.server.send(GameOver(1))
        winner.await()

        assertTrue(player.nopeCancelled)
        assertTrue(link.toServer.isEmpty)
    }

    @Test
    fun `R12 a cancelled question has finished before the next message is shown`() = runTest {
        val winner = async { client.run() }

        link.server.send(AskNope(1, view, NopeData(pair, nopedBy = emptyList())))
        runCurrent()
        link.server.send(CancelQuestion(1))
        link.server.send(Event("Player 1 took a card from player 0"))
        link.server.send(GameOver(1))
        winner.await()

        assertEquals(listOf("Too late for Nope", "Player 1 took a card from player 0"), shown)
    }

    @Test
    fun `an event sent only to this client is shown as private, so the console can tell it from the game's moves`() = runTest {
        val winner = async { client.run() }

        link.server.send(Welcome(3))
        link.server.send(Event("Drew A", onlyForYou = true))
        link.server.send(Event("Player 3 drew a card"))
        link.server.send(GameOver(3))
        winner.await()

        assertEquals(listOf(3, 3, null), received.map { it.onlyFor })
    }
}
