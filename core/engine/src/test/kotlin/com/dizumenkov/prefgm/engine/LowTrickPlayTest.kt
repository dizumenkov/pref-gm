package com.dizumenkov.prefgm.engine
import kotlin.test.*
import kotlin.random.Random
class LowTrickPlayTest {
    @Test fun raspassFullDeal() {
        for (n in 3..4) for (d in 0 until n) {
            var s = LowTrickPlay.raspass(Dealer.deal(n,d,Random(9)), RaspassLeadPolicy.WINNER_LEADS)
            repeat(30) { s = s.play(s.turn,s.legalCards().first()) }
            assertTrue(s.complete)
            assertEquals(10,s.result().tricks.values.sum())
            assertNull(s.result().misereMade)
        }
    }
    @Test fun misereFullDeal() {
        val deal = Dealer.deal(3,2,Random(8))
        var s = LowTrickPlay.misere(deal,0,deal.talon)
        repeat(30) { s = s.play(s.turn,s.legalCards().first()) }
        assertEquals(10,s.result().tricks.values.sum())
        assertEquals(s.result().tricks.getValue(0)==0,s.result().misereMade)
    }
    @Test fun invalidDiscardRejected() {
        val deal = Dealer.deal(3,2)
        assertFailsWith<IllegalArgumentException> { LowTrickPlay.misere(deal,0,listOf(deal.talon.first(),deal.talon.first())) }
    }
    @Test fun talonPolicyStartsWithFirstTalon() {
        val deal=Dealer.deal(3,2,Random(4))
        val play=LowTrickPlay.raspass(deal,RaspassLeadPolicy.FIRST_TWO_TALON_SUITS)
        assertEquals(deal.talon.first(),play.currentTalon)
        assertEquals(1,play.revealedTalon.size)
    }
    @Test fun wrongTurnRejected() {
        val s = LowTrickPlay.raspass(Dealer.deal(3,2),RaspassLeadPolicy.WINNER_LEADS)
        assertFailsWith<IllegalArgumentException> { s.play(s.order.first { it != s.turn },s.legalCards().first()) }
    }
}
