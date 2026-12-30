package explodingkittens.app

import explodingkittens.app.console.ConsoleController
import explodingkittens.app.console.ConsoleListener
import explodingkittens.app.console.InputClosed
import explodingkittens.app.console.SystemTerminal
import explodingkittens.app.console.Terminal
import explodingkittens.app.console.styleOf
import explodingkittens.app.menu.HostGame
import explodingkittens.app.menu.InvalidCardPacks
import explodingkittens.app.menu.JoinGame
import explodingkittens.app.menu.LocalGame
import explodingkittens.app.menu.Menu
import explodingkittens.app.menu.findCardPacks
import explodingkittens.app.players.PacedController
import explodingkittens.bots.BotController
import explodingkittens.core.CardPack
import explodingkittens.core.GameConfig
import explodingkittens.core.UnplayableSetup
import explodingkittens.core.events.GameEventListener
import explodingkittens.network.ConnectionClosed
import explodingkittens.network.DEFAULT_PORT
import explodingkittens.network.ServerConnection
import explodingkittens.network.UnreadableMessage
import explodingkittens.network.acceptPlayers
import explodingkittens.network.client.GameClient
import explodingkittens.network.connectToHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.BindException
import java.net.ConnectException
import java.net.ServerSocket
import java.net.UnknownHostException
import kotlin.random.Random
import kotlin.system.exitProcess

/**
 * The real terminal, card packs, sockets and random source are created here, and [GameFactory] builds the
 * game from them, so no other class opens its own input, output or random source. Only this function ends
 * the program: the others report a problem by throwing, so they never exit under a caller.
 */
fun main() {
    val terminal = SystemTerminal()
    try {
        runBlocking { start(terminal, DEFAULT_PORT) }
    } catch (e: InvalidCardPacks) {
        fail("Cannot start the game: ${e.message}")
    } catch (e: UnplayableSetup) {
        fail("Cannot start the game: ${e.message}")
    } catch (e: CannotConnect) {
        fail(e.message.orEmpty())
    } catch (e: InputClosed) {
        fail("Input closed, game ended")
    } catch (e: ConnectionClosed) {
        fail("Lost connection to the host")
    } catch (e: UnreadableMessage) {
        fail("The host sent a message this game does not understand; do both computers run the same version?")
    } catch (e: IOException) {
        fail("Network error: ${e.message}")
    } catch (e: Exception) {
        // Anything else is a bug: the details are kept, because they are what is needed to fix it.
        System.err.println("Unexpected error, the game has to stop. This is a bug; the details follow.")
        e.printStackTrace()
        exitProcess(1)
    }
}

private fun fail(message: String): Nothing {
    System.err.println(message)
    exitProcess(1)
}

/** Hosting or joining failed for a reason the player can fix, such as a wrong address; the message says how. */
private class CannotConnect(message: String) : Exception(message)

private suspend fun start(terminal: Terminal, port: Int) {
    val packs = findCardPacks()
    when (val choice = Menu(terminal).choose(packs)) {
        is LocalGame -> play(terminal, packs.all, choice.config, remotes = emptyMap())
        is HostGame -> play(terminal, packs.all, choice.config, waitForPlayers(terminal, choice.remoteCount, port))
        is JoinGame -> join(terminal, choice.host, port)
    }
}

private suspend fun waitForPlayers(terminal: Terminal, count: Int, port: Int): Map<Int, ServerConnection> {
    terminal.print("Waiting for $count to join on port $port...")
    val server = try {
        ServerSocket(port)
    } catch (e: BindException) {
        throw CannotConnect("Port $port is already in use; is another game already hosting on this computer?")
    }
    return withContext(Dispatchers.IO) {
        server.use { acceptPlayers(it, GameFactory.remoteSeats(count)) { id -> terminal.print("Player $id joined") } }
    }
}

/** Plays a game at this console; [remotes] are the seats of players who joined over the network. */
private suspend fun play(terminal: Terminal, packs: List<CardPack>, config: GameConfig, remotes: Map<Int, ServerConnection>) {
    val random = Random.Default
    val factory = GameFactory(packs, random) { PacedController(BotController(random)) }
    val game = factory.create(config, ConsoleController(terminal), ConsoleListener(GameFactory.CONSOLE_SEAT, terminal), remotes)
    terminal.print("You are player ${GameFactory.CONSOLE_SEAT}")
    game.run()
    remotes.values.forEach { it.close() }
}

private suspend fun join(terminal: Terminal, host: String, port: Int) {
    val connection = try {
        withContext(Dispatchers.IO) { connectToHost(host, port) }
    } catch (e: UnknownHostException) {
        throw CannotConnect("Unknown host '$host'; check the address")
    } catch (e: ConnectException) {
        throw CannotConnect("Nobody is hosting a game at $host:$port, or it has already started")
    } catch (e: IOException) {
        throw CannotConnect("Could not connect to $host:$port: ${e.message}")
    }
    terminal.print("Connected, waiting for the game to start")
    // The server sends each player only what they may see, so everything that arrives is shown.
    GameClient(connection, ConsoleController(terminal), GameEventListener { terminal.print(it.text, styleOf(it)) }).run()
    connection.close()
}