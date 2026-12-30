package explodingkittens.app

import explodingkittens.bots.BotController
import explodingkittens.core.CardPack
import explodingkittens.core.GameConfig
import explodingkittens.core.UnplayableSetup
import explodingkittens.core.cards.Card
import explodingkittens.core.events.GameEvent
import explodingkittens.core.events.GameEventListener
import explodingkittens.core.events.GameWon
import explodingkittens.core.fakes.EliminatingHandler
import explodingkittens.core.fakes.RecordingHandler
import explodingkittens.core.fakes.TestCard.A
import explodingkittens.core.fakes.TestCard.E
import explodingkittens.core.play.PlayOption
import explodingkittens.core.play.PlayRule
import explodingkittens.core.players.PlayerController
import explodingkittens.core.players.PlayerView
import explodingkittens.network.ConnectionClosed
import explodingkittens.network.ServerConnection
import explodingkittens.network.protocol.ClientMessage
import explodingkittens.network.protocol.ServerMessage
import explodingkittens.network.server.PlayerLeft
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.random.Random

// The app may not use a real card pack in code, so the games here use a small one: plain cards, and E,
// which knocks out whoever draws it, as an Exploding Kitten without a Defuse. Nobody can play a card, so
// every turn is a draw and every game ends.
class GameFactoryTest {

    private object DrawUntilOut : CardPack {
        override val id = "draw-until-out"
        override val isBaseGame = true
        override val playRules = emptyList<PlayRule>()
        override val drawHandlers = listOf(EliminatingHandler(E))

        override fun deckBeforeDeal(playerCount: Int) = List(30) { A }

        override fun startingCards() = emptyList<Card>()

        override fun deckAfterDeal(playerCount: Int) = List(playerCount - 1) { E }
    }

    /** Plays like a bot, and remembers for which seat it was asked. */
    private class Person : PlayerController by BotController(Random(0)) {
        val askedFor = mutableListOf<Int>()

        override suspend fun chooseTurnAction(view: PlayerView): PlayOption {
            askedFor += view.playerId
            return view.options.single()
        }
    }

    /** A player who joined over the network and whose connection is already gone. */
    private class LostConnection : ServerConnection {
        override fun send(message: ServerMessage) {}

        override suspend fun receive(): ClientMessage = throw ConnectionClosed()

        override fun close() {}
    }

    private val person = Person()
    private val heard = mutableListOf<GameEvent>()
    private var botsCreated = 0
    private val factory = GameFactory(listOf(DrawUntilOut), Random(1)) {
        botsCreated++
        BotController(Random(botsCreated))
    }

    private fun config(people: Int, bots: Int) = GameConfig(playerCount = people, botCount = bots, packIds = listOf(DrawUntilOut.id))

    @Test
    fun `the person at the console plays the first seat, the other seats are bots, and the game runs to a winner`() = runTest {
        val game = factory.create(config(people = 1, bots = 2), person, GameEventListener { heard += it }, remotes = emptyMap())

        val winner = game.run()

        assertTrue(person.askedFor.isNotEmpty())
        assertTrue(person.askedFor.all { it == GameFactory.CONSOLE_SEAT })
        assertEquals(2, botsCreated)
        assertEquals(GameWon(winner.id), heard.last())
    }

    @Test
    fun `R16 a player who joined and lost the connection is taken over by a bot, and the person is told`() = runTest {
        val game = factory.create(config(people = 2, bots = 1), person, GameEventListener { heard += it }, mapOf(1 to LostConnection()))

        game.run()

        assertTrue(PlayerLeft(1) in heard)
        assertTrue(heard.last() is GameWon)
    }

    @Test
    fun `R17 players who join get the seats after the console, in the order they join`() {
        assertEquals(listOf(1, 2, 3), GameFactory.remoteSeats(3))
        assertEquals(emptyList<Int>(), GameFactory.remoteSeats(0))
    }

    @Test
    fun `a joined player on any other seat is refused, so nobody receives another player's private events`() {
        val onConsoleSeat = mapOf(GameFactory.CONSOLE_SEAT to LostConnection())

        assertThrows<IllegalArgumentException> {
            factory.create(config(people = 2, bots = 0), person, {}, onConsoleSeat)
        }
    }

    @Test
    fun `R14 an expansion sees a draw before the base game, even when its id sorts first`() = runTest {
        val watcher = RecordingHandler(takes = E, passesOn = true)
        val aardvark = object : CardPack {
            override val id = "aardvark"
            override val playRules = emptyList<PlayRule>()
            override val drawHandlers = listOf(watcher)

            override fun deckBeforeDeal(playerCount: Int) = emptyList<Card>()

            override fun startingCards() = emptyList<Card>()

            override fun deckAfterDeal(playerCount: Int) = emptyList<Card>()
        }
        val packIds = listOf(aardvark.id, DrawUntilOut.id)

        GameFactory(listOf(aardvark, DrawUntilOut), Random(1)) { BotController(Random(0)) }
            .create(GameConfig(playerCount = 1, botCount = 1, packIds = packIds), person, {}, emptyMap())
            .run()

        // The base game's handler never passes a card on, so the expansion saw E only because it came first.
        assertEquals(listOf(E), watcher.handled)
    }

    @Test
    fun `packs that cannot make a game are reported instead of started`() {
        val tooSmall = object : CardPack by DrawUntilOut {
            override val id = "too-small"

            override fun deckBeforeDeal(playerCount: Int) = List(3) { A }
        }

        val error = assertThrows<UnplayableSetup> {
            GameFactory(listOf(tooSmall), Random(1)) { BotController(Random(0)) }
                .create(GameConfig(playerCount = 1, botCount = 1, packIds = listOf("too-small")), person, {}, emptyMap())
        }
        assertTrue("too few to deal" in error.message!!)
    }
}