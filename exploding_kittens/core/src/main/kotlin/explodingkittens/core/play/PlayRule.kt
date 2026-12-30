package explodingkittens.core.play

import explodingkittens.core.Game
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player

/**
 * One way of playing cards, such as a single action card or a pair. Card packs bring their own rules, so an
 * expansion adds plays without changing [Game].
 */
interface PlayRule {
    /** The legal plays this rule offers [player] right now; empty when it has none. */
    fun optionsFor(player: Player, state: GameState): List<PlayOption>

    /**
     * Turns an option this rule offered into the [Action] that carries out its effect. It gets no access to
     * the game: nothing may change yet, because the action can still be cancelled by a Nope, and the action
     * gets the game only when it runs.
     */
    fun toAction(option: PlayOption): Action
}