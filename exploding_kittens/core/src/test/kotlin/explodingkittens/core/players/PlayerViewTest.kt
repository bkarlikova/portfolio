package explodingkittens.core.players

import explodingkittens.core.cards.Deck
import explodingkittens.core.cards.Hand
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import explodingkittens.core.fakes.TestCard.D
import explodingkittens.core.play.PlayOption
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayerViewTest {

    private val alice = Player(0, Hand(listOf(A, B)))
    private val bob = Player(1, Hand(listOf(C)))
    private val carol = Player(2, Hand(listOf(D, D, D)))
    private val state = GameState(listOf(alice, bob, carol), Deck(listOf(A, B, C, D)), firstPlayer = 0)

    @Test
    fun `a player sees their own hand but only the size of the other hands`() {
        val view = PlayerView.of(state, alice)

        assertEquals(listOf(A, B), view.hand)
        assertEquals(listOf(OpponentInfo(1, 1), OpponentInfo(2, 3)), view.opponents)
        assertEquals(4, view.deckSize)
    }

    @Test
    fun `turnsLeft is shown only to the player whose turn it is`() {
        state.turns.attack(extraTurns = 2)

        assertEquals(2, PlayerView.of(state, bob).turnsLeft)
        assertEquals(0, PlayerView.of(state, alice).turnsLeft)
    }

    @Test
    fun `eliminated players are not listed as opponents`() {
        state.eliminate(carol)

        assertEquals(listOf(OpponentInfo(1, 1)), PlayerView.of(state, alice).opponents)
    }

    @Test
    fun `the view lists the options the player can choose from`() {
        val options = listOf(PlayOption(listOf(A), "Play A"), PlayOption(listOf(B), "Play B"))

        assertEquals(options, PlayerView.of(state, alice, options).options)
        assertEquals(emptyList<PlayOption>(), PlayerView.of(state, bob).options)
    }

    @Test
    fun `the view is a copy that does not change with the game`() {
        val view = PlayerView.of(state, alice)

        alice.hand.add(C)

        assertEquals(listOf(A, B), view.hand)
    }
}
