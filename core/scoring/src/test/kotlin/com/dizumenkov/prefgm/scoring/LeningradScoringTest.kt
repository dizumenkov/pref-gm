package com.dizumenkov.prefgm.scoring
import com.dizumenkov.prefgm.model.*
import kotlin.test.*

class LeningradScoringTest {
    private val scoring = LeningradScoring()
    private val c = Contract(6, Strain.SPADES)
    @Test fun poolUnchanged() { assertEquals(DeclarerDelta(pulya=2), scoring.ordinary(c,6)) }
    @Test fun undertricks() { assertEquals(DeclarerDelta(mountain=8), scoring.ordinary(c,4)) }
    @Test fun misere() {
        assertEquals(DeclarerDelta(pulya=10), scoring.misere(0))
        assertEquals(DeclarerDelta(mountain=40), scoring.misere(2))
    }
    @Test fun defense() {
        val base = DefenseScoring.calculate(c,0,mapOf(0 to 7,1 to 1,2 to 2),
            WhistResponsibility.FULL,mapOf(1 to 2,2 to 2),2)
        val result = scoring.defense(base)
        assertEquals(DefenderDelta(4,4),result.defenders[1])
        assertEquals(DefenderDelta(8,0),result.defenders[2])
    }
    @Test fun raspass() {
        assertEquals(mapOf(0 to 4,1 to 6,2 to 10),
            scoring.raspass(mapOf(0 to 2,1 to 3,2 to 5),1,RaspassPolicy()))
    }
    @Test fun configurable() {
        assertEquals(SochiScoring.ordinary(c,4),LeningradScoring(LeningradWeights(1,1)).ordinary(c,4))
        assertFailsWith<IllegalArgumentException> { LeningradWeights(0,1) }
    }
}
