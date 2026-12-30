
package explodingkittens.core

import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.draw.DrawPipeline
import explodingkittens.core.draw.DrawRule
import explodingkittens.core.events.CardsPlayed
import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.events.GameWon
import explodingkittens.core.events.PlayCancelled
import explodingkittens.core.events.TurnEnded
import explodingkittens.core.events.TurnStarted
import explodingkittens.core.nope.NopeWindow
import explodingkittens.core.play.PlayOption
import explodingkittens.core.play.PlayRule
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.core.players.askUntilValid
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlin.random.Random

/**
 * Runs a game from a set-up state until one player is left. Every play goes the same way, whatever the
 * card: offer the options, take the chosen cards, let players Nope it, then carry out its effect. Cards
 * come from the rules and handlers passed in, so a new card pack does not change this class.
 *
 * Only the coroutine running [run] changes the game. Players answer questions; they never change it themselves.
 */
class Game(
    override val state: GameState,
    rules: List<PlayRule>,
    handlers: List<DrawHandler>,
    private val controllers: Map<Int, PlayerController>,
    private val listeners: List<GameEventListener>,
    override val random: Random,
) : GameContext {
    // Pass is part of every game (rule 9), so it is added here rather than expected from a pack.
    private val rules: List<PlayRule> = listOf(DrawRule()) + rules

    // Rule 12 fixes the window at 5 seconds for every game; NopeWindowTest tests it on its own.
    private val nopeWindow = NopeWindow()

    override val draws = DrawPipeline(handlers)

    init {
        val missing = state.players.map { it.id }.filter { it !in controllers }
        require(missing.isEmpty()) { "No controller for players $missing" }
    }

    override fun controllerOf(player: Player): PlayerController = controllers.getValue(player.id)

    override fun publish(event: GameEvent) {
        listeners.forEach { it.onEvent(event) }
    }

    /** Plays turns until one player is left, announces them as the winner (rule 13) and returns them. */
    suspend fun run(): Player {
        while (true) {
            val winner = state.winner
            if (winner != null) {
                publish(GameWon(winner.id))
                return winner
            }
            playTurn()
        }
    }

    /** One turn: the player plays as many cards as they like until something ends the turn (rule 9b). */
    private suspend fun playTurn() {
        val player = state.currentPlayer
        val turn = state.turns.turnNumber
        publish(TurnStarted(player.id, state.turns.turnsLeft))
        while (state.turns.turnNumber == turn) {
            val offers = offersTo(player)
            val chosen = askForPlay(player, offers)
            play(player, chosen, offers.getValue(chosen))
        }
        publish(TurnEnded(player.id))
    }

    /**
     * Every play [player] can make, with the rule that offered it. The rule is looked up here, never taken
     * from the player's answer, so an answer can only ever pick one of these.
     *
     * The rules come in the order of their packs, the base game first (see inPlayOrder). A later rule's
     * play replaces an equal earlier one, so an expansion can change what an existing card does, the same
     * way its draw handlers come before the base game's.
     */
    private fun offersTo(player: Player): Map<PlayOption, PlayRule> {
        val offers = linkedMapOf<PlayOption, PlayRule>()
        for (rule in rules) {
            val options = rule.optionsFor(player, state)
            // The answer could not tell two equal options of one rule apart.
            val repeated = options.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            check(repeated.isEmpty()) { "${rule::class.simpleName} offers the same play twice: ${repeated.map { it.description }}" }
            options.forEach { offers[it] = rule }
        }
        return offers
    }

    private suspend fun askForPlay(player: Player, offers: Map<PlayOption, PlayRule>): PlayOption {
        val view = PlayerView.of(state, player, offers.keys.toList())
        // Rules offer only legal plays, so this one check stops every illegal choice, for every card.
        return askUntilValid(player, { it.chooseTurnAction(view) }, { it in offers })
    }

    private suspend fun play(player: Player, chosen: PlayOption, rule: PlayRule) {
        // The cards are spent even if the play is Noped.
        chosen.cards.forEach(player.hand::remove)
        state.discardPile.add(chosen.cards)
        if (chosen.cards.isNotEmpty()) {
            publish(CardsPlayed(player.id, chosen.description, chosen.target, chosen.namedCard))
        }

        val action = rule.toAction(chosen)
        if (action.isNopeable && nopeWindow.open(chosen, player, this).isCancelled) {
            publish(PlayCancelled(player.id, chosen.description, chosen.target, chosen.namedCard))
            return
        }
        action.execute(this)
    }
}
