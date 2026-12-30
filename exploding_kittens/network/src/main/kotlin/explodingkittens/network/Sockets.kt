package explodingkittens.network

import explodingkittens.network.protocol.Welcome
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/** The port the legacy game used too. */
const val DEFAULT_PORT = 2048

/**
 * Waits until a player has joined for each of [ids], in order, and welcomes each. Blocks the calling thread
 * while waiting.
 */
fun acceptPlayers(server: ServerSocket, ids: List<Int>, onJoined: (id: Int) -> Unit = {}): Map<Int, ServerConnection> =
    ids.associateWith { id ->
        val (outgoing, incoming) = server.accept().toLines()
        JsonConnection.server(outgoing, incoming).also {
            it.send(Welcome(id))
            onJoined(id)
        }
    }

/** Connects to a host; throws [IOException] when nobody answers at [host]:[port]. */
fun connectToHost(host: String, port: Int): ClientConnection {
    val (outgoing, incoming) = Socket(host, port).toLines()
    return JsonConnection.client(outgoing, incoming)
}

/**
 * Links a socket to the line channels a [JsonConnection] uses. A blocking socket read cannot be cancelled,
 * so one thread reads into a channel, as the console does with the keyboard, and one thread writes the
 * outgoing queue, so lines are never written from two places at once.
 */
private fun Socket.toLines(): Pair<SendChannel<String>, ReceiveChannel<String>> {
    val incoming = Channel<String>(Channel.UNLIMITED)
    val outgoing = Channel<String>(Channel.UNLIMITED)
    thread(isDaemon = true, name = "socket reader") {
        try {
            getInputStream().bufferedReader().lineSequence().forEach { incoming.trySend(it) }
        } catch (e: IOException) {
            // The other side is gone; closing the channel below makes receive report ConnectionClosed.
        } finally {
            incoming.close()
        }
    }
    // Not a daemon, so the program waits for queued messages, such as GameOver, to be sent before it ends.
    thread(name = "socket writer") {
        try {
            val writer = getOutputStream().bufferedWriter()
            runBlocking {
                for (line in outgoing) {
                    writer.write(line)
                    writer.newLine()
                    writer.flush()
                }
            }
        } catch (e: IOException) {
            // The other side is gone; the reader reports it, and later sends are dropped (see Connection.send).
        } finally {
            outgoing.cancel()
            close()
        }
    }
    return outgoing to incoming
}