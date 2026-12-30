package explodingkittens.core.events

import explodingkittens.core.cards.Card
import explodingkittens.core.players.PlayerController

/**
 * Something that happened in the game, announced to the listeners. Card packs can add their own events, so
 * this is an open interface rather than a fixed list.
 *
 * Clients only display [text]; they never react to it. Every decision is asked through [PlayerController]
 * instead, so changing a message cannot break a client (requirement 17).
 */
interface GameEvent {
    val text: String

    /** The only player allowed to see it, such as the card they drew; null when everyone may. */
    val onlyFor: Int?
        get() = null

    /** What [playerId] is shown; the same [text] for everyone unless the event speaks to one player as "you". */
    fun textFor(playerId: Int): String = text

    /** Whether [playerId] may see it at all. Every listener that serves one player asks this. */
    fun isShownTo(playerId: Int): Boolean = onlyFor == null || onlyFor == playerId
}

/** Receives every event; one that serves a single player must show it only events [GameEvent.isShownTo] allows. */
fun interface GameEventListener {
    fun onEvent(event: GameEvent)
}

/**
 * An event that names players. Each player reads themself as "YOU", in capitals, so their own part stands
 * out among everyone else's moves; [text] is what a player who is not named reads.
 */
interface NamesPlayers : GameEvent {
    /** The text as [reader] reads it; null for someone who is none of the players named. */
    fun textAs(reader: Int?): String

    override val text: String
        get() = textAs(null)

    override fun textFor(playerId: Int): String = textAs(playerId)
}

/** [playerId] as [reader] reads it: "YOU" for themself, otherwise "Player 2". */
fun playerName(playerId: Int, reader: Int?): String = if (playerId == reader) "YOU" else "Player $playerId"

/** The possessive of [playerName]: "YOUR" or "Player 2's". */
fun playerPossessive(playerId: Int, reader: Int?): String = if (playerId == reader) "YOUR" else "Player $playerId's"

/** Not shown to its own player: they are asked for a play right away, and that question opens the turn for them. */
data class TurnStarted(val playerId: Int, val turnsLeft: Int) : GameEvent {
    override val text: String
        get() = "Player $playerId's turn, $turnsLeft ${if (turnsLeft == 1) "turn" else "turns"} to take"

    override fun isShownTo(playerId: Int): Boolean = playerId != this.playerId
}

/** Closes a turn for the player who took it, so what happens next is clearly the other players' moves. */
data class TurnEnded(val playerId: Int) : GameEvent {
    override val text: String
        get() = "${LINE} end of your turn $LINE"
    override val onlyFor: Int
        get() = playerId

    private companion object {
        val LINE = "━".repeat(24)
    }
}

/**
 * The target and named card are kept apart from the rule's [description], such as "Two TacoCat", so the
 * targeted player can read "on YOU".
 */
data class CardsPlayed(
    val playerId: Int,
    val description: String,
    val target: Int? = null,
    val namedCard: Card? = null,
) : NamesPlayers {
    override fun textAs(reader: Int?): String =
        "${playerName(playerId, reader)} played ${playText(description, target, namedCard, reader)}"
}

data class NopePlayed(val playerId: Int) : NamesPlayers {
    override fun textAs(reader: Int?): String = "${playerName(playerId, reader)} played Nope"
}

data class PlayCancelled(
    val playerId: Int,
    val description: String,
    val target: Int? = null,
    val namedCard: Card? = null,
) : NamesPlayers {
    override fun textAs(reader: Int?): String =
        "${playerPossessive(playerId, reader)} ${playText(description, target, namedCard, reader)} was Noped"
}

data class CardDrawn(val playerId: Int) : NamesPlayers {
    override fun textAs(reader: Int?): String = "${playerName(playerId, reader)} drew a card"
}

/** Only its player sees it, right after [CardDrawn] says who drew, so it does not repeat that. */
data class YouDrew(val playerId: Int, val card: Card) : GameEvent {
    override val text: String
        get() = "Drew ${card.id}"
    override val onlyFor: Int
        get() = playerId
}

data class InvalidChoice(val playerId: Int) : GameEvent {
    override val text: String
        get() = "That was not one of your options, choose again"
    override val onlyFor: Int
        get() = playerId
}

/** Rule 13: announced to everyone. */
data class GameWon(val winnerId: Int) : NamesPlayers {
    override fun textAs(reader: Int?): String = "${playerName(winnerId, reader)} won the game"
}

private fun playText(description: String, target: Int?, namedCard: Card?, reader: Int?): String =
    description + target?.let { " on ${playerName(it, reader)}" }.orEmpty() + namedCard?.let { ", naming ${it.id}" }.orEmpty()