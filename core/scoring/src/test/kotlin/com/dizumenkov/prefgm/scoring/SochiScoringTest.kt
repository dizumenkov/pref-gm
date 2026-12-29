package com.dizumenkov.prefgm.scoring
import com.dizumenkov.prefgm.model.*
import kotlin.test.*

class SochiScoringTest {
    @Test fun tariffs() {
        assertEquals(listOf(2,4,6,8,10),(6..10).map { SochiScoring.tariff(Contract(it,Strain.SPADES)).value })
        assertEquals(listOf(4,2,1,1,1),(6..10).map { SochiScoring.tariff(Contract(it,Strain.NO_TRUMP)).defenseMinimum })
    }
    @Test fun madeContract() {
        assertEquals(DeclarerDelta(pulya=4),SochiScoring.ordinary(Contract(7,Strain.SPADES),8))
    }
    @Test fun failedContract() {
        assertEquals(DeclarerDelta(mountain=12),SochiScoring.ordinary(Contract(8,Strain.SPADES),6))
    }
    @Test fun misere() {
        assertEquals(DeclarerDelta(pulya=10),SochiScoring.misere(0))
        assertEquals(DeclarerDelta(mountain=30),SochiScoring.misere(3))
    }
    @Test fun invalidTricks() {
        assertFailsWith<IllegalArgumentException> { SochiScoring.misere(11) }
        assertFailsWith<IllegalArgumentException> { SochiScoring.ordinary(Contract(6,Strain.SPADES),-1) }
    }
}
