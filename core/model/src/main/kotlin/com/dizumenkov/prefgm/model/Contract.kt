package com.dizumenkov.prefgm.model

enum class Strain(val trump: Suit?) {
    SPADES(Suit.SPADES), CLUBS(Suit.CLUBS), DIAMONDS(Suit.DIAMONDS), HEARTS(Suit.HEARTS), NO_TRUMP(null)
}
data class Contract(val tricks: Int, val strain: Strain): Comparable<Contract> {
    init { require(tricks in 6..10) }
    override fun compareTo(other: Contract): Int =
        compareValuesBy(this, other, { it.tricks }, { it.strain.ordinal })
    companion object {
        fun all(): List<Contract> = (6..10).flatMap { n -> Strain.entries.map { Contract(n, it) } }
    }
}
