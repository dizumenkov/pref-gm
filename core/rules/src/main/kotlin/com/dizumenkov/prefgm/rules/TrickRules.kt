package com.dizumenkov.prefgm.rules
import com.dizumenkov.prefgm.model.*

data class PlayedCard(val playerId: Int, val card: Card)
object TrickRules {
    fun legalCards(hand: List<Card>, trick: List<PlayedCard>, trump: Suit?): List<Card> {
        if (trick.isEmpty()) return hand.toList()
        val lead = trick.first().card.suit
        val following = hand.filter { it.suit == lead }
        if (following.isNotEmpty()) return following
        val trumps = hand.filter { it.suit == trump }
        return trumps.ifEmpty { hand.toList() }
    }
    fun winner(trick: List<PlayedCard>, trump: Suit?): Int {
        require(trick.size == 3 && trick.map { it.playerId }.distinct().size == 3)
        require(trick.map { it.card }.distinct().size == 3)
        val lead = trick.first().card.suit
        val eligible = if (trump != null && trick.any { it.card.suit == trump }) trump else lead
        return trick.filter { it.card.suit == eligible }.maxBy { it.card.rank.ordinal }.playerId
    }
}
