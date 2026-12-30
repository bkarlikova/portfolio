package explodingkittens.core

import explodingkittens.core.draw.DrawPipeline
import explodingkittens.core.events.GameEvent
import explodingkittens.core.play.Action
import explodingkittens.core.players.PlayerController
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlin.random.Random

/** What an [Action] may use while it carries out its effect. */
interface GameContext {
    val state: GameState

    /** Passed in rather than created, so tests can fix shuffles and random steals with a seed. */
    val random: Random

    /** Here rather than inside one action, so any card that draws, also from an expansion, uses the same handlers. */
    val draws: DrawPipeline

    /**
     * The player's controller, which the game asks for plays and Nopes. A card asks its own questions, such
     * as which card to give for a Favor, through askToChoose and askForNumber instead, which check them.
     */
    fun controllerOf(player: Player): PlayerController

    /** Announces [event] to every listener; the game does not know who listens. */
    fun publish(event: GameEvent)
}
