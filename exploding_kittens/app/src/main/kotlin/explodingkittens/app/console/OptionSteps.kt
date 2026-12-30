package explodingkittens.app.console

import explodingkittens.core.cards.Card
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.PlayerView

/** One question of the dialog. Each choice keeps the options that match it. */
data class Step(val question: String, val choices: List<Choice>)

data class Choice(val label: String, val options: List<PlayOption>)

/**
 * Splits the offered plays into small questions: first the cards, then the target, then the named card. A
 * triple alone can give dozens of options, which would be too long as one list.
 *
 * It looks only at an option's cards, target, named card and description, so plays from a new card pack
 * get the same dialog without any change here.
 */
class OptionSteps(private val view: PlayerView) {
    // The options left after each answer; the first entry is all of them.
    private val narrowed = mutableListOf(view.options)

    init {
        require(view.options.isNotEmpty()) { "A player is asked for a play only when there are options" }
    }

    /** The play the answers lead to, or null while questions are left. The first question is always asked. */
    val chosen: PlayOption?
        get() = if (narrowed.size > 1) narrowed.last().singleOrNull() else null

    val canGoBack: Boolean
        get() = narrowed.size > 1

    fun currentStep(): Step {
        val left = narrowed.last()
        return when {
            narrowed.size == 1 -> Step(
                "What do you want to do?",
                left.groupBy { it.cards }.values.map { Choice(groupLabel(it), it) },
            )
            left.differIn { it.target } -> Step(
                "${cardsLabel(left.first().cards)}: which player?",
                left.groupBy { it.target }.values.map { Choice(targetLabel(it.first()), it) },
            )
            left.differIn { it.namedCard } -> Step(
                namedCardQuestion(left.first()),
                left.groupBy { it.namedCard }.values.map { Choice(it.first().namedCard?.id ?: it.first().description, it) },
            )
            // A pack may offer two plays that differ in nothing above; then the rules' own descriptions decide.
            else -> Step("Which play?", left.map { Choice(it.description, listOf(it)) })
        }
    }

    fun choose(choiceIndex: Int) {
        narrowed += currentStep().choices[choiceIndex].options
    }

    fun back() {
        check(canGoBack) { "There is no earlier question" }
        narrowed.removeAt(narrowed.lastIndex)
    }

    // Always the cards, not the rule's description, so a pair reads "2 × TacoCat" whether one or several
    // players can be its target. Only a play without cards, such as passing, needs its description.
    private fun groupLabel(group: List<PlayOption>): String {
        val cards = group.first().cards
        return if (cards.isEmpty()) group.first().description else cardsLabel(cards)
    }

    private fun targetLabel(option: PlayOption): String {
        val target = option.target ?: return option.description
        val handSize = view.opponents.find { it.playerId == target }?.handSize ?: return "Player $target"
        return "Player $target (${cardCount(handSize)})"
    }

    private fun namedCardQuestion(option: PlayOption): String =
        if (option.target == null) "Which card do you name?" else "Which card do you ask player ${option.target} for?"

    private fun <T> List<PlayOption>.differIn(selector: (PlayOption) -> T): Boolean = map(selector).distinct().size > 1
}

/** Cards in a short form, such as "Defuse, Skip, 3 × TacoCat". */
fun cardsLabel(cards: List<Card>): String =
    cards.groupingBy { it }.eachCount().entries.joinToString { (card, count) -> countedName(card, count) }

/** The hand in the same short form, with each card's note, such as "Defuse, 3 × TacoCat (no effect)". */
fun handLabel(cards: List<Card>): String =
    cards.groupingBy { it }.eachCount().entries.joinToString { (card, count) ->
        val name = countedName(card, count)
        card.note?.let { "$name ($it)" } ?: name
    }

private fun countedName(card: Card, count: Int): String = if (count == 1) card.id else "$count × ${card.id}"

fun cardCount(count: Int): String = if (count == 1) "1 card" else "$count cards"