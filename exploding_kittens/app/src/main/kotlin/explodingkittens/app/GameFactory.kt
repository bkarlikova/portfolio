package explodingkittens.app

import explodingkittens.core.CardPack
import explodingkittens.core.Game
import explodingkittens.core.GameConfig
import explodingkittens.core.GameSetup
import explodingkittens.core.UnplayableSetup
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.players.PlayerController
import explodingkittens.network.ServerConnection
import explodingkittens.network.server.NetworkBroadcaster
import explodingkittens.network.server.RemotePlayerController
import explodingkittens.network.server.TakeoverController
import kotlin.random.Random

/**
 * Builds a game that is ready to run from what the menu chose (Factory): who plays which seat, the chosen
 * packs' rules and handlers, and who hears the events. It has no input, output or exit of its own, so the
 * way a game is put together can be tested; Main only creates the real console and sockets and hands them in.
 */
class GameFactory(
    private val packs: List<CardPack>,
    private val random: Random,
    private val createBot: () -> PlayerController,
) {
    /**
     * [console] plays [CONSOLE_SEAT] and [consoleListener] shows it the events. Each seat in [remotes] is a
     * player who joined over the network, and a bot takes it over if their connection is lost. Every other
     * seat is a bot.
     *
     * @throws UnplayableSetup when the chosen packs cannot make a game, such as too few cards to deal.
     * @throws IllegalArgumentException when [remotes] are not on [remoteSeats]: a player on another seat
     * would receive the private events of a player who is not them.
     */
    fun create(
        config: GameConfig,
        console: PlayerController,
        consoleListener: GameEventListener,
        remotes: Map<Int, ServerConnection>,
    ): Game {
        require(remotes.keys == remoteSeats(remotes.size).toSet()) {
            "Players who join sit on ${remoteSeats(remotes.size)}, not on ${remotes.keys}"
        }
        // The chosen packs come back in play order, so the expansions' rules and handlers come after the base game's.
        val (state, chosen) = GameSetup(random).create(config, packs)
        val listeners = listOf(consoleListener, NetworkBroadcaster(remotes))
        val announce = GameEventListener { event -> listeners.forEach { it.onEvent(event) } }
        val controllers = state.players.associate { player ->
            player.id to seat(player.id, console, remotes[player.id], announce)
        }
        return Game(state, chosen.flatMap { it.playRules }, chosen.flatMap { it.drawHandlers }, controllers, listeners, random)
    }

    private fun seat(id: Int, console: PlayerController, connection: ServerConnection?, announce: GameEventListener): PlayerController =
        when {
            id == CONSOLE_SEAT -> console
            connection != null -> TakeoverController(id, RemotePlayerController(connection), createBot(), announce)
            else -> createBot()
        }

    companion object {
        /** The person at this console always plays the first seat; players who join get the next ones. */
        const val CONSOLE_SEAT = 0

        /** The seats of [count] players who join over the network, in the order they join. */
        fun remoteSeats(count: Int): List<Int> = (CONSOLE_SEAT + 1..CONSOLE_SEAT + count).toList()
    }
}