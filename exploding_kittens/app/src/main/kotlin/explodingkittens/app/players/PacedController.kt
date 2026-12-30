package explodingkittens.app.players

import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Passes each answer of [player] on after [pause], so a person can follow what the bots do. A decorator:
 * waiting is for a person watching, not part of deciding, so the bot itself stays instant wherever nobody
 * watches, and any other controller can be paced without changing it.
 */
class PacedController(
    private val player: PlayerController,
    private val pause: Duration = 1000.milliseconds,
) : PlayerController {

    override suspend fun chooseTurnAction(view: PlayerView): PlayOption = paced { player.chooseTurnAction(view) }

    override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int =
        paced { player.chooseOne(view, question, choices) }

    override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int =
        paced { player.chooseNumber(view, question, range) }

    override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean =
        paced { player.wantsToNope(view, request) }

    private suspend fun <T> paced(answer: suspend () -> T): T {
        delay(pause)
        return answer()
    }
}