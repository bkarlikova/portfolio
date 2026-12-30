package explodingkittens.core.players

import explodingkittens.core.cards.Card
import explodingkittens.core.play.PlayOption
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player

/** What a player may know about an opponent: not their cards, only how many they hold. */
data class OpponentInfo(val playerId: Int, val handSize: Int)

/**
 * What one player may see of the game, handed to their controller when it has to decide something.
 * It is a copy, so a bot or a remote client can neither see other hands nor change the game.
 */
data class PlayerView(
    val playerId: Int,
    val hand: List<Card>,
    val opponents: List<OpponentInfo>,
    val deckSize: Int,
    /** Turns this player still has to take; 0 when it is not their turn. */
    val turnsLeft: Int,
    /** The plays this player can choose from; empty when they are not asked for a play. */
    val options: List<PlayOption> = emptyList(),
) {
    companion object {
        fun of(state: GameState, player: Player, options: List<PlayOption> = emptyList()): PlayerView = PlayerView(
            playerId = player.id,
            hand = player.hand.toList(),
            opponents = state.activePlayers
                .filter { it.id != player.id }
                .map { OpponentInfo(it.id, it.hand.size) },
            deckSize = state.deck.size,
            turnsLeft = if (state.turns.current == player.id) state.turns.turnsLeft else 0,
            options = options.toList(),
        )
    }
}
