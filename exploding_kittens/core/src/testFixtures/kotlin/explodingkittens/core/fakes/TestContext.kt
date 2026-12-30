package explodingkittens.core.fakes

import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.draw.DrawPipeline
import explodingkittens.core.events.GameEvent
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlin.time.Duration

// A context for tests of single actions and handlers, without a running game.
class TestContext(
    override val state: GameState,
    handlers: List<DrawHandler> = emptyList(),
    override val random: Random = Random(0),
    private val controllers: Map<Int, PlayerController> = emptyMap(),
) : GameContext {
    override val draws = DrawPipeline(handlers)

    val events = mutableListOf<GameEvent>()

    override fun controllerOf(player: Player): PlayerController =
        controllers[player.id] ?: throw UnsupportedOperationException("No controller for player ${player.id}")

    override fun publish(event: GameEvent) {
        events.add(event)
    }
}

// Takes one kind of card and remembers what it was given, so a test can see which handler ran. With
// [passesOn] it then leaves the card to the handlers below it.
class RecordingHandler(private val takes: Card, private val passesOn: Boolean = false) : DrawHandler {
    val handled = mutableListOf<Card>()

    override fun handles(card: Card): Boolean = card == takes

    override suspend fun handle(card: Card, player: Player, context: GameContext, next: suspend () -> Unit) {
        handled.add(card)
        if (passesOn) next()
    }
}

// Eliminates whoever draws the card, like an Exploding Kitten without a Defuse.
class EliminatingHandler(private val takes: Card) : DrawHandler {
    override fun handles(card: Card): Boolean = card == takes

    override suspend fun handle(card: Card, player: Player, context: GameContext, next: suspend () -> Unit) {
        context.state.eliminate(player)
    }
}

// Answers Nope requests in order, each after a delay; requests beyond the list are never answered, like a
// player who does not react. Tests run in virtual time, so the delays take no real time.
class NopeAnswers(vararg answers: Pair<Duration, Boolean>) : PlayerController {
    private val remaining = ArrayDeque(answers.toList())
    val requests = mutableListOf<NopeRequest>()

    override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean {
        requests.add(request)
        val (wait, answer) = remaining.removeFirstOrNull() ?: awaitCancellation()
        delay(wait)
        return answer
    }

    override suspend fun chooseTurnAction(view: PlayerView): PlayOption = throw UnsupportedOperationException()

    override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int =
        throw UnsupportedOperationException()

    override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int =
        throw UnsupportedOperationException()
}
