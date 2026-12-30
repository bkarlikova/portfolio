package explodingkittens.basegame.cards

import explodingkittens.core.cards.Card

/** The cards of the base game, except Nope, which core defines because it can stop any card. */
enum class BaseCard(override val note: String? = null) : Card {
    ExplodingKitten,
    Defuse,
    Attack,
    Favor,
    Shuffle,
    Skip,
    SeeTheFuture,

    // Cat cards only count as a pair or triple of the same kind; their names alone don't tell a player that.
    HairyPotatoCat(NO_EFFECT),
    Cattermelon(NO_EFFECT),
    RainbowRalphingCat(NO_EFFECT),
    TacoCat(NO_EFFECT),
    OverweightBikiniCat(NO_EFFECT);

    override val id: String
        get() = name
}

private const val NO_EFFECT = "no effect"
