package explodingkittens.network

import explodingkittens.basegame.BaseGamePack
import explodingkittens.bots.BotController
import explodingkittens.core.Game
import explodingkittens.core.GameConfig
import explodingkittens.core.GameSetup
import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.network.client.GameClient
import explodingkittens.network.server.NetworkBroadcaster
import explodingkittens.network.server.PlayerLeft
import explodingkittens.network.server.RemotePlayerController
import explodingkittens.network.server.TakeoverController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.ServerSocket
import java.util.Collections
import kotlin.random.Random

/**
 * Whole games over real sockets on this computer, with bots on both sides. Real threads and a real clock,
 * so these are the closest the tests get to two people on two computers.
 */
class SocketGameTest {

    private val pack = BaseGamePack()
    private val events: MutableList<GameEvent> = Collections.synchronizedList(mutableListOf())

    /** Runs a game in which players 1 to [remoteCount] join over sockets and the first seat is a local bot. */
    private suspend fun playOverSockets(remoteCount: Int, seed: Int, client: (id: Int, ClientConnection) -> PlayerController) =
        coroutineScope {
            ServerSocket(0).use { server ->
                // Connected one after another, so the server, which numbers players in the order they arrive,
                // gives client n the id n. Connecting in parallel made the ids a race.
                val clientConnections = withContext(Dispatchers.IO) {
                    (1..remoteCount).associateWith { connectToHost("localhost", server.localPort) }
                }
                val clients = clientConnections.map { (id, connection) ->
                    async(Dispatchers.IO) {
                        runCatching { GameClient(connection, client(id, connection), GameEventListener {}).run() }
                    }
                }
                val connections = withContext(Dispatchers.IO) { acceptPlayers(server, (1..remoteCount).toList()) }
                val state = GameSetup(Random(seed)).create(GameConfig(1 + remoteCount, packIds = listOf(pack.id)), listOf(pack)).state
                val announce = GameEventListener { events += it }
                val controllers = state.players.associate { player ->
                    val bot = BotController(Random(seed * 10 + player.id))
                    val connection = connections[player.id]
                    player.id to if (connection == null) bot else TakeoverController(player.id, RemotePlayerController(connection), bot, announce)
                }
                val winner = Game(state, pack.playRules, pack.drawHandlers, controllers, listOf(NetworkBroadcaster(connections), announce), Random(seed)).run()
                connections.values.forEach { it.close() }
                winner.id to clients.awaitAll()
            }
        }

    @Test
    fun `R17 whole games over real sockets end with the same winner for every client`() = runBlocking {
        repeat(3) { seed ->
            val (winner, clientResults) = playOverSockets(remoteCount = 3, seed) { id, _ -> BotController(Random(seed * 10 + id)) }

            assertEquals(List(3) { winner }, clientResults.map { it.getOrThrow() }, "seed $seed")
        }
    }

    @Test
    fun `R16 R17 a player who disconnects is replaced by a bot and the game still finishes`(): Unit = runBlocking {
        val (winner, clientResults) = playOverSockets(remoteCount = 2, seed = 1) { id, connection ->
            val bot = BotController(Random(id))
            if (id != 2) {
                bot
            } else {
                // Leaves at their first turn, while the server waits for the answer.
                object : PlayerController by bot {
                    override suspend fun chooseTurnAction(view: PlayerView): PlayOption {
                        connection.close()
                        awaitCancellation()
                    }
                }
            }
        }

        assertTrue(PlayerLeft(2) in events)
        assertEquals(winner, clientResults[0].getOrThrow())
        assertThrows<ConnectionClosed> { clientResults[1].getOrThrow() }
    }
}