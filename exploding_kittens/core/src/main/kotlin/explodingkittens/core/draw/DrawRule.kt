package explodingkittens.core.draw

import explodingkittens.core.GameContext
import explodingkittens.core.events.CardDrawn
import explodingkittens.core.play.Action
import explodingkittens.core.play.PlayOption
import explodingkittens.core.play.PlayRule
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player

/**
 * Pass: draw a card and end the turn (rule 9a). It is offered on every turn of every game, so it belongs to
 * core rather than to a card pack, and it is a rule like any other so the game needs no special case for it.
 */
class DrawRule : PlayRule {
    override fun optionsFor(player: Player, state: GameState): List<PlayOption> =
        listOf(PlayOption(emptyList(), "Pass: draw a card and end your turn"))

    override fun toAction(option: PlayOption): Action = DrawAction()
}

class DrawAction : Action {
    // Rule 12 lets a Nope stop only the cards of rule 11; drawing is not one of them.
    override val isNopeable = false

    override suspend fun execute(context: GameContext) {
        val state = context.state
        val player = state.currentPlayer
        context.publish(CardDrawn(player.id))
        // The deck is never empty here. One Exploding Kitten fewer than players goes into it (rule 6), a
        // defused kitten goes back, and each kitten that explodes takes a player with it, so while two
        // players are left at least one kitten is in the deck. A pack that keeps kittens out of the deck,
        // such as a Streaking Kitten held in the hand, must keep this true; otherwise Deck.draw stops the game.
        context.draws.onDraw(state.deck.draw(), player, context)
        // A player who exploded has already left the turn order, which passed the turn on.
        if (!state.isEliminated(player)) {
            state.turns.endTurn()
        }
    }
}
