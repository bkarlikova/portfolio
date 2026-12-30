package explodingkittens.core

import explodingkittens.core.cards.Card
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.play.PlayRule

/**
 * A set of cards with the rules and draw handlers they need: the base game is one, each expansion another.
 * The game is built from the packs chosen, so a new pack is added without changing core.
 *
 * The three card lists follow the setup steps: build the deck, deal, then add the cards that must not be
 * dealt (rules 2–7).
 */
interface CardPack {
    /** Names the pack in the menu and in the game settings. */
    val id: String

    /**
     * Whether this pack is the game itself rather than an expansion. Every game has exactly one, which is
     * always played, and every expansion builds on it. The base game says yes, so nothing needs its name.
     */
    val isBaseGame: Boolean
        get() = false

    /**
     * An expansion's play that equals one of the base game's replaces it, so the expansion can change what an
     * existing card does (see [inPlayOrder]).
     */
    val playRules: List<PlayRule>

    /**
     * An expansion's handlers see a draw before the base game's, so they can change what an existing card
     * does and pass the rest on (see [inPlayOrder]). Within one pack, a handler listed later sees a draw
     * before the ones listed above it.
     */
    val drawHandlers: List<DrawHandler>

    /** The cards in the deck before the hands are dealt (rule 3). */
    fun deckBeforeDeal(playerCount: Int): List<Card>

    /** The cards every player gets besides the dealt ones, such as one Defuse (rule 2). */
    fun startingCards(): List<Card>

    /** The cards shuffled into the deck after dealing, such as the Exploding Kittens (rule 6). */
    fun deckAfterDeal(playerCount: Int): List<Card>
}

/**
 * [packs] in the order the game uses them: the base game first, then the expansions by id. A later pack's
 * draw handlers and plays come before an earlier one's, so every expansion builds on the base game, whatever
 * the ids. Two expansions that change the same card meet in the order of their ids. The menu shows this order
 * too, so what a player sees is what the game does.
 */
fun inPlayOrder(packs: Collection<CardPack>): List<CardPack> {
    val (bases, expansions) = packs.partition { it.isBaseGame }
    return bases + expansions.sortedBy { it.id }
}
