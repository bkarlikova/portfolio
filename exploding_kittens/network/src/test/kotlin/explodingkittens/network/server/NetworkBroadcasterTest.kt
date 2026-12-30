package explodingkittens.network.server

import explodingkittens.core.events.CardDrawn
import explodingkittens.core.events.GameWon
import explodingkittens.core.events.TurnStarted
import explodingkittens.core.events.YouDrew
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.network.Link
import explodingkittens.network.protocol.Event
import explodingkittens.network.protocol.GameOver
import explodingkittens.network.protocol.ServerMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// isEmpty tells when everything sent so far has been read.
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkBroadcasterTest {

    private val links = mapOf(0 to Link(), 1 to Link())
    private val broadcaster = NetworkBroadcaster(links.mapValues { it.value.server })

    private suspend fun receivedBy(player: Int): List<ServerMessage> {
        val link = links.getValue(player)
        return buildList { while (!link.toClient.isEmpty) add(link.client.receive()) }
    }

    @Test
    fun `R17 a private event is sent only to its player, a public one to everyone`() = runTest {
        broadcaster.onEvent(YouDrew(1, A))
        broadcaster.onEvent(CardDrawn(1))

        assertEquals(listOf(Event("Player 1 drew a card")), receivedBy(0))
        assertEquals(listOf(Event("Drew A", onlyForYou = true), Event("YOU drew a card")), receivedBy(1))
    }

    @Test
    fun `an event hidden from a player is not sent to them`() = runTest {
        broadcaster.onEvent(TurnStarted(0, 1))

        assertEquals(emptyList<ServerMessage>(), receivedBy(0))
        assertEquals(listOf(Event("Player 0's turn, 1 turn to take")), receivedBy(1))
    }

    @Test
    fun `R13 the win is announced, the winner is told they won, then every client is told the game is over`() = runTest {
        broadcaster.onEvent(GameWon(1))

        assertEquals(listOf(Event("Player 1 won the game"), GameOver(1)), receivedBy(0))
        assertEquals(listOf(Event("YOU won the game"), GameOver(1)), receivedBy(1))
    }
}