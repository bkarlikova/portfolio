package explodingkittens.basegame.combos

import explodingkittens.basegame.plays.targetsFor
import explodingkittens.core.cards.Card
import explodingkittens.core.play.Action
import explodingkittens.core.play.PlayOption
import explodingkittens.core.play.PlayRule
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player

// Combos: two or three cards of the same kind, any kind (rules 11f, 11g). Each is offered once per possible
// target, so a player can never target themself.

/** Rule 11f: two of a kind steal a random card from another player. */
class PairRule : PlayRule {
    override fun optionsFor(player: Player, state: GameState): List<PlayOption> =
        kindsHeld(player, atLeast = 2).flatMap { card ->
            targetsFor(player, state).map { target ->
                PlayOption(listOf(card, card), "Two ${card.id}", target = target.id)
            }
        }

    override fun toAction(option: PlayOption): Action =
        StealRandomAction(requireNotNull(option.target) { "A pair must target a player: $option" })
}

/** Rule 11g: three of a kind name a card, which the target must hand over if they hold it. */
class TripleRule : PlayRule {
    override fun optionsFor(player: Player, state: GameState): List<PlayOption> =
        kindsHeld(player, atLeast = 3).flatMap { card ->
            targetsFor(player, state).flatMap { target ->
                nameableCards(state).map { named ->
                    PlayOption(
                        listOf(card, card, card),
                        "Three ${card.id}",
                        target = target.id,
                        namedCard = named,
                    )
                }
            }
        }

    override fun toAction(option: PlayOption): Action =
        TakeNamedAction(
            requireNotNull(option.target) { "Three of a kind must target a player: $option" },
            requireNotNull(option.namedCard) { "Three of a kind must name a card: $option" },
        )

    /**
     * Every kind of card in this game. Each card is always somewhere in the deck, a hand or the discard pile,
     * so this also covers cards from expansions without this rule knowing them.
     */
    private fun nameableCards(state: GameState): List<Card> =
        (state.deck.toList() + state.discardPile.toList() + state.players.flatMap { it.hand.toList() })
            .distinct()
            .sortedBy { it.id }
}

private fun kindsHeld(player: Player, atLeast: Int): List<Card> =
    player.hand.toList().distinct().filter { player.hand.count(it) >= atLeast }
