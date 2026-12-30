package explodingkittens.network.server

import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.events.GameWon
import explodingkittens.network.ServerConnection
import explodingkittens.network.protocol.Event
import explodingkittens.network.protocol.GameOver

/**
 * Sends the game's events to the remote players, by player id. A private event is sent only to its player,
 * so other clients never receive it at all, not even to hide it.
 */
class NetworkBroadcaster(private val connections: Map<Int, ServerConnection>) : GameEventListener {
    override fun onEvent(event: GameEvent) {
        val receivers = connections.filterKeys(event::isShownTo)
        receivers.forEach { (playerId, connection) ->
            connection.send(Event(event.textFor(playerId), onlyForYou = event.onlyFor != null))
        }
        // A typed message, so clients know the game ended without reading the text.
        if (event is GameWon) connections.values.forEach { it.send(GameOver(event.winnerId)) }
    }
}