package explodingkittens.network.client

import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.network.ClientConnection
import explodingkittens.network.protocol.Answer
import explodingkittens.network.protocol.AskNope
import explodingkittens.network.protocol.CancelQuestion
import explodingkittens.network.protocol.ChooseNumber
import explodingkittens.network.protocol.ChooseOne
import explodingkittens.network.protocol.ChooseTurnAction
import explodingkittens.network.protocol.Event
import explodingkittens.network.protocol.GameOver
import explodingkittens.network.protocol.Question
import explodingkittens.network.protocol.Welcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Text from the server; it was already filtered there, so every client may show it. [onlyFor] is this
 * client's own id for a private event, as it was on the server, so the client can show it differently.
 */
data class RemoteEvent(override val text: String, override val onlyFor: Int? = null) : GameEvent

/**
 * The client side of a network game (Adapter): it turns each message into a call on an ordinary
 * [PlayerController] and [GameEventListener], so the console player, or a bot, works here unchanged.
 */
class GameClient(
    private val connection: ClientConnection,
    private val controller: PlayerController,
    private val listener: GameEventListener,
) {
    /** Plays until the server announces the end, and returns the winner's id. */
    suspend fun run(): Int = coroutineScope {
        // Questions are answered in their own coroutine, so messages keep arriving meanwhile, such as the
        // cancel that ends a Nope question.
        val open = mutableMapOf<Int, Job>()
        var winner: Int? = null
        // The server always sends Welcome first, so the id is known before any private event arrives.
        var playerId: Int? = null
        while (winner == null) {
            when (val message = connection.receive()) {
                is Welcome -> {
                    playerId = message.playerId
                    listener.onEvent(RemoteEvent("You are player ${message.playerId}", onlyFor = playerId))
                }
                is Event -> listener.onEvent(RemoteEvent(message.text, if (message.onlyForYou) playerId else null))
                is Question -> open[message.questionId] = launch {
                    connection.send(Answer(message.questionId, answer(message)))
                    open.remove(message.questionId)
                }
                // Waits until the question has ended, so what it prints ("Too late") comes before the next event.
                is CancelQuestion -> open.remove(message.questionId)?.cancelAndJoin()
                is GameOver -> winner = message.winnerId
            }
        }
        coroutineContext.cancelChildren()
        winner
    }

    /** Asks the controller and turns its answer into the number of the listed choice. */
    private suspend fun answer(question: Question): Int {
        val view = question.view.toView()
        return when (question) {
            is ChooseTurnAction -> view.options.indexOf(controller.chooseTurnAction(view))
            is ChooseOne -> controller.chooseOne(view, CardQuestion(question.key, question.question), question.choices)
            is ChooseNumber -> controller.chooseNumber(view, CardQuestion(question.key, question.question), question.min..question.max)
            is AskNope -> if (controller.wantsToNope(view, question.request.toRequest())) Answer.YES else Answer.NO
        }
    }
}