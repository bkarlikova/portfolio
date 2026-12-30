package explodingkittens.bots

import explodingkittens.basegame.BaseGamePack
import explodingkittens.core.Game
import explodingkittens.core.GameConfig
import explodingkittens.core.GameSetup
import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.events.GameWon
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.B
import explodingkittens.core.fakes.TestCard.C
import explodingkittens.core.nope.NopeRequest
import explodingkittens.core.play.PlayOption
import explodingkittens.core.players.CardQuestion
import explodingkittens.core.players.PlayerView
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.random.Random

class BotControllerTest {

    private val options = listOf(
        PlayOption(listOf(A), "Play A"),
        PlayOption(listOf(B), "Play B", target = 1),
        PlayOption(emptyList(), "Pass"),
    )
    private val view = PlayerView(
        playerId = 0,
        hand = listOf(A, B, C),
        opponents = emptyList(),
        deckSize = 4,
        turnsLeft = 1,
        options = options,
    )

    private fun bots(seeds: IntRange) = seeds.map { BotController(Random(it)) }

    @Test
    fun `the bot picks every offered option sometimes and nothing else`() = runTest {
        val picked = bots(0 until 50).map { it.chooseTurnAction(view) }.toSet()

        assertEquals(options.toSet(), picked)
    }

    @Test
    fun `the bot picks any of the listed choices, and only those`() = runTest {
        val picked = bots(0 until 50).map { it.chooseOne(view, CardQuestion("test.question", "Which card do you give?"), listOf("A", "B", "C")) }.toSet()

        assertEquals(setOf(0, 1, 2), picked)
    }

    @Test
    fun `a question with nothing to choose is refused with its key, instead of failing somewhere inside the bot`() = runTest {
        val bot = BotController(Random(0))
        val discard = CardQuestion("test.garbage.discard", "Which card do you discard?")

        val list = assertThrows<IllegalArgumentException> { bot.chooseOne(view, discard, emptyList()) }
        val number = assertThrows<IllegalArgumentException> { bot.chooseNumber(view, discard, 3..2) }

        assertTrue("test.garbage.discard" in list.message!! && "test.garbage.discard" in number.message!!)
    }

    @Test
    fun `R10a the bot picks any number in the range, such as a place from the top to the bottom of the deck`() = runTest {
        val positions = bots(0 until 100).map { it.chooseNumber(view, CardQuestion("test.question", "Where?"), 0..4) }.toSet()

        assertEquals((0..4).toSet(), positions)
    }

    @Test
    fun `the bot Nopes a play aimed at it`() = runTest {
        val request = NopeRequest(options[1], nopedBy = emptyList())

        assertTrue(BotController(Random(0)).wantsToNope(view.copy(playerId = 1), request))
    }

    @Test
    fun `the bot lets plays aimed at others go ahead, and never plays a Yup`() = runTest {
        val bot = BotController(Random(0))
        val aimedAtOther = NopeRequest(options[1], nopedBy = emptyList())
        val alreadyNoped = NopeRequest(options[1], nopedBy = listOf(3))

        assertFalse(bot.wantsToNope(view, aimedAtOther))
        assertFalse(bot.wantsToNope(view.copy(playerId = 1), alreadyNoped))
    }

    @ParameterizedTest(name = "{0} bots")
    @ValueSource(ints = [2, 3, 4, 5])
    fun `R16 R13 bots play whole games to a single winner without losing or making up cards`(botCount: Int) = runTest {
        repeat(10) { seed ->
            val pack = BaseGamePack()
            val config = GameConfig(playerCount = 0, botCount = botCount, packIds = listOf(pack.id))
            val state = GameSetup(Random(seed)).create(config, listOf(pack)).state
            val cardsAtStart = state.deck.size + state.players.sumOf { it.hand.size }
            val events = mutableListOf<GameEvent>()

            val winner = Game(
                state,
                pack.playRules,
                pack.drawHandlers,
                state.players.associate { it.id to BotController(Random(seed * 10 + it.id)) },
                listOf(GameEventListener { events += it }),
                Random(seed),
            ).run()

            assertEquals(listOf(winner), state.activePlayers, "seed $seed")
            assertEquals(GameWon(winner.id), events.last(), "seed $seed")
            val cardsAtEnd = state.deck.size + state.discardPile.toList().size + state.players.sumOf { it.hand.size }
            assertEquals(cardsAtStart, cardsAtEnd, "seed $seed")
        }
    }
}
