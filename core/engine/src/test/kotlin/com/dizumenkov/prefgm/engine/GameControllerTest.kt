package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import kotlin.random.Random
import kotlin.test.*
class GameControllerTest {
    @Test fun ordinaryRound() {
        val g = GameController(3,2,Random(12),stalingrad=true)
        val c = Contract(6,Strain.SPADES)
        g.dispatch(0,DealAction.Auction(AuctionAction.Bid(c)))
        g.dispatch(1,DealAction.Auction(AuctionAction.Pass))
        g.dispatch(2,DealAction.Auction(AuctionAction.Pass))
        assertEquals(12,g.observe(0).hand.size)
        assertEquals(10,g.observe(1).hand.size)
        g.dispatch(0,DealAction.Order(g.observe(0).hand.take(2),c))
        assertFailsWith<IllegalArgumentException> { g.dispatch(1,DealAction.Defend(DefenseChoice.PASS)) }
        assertEquals(1,g.turn)
        g.dispatch(1,DealAction.Defend(DefenseChoice.WHIST))
        g.dispatch(2,DealAction.Defend(DefenseChoice.WHIST))
        repeat(30) { val p = requireNotNull(g.turn); g.dispatch(p,DealAction.Play(g.observe(p).legalCards.first())) }
        assertEquals(GamePhase.DEAL_COMPLETED,g.phase)
        assertEquals(10,(g.result() as RoundResult.Ordinary).result.tricks.values.sum())
    }
    @Test fun sixSpadesAllowsPassWithoutStalingrad() {
        val g = GameController(3,2,Random(12),stalingrad=false)
        val c = Contract(6,Strain.SPADES)
        g.dispatch(0,DealAction.Auction(AuctionAction.Bid(c)))
        g.dispatch(1,DealAction.Auction(AuctionAction.Pass))
        g.dispatch(2,DealAction.Auction(AuctionAction.Pass))
        g.dispatch(0,DealAction.Order(g.observe(0).hand.take(2),c))
        assertTrue(DefenseChoice.PASS in g.legalDefenseChoices())
        g.dispatch(1,DealAction.Defend(DefenseChoice.PASS))
        assertEquals(2,g.turn)
        g.dispatch(2,DealAction.Defend(DefenseChoice.PASS))
        assertEquals(GamePhase.DEAL_COMPLETED,g.phase)
        assertTrue((g.result() as RoundResult.Ordinary).result.conceded)
    }
    @Test fun raspassRoundWithDealer() {
        val g = GameController(4,3,Random(12))
        assertTrue(g.observe(3).hand.isEmpty())
        repeat(3) { g.dispatch(requireNotNull(g.turn),DealAction.Auction(AuctionAction.Pass)) }
        repeat(30) { val p = requireNotNull(g.turn); g.dispatch(p,DealAction.Play(g.observe(p).legalCards.first())) }
        assertEquals(10,(g.result() as RoundResult.Raspass).result.tricks.values.sum())
    }
    @Test fun wrongActionDoesNotAdvance() {
        val g = GameController(3,2)
        assertFailsWith<IllegalArgumentException> { g.dispatch(1,DealAction.Auction(AuctionAction.Pass)) }
        assertEquals(0,g.turn)
        assertFailsWith<IllegalStateException> { g.result() }
    }
}
