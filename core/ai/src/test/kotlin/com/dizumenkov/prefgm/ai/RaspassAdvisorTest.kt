package com.dizumenkov.prefgm.ai
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.test.*

class RaspassAdvisorTest {
    @Test fun forcedCard() {
        val card=Card(Suit.SPADES,Rank.SEVEN)
        assertEquals(RaspassHint(card,HintReason.FORCED),RaspassAdvisor.advise(listOf(card),emptyList(),emptyList()))
    }
    @Test fun underplay() {
        val low=Card(Suit.SPADES,Rank.SEVEN)
        val high=Card(Suit.SPADES,Rank.ACE)
        val trick=listOf(PlayedCard(1,Card(Suit.SPADES,Rank.TEN)))
        assertEquals(RaspassHint(low,HintReason.UNDERPLAY),RaspassAdvisor.advise(listOf(low,high),trick,emptyList()))
    }
    @Test fun discard() {
        val hand=listOf(Card(Suit.CLUBS,Rank.ACE),Card(Suit.HEARTS,Rank.SEVEN))
        val trick=listOf(PlayedCard(1,Card(Suit.SPADES,Rank.TEN)))
        val hint=RaspassAdvisor.advise(hand,trick,emptyList())
        assertTrue(hint.card in hand)
        assertEquals(HintReason.DISCARD,hint.reason)
    }
}
