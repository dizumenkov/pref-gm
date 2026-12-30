package com.dizumenkov.prefgm.ai
import com.dizumenkov.prefgm.model.*
import kotlin.random.Random
import kotlin.test.*

class AuditAiTest {
    private val deck=Suit.entries.flatMap{s->Rank.entries.map{Card(s,it)}}
    private val bot=BotSettings("Test",Difficulty.HARD,50,50)
    @Test fun longNoTrumpSuitCountsAsTricks() {
        val hand=deck.filter{it.suit==Suit.SPADES}
        assertEquals(8.0,ContractBot.strength(hand,Strain.NO_TRUMP))
    }
    @Test fun cautiousBotCanChooseClosedDefense() {
        val strong=deck.filter{it.suit==Suit.SPADES}.takeLast(6)+deck.filter{it.suit==Suit.HEARTS}.takeLast(4)
        assertFalse(ContractBot.preferOpen(strong,Contract(6,Strain.SPADES),30))
    }
    @Test fun exactKnownHandsRemainPlayable() {
        val hand=deck.take(10)
        val known=mapOf(1 to deck.drop(10).take(10),2 to deck.drop(20).take(10))
        val chosen=Lookahead.choose(hand,emptyList(),emptyList(),listOf(0,1,2),0,Contract(6,Strain.SPADES),0,false,bot,Random(5),knownHands=known,knownDead=deck.takeLast(2))
        assertTrue(chosen in hand)
    }
    @Test fun auctionNeverReturnsForbiddenMisere() {
        val choice=ContractBot.auction(deck.take(10),emptyList(),false,bot,Random(12))
        assertFalse(choice.misere)
        assertNull(choice.contract)
    }
    @Test fun forcedSuitChoiceAlwaysLegal() {
        val legal=listOf(Card(Suit.HEARTS,Rank.SEVEN),Card(Suit.HEARTS,Rank.KING))
        assertTrue(RaspassBot.forcedLead(legal,emptyList(),Card(Suit.HEARTS,Rank.ACE),true) in legal)
    }
}
