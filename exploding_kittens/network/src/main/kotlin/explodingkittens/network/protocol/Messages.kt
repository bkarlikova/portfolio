package explodingkittens.network.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Everything that crosses the network. Each message is a typed class, so neither side reads meaning out of
// text; only Event.text is shown to the player, and nothing ever reacts to it (requirement 17).

/** Cards travel as their id, so a client can show cards from any pack without having that pack. */
@Serializable
data class OptionData(
    val cards: List<String>,
    val description: String,
    val target: Int? = null,
    val namedCard: String? = null,
)

@Serializable
data class OpponentData(val playerId: Int, val handSize: Int)

@Serializable
data class ViewData(
    val playerId: Int,
    val hand: List<String>,
    val opponents: List<OpponentData>,
    val deckSize: Int,
    val turnsLeft: Int,
    val options: List<OptionData> = emptyList(),
    /** The note of each card in the hand that has one, by card id, since the client has no card pack to ask. */
    val notes: Map<String, String> = emptyMap(),
)

@Serializable
data class NopeData(val play: OptionData, val nopedBy: List<Int>)

/** Sent by the server. */
@Serializable
sealed interface ServerMessage

@Serializable
@SerialName("welcome")
data class Welcome(val playerId: Int) : ServerMessage

@Serializable
@SerialName("event")
data class Event(
    val text: String,
    /** True for a private event, which only this client receives; a client may show it differently. */
    val onlyForYou: Boolean = false,
) : ServerMessage

/**
 * A decision the server waits for. The answer must carry the same [questionId], so an answer that arrives
 * after its question was closed, such as a late Nope, is never taken for the next question.
 */
@Serializable
sealed interface Question : ServerMessage {
    val questionId: Int
    val view: ViewData
}

@Serializable
@SerialName("chooseTurnAction")
data class ChooseTurnAction(override val questionId: Int, override val view: ViewData) : Question

/**
 * A card's question with a list of answers; the answer is the index of the one chosen. [key] names the
 * question for programs, [question] is its text for people (see CardQuestion).
 */
@Serializable
@SerialName("chooseOne")
data class ChooseOne(
    override val questionId: Int,
    override val view: ViewData,
    val key: String,
    val question: String,
    val choices: List<String>,
) : Question

/** A card's question answered with a whole number from [min] to [max], named and worded as in [ChooseOne]. */
@Serializable
@SerialName("chooseNumber")
data class ChooseNumber(
    override val questionId: Int,
    override val view: ViewData,
    val key: String,
    val question: String,
    val min: Int,
    val max: Int,
) : Question

@Serializable
@SerialName("askNope")
data class AskNope(override val questionId: Int, override val view: ViewData, val request: NopeData) : Question

/** The server stopped waiting for this question, such as when the Nope window closed. */
@Serializable
@SerialName("cancelQuestion")
data class CancelQuestion(val questionId: Int) : ServerMessage

@Serializable
@SerialName("gameOver")
data class GameOver(val winnerId: Int) : ServerMessage

/** Sent by a client. */
@Serializable
sealed interface ClientMessage

/**
 * A number that points into what the question listed: an option, a card in the hand, a position in the
 * deck, or [YES] / [NO] to playing a Nope. A client can only pick, never make up a play or a card.
 */
@Serializable
@SerialName("answer")
data class Answer(val questionId: Int, val choice: Int) : ClientMessage {
    companion object {
        const val NO = 0
        const val YES = 1
    }
}