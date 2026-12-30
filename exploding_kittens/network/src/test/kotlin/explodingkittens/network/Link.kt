package explodingkittens.network

import kotlinx.coroutines.channels.Channel

/**
 * A server and a client connected in memory. Messages still go through JSON, and the raw lines are open,
 * so tests can read the JSON or send a broken line.
 */
class Link {
    val toClient = Channel<String>(Channel.UNLIMITED)
    val toServer = Channel<String>(Channel.UNLIMITED)
    val server = JsonConnection.server(outgoing = toClient, incoming = toServer)
    val client = JsonConnection.client(outgoing = toServer, incoming = toClient)
}