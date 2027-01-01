package com.dizumenkov.prefgm.scoring
import com.dizumenkov.prefgm.model.*
import kotlin.test.*

class ConventionScoringTest {
    @Test fun singleWhistDistributions() {
        val c=Contract(6,Strain.SPADES)
        val tricks=mapOf(0 to 5,1 to 2,2 to 3)
        val expected=mapOf(WhistDistribution.GREEDY to listOf(12,2),WhistDistribution.GENTLEMAN to listOf(7,7),WhistDistribution.GREEDY_INCOMPLETE to listOf(12,0),WhistDistribution.GREEDY_NONE to listOf(10,0))
        for((mode,v) in expected) {
            val d=SingleWhistScoring.playedWithIndividualCompensation(c,0,1,tricks,WhistResponsibility.FULL,mode,2)
            assertEquals(v,listOf(d.defenders.getValue(1).whists,d.defenders.getValue(2).whists))
        }
    }
    @Test fun highContractResponsibility() {
        val c=Contract(8,Strain.SPADES)
        fun score(both:Boolean)=DefenseScoring.calculate(c,0,mapOf(0 to 10,1 to 0,2 to 0),WhistResponsibility.FULL,mapOf(1 to 0,2 to 1),6,bothFull=both)
        assertEquals(listOf(0,6),score(false).defenders.values.map{it.mountain})
        assertEquals(listOf(6,6),score(true).defenders.values.map{it.mountain})
    }
}
