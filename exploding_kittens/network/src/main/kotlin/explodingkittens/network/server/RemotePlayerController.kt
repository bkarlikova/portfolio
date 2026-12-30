package explodingkittens.network.server

import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.network.ServerConnection
import explodingkittens.network.UnreadableMessage
import explodingkittens.network.protocol.Answer
import explodingkittens.network.protocol.AskNope
import explodingkittens.network.protocol.CancelQuestion
import explodingkittens.network.protocol.ChooseNumber
import explodingkittens.network.protocol.ChooseOne
import explodingkittens.network.protocol.ChooseTurnAction
import explodingkittens.network.protocol.Event
import explodingkittens.network.protocol.Question
import explodingkittens.network.protocol.toData
import kotlinx.coroutines.CancellationException

/**
 * A player on another computer (Adapter): it turns each question of the game into a message and the
 * answer back into a game object, so the game cannot tell a remote player from any other.
 *
 * A number outside what was listed is asked again here, as the console does with a typo. Whether the
 * choice is legal is still checked by the game.
 */
class RemotePlayerController(private val connection: ServerConnection) : PlayerController {
    private var lastQuestionId = 0

    override suspend fun chooseTurnAction(view: PlayerView): PlayOption {
        val choice = ask({ ChooseTurnAction(it, view.toData()) }) { it in view.options.indices }
        return view.options[choice]
    }

    override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int =
        ask({ ChooseOne(it, view.toData(), question.key, question.text, choices) }) { it in choices.indices }

    override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int =
        ask({ ChooseNumber(it, view.toData(), question.key, question.text, range.first, range.last) }) { it in range }

    override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean =
        ask({ AskNope(it, view.toData(), request.toData()) }) { it == Answer.NO || it == Answer.YES } == Answer.YES

    private suspend fun ask(question: (questionId: Int) -> Question, isListed: (Int) -> Boolean): Int {
        while (true) {
            val questionId = ++lastQuestionId
            connection.send(question(questionId))
            val choice = try {
                answerTo(questionId)
            } catch (e: CancellationException) {
                // The game stopped waiting, such as at the end of the Nope window; the client must stop too.
                connection.send(CancelQuestion(questionId))
                throw e
            }
            if (choice != null && isListed(choice)) return choice
            connection.send(Event("That was not one of the choices, choose again", onlyForYou = true))
        }
    }

    /** The choice answering [questionId], or null when the client sent something unreadable. */
    private suspend fun answerTo(questionId: Int): Int? {
        while (true) {
            val message = try {
                connection.receive()
            } catch (e: UnreadableMessage) {
                return null
            }
            // An answer to an earlier question arrived too late and is ignored.
            if (message is Answer && message.questionId == questionId) return message.choice
        }
    }
}