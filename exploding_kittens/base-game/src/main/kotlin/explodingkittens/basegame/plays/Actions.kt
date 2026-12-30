package explodingkittens.basegame.plays

import explodingkittens.basegame.events.CardTaken
import explodingkittens.basegame.events.FutureSeen
import explodingkittens.basegame.events.NothingToGive
import explodingkittens.basegame.events.YouGave
import explodingkittens.basegame.events.YouReceived
import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.play.Action
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.askToChoose

// The effects of the single action cards. Every one can be Noped (rule 12), and each only carries out its
// effect: the game has already discarded the card.

/** Rule 11a: ends the turn without drawing; the next player takes 2 turns, plus any the attacker still owed. */
class AttackAction : Action {
    override val isNopeable = true

    override suspend fun execute(context: GameContext) {
        context.state.turns.attack(extraTurns = 2)
    }
}

/** Rule 11d: ends one turn without drawing. */
class SkipAction : Action {
    override val isNopeable = true

    override suspend fun execute(context: GameContext) {
        context.state.turns.endTurn()
    }
}

/** Rule 11c. */
class ShuffleAction : Action {
    override val isNopeable = true

    override suspend fun execute(context: GameContext) {
        context.state.deck.shuffle(context.random)
    }
}

/** Rule 11e: shows the top 3 cards, or fewer when the deck is smaller, to the player only. */
class SeeTheFutureAction : Action {
    override val isNopeable = true

    override suspend fun execute(context: GameContext) {
        val state = context.state
        context.publish(FutureSeen(state.currentPlayer.id, state.deck.peek(3)))
    }
}

/** Rule 11b: the target gives the player a card of the target's choice. */
class FavorAction(private val targetId: Int) : Action {
    override val isNopeable = true

    override suspend fun execute(context: GameContext) {
        val state = context.state
        val receiver = state.currentPlayer
        val target = state.player(targetId)
        // The target may have spent their last card on a Nope while this play waited.
        if (target.hand.isEmpty()) {
            context.publish(NothingToGive(target.id))
            return
        }
        // Each kind once: which of two TacoCats is given makes no difference.
        val kinds = target.hand.toList().distinct()
        val card = kinds[context.askToChoose(target, GIVE_FOR_FAVOR, kinds.map(Card::id))]
        target.hand.remove(card)
        receiver.hand.add(card)
        context.publish(CardTaken(target.id, receiver.id))
        context.publish(YouGave(target.id, card))
        context.publish(YouReceived(receiver.id, card))
    }

    private companion object {
        val GIVE_FOR_FAVOR = CardQuestion("base.favor.give", "Which card do you give?")
    }
}
