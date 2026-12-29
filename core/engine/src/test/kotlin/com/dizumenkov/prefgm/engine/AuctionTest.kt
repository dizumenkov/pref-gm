package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import kotlin.test.*
class AuctionTest {
    private val six = Contract(6, Strain.SPADES)
    @Test fun allPass() {
        val s = AuctionState.start(listOf(0,1,2)).apply(0,AuctionAction.Pass).apply(1,AuctionAction.Pass).apply(2,AuctionAction.Pass)
        assertEquals(AuctionOutcome.Raspass,s.outcome)
    }
    @Test fun winner() {
        val s = AuctionState.start(listOf(0,1,2)).apply(0,AuctionAction.Bid(six)).apply(1,AuctionAction.Pass).apply(2,AuctionAction.Pass)
        assertEquals(AuctionOutcome.Winner(0,six),s.outcome)
    }
    @Test fun wrongTurnRejected() {
        assertFailsWith<IllegalArgumentException> { AuctionState.start(listOf(0,1,2)).apply(1,AuctionAction.Pass) }
    }
    @Test fun seniorCanHoldBid() {
        val s = AuctionState.start(listOf(0,1,2)).apply(0,AuctionAction.Bid(six)).apply(1,AuctionAction.Bid(Contract(6,Strain.CLUBS))).apply(2,AuctionAction.Pass)
        assertTrue(AuctionAction.Bid(Contract(6,Strain.CLUBS)) in s.legalActions())
    }
    @Test fun talonAndDiscard() {
        val t = TalonSelection.take(Dealer.deal(3,2),AuctionOutcome.Winner(0,six))
        assertEquals(12,t.cards.size)
        assertEquals(10,t.finish(t.cards.take(2),six).cards.size)
        assertFailsWith<IllegalArgumentException> { t.finish(listOf(t.cards.first(),t.cards.first()),six) }
    }
}
