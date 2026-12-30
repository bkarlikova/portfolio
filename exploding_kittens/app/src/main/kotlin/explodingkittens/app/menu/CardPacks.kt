package explodingkittens.app.menu

import explodingkittens.core.CardPack
import explodingkittens.core.GameConfig
import explodingkittens.core.cards.Card
import explodingkittens.core.inPlayOrder
import java.util.ServiceConfigurationError
import java.util.ServiceLoader

/**
 * The installed card packs cannot make a working game, such as when none is found. It is a problem with the
 * installation, not a bug, so it is reported as a message rather than a stack trace.
 */
class InvalidCardPacks(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/**
 * Finds every card pack on the classpath through its META-INF/services entry. The app never names a pack,
 * so a new expansion is added by putting its jar next to the others, without recompiling anything.
 */
fun findCardPacks(): InstalledPacks {
    val found = try {
        ServiceLoader.load(CardPack::class.java).toList()
    } catch (e: ServiceConfigurationError) {
        throw InvalidCardPacks("A card pack could not be loaded: ${e.message}", e)
    }
    return checkedCardPacks(found)
}

/** The packs of a working installation: exactly one base game, and the expansions found besides it. */
data class InstalledPacks(val base: CardPack, val expansions: List<CardPack>) {
    /** Every pack, in the order the game uses them, which is also the order the menu shows. */
    val all: List<CardPack>
        get() = listOf(base) + expansions
}

/** Fails at start, naming the cause, when the installation is broken. */
fun checkedCardPacks(packs: List<CardPack>): InstalledPacks {
    if (packs.isEmpty()) throw InvalidCardPacks("No card packs found; is base-game on the classpath?")
    val sharedPackIds = packs.groupBy { it.id }.filterValues { it.size > 1 }.keys
    if (sharedPackIds.isNotEmpty()) throw InvalidCardPacks("More than one card pack has the id $sharedPackIds")
    // Players name cards by id and the network sends only ids, so two different cards with one id would
    // be mixed up, such as when naming a card for three of a kind.
    val sharedCardIds = packs.flatMap(::cardsOf).distinct().groupBy { it.id }.filterValues { it.size > 1 }.keys
    if (sharedCardIds.isNotEmpty()) throw InvalidCardPacks("Different cards share the id $sharedCardIds")
    // Every game is played on the base game, so without exactly one there is nothing to play.
    val bases = packs.filter { it.isBaseGame }.map { it.id }
    if (bases.isEmpty()) throw InvalidCardPacks("No base game found; is base-game on the classpath?")
    if (bases.size > 1) throw InvalidCardPacks("More than one base game: $bases")
    val ordered = inPlayOrder(packs)
    return InstalledPacks(base = ordered.first(), expansions = ordered.drop(1))
}

/** Every card a pack can bring, for any number of players. */
private fun cardsOf(pack: CardPack): List<Card> =
    GameConfig.PLAYER_RANGE.flatMap { players -> pack.deckBeforeDeal(players) + pack.deckAfterDeal(players) } +
        pack.startingCards()