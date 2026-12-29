package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.random.Random

object RaspassBot {
    fun forcedLead(legal:List<Card>,trick:List<PlayedCard>,talon:Card,dealerCompetes:Boolean):Card {
        require(legal.isNotEmpty())
        val high=(trick.map{it.card}.filter{it.suit==talon.suit}.map{it.rank.ordinal}+if(dealerCompetes)listOf(talon.rank.ordinal) else emptyList()).maxOrNull() ?: -1
        val losing=legal.filter{it.suit!=talon.suit || it.rank.ordinal<high}
        return if(losing.isNotEmpty())losing.maxBy{it.rank.ordinal} else legal.minBy{it.rank.ordinal}
    }
    fun choose(hand: List<Card>, trick: List<PlayedCard>, history: List<List<PlayedCard>>,
               difficulty: Difficulty, random: Random = Random.Default): Card {
        val legal = TrickRules.legalCards(hand, trick, null)
        require(legal.isNotEmpty())
        if (difficulty == Difficulty.EASY) return legal.random(random)
        val lead = trick.firstOrNull()?.card?.suit
        val high = trick.filter { it.card.suit == lead }.maxOfOrNull { it.card.rank.ordinal }
        val losing = legal.filter { it.suit != lead || it.rank.ordinal < (high ?: -1) }
        if (difficulty == Difficulty.MEDIUM) {
            return if (lead != null && losing.isNotEmpty()) losing.maxBy { it.rank.ordinal }
            else legal.minBy { it.rank.ordinal }
        }
        val seen = (history.flatten() + trick).map { it.card }.toSet() + hand
        val voids = history.flatMap { t -> t.drop(1).filter { it.card.suit != t.first().card.suit }.map { it.playerId to t.first().card.suit } }.toSet()
        fun danger(c: Card): Double {
            val unknown = Rank.entries.filter { Card(c.suit,it) !in seen }
            val higher = unknown.count { it.ordinal > c.rank.ordinal }
            val lower = unknown.size - higher
            val voidCount = voids.count { it.second == c.suit }
            return (lower + 1.0) / (higher + lower + 1.0) + voidCount * 0.15 + c.rank.ordinal * 0.015
        }
        if (lead != null && losing.isNotEmpty()) return losing.maxBy { danger(it) }
        if (lead != null && trick.size == 2) return legal.maxBy { danger(it) }
        // When leading, favor a low card from a suit with outstanding higher cards.
        // A known void makes leading that suit less attractive.
        return legal.minBy { danger(it) }
    }
}
