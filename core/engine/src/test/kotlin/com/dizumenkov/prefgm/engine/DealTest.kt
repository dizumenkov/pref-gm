package com.dizumenkov.prefgm.engine
import kotlin.test.*
import kotlin.random.Random
class DealTest {
    @Test fun allCardsDistributed() {
        for (players in 3..4) for (dealer in 0 until players) {
            val deal = Dealer.deal(players, dealer, Random(42))
            assertEquals(3, deal.hands.size)
            assertTrue(deal.hands.values.all { it.size == 10 })
            assertEquals(2, deal.talon.size)
            assertEquals(Dealer.deck().toSet(), (deal.hands.values.flatten() + deal.talon).toSet())
            assertEquals(players == 3, dealer in deal.hands)
        }
    }
    @Test fun dealerRotates() { assertEquals(0, Dealer.nextDealer(3, 4)) }
}
