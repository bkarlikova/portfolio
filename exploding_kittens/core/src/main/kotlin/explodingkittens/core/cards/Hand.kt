package explodingkittens.core.cards

import kotlin.random.Random

/** The cards one player holds. */
class Hand(initialCards: List<Card> = emptyList()) {
    private val cards: MutableList<Card> = initialCards.toMutableList()

    val size: Int
        get() = cards.size

    fun isEmpty(): Boolean = cards.isEmpty()

    operator fun contains(card: Card): Boolean = card in cards

    fun count(card: Card): Int = cards.count { it == card }

    fun add(card: Card) {
        cards.add(card)
    }

    /** Removes one copy of [card]; playing a card the player does not hold is an error. */
    fun remove(card: Card) {
        val removed = cards.remove(card)
        require(removed) { "The hand does not hold ${card.id}" }
    }

    /**
     * Removes a card picked at random, as when a player steals with two of a kind (rule 11f). Every card can
     * be picked, including the last one. The random source is passed in so tests can fix the pick.
     */
    fun takeRandom(random: Random): Card {
        check(cards.isNotEmpty()) { "Cannot take a card from an empty hand" }
        return cards.removeAt(random.nextInt(cards.size))
    }

    /** Empties the hand and returns what it held, as when a player explodes (rule 10b). */
    fun removeAll(): List<Card> {
        val removed = cards.toList()
        cards.clear()
        return removed
    }

    /** A copy, so callers cannot change the hand behind its back. */
    fun toList(): List<Card> = cards.toList()
}
