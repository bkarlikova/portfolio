package explodingkittens.network

import explodingkittens.basegame.BaseGamePack
import explodingkittens.bots.BotController
import explodingkittens.core.Game
import explodingkittens.core.GameConfig
import explodingkittens.core.GameSetup
import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.network.client.GameClient
import explodingkittens.network.server.NetworkBroadcaster
import explodingkittens.network.server.RemotePlayerController
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.random.Random

/**
 * Whole games in which every player sits behind the network layer: the game asks RemotePlayerControllers,
 * every message goes through JSON, and bots answer on the client side through GameClient. Only the socket
 * is left out.
 */
class NetworkGameTest {

    @ParameterizedTest(name = "{0} players")
    @ValueSource(ints = [2, 3, 4, 5])
    fun `R17 games played over the network end with the same winner for every client`(playerCount: Int) = runTest {
        repeat(5) { seed ->
            val pack = BaseGamePack()
            val config = GameConfig(playerCount = playerCount, packIds = listOf(pack.id))
            val state = GameSetup(Random(seed)).create(config, listOf(pack)).state
            val links = state.players.associate { it.id to Link() }
            val shown = links.mapValues { mutableListOf<String>() }
            val serverEvents = mutableListOf<GameEvent>()

            val clients = links.map { (id, link) ->
                val bot = BotController(Random(seed * 10 + id))
                async { GameClient(link.client, bot, GameEventListener { shown.getValue(id) += it.text }).run() }
            }
            val winner = Game(
                state,
                pack.playRules,
                pack.drawHandlers,
                links.mapValues { RemotePlayerController(it.value.server) },
                listOf(NetworkBroadcaster(links.mapValues { it.value.server }), GameEventListener { serverEvents += it }),
                Random(seed),
            ).run()

            assertEquals(List(playerCount) { winner.id }, clients.awaitAll(), "seed $seed")
            // Each client saw exactly the public events and its own private ones, in order, and nothing else.
            links.keys.forEach { id ->
                val allowed = serverEvents.filter { it.isShownTo(id) }.map { it.textFor(id) }
                assertEquals(allowed, shown.getValue(id), "seed $seed, player $id")
            }
        }
    }
}