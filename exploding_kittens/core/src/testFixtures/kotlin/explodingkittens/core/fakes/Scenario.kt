package explodingkittens.core.fakes

import explodingkittens.core.CardPack
import explodingkittens.core.Game
import explodingkittens.core.cards.Card
import explodingkittens.core.cards.Deck
import explodingkittens.core.cards.Hand
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.events.TurnStarted
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.play.PlayRule
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * A small game with named players who follow a script, for tests that read like the rules:
 *
 * ```
 * val result = scenario {
 *     pack(BaseGamePack())
 *     deck(TacoCat, ExplodingKitten)
 *     player("Alice", hand = listOf(Attack)) { play(Attack) }
 *     player("Bob") { pass(); pass() }
 * }.run()
 * ```
 *
 * The game runs until someone wins or a player is asked for a play their script does not have, so a test
 * scripts only the turns it is about. Run it inside `runTest`, so Nope windows pass in virtual time.
 */
fun scenario(build: ScenarioBuilder.() -> Unit): Scenario = ScenarioBuilder().apply(build).toScenario()

class ScenarioBuilder internal constructor() {
    private val deck = mutableListOf<Card>()
    private val seats = mutableListOf<Pair<List<Card>, Script>>()
    private val rules = mutableListOf<PlayRule>()
    private val handlers = mutableListOf<DrawHandler>()

    /** Who starts; the first player added when not set. */
    var firstPlayer: String? = null

    var seed: Int = 0

    /** The deck, top card first. */
    fun deck(vararg cards: Card) {
        deck += cards
    }

    fun player(name: String, hand: List<Card> = emptyList(), script: Script.() -> Unit = {}) {
        require(seats.none { it.second.name == name }) { "Two players are called $name" }
        seats += hand to Script(name, ::idOf).apply(script)
    }

    fun pack(pack: CardPack) {
        rules += pack.playRules
        handlers += pack.drawHandlers
    }

    fun rules(vararg playRules: PlayRule) {
        rules += playRules
    }

    fun handlers(vararg drawHandlers: DrawHandler) {
        handlers += drawHandlers
    }

    private fun idOf(name: String): Int =
        seats.indexOfFirst { it.second.name == name }.also { require(it >= 0) { "No player called $name" } }

    internal fun toScenario(): Scenario {
        val players = seats.mapIndexed { id, (hand, _) -> Player(id, Hand(hand)) }
        val state = GameState(players, Deck(deck), firstPlayer = firstPlayer?.let(::idOf) ?: 0)
        val events = mutableListOf<GameEvent>()
        val scripts = seats.map { it.second }
        val game = Game(
            state,
            rules,
            handlers,
            scripts.withIndex().associate { (id, script) -> id to script },
            listOf(GameEventListener { events += it }),
            Random(seed),
        )
        return Scenario(game, events, scripts)
    }
}

class Scenario internal constructor(
    private val game: Game,
    private val events: List<GameEvent>,
    private val scripts: List<Script>,
) {
    suspend fun run(): ScenarioResult {
        val winner = try {
            game.run().id
        } catch (ended: ScriptEnded) {
            null
        }
        return ScenarioResult(game.state, events.toList(), scripts, winner)
    }
}

/** What a player does when asked. Unscripted Nope requests are never answered, like a player who waits. */
class Script internal constructor(val name: String, private val idOf: (String) -> Int) : PlayerController {
    private val plays = ArrayDeque<(PlayerView) -> PlayOption>()
    private val pickedCards = ArrayDeque<Card>()
    private val pickedNumbers = ArrayDeque<Int>()
    private val nopeDelays = ArrayDeque<Duration>()
    internal val nopeRequests = mutableListOf<NopeRequest>()
    internal val questions = mutableListOf<Asked>()

    /** Plays exactly [cards], with the target and named card when the play needs them. */
    fun play(vararg cards: Card, target: String? = null, naming: Card? = null) {
        plays += { view ->
            view.options.find {
                it.cards == cards.toList() && it.target == target?.let(idOf) && it.namedCard == naming
            } ?: error("$name cannot play ${cards.map { it.id }} on $target; offered: ${view.options.map { it.description }}")
        }
    }

    fun pass() {
        // Passing is the only play without cards (rule 9).
        plays += { view -> view.options.first { it.cards.isEmpty() } }
    }

    /** Picks any option, also one that was not offered, to test how the game reacts. */
    fun choose(pick: (PlayerView) -> PlayOption) {
        plays += pick
    }

    /**
     * Answers the next list question a card asks, such as which card to give for a Favor, with [card]. A card
     * that is not listed is answered as an unlisted choice, to test how the game reacts.
     */
    fun picks(card: Card) {
        pickedCards += card
    }

    /**
     * Answers the next number question a card asks, such as where a defused kitten goes back, with [number],
     * also one outside the range.
     */
    fun picksNumber(number: Int) {
        pickedNumbers += number
    }

    fun nopes(after: Duration = 1.seconds) {
        nopeDelays += after
    }

    override suspend fun chooseTurnAction(view: PlayerView): PlayOption =
        (plays.removeFirstOrNull() ?: throw ScriptEnded())(view)

    override suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int {
        questions += Asked(question, choices = choices)
        val card = pickedCards.removeFirstOrNull() ?: error("$name was asked \"${question.text}\" (${question.key}), but no picks(...) is scripted")
        return choices.indexOf(card.id)
    }

    override suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int {
        questions += Asked(question, range = range)
        return pickedNumbers.removeFirstOrNull() ?: error("$name was asked \"${question.text}\" (${question.key}), but no picksNumber(...) is scripted")
    }

    override suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean {
        nopeRequests += request
        delay(nopeDelays.removeFirstOrNull() ?: awaitCancellation())
        return true
    }
}

/** A question a card asked a player: a list question has [choices], a number question a [range]. */
data class Asked(val question: CardQuestion, val choices: List<String> = emptyList(), val range: IntRange? = null)

/** Stops a scenario when a player has no more scripted plays; it is not a test failure. */
class ScriptEnded internal constructor() : Exception()

class ScenarioResult internal constructor(
    val state: GameState,
    val events: List<GameEvent>,
    private val scripts: List<Script>,
    private val winnerId: Int?,
) {
    /** Null when the scenario ended because a script ran out. */
    val winner: String?
        get() = winnerId?.let(::name)

    val deck: List<Card>
        get() = state.deck.toList()

    val discardPile: List<Card>
        get() = state.discardPile.toList()

    /** Every TurnStarted, as (player, turns left). */
    val turnsStarted: List<Pair<String, Int>>
        get() = events.filterIsInstance<TurnStarted>().map { name(it.playerId) to it.turnsLeft }

    fun id(name: String): Int = scripts.indexOfFirst { it.name == name }.also { require(it >= 0) { "No player called $name" } }

    fun name(id: Int): String = scripts[id].name

    fun hand(name: String): List<Card> = state.player(id(name)).hand.toList()

    fun isOut(name: String): Boolean = state.isEliminated(state.player(id(name)))

    /** The events [name] is allowed to see: public ones and those meant only for them. */
    fun seenBy(name: String): List<GameEvent> = events.filter { it.isShownTo(id(name)) }

    fun nopeRequestsTo(name: String): List<NopeRequest> = scripts[id(name)].nopeRequests.toList()

    fun questionsTo(name: String): List<Asked> = scripts[id(name)].questions.toList()
}
