package explodingkittens.core.state

import explodingkittens.core.cards.Hand

/**
 * A seat at the table and the cards in it. Whether the player is still in the game is not stored here but
 * asked from [GameState.isEliminated], so it cannot disagree with the turn order.
 */
class Player(val id: Int, val hand: Hand = Hand())
