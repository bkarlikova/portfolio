package explodingkittens.app.menu

import explodingkittens.core.CardPack
import explodingkittens.core.cards.Card
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.play.PlayRule

// The menu only reads a pack's id and whether it is the base game; the cards matter only for checking card ids.
class FakePack(
    override val id: String,
    override val isBaseGame: Boolean = false,
    private val cards: List<Card> = emptyList(),
) : CardPack {
    override val playRules = emptyList<PlayRule>()
    override val drawHandlers = emptyList<DrawHandler>()

    override fun deckBeforeDeal(playerCount: Int) = cards

    override fun startingCards() = emptyList<Card>()

    override fun deckAfterDeal(playerCount: Int) = emptyList<Card>()
}