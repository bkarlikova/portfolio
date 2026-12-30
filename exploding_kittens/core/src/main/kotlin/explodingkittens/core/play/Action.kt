package explodingkittens.core.play

import explodingkittens.core.GameContext

/**
 * The effect of a play, kept as an object so it can wait while players decide whether to Nope it, and be
 * dropped if they do. The played cards are discarded either way, so an action only carries out the effect.
 */
interface Action {
    /** Whether a Nope can cancel it (rule 12). */
    val isNopeable: Boolean

    /** Suspends because some effects wait for a player's answer, such as which card to give for a Favor. */
    suspend fun execute(context: GameContext)
}
