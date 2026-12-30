package explodingkittens.core.cards

import kotlin.random.Random

/** The draw pile. Index 0 is the top card. */
class Deck(initialCards: List<Card> = emptyList()) {
    private val cards: MutableList<Card> = initialCards.toMutableList()

    val size: Int
        get() = cards.size

    fun draw(): Card {
        check(cards.isNotEmpty()) { "Cannot draw from an empty deck" }
        return cards.removeAt(0)
    }

    /** Puts [card] so that [index] cards lie above it: 0 is the top, [size] is the bottom. */
    fun insertAt(index: Int, card: Card) {
        require(index in 0..size) { "Position $index is outside the deck (0..$size)" }
        cards.add(index, card)
    }

    /** The top [count] cards, top first, without removing them; fewer if the deck is smaller. */
    fun peek(count: Int): List<Card> {
        require(count >= 0) { "Cannot look at $count cards" }
        return cards.take(count)
    }

    /** Adds [newCards] at the bottom. */
    fun addAll(newCards: Collection<Card>) {
        cards.addAll(newCards)
    }

    // The random source is passed in so tests can fix the order with a seed.
    fun shuffle(random: Random) {
        cards.shuffle(random)
    }

    /** A copy, so callers cannot change the deck behind its back. */
    fun toList(): List<Card> = cards.toList()
}
