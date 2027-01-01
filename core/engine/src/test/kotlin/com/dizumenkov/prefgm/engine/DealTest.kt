package com.dizumenkov.prefgm.engine
import kotlin.test.*
import kotlin.random.Random
class DealTest {
    @Test fun allCardsDistributed() {
        for (dealer in 0..2) {
            val deal = Dealer.deal(3, dealer, Random(42))
            assertEquals(3, deal.hands.size)
            assertTrue(deal.hands.values.all { it.size == 10 })
            assertEquals(2, deal.talon.size)
            assertEquals(Dealer.deck().toSet(), (deal.hands.values.flatten() + deal.talon).toSet())
            assertTrue(dealer in deal.hands)
        }
    }
    @Test fun unsupportedSeatCountRejected() { assertFailsWith<IllegalArgumentException> { Dealer.deal(4,0) } }
    @Test fun dealerRotates() { assertEquals(0, Dealer.nextDealer(2, 3)) }
}
