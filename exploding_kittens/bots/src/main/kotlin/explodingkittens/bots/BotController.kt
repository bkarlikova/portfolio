package explodingkittens.bots

import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import kotlin.random.Random

/**
 * A bot that takes a player's seat (requirement 16). The game cannot tell it from a person: it answers the
 * same questions through the same interface.
 *
 * It chooses at random. The game only ever offers legal plays, so even a random bot never makes an illegal
 * move. The random source is passed in, so a game with bots can be repeated in a test.
 */
class BotController(private val random: Random) : PlayerController {

    override suspend fun chooseTurnAction(view: PlayerView): PlayOption = view.options.random(random)

    // A random answer needs no more than the choices; a smarter bot would tell questions apart by their key.
    // An empty question breaks the PlayerController contract; saying which one finds the card that asked it.
    override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int {
        require(choices.isNotEmpty()) { "${question.key} was asked without any choices" }
        return choices.indices.random(random)
    }

    override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int {
        require(!range.isEmpty()) { "${question.key} was asked with the empty range $range" }
        return range.random(random)
    }

    /** Stops plays aimed at the bot itself, and never answers a Nope with a Yup. */
    override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean {
        val currentlyGoesAhead = request.nopedBy.size % 2 == 0
        return currentlyGoesAhead && request.play.target == view.playerId
    }
}
