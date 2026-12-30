package explodingkittens.core.cards

/**
 * Cards that have been played or discarded. It only stores them: no rule reads its history, so an old
 * Attack lying here can no longer change the current turn (rule 11a.i in the original code).
 */
class DiscardPile {
    private val cards = mutableListOf<Card>()

    fun add(discarded: Collection<Card>) {
        cards.addAll(discarded)
    }

    /** A copy, so callers cannot change the pile behind its back. */
    fun toList(): List<Card> = cards.toList()
}
