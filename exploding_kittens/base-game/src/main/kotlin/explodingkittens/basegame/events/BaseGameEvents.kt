package explodingkittens.basegame.events

import explodingkittens.core.cards.Card
import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.NamesPlayers
import explodingkittens.core.events.playerName

// The private events below follow a public one that already says who did what, so they tell only the card.

/** Rule 11e: only the player who played SeeTheFuture sees the cards. */
data class FutureSeen(val playerId: Int, val cards: List<Card>) : GameEvent {
    override val text: String
        get() = if (cards.isEmpty()) "The deck is empty" else "Top cards: ${cards.joinToString { it.id }}"
    override val onlyFor: Int
        get() = playerId
}

/** Everyone sees that a card changed hands, not which one. */
data class CardTaken(val fromId: Int, val toId: Int) : NamesPlayers {
    override fun textAs(reader: Int?): String =
        "${playerName(toId, reader)} took a card from ${playerName(fromId, reader)}"
}

data class YouReceived(val playerId: Int, val card: Card) : GameEvent {
    override val text: String
        get() = "Got ${card.id}"
    override val onlyFor: Int
        get() = playerId
}

data class YouGave(val playerId: Int, val card: Card) : GameEvent {
    override val text: String
        get() = "Gave ${card.id}"
    override val onlyFor: Int
        get() = playerId
}

/** A combo takes the card, so the player who lost it did not choose it, unlike with [YouGave]. */
data class YouLost(val playerId: Int, val card: Card) : GameEvent {
    override val text: String
        get() = "Lost ${card.id}"
    override val onlyFor: Int
        get() = playerId
}

data class NothingToGive(val playerId: Int) : NamesPlayers {
    override fun textAs(reader: Int?): String =
        "${playerName(playerId, reader)} ${if (playerId == reader) "have" else "has"} no cards to give"
}

/** Rule 11g: naming a card the target does not hold is a legal play that gets nothing, so everyone hears it. */
data class NamedCardMissing(val playerId: Int, val card: Card) : NamesPlayers {
    override fun textAs(reader: Int?): String = "${playerName(playerId, reader)} did not have ${card.id}"
}

/** Tells the player why they are asked where to put the kitten; the others learn it from [KittenDefused]. */
data class SavedByDefuse(val playerId: Int) : GameEvent {
    override val text: String
        get() = "You drew an Exploding Kitten, your Defuse saves you"
    override val onlyFor: Int
        get() = playerId
}

/** Where the kitten went back stays secret; that is the point of choosing the place (rule 10a). */
data class KittenDefused(val playerId: Int) : NamesPlayers {
    override fun textAs(reader: Int?): String =
        "${playerName(playerId, reader)} defused an Exploding Kitten and put it back in the deck"
}

data class PlayerExploded(val playerId: Int) : NamesPlayers {
    override fun textAs(reader: Int?): String = "${playerName(playerId, reader)} exploded"
}