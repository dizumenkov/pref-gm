package com.dizumenkov.prefgm.rules
import com.dizumenkov.prefgm.model.*
import kotlin.test.*
class DefensePolicyTest {
    @Test fun onlySixSpades() {
        for (c in Contract.all()) {
            assertFalse(DefensePolicy.mandatoryClosedWhist(c,false))
            assertEquals(c == Contract(6,Strain.SPADES),DefensePolicy.mandatoryClosedWhist(c,true))
        }
    }
}
