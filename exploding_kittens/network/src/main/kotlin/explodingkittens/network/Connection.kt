package explodingkittens.network

import explodingkittens.network.protocol.ClientMessage
import explodingkittens.network.protocol.ServerMessage
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * One side of a link between server and client. The game side only sees typed messages, so the transport
 * and the message format can change without touching it.
 */
interface Connection<Send, Receive> {
    /**
     * Queues [message]. One writer sends the queue in order, so messages from parallel questions never mix.
     * After the connection closed it does nothing; [receive] reports the loss.
     */
    fun send(message: Send)

    /** Waits for the next message; throws [ConnectionClosed] when the other side is gone. */
    suspend fun receive(): Receive

    fun close()
}

typealias ServerConnection = Connection<ServerMessage, ClientMessage>
typealias ClientConnection = Connection<ClientMessage, ServerMessage>

class ConnectionClosed : RuntimeException("The connection was closed")

/** A line arrived that is not a message of this protocol, such as from a faulty or tampered client. */
class UnreadableMessage(line: String, cause: Throwable) : RuntimeException("Unreadable message: $line", cause)

/**
 * Messages as JSON, one per line, over any line-based link: a socket in a real game, or channels in tests.
 * The `type` field names the message class.
 */
class JsonConnection<Send : Any, Receive : Any>(
    private val outgoing: SendChannel<String>,
    private val incoming: ReceiveChannel<String>,
    private val sendAs: KSerializer<Send>,
    private val receiveAs: KSerializer<Receive>,
) : Connection<Send, Receive> {

    override fun send(message: Send) {
        // Once the other side is gone the message is dropped. The loss is not hidden: receive reports it,
        // and that is where the game handles it. Failing here would let one lost client stop the game for
        // everyone at the next broadcast.
        outgoing.trySend(json.encodeToString(sendAs, message))
    }

    override suspend fun receive(): Receive {
        val line = incoming.receiveCatching().getOrNull() ?: throw ConnectionClosed()
        try {
            return json.decodeFromString(receiveAs, line)
        } catch (e: IllegalArgumentException) {
            // Covers SerializationException, which is a subclass.
            throw UnreadableMessage(line, e)
        }
    }

    override fun close() {
        outgoing.close()
    }

    companion object {
        // Unknown fields are skipped, so a newer server can add a field without breaking older clients.
        private val json = Json { ignoreUnknownKeys = true }

        fun server(outgoing: SendChannel<String>, incoming: ReceiveChannel<String>): ServerConnection =
            JsonConnection(outgoing, incoming, ServerMessage.serializer(), ClientMessage.serializer())

        fun client(outgoing: SendChannel<String>, incoming: ReceiveChannel<String>): ClientConnection =
            JsonConnection(outgoing, incoming, ClientMessage.serializer(), ServerMessage.serializer())
    }
}