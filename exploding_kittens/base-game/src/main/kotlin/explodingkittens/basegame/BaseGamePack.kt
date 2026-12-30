package explodingkittens.basegame

import explodingkittens.basegame.cards.BaseCard.Attack
import explodingkittens.basegame.cards.BaseCard.Cattermelon
import explodingkittens.basegame.cards.BaseCard.Defuse
import explodingkittens.basegame.cards.BaseCard.ExplodingKitten
import explodingkittens.basegame.cards.BaseCard.Favor
import explodingkittens.basegame.cards.BaseCard.HairyPotatoCat
import explodingkittens.basegame.cards.BaseCard.OverweightBikiniCat
import explodingkittens.basegame.cards.BaseCard.RainbowRalphingCat
import explodingkittens.basegame.cards.BaseCard.SeeTheFuture
import explodingkittens.basegame.cards.BaseCard.Shuffle
import explodingkittens.basegame.cards.BaseCard.Skip
import explodingkittens.basegame.cards.BaseCard.TacoCat
import explodingkittens.basegame.combos.PairRule
import explodingkittens.basegame.combos.TripleRule
import explodingkittens.basegame.kitten.ExplodingKittenHandler
import explodingkittens.basegame.plays.AttackAction
import explodingkittens.basegame.plays.FavorAction
import explodingkittens.basegame.plays.SeeTheFutureAction
import explodingkittens.basegame.plays.ShuffleAction
import explodingkittens.basegame.plays.SingleCardRule
import explodingkittens.basegame.plays.SkipAction
import explodingkittens.core.CardPack
import explodingkittens.core.cards.Card
import explodingkittens.core.cards.CoreCard.Nope
import explodingkittens.core.draw.DrawHandler
import explodingkittens.core.play.PlayRule

/**
 * The base game. It is a card pack like any expansion and is found the same way, through
 * META-INF/services, so the app never names this class.
 */
class BaseGamePack : CardPack {
    override val id = "base"

    override val isBaseGame = true

    override val playRules: List<PlayRule> = listOf(
        SingleCardRule(Attack) { AttackAction() },
        SingleCardRule(Skip) { SkipAction() },
        SingleCardRule(Shuffle) { ShuffleAction() },
        SingleCardRule(SeeTheFuture) { SeeTheFutureAction() },
        SingleCardRule(Favor, targeted = true) { option ->
            FavorAction(requireNotNull(option.target) { "A Favor must target a player: $option" })
        },
        PairRule(),
        TripleRule(),
    )

    override val drawHandlers: List<DrawHandler> = listOf(ExplodingKittenHandler())

    /** Rule 3. */
    override fun deckBeforeDeal(playerCount: Int): List<Card> {
        val counts: Map<Card, Int> = mapOf(
            Defuse to if (playerCount <= 4) 2 else 1,
            Attack to 4,
            Favor to 4,
            Nope to 5,
            Shuffle to 4,
            Skip to 4,
            SeeTheFuture to 5,
            HairyPotatoCat to 4,
            Cattermelon to 4,
            RainbowRalphingCat to 4,
            TacoCat to 4,
            OverweightBikiniCat to 4,
        )
        return counts.flatMap { (card, count) -> List(count) { card } }
    }

    /** Rule 2. */
    override fun startingCards(): List<Card> = listOf(Defuse)

    /** Rule 6: one fewer Exploding Kitten than players. */
    override fun deckAfterDeal(playerCount: Int): List<Card> = List(playerCount - 1) { ExplodingKitten }
}
