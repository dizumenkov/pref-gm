package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.random.Random
import kotlin.test.*

class LookaheadTest {
    private fun card(rank:Rank,suit:Suit=Suit.SPADES)=Card(suit,rank)
    private fun bot(d:Difficulty)=BotSettings("Test",d,50,100)

    @Test fun forcedMoveAtEveryLevel() {
        val hand=listOf(card(Rank.SEVEN),card(Rank.ACE,Suit.HEARTS))
        val trick=listOf(PlayedCard(1,card(Rank.KING)))
        for(d in Difficulty.entries) assertEquals(hand.first(),Lookahead.choose(hand,trick,emptyList(),listOf(0,1,2),0,null,null,false,bot(d),Random(7)))
    }
    @Test fun incompleteObservationFallsBack() {
        val hand=listOf(card(Rank.SEVEN),card(Rank.ACE))
        assertNull(Lookahead.choose(hand,emptyList(),emptyList(),listOf(0,1,2),0,null,null,false,bot(Difficulty.HARD),Random(7)))
    }
    @Test fun fullOpeningReturnsLegalCard() {
        val hand=Suit.entries.flatMap{s->Rank.entries.map{Card(s,it)}}.take(10)
        for(d in listOf(Difficulty.MEDIUM,Difficulty.HARD)) {
            val chosen=Lookahead.choose(hand,emptyList(),emptyList(),listOf(0,1,2),0,null,null,false,bot(d),Random(7))
            assertTrue(chosen in hand)
        }
    }
    @Test fun reproducibleSeed() {
        val hand=Suit.entries.flatMap{s->Rank.entries.map{Card(s,it)}}.take(10)
        fun run()=Lookahead.choose(hand,emptyList(),emptyList(),listOf(0,1,2),0,Contract(6,Strain.SPADES),0,false,bot(Difficulty.HARD),Random(19))
        assertEquals(run(),run())
    }
    @Test fun orderRespectsAuctionAndDiscardsTwo() {
        val hand=Suit.entries.flatMap{s->Rank.entries.map{Card(s,it)}}.take(12)
        val minimum=Contract(7,Strain.HEARTS)
        for(d in Difficulty.entries) {
            val result=ContractBot.order(hand,minimum,false,bot(d))
            assertTrue(requireNotNull(result.contract)>=minimum)
            assertEquals(2,result.discard.distinct().size)
            assertTrue(hand.containsAll(result.discard))
        }
    }
    @Test fun misereDiscardPreservesLowCards() {
        val hand=listOf(Rank.SEVEN,Rank.EIGHT,Rank.NINE,Rank.TEN,Rank.JACK,Rank.QUEEN).map{card(it)}+
            listOf(Rank.SEVEN,Rank.EIGHT,Rank.NINE,Rank.TEN,Rank.KING,Rank.ACE).map{card(it,Suit.HEARTS)}
        val result=ContractBot.order(hand,null,true,bot(Difficulty.HARD))
        assertNull(result.contract)
        assertTrue(result.discard.none{it.rank==Rank.SEVEN})
    }
    @Test fun forcedTalonSuitOverridesFirstCard() {
        val hand=listOf(card(Rank.SEVEN,Suit.SPADES),card(Rank.ACE,Suit.HEARTS))
        val trick=listOf(PlayedCard(1,card(Rank.KING,Suit.HEARTS)))
        assertEquals(hand.first(),Lookahead.choose(hand,trick,emptyList(),listOf(0,1,2),0,null,null,false,bot(Difficulty.HARD),Random(7),forcedHistory=listOf(Suit.SPADES)))
    }
}
