package com.dizumenkov.prefgm.scoring
import com.dizumenkov.prefgm.model.*
import kotlin.test.*

class DefenseScoringTest {
    private val c = Contract(6, Strain.SPADES)
    private fun score(a: Int,b: Int, responsibility: WhistResponsibility = WhistResponsibility.FULL) =
        DefenseScoring.calculate(c,0,mapOf(0 to (10-a-b),1 to a,2 to b),responsibility,mapOf(1 to 2,2 to 2),2)
    @Test fun made() {
        val s = score(2,2)
        assertEquals(DeclarerDelta(pulya=2),s.declarer)
        assertEquals(DefenderDelta(4,0),s.defenders[1])
    }
    @Test fun undertrickCompensation() {
        val s = score(3,2)
        assertEquals(DeclarerDelta(mountain=2),s.declarer)
        assertEquals(DefenderDelta(8,0),s.defenders[1])
        assertEquals(DefenderDelta(6,0),s.defenders[2])
    }
    @Test fun responsibility() {
        assertEquals(2,score(1,2).defenders.getValue(1).mountain)
        assertEquals(1,score(1,2,WhistResponsibility.HALF).defenders.getValue(1).mountain)
    }
    @Test fun collectiveMinimumMet() {
        assertEquals(0,score(0,4).defenders.getValue(1).mountain)
    }
    @Test fun invalidObligations() {
        assertFailsWith<IllegalArgumentException> {
            DefenseScoring.calculate(c,0,mapOf(0 to 6,1 to 2,2 to 2),WhistResponsibility.FULL,mapOf(1 to 1,2 to 1),2)
        }
    }
}
