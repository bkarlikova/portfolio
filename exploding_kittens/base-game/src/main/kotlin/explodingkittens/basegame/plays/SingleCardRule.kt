package explodingkittens.basegame.plays

import explodingkittens.core.cards.Card
import explodingkittens.core.play.Action
import explodingkittens.core.play.PlayOption
import explodingkittens.core.play.PlayRule
import explodingkittens.core.state.GameState
import explodingkittens.core.state.Player

/**
 * Playing one action card on its own. One rule serves every such card; they differ only in the action they
 * create and in whether they need a target.
 *
 * A targeted card is offered once per possible target (see [targetsFor]), so a player can never target
 * themself or someone who is out (rule 11b).
 */
class SingleCardRule(
    private val card: Card,
    private val targeted: Boolean = false,
    private val createAction: (PlayOption) -> Action,
) : PlayRule {
    override fun optionsFor(player: Player, state: GameState): List<PlayOption> {
        if (card !in player.hand) return emptyList()
        if (!targeted) return listOf(PlayOption(listOf(card), card.id))
        return targetsFor(player, state)
            .map { target -> PlayOption(listOf(card), card.id, target = target.id) }
    }

    override fun toAction(option: PlayOption): Action = createAction(option)
}
