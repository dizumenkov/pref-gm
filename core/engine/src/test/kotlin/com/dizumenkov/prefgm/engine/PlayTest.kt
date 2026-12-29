package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import kotlin.random.Random
import kotlin.test.*
class PlayTest {
    private fun start(players: Int = 3, dealer: Int = 2): PlayState {
        val deal = Dealer.deal(players, dealer, Random(7))
        val declarer = deal.hands.keys.first()
        val contract = Contract(6, Strain.SPADES)
        val talon = TalonSelection.take(deal, AuctionOutcome.Winner(declarer, contract))
        val ordered = talon.finish(talon.cards.take(2), contract)
        val defenders = deal.hands.keys.filterNot { it == declarer }
        val defense = DefenseState(declarer, defenders).choose(defenders[0], DefenseChoice.WHIST).choose(defenders[1], DefenseChoice.WHIST)
        return PlayState.start(deal, ordered, defense)
    }
    @Test fun fullDeal() {
        for (players in 3..4) for (dealer in 0 until players) {
            var state = start(players, dealer)
            repeat(30) { state = state.play(state.turn, state.legalCards().first()) }
            assertTrue(state.complete)
            assertEquals(10, state.result().tricks.values.sum())
            assertTrue(state.hands.values.all { it.isEmpty() })
            assertEquals(30, state.completedTricks.flatten().map { it.card }.distinct().size)
            assertTrue(state.legalCards().isEmpty())
        }
    }
    @Test fun wrongTurnRejected() {
        val s = start()
        assertFailsWith<IllegalArgumentException> { s.play(s.order.first { it != s.turn }, s.legalCards().first()) }
    }
    @Test fun resultBeforeEndRejected() { assertFailsWith<IllegalStateException> { start().result() } }
    @Test fun defenseOrder() {
        val s = DefenseState(0, listOf(1,2))
        assertFailsWith<IllegalArgumentException> { s.choose(2, DefenseChoice.WHIST) }
        assertTrue(s.choose(1, DefenseChoice.WHIST).choose(2, DefenseChoice.WHIST).bothWhist)
    }
}
