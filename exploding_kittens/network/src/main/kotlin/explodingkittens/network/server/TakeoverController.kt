package explodingkittens.network.server

import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.network.ConnectionClosed

data class PlayerLeft(val playerId: Int) : GameEvent {
    override val text: String
        get() = "Player $playerId left, a bot takes over"
}

/**
 * Keeps a remote player's seat going when their connection is lost (a decorator): from then on [standIn]
 * answers, starting with the question that was open. The game never sees the loss, so one lost client
 * cannot stop the game for the others; this matters most in the Nope window, where an error would end
 * the questions to every player.
 */
class TakeoverController(
    private val playerId: Int,
    private val remote: PlayerController,
    private val standIn: PlayerController,
    private val announce: GameEventListener,
) : PlayerController {
    private var connected = true

    override suspend fun chooseTurnAction(view: PlayerView): PlayOption = answer { it.chooseTurnAction(view) }

    override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int =
        answer { it.chooseOne(view, question, choices) }

    override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int =
        answer { it.chooseNumber(view, question, range) }

    override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean = answer { it.wantsToNope(view, request) }

    private suspend fun <T> answer(question: suspend (PlayerController) -> T): T {
        if (connected) {
            try {
                return question(remote)
            } catch (e: ConnectionClosed) {
                connected = false
                announce.onEvent(PlayerLeft(playerId))
            }
        }
        return question(standIn)
    }
}