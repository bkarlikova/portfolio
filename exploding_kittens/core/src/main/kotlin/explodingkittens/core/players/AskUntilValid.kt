package explodingkittens.core.players

import explodingkittens.core.GameContext
import explodingkittens.core.events.InvalidChoice
import explodingkittens.core.state.Player

/**
 * Asks [player] until [isValid] accepts the answer. A refused answer is reported to that player only and
 * the game goes on, so one faulty or tampered client cannot crash the game for everyone.
 */
suspend fun <T> GameContext.askUntilValid(
    player: Player,
    ask: suspend (PlayerController) -> T,
    isValid: (T) -> Boolean,
): T {
    while (true) {
        val answer = ask(controllerOf(player))
        if (isValid(answer)) return answer
        publish(InvalidChoice(player.id))
    }
}

// The two questions a card can ask (see PlayerController). Cards ask through these rather than the
// controller, so every card gets the same checks, and no player is ever asked a question without an answer.

/**
 * Asks [player] to pick one of [choices] and returns its index. With a single choice there is nothing to
 * decide, so it is taken without asking.
 *
 * @throws IllegalArgumentException when [choices] is empty: the card should not have asked.
 */
suspend fun GameContext.askToChoose(player: Player, question: CardQuestion, choices: List<String>): Int {
    require(choices.isNotEmpty()) { "\"${question.text}\" (${question.key}) was asked without any choices" }
    if (choices.size == 1) return 0
    val view = PlayerView.of(state, player)
    return askUntilValid(player, { it.chooseOne(view, question, choices) }, { it in choices.indices })
}

/**
 * Asks [player] for a whole number in [range]. With a single number there is nothing to decide, such as
 * where a kitten goes back into an empty deck, so it is taken without asking.
 *
 * @throws IllegalArgumentException when [range] is empty: the card should not have asked.
 */
suspend fun GameContext.askForNumber(player: Player, question: CardQuestion, range: IntRange): Int {
    require(!range.isEmpty()) { "\"${question.text}\" (${question.key}) was asked with the empty range $range" }
    if (range.first == range.last) return range.first
    val view = PlayerView.of(state, player)
    return askUntilValid(player, { it.chooseNumber(view, question, range) }, { it in range })
}