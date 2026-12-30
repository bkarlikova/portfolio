package explodingkittens.core.fakes

import explodingkittens.core.cards.Card

// Core cannot see the base game's cards, so its tests bring their own.
enum class TestCard : Card {
    A, B, C, D, E;

    override val id: String
        get() = name
}
