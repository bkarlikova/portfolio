package explodingkittens.core.draw

import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.events.YouDrew
import explodingkittens.core.state.Player

/**
 * Passes a drawn card along a chain of handlers (Chain of Responsibility). Each handler that takes the card
 * either handles it or passes it on to the next one; a card no handler keeps is an ordinary card and goes
 * into the hand.
 *
 * The last handler in the list sees a draw first, also among the handlers of one pack. The game lists the
 * packs with the base game first (see inPlayOrder), so an expansion's handler comes before the base game's,
 * and can change what an existing card does without changing it.
 */
class DrawPipeline(handlers: List<DrawHandler>) {
    private val chain: List<DrawHandler> = handlers.reversed()

    suspend fun onDraw(card: Card, player: Player, context: GameContext) = passAlong(0, card, player, context)

    private suspend fun passAlong(from: Int, card: Card, player: Player, context: GameContext) {
        val index = (from until chain.size).firstOrNull { chain[it].handles(card) }
        if (index == null) {
            player.hand.add(card)
            context.publish(YouDrew(player.id, card))
        } else {
            // Passing a card on twice would run the handlers below twice, such as defusing one kitten twice.
            var passedOn = false
            chain[index].handle(card, player, context) {
                check(!passedOn) { "A draw handler passed ${card.id} on more than once" }
                passedOn = true
                passAlong(index + 1, card, player, context)
            }
        }
    }
}