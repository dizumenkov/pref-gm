package com.dizumenkov.prefgm.scoring
import com.dizumenkov.prefgm.model.*
import kotlin.test.*
class SingleWhistScoringTest {
    private val c = Contract(6,Strain.SPADES)
    @Test fun bothPass() {
        val s = SingleWhistScoring.bothPass(c,listOf(1,2))
        assertEquals(2,s.declarer.pulya)
        assertTrue(s.defenders.values.all { it == DefenderDelta(0,0) })
    }
    @Test fun halfWhist() {
        assertEquals(4,SingleWhistScoring.halfWhist(c,1,2).defenders.getValue(1).whists)
        assertEquals(4,SingleWhistScoring.halfWhist(Contract(7,Strain.CLUBS),1,2).defenders.getValue(1).whists)
        assertFailsWith<IllegalArgumentException> { SingleWhistScoring.halfWhist(Contract(8,Strain.SPADES),1,2) }
    }
    @Test fun greedy() {
        val s = SingleWhistScoring.played(c,0,1,mapOf(0 to 5,1 to 2,2 to 3),WhistResponsibility.FULL,WhistDistribution.GREEDY,2)
        assertEquals(DefenderDelta(12,0),s.defenders[1])
        assertEquals(DefenderDelta(0,0),s.defenders[2])
    }
    @Test fun gentleman() {
        val s = SingleWhistScoring.played(c,0,1,mapOf(0 to 5,1 to 2,2 to 3),WhistResponsibility.FULL,WhistDistribution.GENTLEMAN,2)
        assertEquals(6,s.defenders.getValue(1).whists)
        assertEquals(6,s.defenders.getValue(2).whists)
    }
    @Test fun penaltyOnlyActive() {
        val s = SingleWhistScoring.played(c,0,1,mapOf(0 to 8,1 to 1,2 to 1),WhistResponsibility.HALF,WhistDistribution.GENTLEMAN,2)
        assertEquals(DefenderDelta(4,2),s.defenders[1])
        assertEquals(DefenderDelta(0,0),s.defenders[2])
    }
}
