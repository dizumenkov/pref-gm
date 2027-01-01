package com.dizumenkov.prefgm.scoring
import com.dizumenkov.prefgm.model.*
import kotlin.test.*

class TalonPremiumTest {
    private fun sp(rank:Rank)=Card(Suit.SPADES,rank)
    @Test fun combinations() {
        assertEquals(3,SochiScoring.talonPremiumUnits(listOf(sp(Rank.ACE),Card(Suit.HEARTS,Rank.ACE))))
        assertEquals(2,SochiScoring.talonPremiumUnits(listOf(sp(Rank.KING),sp(Rank.ACE))))
        assertEquals(1,SochiScoring.talonPremiumUnits(listOf(sp(Rank.KING),sp(Rank.QUEEN))))
        assertEquals(1,SochiScoring.talonPremiumUnits(listOf(sp(Rank.ACE),sp(Rank.SEVEN))))
        assertEquals(0,SochiScoring.talonPremiumUnits(listOf(sp(Rank.KING),Card(Suit.HEARTS,Rank.QUEEN))))
    }
}
