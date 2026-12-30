package explodingkittens.core.state

import explodingkittens.core.cards.Deck
import explodingkittens.core.cards.DiscardPile

/**
 * Everything one game is made of. Each game has its own state, so nothing is shared between games or
 * tests, unlike the static fields of the original code.
 *
 * The number of players (rule 1) is checked where the game is set up, not here, so a card pack that
 * allows a different number does not have to change core.
 */
class GameState(
    players: List<Player>,
    val deck: Deck,
    firstPlayer: Int,
) {
    val players: List<Player> = players.toList()

    // Every game starts with an empty one, so it is not passed in.
    val discardPile: DiscardPile = DiscardPile()

    // Built from the players rather than passed in, so the turn order always matches them. TurnTracker
    // also rejects duplicate ids and a first player who is not seated.
    val turns: TurnTracker = TurnTracker(players.map { it.id }, firstPlayer)

    val currentPlayer: Player
        get() = player(turns.current)

    /** The players still in the game, in seating order. */
    val activePlayers: List<Player>
        get() = turns.activePlayers.map(::player)

    /** The last player left (rule 13), or null while the game is still on. */
    val winner: Player?
        get() = activePlayers.singleOrNull()

    fun player(id: Int): Player =
        players.find { it.id == id } ?: throw IllegalArgumentException("No player with id $id")

    fun isEliminated(player: Player): Boolean = !turns.isActive(player.id)

    /** Takes [player] out of the turn order and discards their hand, together (rule 10b). */
    fun eliminate(player: Player) {
        // TurnTracker checks first, so a player who cannot be eliminated keeps their hand.
        turns.eliminate(player.id)
        discardPile.add(player.hand.removeAll())
    }
}
