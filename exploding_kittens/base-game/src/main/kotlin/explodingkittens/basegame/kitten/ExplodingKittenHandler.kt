package explodingkittens.basegame.kitten

import explodingkittens.basegame.cards.BaseCard.Defuse
import explodingkittens.basegame.cards.BaseCard.ExplodingKitten
import explodingkittens.basegame.events.KittenDefused
import explodingkittens.basegame.events.PlayerExploded
import explodingkittens.basegame.events.SavedByDefuse
import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.askForNumber
import explodingkittens.core.state.Player

/** Rule 10: a drawn Exploding Kitten is defused with a Defuse from the hand, or the player explodes. */
class ExplodingKittenHandler : DrawHandler {
    override fun handles(card: Card): Boolean = card == ExplodingKitten

    // The end of the chain for a kitten: it is always defused or explodes, so nothing is passed on.
    override suspend fun handle(card: Card, player: Player, context: GameContext, next: suspend () -> Unit) {
        if (Defuse in player.hand) defuse(card, player, context) else explode(card, player, context)
    }

    /**
     * Rule 10a: the player puts the kitten back wherever they like; an invalid place is asked again. In an
     * empty deck the only place is the top, and [askForNumber] takes it without asking.
     */
    private suspend fun defuse(kitten: Card, player: Player, context: GameContext) {
        val state = context.state
        context.publish(SavedByDefuse(player.id))
        player.hand.remove(Defuse)
        state.discardPile.add(listOf(Defuse))
        val deckSize = state.deck.size
        val question = CardQuestion("base.defuse.place", "Where do you put the Exploding Kitten back? 0 is the top, $deckSize the bottom")
        state.deck.insertAt(context.askForNumber(player, question, 0..deckSize), kitten)
        context.publish(KittenDefused(player.id))
    }

    /** Rule 10b: the hand and the kitten are discarded, and the player takes no more turns. */
    private fun explode(kitten: Card, player: Player, context: GameContext) {
        context.state.discardPile.add(listOf(kitten))
        context.state.eliminate(player)
        context.publish(PlayerExploded(player.id))
    }
}
