package com.dizumenkov.prefgm.scoring
import kotlin.test.*
class RaspassScoringTest {
    @Test fun constant() { assertEquals(2,RaspassPolicy(2).price(10)) }
    @Test fun arithmetic() { assertEquals(listOf(1,2,3,4),(1..4).map { RaspassPolicy(progression=RaspassProgression.ARITHMETIC).price(it) }) }
    @Test fun geometricCap() { assertEquals(listOf(1,2,4,5,5),(1..5).map { RaspassPolicy(progression=RaspassProgression.GEOMETRIC,maximum=5).price(it) }) }
    @Test fun mountain() { assertEquals(mapOf(0 to 0,1 to 6,2 to 14),RaspassScoring.mountain(mapOf(0 to 0,1 to 3,2 to 7),1,RaspassPolicy(2))) }
    @Test fun invalid() { assertFailsWith<IllegalArgumentException> { RaspassScoring.mountain(mapOf(0 to 1,1 to 2,2 to 3),1,RaspassPolicy()) } }
}
