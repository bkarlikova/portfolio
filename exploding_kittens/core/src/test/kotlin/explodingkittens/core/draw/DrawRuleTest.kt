package explodingkittens.core.draw

import explodingkittens.core.GameContext
import explodingkittens.core.cards.Card
import explodingkittens.core.cards.Deck
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.E
import explodingkittens.core.fakes.TestContext
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class DrawRuleTest {

    private val alice = Player(0)
    private val bob = Player(1)
    private val carol = Player(2)
    private val state = GameState(listOf(alice, bob, carol), Deck(listOf(A, B)), firstPlayer = 0)
    private val rule = DrawRule()

    private suspend fun pass(context: GameContext) {
        val option = rule.optionsFor(state.currentPlayer, state).single()
        rule.toAction(option).execute(context)
    }

    @Test
    fun `R9 pass is offered as one option that plays no cards`() {
        val option = rule.optionsFor(alice, state).single()

        assertEquals(emptyList<Card>(), option.cards)
    }

    @Test
    fun `R9a pass draws the top card into the hand and ends the turn`() = runTest {
        pass(TestContext(state))

        assertEquals(listOf(A), alice.hand.toList())
        assertEquals(listOf(B), state.deck.toList())
        assertEquals(bob, state.currentPlayer)
    }

    @Test
    fun `R9a an attacked player who passes still has their second turn`() = runTest {
        state.turns.attack(extraTurns = 2)

        pass(TestContext(state))

        assertEquals(bob, state.currentPlayer)
        assertEquals(1, state.turns.turnsLeft)
    }

    @Test
    fun `R10b a player eliminated by the drawn card passes the turn on only once`() = runTest {
        val explodes = object : DrawHandler {
            override fun handles(card: Card) = card == E

            override suspend fun handle(card: Card, player: Player, context: GameContext, next: suspend () -> Unit) =
                context.state.eliminate(player)
        }
        val state = GameState(listOf(alice, bob, carol), Deck(listOf(E)), firstPlayer = 0)

        val context = TestContext(state, listOf(explodes))
        val option = rule.optionsFor(alice, state).single()
        rule.toAction(option).execute(context)

        assertEquals(bob, state.currentPlayer)
    }

    @Test
    fun `R12 drawing cannot be Noped`() {
        val option = rule.optionsFor(alice, state).single()

        assertFalse(rule.toAction(option).isNopeable)
    }
}
