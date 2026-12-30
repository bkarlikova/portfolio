package explodingkittens.network

import explodingkittens.network.protocol.Answer
import explodingkittens.network.protocol.AskNope
import explodingkittens.network.protocol.CancelQuestion
import explodingkittens.network.protocol.ChooseNumber
import explodingkittens.network.protocol.ChooseOne
import explodingkittens.network.protocol.ChooseTurnAction
import explodingkittens.network.protocol.Event
import explodingkittens.network.protocol.GameOver
import explodingkittens.network.protocol.NopeData
import explodingkittens.network.protocol.OpponentData
import explodingkittens.network.protocol.OptionData
import explodingkittens.network.protocol.ViewData
import explodingkittens.network.protocol.Welcome
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ConnectionTest {

    private val triple = OptionData(listOf("TacoCat", "TacoCat", "TacoCat"), "Three TacoCat on player 1, naming Defuse", 1, "Defuse")
    private val view = ViewData(0, listOf("Defuse", "TacoCat"), listOf(OpponentData(1, 4)), 30, 1, listOf(triple))

    @Test
    fun `every server message arrives at the client unchanged`() = runTest {
        val link = Link()
        val messages = listOf(
            Welcome(2),
            Event("Player 1 drew a card"),
            ChooseTurnAction(1, view),
            ChooseOne(2, view, "base.favor.give", "Which card do you give?", listOf("Defuse", "TacoCat")),
            ChooseNumber(3, view, "base.defuse.place", "Where do you put the Exploding Kitten back?", min = 0, max = 30),
            AskNope(4, view, NopeData(triple, nopedBy = listOf(2))),
            CancelQuestion(4),
            GameOver(1),
        )

        messages.forEach(link.server::send)

        assertEquals(messages, messages.map { link.client.receive() })
    }

    @Test
    fun `R17 a message is typed JSON, not text to search for keywords`() = runTest {
        val link = Link()

        link.client.send(Answer(questionId = 3, choice = 1))

        assertEquals("""{"type":"answer","questionId":3,"choice":1}""", link.toServer.receive())
    }

    @Test
    fun `fields a newer server adds are skipped by an older client`() = runTest {
        val link = Link()

        link.toClient.send("""{"type":"welcome","playerId":2,"colour":"red"}""")

        assertEquals(Welcome(2), link.client.receive())
    }

    @Test
    fun `a line that is not a message is reported, not guessed at`() = runTest {
        val link = Link()

        link.toServer.send("Attack")

        assertThrows<UnreadableMessage> { link.server.receive() }
    }

    @Test
    fun `receiving after the other side closed reports it`() = runTest {
        val link = Link()

        link.client.close()

        assertThrows<ConnectionClosed> { link.server.receive() }
    }

    @Test
    fun `sending on a closed connection does not stop the sender`() {
        val link = Link()

        link.server.close()
        link.server.send(Event("Player 1 drew a card"))
    }
}