package explodingkittens.core.players

import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.nope.NopeWindow
import explodingkittens.core.play.PlayOption

/**
 * The decisions a player makes. The game does not know who answers: a person at the console, a remote
 * client or a bot.
 *
 * Choosing a play and Nope are part of every game, so they have their own functions. Any other question
 * comes from a card, such as which card to give for a Favor. Those are asked through [chooseOne] and
 * [chooseNumber], with the card pack's own wording, so a new card can ask a new question without a change
 * to core or to any player.
 *
 * The functions suspend because a remote player answers over the network; the game can wait for them
 * without blocking a thread.
 */
interface PlayerController {
    /** Picks one of [PlayerView.options]. */
    suspend fun chooseTurnAction(view: PlayerView): PlayOption

    /**
     * Picks one of [choices], asked as [question], and returns its index. [choices] is never empty: cards
     * ask through [askToChoose], which refuses an empty question and does not ask when there is one choice.
     */
    suspend fun chooseOne(view: PlayerView, question: CardQuestion, choices: List<String>): Int

    /**
     * Picks a whole number in [range], asked as [question]. [range] is never empty: cards ask through
     * [askForNumber], which refuses an empty range and does not ask when there is one number.
     */
    suspend fun chooseNumber(view: PlayerView, question: CardQuestion, range: IntRange): Int

    /**
     * Whether to play a Nope (rule 12). The controller answers whenever its player decides; [NopeWindow]
     * stops waiting after its timeout, so the time limit is kept in one place.
     */
    suspend fun wantsToNope(view: PlayerView, request: NopeRequest): Boolean
}
