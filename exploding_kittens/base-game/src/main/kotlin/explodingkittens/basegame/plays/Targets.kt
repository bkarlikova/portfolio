package explodingkittens.basegame.plays

import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player

/**
 * The players a card that takes from someone can target: everyone else still in the game who has a card
 * to give. A target can still run out of cards before the play is carried out, during the Nope window, so
 * the actions check again.
 */
fun targetsFor(player: Player, state: GameState): List<Player> =
    state.activePlayers.filter { it != player && !it.hand.isEmpty() }
