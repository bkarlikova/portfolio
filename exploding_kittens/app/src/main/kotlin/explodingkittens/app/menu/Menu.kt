package explodingkittens.app.menu

import explodingkittens.app.console.Questions
import explodingkittens.app.console.Terminal
import explodingkittens.core.GameConfig

/** What the person chose to do in the menu. */
sealed interface MenuChoice

/** The person at this console against bots. */
data class LocalGame(val config: GameConfig) : MenuChoice

/** The person at this console hosts; everyone else in [GameConfig.playerCount] joins over the network. */
data class HostGame(val config: GameConfig) : MenuChoice {
    val remoteCount: Int
        get() = config.playerCount - 1
}

data class JoinGame(val host: String) : MenuChoice

/**
 * The menu before a game (requirement 15): where to play, which card packs and how many bots. It only
 * builds a [GameConfig], which checks the settings itself, so the rules for a valid game are kept in one
 * place; the ranges asked here are derived from it.
 */
class Menu(private val terminal: Terminal) {
    private val questions = Questions(terminal)

    suspend fun choose(packs: InstalledPacks): MenuChoice {
        val modes = listOf("On this computer, against bots", "Host a network game", "Join a network game")
        return when (questions.chooseFrom("How do you want to play?", modes)) {
            1 -> LocalGame(chooseLocalGame(packs))
            2 -> HostGame(chooseHostedGame(packs))
            else -> JoinGame(chooseHost())
        }
    }

    private suspend fun chooseLocalGame(packs: InstalledPacks): GameConfig {
        val packIds = choosePacks(packs)
        val bots = 1..OTHERS_AT_MOST
        val botCount = questions.askNumber("How many bots do you want to play against? (${bots.first} to ${bots.last})", bots)
        return GameConfig(playerCount = 1, botCount = botCount, packIds = packIds)
    }

    private suspend fun chooseHostedGame(packs: InstalledPacks): GameConfig {
        val packIds = choosePacks(packs)
        val remoteCount = questions.askNumber("How many players will join over the network? (1 to $OTHERS_AT_MOST)", 1..OTHERS_AT_MOST)
        val botsAtMost = OTHERS_AT_MOST - remoteCount
        val botCount = if (botsAtMost == 0) 0 else questions.askNumber("How many bots? (0 to $botsAtMost)", 0..botsAtMost)
        return GameConfig(playerCount = 1 + remoteCount, botCount = botCount, packIds = packIds)
    }

    private suspend fun chooseHost(): String =
        questions.askText("Host address (Enter for localhost):").ifEmpty { "localhost" }

    /** The base game is always played; only the expansions are chosen, and none is a valid choice. */
    private suspend fun choosePacks(packs: InstalledPacks): List<String> {
        val base = packs.base.id
        val expansions = packs.expansions.map { it.id }
        if (expansions.isEmpty()) {
            terminal.print("Card packs: $base")
            return listOf(base)
        }
        val selected = mutableSetOf<String>()
        while (true) {
            val labels = expansions.map { "[${if (it in selected) "x" else " "}] $it" }
            val number = questions.chooseFrom("Expansions, played with $base (a number switches one on or off):", labels, zeroLabel = "Done")
            if (number == 0) return listOf(base) + expansions.filter { it in selected }
            val id = expansions[number - 1]
            if (!selected.remove(id)) selected.add(id)
        }
    }

    private companion object {
        /** Players besides the one at this console: everyone the rules allow, minus them (rule 1). */
        val OTHERS_AT_MOST = GameConfig.PLAYER_RANGE.last - 1
    }
}