package explodingkittens.core

/**
 * The settings a game starts from, as chosen in the menu. They are checked here, where they enter, so an
 * invalid game can never be created.
 */
data class GameConfig(
    val playerCount: Int,
    val botCount: Int = 0,
    /** The card packs to play with, by [CardPack.id]. */
    val packIds: List<String>,
) {
    init {
        require(playerCount >= 0 && botCount >= 0) { "Player and bot counts cannot be negative" }
        require(totalPlayers in PLAYER_RANGE) {
            "A game needs $PLAYER_RANGE players including bots, not $totalPlayers"
        }
        require(packIds.isNotEmpty()) { "No card pack chosen; a game needs at least the base game" }
        require(packIds.toSet().size == packIds.size) { "A card pack is chosen twice: $packIds" }
    }

    val totalPlayers: Int
        get() = playerCount + botCount

    companion object {
        /** Rule 1. */
        val PLAYER_RANGE = 2..5
    }
}
