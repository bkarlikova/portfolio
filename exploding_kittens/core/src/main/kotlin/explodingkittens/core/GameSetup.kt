package explodingkittens.core

import explodingkittens.core.cards.Deck
import explodingkittens.core.cards.Hand
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlin.random.Random

/**
 * Builds the state a game starts in, following setup rules 2–8. The cards come from the chosen packs, so
 * the counts (such as the number of Defuse cards) are each pack's responsibility; setup only combines them.
 *
 * The random source is passed in so tests can fix every shuffle and the first player with a seed.
 */
class GameSetup(private val random: Random) {

    /**
     * Builds the state from the packs in [available] that [config] chooses, and hands those packs back in
     * the order the game uses them, so they are chosen and ordered in this one place. Players get ids 0
     * until the total.
     *
     * @throws UnplayableSetup when the chosen packs cannot make a game.
     */
    fun create(config: GameConfig, available: List<CardPack>): GameStart {
        val packs = packsFor(config, available)
        val playerCount = config.totalPlayers

        val deck = Deck(packs.flatMap { it.deckBeforeDeal(playerCount) })
        if (deck.size < playerCount * CARDS_DEALT) {
            throw UnplayableSetup("The chosen packs have ${deck.size} cards, too few to deal $CARDS_DEALT to $playerCount players")
        }
        deck.shuffle(random)

        val players = (0 until playerCount).map { id ->
            val hand = Hand(packs.flatMap { it.startingCards() })
            repeat(CARDS_DEALT) { hand.add(deck.draw()) }
            Player(id, hand)
        }

        deck.addAll(packs.flatMap { it.deckAfterDeal(playerCount) })
        deck.shuffle(random)

        return GameStart(GameState(players, deck, firstPlayer = random.nextInt(playerCount)), packs)
    }

    /**
     * The packs [config] chooses, in the order the game uses them (see [inPlayOrder]).
     *
     * @throws UnplayableSetup when a pack is unknown, or there is not exactly one base game among them.
     */
    private fun packsFor(config: GameConfig, available: List<CardPack>): List<CardPack> {
        val packs = config.packIds.map { id ->
            available.find { it.id == id }
                ?: throw UnplayableSetup("Unknown card pack '$id'; found: ${available.map { it.id }}")
        }
        val bases = packs.filter { it.isBaseGame }.map { it.id }
        if (bases.isEmpty()) throw UnplayableSetup("No base game chosen; expansions are played on top of it")
        if (bases.size > 1) throw UnplayableSetup("More than one base game chosen: $bases")
        return inPlayOrder(packs)
    }

    companion object {
        /** Rule 5. */
        const val CARDS_DEALT = 7
    }
}

/**
 * What a game starts with: its state, and the chosen [packs] in the order the game uses their rules and
 * draw handlers (see [inPlayOrder]).
 */
data class GameStart(val state: GameState, val packs: List<CardPack>)

/**
 * The chosen packs cannot make a game, such as too few cards to deal. Its own type, so the app can tell the
 * player what to change instead of treating it like a bug. It is not an IllegalArgumentException, which every
 * failed `require` throws, so catching one can never catch the other by mistake.
 */
class UnplayableSetup(message: String) : RuntimeException(message)
