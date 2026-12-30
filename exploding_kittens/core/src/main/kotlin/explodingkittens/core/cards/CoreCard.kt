package explodingkittens.core.cards

import explodingkittens.core.nope.NopeWindow

/**
 * Cards whose meaning is part of core itself. Nope can stop any played card, including those of future
 * expansions (rule 12), so it is defined next to [NopeWindow], which gives it that meaning. Card packs
 * still decide how many of them go into the deck.
 */
enum class CoreCard : Card {
    Nope;

    override val id: String
        get() = name
}
