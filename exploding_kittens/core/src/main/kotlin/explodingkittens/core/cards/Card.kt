package explodingkittens.core.cards

/**
 * A kind of card, such as Attack or Defuse. Core knows only this interface; the cards themselves come
 * from card packs, so a pack can add new cards without changing core.
 *
 * No card carries state of its own, so two Attacks are the same value: a deck with three Attacks holds
 * the same card three times.
 */
interface Card {
    /** Names the card to players and in network messages, so it must be unique among the loaded packs. */
    val id: String

    /**
     * A short remark shown next to the card in a player's hand, such as "no effect" for a card that only
     * counts in a pair. Null when the name already says what the card does, which is why that is the default.
     */
    val note: String?
        get() = null
}
