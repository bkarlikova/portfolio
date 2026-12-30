package explodingkittens.core

import explodingkittens.core.cards.Card
import explodingkittens.core.cards.CoreCard.Nope
import explodingkittens.core.cards.Deck
import explodingkittens.core.events.CardDrawn
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.events.GameWon
import explodingkittens.core.events.InvalidChoice
import explodingkittens.core.events.NopePlayed
import explodingkittens.core.events.PlayCancelled
import explodingkittens.core.events.TurnEnded
import explodingkittens.core.events.YouDrew
import explodingkittens.core.fakes.EliminatingHandler
import explodingkittens.core.fakes.NopeAnswers
import explodingkittens.core.fakes.ScenarioBuilder
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import explodingkittens.core.fakes.TestCard.D
import explodingkittens.core.fakes.TestCard.E
import explodingkittens.core.fakes.scenario
import explodingkittens.core.play.Action
import explodingkittens.core.play.PlayOption
import explodingkittens.core.play.PlayRule
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.random.Random

class GameTest {

    // Offers to play [card] when it is in the hand; its effect is recorded, plus anything extra.
    private class CardRule(
        private val card: Card,
        private val nopeable: Boolean = true,
        private val effect: (GameContext) -> Unit = {},
    ) : PlayRule {
        val executed = mutableListOf<Card>()

        override fun optionsFor(player: Player, state: GameState): List<PlayOption> =
            if (card in player.hand) listOf(PlayOption(listOf(card), "Play ${card.id}")) else emptyList()

        override fun toAction(option: PlayOption): Action = object : Action {
            override val isNopeable = nopeable

            override suspend fun execute(context: GameContext) {
                executed.add(card)
                effect(context)
            }
        }
    }

    // E plays the part of an Exploding Kitten that cannot be defused, so drawing it ends a player's game.
    private fun game(setup: ScenarioBuilder.() -> Unit) = scenario {
        handlers(EliminatingHandler(E))
        setup()
    }

    @Test
    fun `R9b R9a a player plays several cards, then passes and draws`() = runTest {
        val ruleA = CardRule(A)
        val ruleB = CardRule(B)

        val result = game {
            rules(ruleA, ruleB)
            deck(C, E)
            player("Alice", hand = listOf(A, B)) { play(A); play(B); pass() }
            player("Bob") { pass() }
        }.run()

        assertEquals(listOf(A), ruleA.executed)
        assertEquals(listOf(B), ruleB.executed)
        assertEquals("Alice", result.winner)
        assertEquals(listOf(C), result.hand("Alice"))
    }

    @Test
    fun `a play is carried out by the rule that offered it, even when the answer is a copy of the option`() = runTest {
        val ruleA = CardRule(A)

        game {
            rules(ruleA)
            deck(C, E)
            // A remote player's answer is rebuilt from a message, so it is equal to the offer, not the same object.
            player("Alice", hand = listOf(A)) { choose { PlayOption(listOf(A), "Play A") }; pass() }
            player("Bob") { pass() }
        }.run()

        assertEquals(listOf(A), ruleA.executed)
    }

    @Test
    fun `R14 a later rule's equal play replaces the earlier one, so an expansion can change what a card does`() = runTest {
        val base = CardRule(A)
        val expansion = CardRule(A)
        var offered = emptyList<PlayOption>()

        game {
            rules(base, expansion)
            deck(C, E)
            player("Alice", hand = listOf(A)) {
                choose { view -> offered = view.options; view.options.first { it.cards == listOf(A) } }
                pass()
            }
            player("Bob") { pass() }
        }.run()

        assertEquals(listOf(A), expansion.executed)
        assertEquals(emptyList<Card>(), base.executed)
        assertEquals(1, offered.count { it.cards == listOf(A) })
    }

    @Test
    fun `one rule offering the same play twice is a card pack error that names the rule`() = runTest {
        val error = assertThrows<IllegalStateException> {
            game {
                rules(OffersTwice)
                deck(C, E)
                player("Alice", hand = listOf(A)) { pass() }
                player("Bob") { pass() }
            }.run()
        }

        assertTrue("OffersTwice" in error.message!! && "Play A" in error.message!!)
    }

    private object OffersTwice : PlayRule {
        override fun optionsFor(player: Player, state: GameState): List<PlayOption> =
            List(2) { PlayOption(listOf(A), "Play A") }

        override fun toAction(option: PlayOption): Action = error("Never played")
    }

    @Test
    fun `R13 the winner is announced to everyone, last`() = runTest {
        val result = game {
            deck(C, E)
            player("Alice") { pass() }
            player("Bob") { pass() }
        }.run()

        assertEquals(GameWon(result.id("Alice")), result.events.last())
        assertEquals(result.events.last(), result.seenBy("Bob").last())
    }

    @Test
    fun `R11a an attacked player starts two turns`() = runTest {
        val result = game {
            rules(CardRule(A) { it.state.turns.attack(extraTurns = 2) })
            deck(C, D, E)
            player("Alice", hand = listOf(A)) { play(A); pass() }
            player("Bob") { pass(); pass() }
        }.run()

        assertEquals(listOf("Alice" to 1, "Bob" to 2, "Bob" to 1, "Alice" to 1), result.turnsStarted)
    }

    @Test
    fun `R12 a Noped play is discarded but has no effect`() = runTest {
        val ruleA = CardRule(A)

        val result = game {
            rules(ruleA)
            deck(E)
            player("Alice", hand = listOf(A)) { play(A); pass() }
            player("Bob", hand = listOf(Nope)) { nopes() }
        }.run()

        assertEquals(emptyList<Card>(), ruleA.executed)
        assertEquals(listOf<Card>(A, Nope), result.discardPile.take(2))
        assertTrue(NopePlayed(result.id("Bob")) in result.events)
        assertTrue(PlayCancelled(result.id("Alice"), "Play A") in result.events)
    }

    @Test
    fun `R12 a play that cannot be Noped skips the Nope window`() = runTest {
        val ruleA = CardRule(A, nopeable = false)

        val result = game {
            rules(ruleA)
            deck(E)
            player("Alice", hand = listOf(A)) { play(A); pass() }
            player("Bob", hand = listOf(Nope)) { nopes() }
        }.run()

        assertEquals(listOf(A), ruleA.executed)
        assertEquals(emptyList<Any>(), result.nopeRequestsTo("Bob"))
    }

    @Test
    fun `a choice that was not offered is refused and the player is asked again`() = runTest {
        val result = game {
            deck(C, E)
            player("Alice", hand = listOf(B)) {
                choose { PlayOption(listOf(B), "Steal from myself", target = 0) }
                pass()
            }
            player("Bob") { pass() }
        }.run()

        val refusal = InvalidChoice(result.id("Alice"))
        assertTrue(refusal in result.seenBy("Alice"))
        assertFalse(refusal in result.seenBy("Bob"))
        assertTrue(B in result.hand("Alice"))
    }

    @Test
    fun `R10b an eliminated player is never asked again`() = runTest {
        // If Alice were asked again, her script would end the game early and there would be no winner.
        val result = game {
            deck(E, C, D, E)
            player("Alice") { pass() }
            player("Bob") { pass(); pass() }
            player("Carol") { pass() }
        }.run()

        assertTrue(result.isOut("Alice"))
        assertEquals("Carol", result.winner)
    }

    @Test
    fun `everyone hears that a card was drawn, only the drawer hears which`() = runTest {
        val result = game {
            deck(C, E)
            player("Alice") { pass() }
            player("Bob") { pass() }
        }.run()

        val alice = result.id("Alice")
        assertTrue(CardDrawn(alice) in result.seenBy("Bob"))
        assertTrue(YouDrew(alice, C) in result.seenBy("Alice"))
        assertFalse(result.seenBy("Bob").any { it is YouDrew })
    }

    @Test
    fun `every turn ends with an announcement to the player who took it, also when they explode`() = runTest {
        val result = game {
            deck(C, E)
            player("Alice") { pass() }
            player("Bob") { pass() }
        }.run()

        assertEquals(listOf(TurnEnded(result.id("Alice")), TurnEnded(result.id("Bob"))), result.events.filterIsInstance<TurnEnded>())
        assertEquals(GameWon(result.id("Alice")), result.events.last())
    }

    @Test
    fun `a game cannot start without a controller for every player`() {
        val state = GameState(listOf(Player(0), Player(1)), Deck(listOf(E)), firstPlayer = 0)

        assertThrows<IllegalArgumentException> {
            Game(state, emptyList(), emptyList(), mapOf(0 to NopeAnswers()), listOf(GameEventListener {}), Random(0))
        }
    }
}
