package com.dizumenkov.prefgm.rules
import com.dizumenkov.prefgm.model.*
import kotlin.test.*
class TrickRulesTest {
    private val lead = PlayedCard(0, Card(Suit.HEARTS, Rank.ACE))
    private val heart = Card(Suit.HEARTS, Rank.SEVEN)
    private val trump = Card(Suit.SPADES, Rank.SEVEN)
    private val other = Card(Suit.CLUBS, Rank.ACE)
    @Test fun followSuitFirst() { assertEquals(listOf(heart), TrickRules.legalCards(listOf(heart,trump,other),listOf(lead),Suit.SPADES)) }
    @Test fun trumpIfVoid() { assertEquals(listOf(trump), TrickRules.legalCards(listOf(trump,other),listOf(lead),Suit.SPADES)) }
    @Test fun discardWithoutTrump() { assertEquals(listOf(trump,other), TrickRules.legalCards(listOf(trump,other),listOf(lead),null)) }
    @Test fun trumpWins() { assertEquals(1, TrickRules.winner(listOf(lead,PlayedCard(1,trump),PlayedCard(2,other)),Suit.SPADES)) }
    @Test fun leadWinsWithoutTrump() { assertEquals(0, TrickRules.winner(listOf(lead,PlayedCard(1,trump),PlayedCard(2,other)),null)) }
}
