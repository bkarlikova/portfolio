package explodingkittens.basegame.combos

import explodingkittens.basegame.events.CardTaken
import explodingkittens.basegame.events.NamedCardMissing
import explodingkittens.basegame.events.NothingToGive
import explodingkittens.basegame.events.YouLost
import explodingkittens.basegame.events.YouReceived
import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.play.Action
import explodingkittens.core.state.Player

/** Rule 11f: any card can be taken, including the target's last one. */
class StealRandomAction(private val targetId: Int) : Action {
    override val isNopeable = true

    override suspend fun execute(context: GameContext) {
        val state = context.state
        val target = state.player(targetId)
        if (target.hand.isEmpty()) {
            context.publish(NothingToGive(target.id))
            return
        }
        moveCard(target.hand.takeRandom(context.random), from = target, to = state.currentPlayer, context)
    }
}

/** Rule 11g: the named card moves only if the target holds it; otherwise the play gets nothing. */
class TakeNamedAction(private val targetId: Int, private val named: Card) : Action {
    override val isNopeable = true

    override suspend fun execute(context: GameContext) {
        val state = context.state
        val target = state.player(targetId)
        if (named !in target.hand) {
            context.publish(NamedCardMissing(target.id, named))
            return
        }
        target.hand.remove(named)
        moveCard(named, from = target, to = state.currentPlayer, context)
    }
}

/** Gives [card], already taken from [from]'s hand, to [to]; only the two of them learn which card it was. */
private fun moveCard(card: Card, from: Player, to: Player, context: GameContext) {
    to.hand.add(card)
    context.publish(CardTaken(from.id, to.id))
    context.publish(YouLost(from.id, card))
    context.publish(YouReceived(to.id, card))
}
