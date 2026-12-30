package explodingkittens.app.console

import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.OpponentInfo
import explodingkittens.core.players.PlayerView
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// TestCard stands in for any pack's cards: the steps must work for cards they have never heard of.
class OptionStepsTest {

    private val pass = PlayOption(emptyList(), "Pass")
    private val single = PlayOption(listOf(A), "A")
    private val singleOn1 = PlayOption(listOf(B), "B on player 1", target = 1)
    private val singleOn2 = PlayOption(listOf(B), "B on player 2", target = 2)
    private val pairOn1 = PlayOption(listOf(C, C), "Two C on player 1", target = 1)
    private val triples = listOf(1, 2).flatMap { target ->
        listOf(A, B).map { named ->
            PlayOption(listOf(C, C, C), "Three C on player $target, naming ${named.id}", target, named)
        }
    }

    private fun steps(vararg options: PlayOption) = OptionSteps(
        PlayerView(
            playerId = 0,
            hand = emptyList(),
            opponents = listOf(OpponentInfo(1, 5), OpponentInfo(2, 1)),
            deckSize = 10,
            turnsLeft = 1,
            options = options.toList(),
        ),
    )

    private fun OptionSteps.labels() = currentStep().choices.map { it.label }

    @Test
    fun `the first question groups the plays by their cards`() {
        val steps = steps(single, singleOn1, singleOn2, *triples.toTypedArray(), pass)

        assertEquals(listOf("A", "B", "3 × C", "Pass"), steps.labels())
    }

    @Test
    fun `a play with only one target is named by its cards too, so the label does not depend on how many players are left`() {
        val steps = steps(pairOn1, pass)

        assertEquals(listOf("2 × C", "Pass"), steps.labels())
        steps.choose(0)
        assertEquals(pairOn1, steps.chosen)
    }

    @Test
    fun `the first question is asked even when there is only one play`() {
        val steps = steps(pass)

        assertNull(steps.chosen)
        steps.choose(0)
        assertEquals(pass, steps.chosen)
    }

    @Test
    fun `a play with one option is chosen in one step`() {
        val steps = steps(single, pass)

        steps.choose(0)

        assertEquals(single, steps.chosen)
    }

    @Test
    fun `a play with several targets asks for the target, with their hand sizes`() {
        val steps = steps(singleOn1, singleOn2, pass)

        steps.choose(0)

        assertEquals("B: which player?", steps.currentStep().question)
        assertEquals(listOf("Player 1 (5 cards)", "Player 2 (1 card)"), steps.labels())
        steps.choose(1)
        assertEquals(singleOn2, steps.chosen)
    }

    @Test
    fun `R11g a triple asks for the cards, then the target, then the named card`() {
        val steps = steps(*triples.toTypedArray(), pass)

        steps.choose(0)
        steps.choose(1)
        assertEquals("Which card do you ask player 2 for?", steps.currentStep().question)
        assertEquals(listOf("A", "B"), steps.labels())
        steps.choose(1)

        assertEquals(triples.single { it.target == 2 && it.namedCard == B }, steps.chosen)
    }

    @Test
    fun `back returns to the previous question, and the first has no back`() {
        val steps = steps(singleOn1, singleOn2, pass)
        assertFalse(steps.canGoBack)

        steps.choose(0)
        assertTrue(steps.canGoBack)
        steps.back()

        assertFalse(steps.canGoBack)
        assertEquals("What do you want to do?", steps.currentStep().question)
        steps.choose(1)
        assertEquals(pass, steps.chosen)
    }

    @Test
    fun `plays with the same cards and target, such as from two packs, are told apart by their descriptions`() {
        val first = PlayOption(listOf(A, A), "Two A: peek")
        val second = PlayOption(listOf(A, A), "Two A: shuffle")
        val steps = steps(first, second)

        steps.choose(0)

        assertEquals(listOf("Two A: peek", "Two A: shuffle"), steps.labels())
        steps.choose(1)
        assertEquals(second, steps.chosen)
    }
}