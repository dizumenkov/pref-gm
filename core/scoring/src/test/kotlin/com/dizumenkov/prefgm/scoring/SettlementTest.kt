package com.dizumenkov.prefgm.scoring
import com.dizumenkov.prefgm.model.*
import kotlin.test.*

class SettlementTest {
    @Test fun equalScoresCancel() {
        val result = Settlement.calculate(ScoreBoard((0..2).map { PlayerScore(it,10,5) }))
        assertTrue(result.balances.values.all { it.numerator == 0L })
    }
    @Test fun mountainThreePlayersExact() {
        val result = Settlement.calculate(ScoreBoard(listOf(PlayerScore(0,mountain=1),PlayerScore(1),PlayerScore(2))))
        assertEquals(listOf(-20L,10L,10L),result.balances.values.map { it.numerator })
        assertTrue(result.balances.values.all { it.denominator == 3 })
    }
    @Test fun directedWhists() {
        val result = Settlement.calculate(ScoreBoard(listOf(PlayerScore(0,whists=mapOf(1 to 12)),PlayerScore(1,whists=mapOf(0 to 2)),PlayerScore(2))))
        assertEquals(listOf(30L,-30L,0L),result.balances.values.map { it.numerator })
    }
    @Test fun fourPlayersPool() {
        val result = Settlement.calculate(ScoreBoard((0..3).map { PlayerScore(it,pulya=if(it==0) 4 else 0) }))
        assertEquals(listOf(120L,-40L,-40L,-40L),result.balances.values.map { it.numerator })
    }
    @Test fun invalidClaimsRejected() {
        assertFailsWith<IllegalArgumentException> { Settlement.calculate(ScoreBoard(listOf(PlayerScore(0,whists=mapOf(0 to 1)),PlayerScore(1),PlayerScore(2)))) }
    }
}
