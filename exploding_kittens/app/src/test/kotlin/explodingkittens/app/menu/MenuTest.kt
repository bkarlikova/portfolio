package explodingkittens.app.menu

import explodingkittens.app.console.FakeTerminal
import explodingkittens.core.GameConfig
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MenuTest {

    private val base = FakePack("base", isBaseGame = true)
    private val expansion = FakePack("imploding")
    private val onlyBase = InstalledPacks(base, expansions = emptyList())

    // The first answer of each local game is "1": play on this computer.
    private suspend fun localGame(vararg answers: String, expansions: List<FakePack> = emptyList()): Pair<GameConfig, FakeTerminal> {
        val terminal = FakeTerminal("1", *answers)
        val choice = Menu(terminal).choose(InstalledPacks(base, expansions)) as LocalGame
        return choice.config to terminal
    }

    @Test
    fun `R15 with a single pack only the bots are asked`() = runTest {
        val (config, terminal) = localGame("3")

        assertEquals(GameConfig(playerCount = 1, botCount = 3, packIds = listOf("base")), config)
        assertTrue("Card packs: base" in terminal.printed)
    }

    @Test
    fun `R1 the bot count is asked again until the game has 2 to 5 players`() = runTest {
        val (config, terminal) = localGame("0", "5", "4")

        assertEquals(4, config.botCount)
        assertEquals(2, terminal.printed.count { it == "Please enter a number from 1 to 4" })
    }

    @Test
    fun `R15 the base game is always played, and only expansions are offered`() = runTest {
        val (config, terminal) = localGame("0", "1", expansions = listOf(expansion))

        assertEquals(listOf("base"), config.packIds)
        assertEquals(listOf("  1. [ ] imploding"), terminal.printed.filter { "[ ]" in it || "[x]" in it })
    }

    @Test
    fun `R15 a number switches an expansion on or off`() = runTest {
        val (config, terminal) = localGame("1", "1", "1", "0", "1", expansions = listOf(expansion))

        assertEquals(listOf("base", "imploding"), config.packIds)
        assertTrue("  1. [x] imploding" in terminal.printed)
    }

    @Test
    fun `R17 a host chooses how many join over the network, and bots fill up to 5 players`() = runTest {
        val terminal = FakeTerminal("2", "2", "3", "2")

        val choice = Menu(terminal).choose(onlyBase) as HostGame

        assertEquals(GameConfig(playerCount = 3, botCount = 2, packIds = listOf("base")), choice.config)
        assertEquals(2, choice.remoteCount)
        assertTrue("Please enter a number from 0 to 2" in terminal.printed)
    }

    @Test
    fun `R1 with 4 players joining there is no room for bots, so they are not asked`() = runTest {
        val terminal = FakeTerminal("2", "4")

        val choice = Menu(terminal).choose(onlyBase) as HostGame

        assertEquals(GameConfig(playerCount = 5, botCount = 0, packIds = listOf("base")), choice.config)
        assertTrue(terminal.printed.none { it.startsWith("How many bots") })
    }

    @Test
    fun `R17 joining asks for the host, with this computer when nothing is typed`() = runTest {
        assertEquals(JoinGame("192.168.1.20"), Menu(FakeTerminal("3", " 192.168.1.20 ")).choose(onlyBase))
        assertEquals(JoinGame("localhost"), Menu(FakeTerminal("3", "")).choose(onlyBase))
    }
}