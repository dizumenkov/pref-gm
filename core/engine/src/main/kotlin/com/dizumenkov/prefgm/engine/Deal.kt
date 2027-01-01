package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import kotlin.random.Random

data class Deal(val dealer: Int, val hands: Map<Int, List<Card>>, val talon: List<Card>) {
    init { require(dealer in 0..2 && hands.keys == setOf(0,1,2)) }
}
object Dealer {
    fun deck(): List<Card> = Suit.entries.flatMap { s -> Rank.entries.map { Card(s, it) } }
    fun nextDealer(dealer: Int, players: Int): Int {
        require(players == 3 && dealer in 0 until players)
        return (dealer + 1) % players
    }
    fun deal(players: Int, dealer: Int, random: Random = Random.Default): Deal {
        require(players == 3 && dealer in 0 until players)
        val active = (1..players).map { (dealer + it) % players }
        val cards = deck().shuffled(random)
        val hands = active.associateWith { mutableListOf<Card>() }
        var cursor = 0
        val talon = mutableListOf<Card>()
        repeat(5) { round ->
            active.forEach { hands.getValue(it).addAll(cards.subList(cursor, cursor + 2)); cursor += 2 }
            if (round == 1) { talon.addAll(cards.subList(cursor, cursor + 2)); cursor += 2 }
        }
        return Deal(dealer, hands.mapValues { it.value.toList() }, talon.toList())
    }
}
