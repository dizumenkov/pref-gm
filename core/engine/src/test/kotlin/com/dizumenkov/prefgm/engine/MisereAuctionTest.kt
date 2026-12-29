package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import kotlin.test.*
class MisereAuctionTest {
    @Test fun nineOverbidsMisere() {
        val s = AuctionState.start(listOf(0,1,2)).apply(0,AuctionAction.Misere)
        assertTrue(AuctionAction.Bid(Contract(9,Strain.SPADES)) in s.legalActions())
        assertFalse(AuctionAction.Bid(Contract(8,Strain.NO_TRUMP)) in s.legalActions())
    }
    @Test fun protectedMisere() {
        val s = AuctionState.start(listOf(0,1,2),false).apply(0,AuctionAction.Misere)
        assertEquals(listOf(AuctionAction.Pass),s.legalActions())
    }
    @Test fun noMisereAfterBid() {
        val s = AuctionState.start(listOf(0,1,2)).apply(0,AuctionAction.Bid(Contract(6,Strain.SPADES))).apply(1,AuctionAction.Bid(Contract(6,Strain.CLUBS))).apply(2,AuctionAction.Pass)
        assertFalse(AuctionAction.Misere in s.legalActions())
    }
    @Test fun fullMisere() {
        val g = GameController(3,2)
        g.dispatch(0,DealAction.Auction(AuctionAction.Misere))
        g.dispatch(1,DealAction.Auction(AuctionAction.Pass))
        g.dispatch(2,DealAction.Auction(AuctionAction.Pass))
        assertEquals(12,g.observe(0).hand.size)
        g.dispatch(0,DealAction.OrderMisere(g.observe(0).hand.take(2)))
        repeat(30) { val p = requireNotNull(g.turn); g.dispatch(p,DealAction.Play(g.observe(p).legalCards.first())) }
        assertEquals(10,(g.result() as RoundResult.Misere).result.tricks.values.sum())
    }
}
