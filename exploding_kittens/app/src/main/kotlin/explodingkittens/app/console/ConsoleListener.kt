package explodingkittens.app.console

import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener

/** Shows the person at the console what happens: every public event, and the private ones meant for them. */
class ConsoleListener(private val playerId: Int, private val terminal: Terminal) : GameEventListener {
    override fun onEvent(event: GameEvent) {
        if (event.isShownTo(playerId)) terminal.print(event.textFor(playerId), styleOf(event))
    }
}

/**
 * The moves everyone sees are bold, so the game's flow can be followed at a glance; what only this player
 * learns, such as the card they drew, is plain and reads as a note under the move.
 */
fun styleOf(event: GameEvent): TextStyle = if (event.onlyFor == null) TextStyle.Bold else TextStyle.Plain