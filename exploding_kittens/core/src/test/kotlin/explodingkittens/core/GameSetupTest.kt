package explodingkittens.core

import explodingkittens.core.cards.Card
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.play.PlayRule
import explodingkittens.core.state.GameState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.random.Random

class GameSetupTest {

    // Distinct cards, so a test can tell where each one ended up.
    private data class Numbered(val number: Int) : Card {
        override val id: String
            get() = "N$number"
    }

    private object Starting : Card {
        override val id = "Starting"
    }

    private object AfterDeal : Card {
        override val id = "AfterDeal"
    }

    private class TestPack(
        override val id: String,
        private val beforeDeal: List<Card>,
        private val starting: List<Card> = emptyList(),
        private val afterDeal: (Int) -> List<Card> = { emptyList() },
        override val isBaseGame: Boolean = true,
    ) : CardPack {
        override val playRules: List<PlayRule> = emptyList()
        override val drawHandlers: List<DrawHandler> = emptyList()

        override fun deckBeforeDeal(playerCount: Int) = beforeDeal

        override fun startingCards() = starting

        override fun deckAfterDeal(playerCount: Int) = afterDeal(playerCount)
    }

    private val numbered = (1..40).map(::Numbered)
    private val pack = TestPack(
        "test",
        beforeDeal = numbered,
        starting = listOf(Starting),
        afterDeal = { players -> List(players - 1) { AfterDeal } },
    )

    private fun setUp(players: Int = 3, seed: Int = 0): GameState =
        GameSetup(Random(seed)).create(GameConfig(playerCount = players, packIds = listOf("test")), listOf(pack)).state

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 6])
    fun `R1 a game with fewer than 2 or more than 5 players is rejected`(players: Int) {
        assertThrows<IllegalArgumentException> { GameConfig(playerCount = players, packIds = listOf("test")) }
    }

    @Test
    fun `R1 bots count as players`() {
        assertEquals(5, GameConfig(playerCount = 3, botCount = 2, packIds = listOf("test")).totalPlayers)
        assertThrows<IllegalArgumentException> { GameConfig(playerCount = 4, botCount = 2, packIds = listOf("test")) }
    }

    @Test
    fun `R2 R5 each player gets the starting cards and 7 dealt cards`() {
        val state = setUp(players = 4)

        assertEquals(4, state.players.size)
        for (player in state.players) {
            assertEquals(8, player.hand.size)
            assertEquals(1, player.hand.count(Starting))
        }
    }

    @Test
    fun `R5 dealt cards come from the deck, so no card is lost or doubled`() {
        val state = setUp(players = 3)

        val everyCard = state.players.flatMap { it.hand.toList() } + state.deck.toList()
        val numberedCards = everyCard.filterIsInstance<Numbered>()

        assertEquals(numbered.toSet(), numberedCards.toSet())
        assertEquals(numbered.size, numberedCards.size)
    }

    @Test
    fun `R6 the after-deal cards are never dealt but are all in the deck`() {
        val state = setUp(players = 4)

        assertTrue(state.players.none { AfterDeal in it.hand })
        assertEquals(3, state.deck.toList().count { it == AfterDeal })
    }

    @Test
    fun `R4 the deck is shuffled before dealing`() {
        val firstHands = (0 until 10).map { seed -> setUp(seed = seed).players[0].hand.toList() }.toSet()

        assertTrue(firstHands.size > 1, "Every seed dealt the same hand")
        assertFalse(listOf(Starting) + numbered.take(7) in firstHands, "Cards were dealt in pack order")
    }

    @Test
    fun `R7 the deck is shuffled again after the after-deal cards are added`() {
        val positions = (0 until 10).map { seed -> setUp(seed = seed).deck.toList().indexOf(AfterDeal) }.toSet()

        assertTrue(positions.size > 1, "The after-deal cards are always in the same place")
    }

    @Test
    fun `R8 the first player is chosen at random`() {
        val firstPlayers = (0 until 50).map { seed -> setUp(players = 3, seed = seed).currentPlayer.id }.toSet()

        assertEquals(setOf(0, 1, 2), firstPlayers)
    }

    @Test
    fun `R14 the setup hands back the chosen packs with its state, the base game first, then the expansions by id`() {
        val zebra = TestPack("zebra", beforeDeal = emptyList(), isBaseGame = false)
        val aardvark = TestPack("aardvark", beforeDeal = emptyList(), isBaseGame = false)
        val config = GameConfig(playerCount = 2, packIds = listOf("zebra", "aardvark", "test"))

        val start = GameSetup(Random(0)).create(config, listOf(zebra, pack, aardvark))

        assertEquals(listOf("test", "aardvark", "zebra"), start.packs.map { it.id })
        assertEquals(2, start.state.players.size)
    }

    @Test
    fun `the play order puts the base game first and the expansions by id, for every caller`() {
        val zebra = TestPack("zebra", beforeDeal = emptyList(), isBaseGame = false)
        val aardvark = TestPack("aardvark", beforeDeal = emptyList(), isBaseGame = false)

        assertEquals(listOf("test", "aardvark", "zebra"), inPlayOrder(listOf(zebra, aardvark, pack)).map { it.id })
    }

    @Test
    fun `R14 expansions without the base game cannot make a game`() {
        val expansion = TestPack("extra", beforeDeal = numbered, isBaseGame = false)
        val config = GameConfig(playerCount = 2, packIds = listOf("extra"))

        val error = assertThrows<UnplayableSetup> { GameSetup(Random(0)).create(config, listOf(pack, expansion)) }
        assertTrue("base game" in error.message!!)
    }

    @Test
    fun `two base games cannot be played together`() {
        val other = TestPack("other", beforeDeal = numbered)
        val config = GameConfig(playerCount = 2, packIds = listOf("test", "other"))

        assertThrows<UnplayableSetup> { GameSetup(Random(0)).create(config, listOf(pack, other)) }
    }

    @Test
    fun `cards from all chosen packs are combined`() {
        val extra = TestPack("extra", beforeDeal = List(5) { AfterDeal }, isBaseGame = false)
        val config = GameConfig(playerCount = 2, packIds = listOf("test", "extra"))

        val state = GameSetup(Random(0)).create(config, listOf(pack, extra)).state

        val everyCard = state.players.flatMap { it.hand.toList() } + state.deck.toList()
        assertEquals(numbered.size + 2 + 5 + 1, everyCard.size)
    }

    @Test
    fun `a pack that was not found is reported by name`() {
        val config = GameConfig(playerCount = 2, packIds = listOf("missing"))

        val error = assertThrows<UnplayableSetup> { GameSetup(Random(0)).create(config, listOf(pack)) }
        assertTrue("missing" in error.message!!)
    }

    @Test
    fun `too few cards to deal is an error, not a crash during the deal`() {
        val small = TestPack("small", beforeDeal = numbered.take(10))
        val config = GameConfig(playerCount = 2, packIds = listOf("small"))

        assertThrows<UnplayableSetup> { GameSetup(Random(0)).create(config, listOf(small)) }
    }

    @Test
    fun `settings without any card pack are rejected, since a game needs at least the base game`() {
        val error = assertThrows<IllegalArgumentException> { GameConfig(playerCount = 2, packIds = emptyList()) }

        assertEquals("No card pack chosen; a game needs at least the base game", error.message)
    }

    @Test
    fun `a pack chosen twice is rejected`() {
        assertThrows<IllegalArgumentException> { GameConfig(playerCount = 2, packIds = listOf("test", "test")) }
    }
}
