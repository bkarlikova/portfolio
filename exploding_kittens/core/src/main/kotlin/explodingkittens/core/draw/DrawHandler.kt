package explodingkittens.core.draw

import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.state.Player

/**
 * Handles a drawn card that does more than go into the hand, such as an Exploding Kitten. Card packs bring
 * their own handlers, so an expansion changes what a draw does without changing core.
 */
interface DrawHandler {
    fun handles(card: Card): Boolean

    /**
     * Either handles the card completely, or calls [next] to leave it to the handlers below this one, such
     * as the base game's: an expansion card that changes what happens only in some cases does its part and
     * passes the rest on. Below the last handler, the card goes into the hand.
     *
     * The card must end up in exactly one place. A handler that does not call [next] owns the card and must
     * put it somewhere, such as back into the deck or onto the discard pile, or it is lost. A handler that
     * calls [next] leaves the card where the handlers below put it, and calls [next] at most once; a second
     * call is an error. A handler that keeps an Exploding Kitten out of the deck must also make sure the
     * deck can never run out (see DrawAction).
     *
     * Suspends because handling may wait for the player, such as where to put a defused kitten.
     */
    suspend fun handle(card: Card, player: Player, context: GameContext, next: suspend () -> Unit)
}