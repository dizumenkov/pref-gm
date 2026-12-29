package com.dizumenkov.prefgm.ai
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.test.*

class RaspassBotTest {
    private val low=Card(Suit.SPADES,Rank.SEVEN)
    private val high=Card(Suit.SPADES,Rank.KING)
    private val off=Card(Suit.HEARTS,Rank.ACE)
    @Test fun followsSuitAtEveryLevel() {
        val trick=listOf(PlayedCard(1,Card(Suit.SPADES,Rank.TEN)))
        for(level in Difficulty.entries) repeat(30) {
            assertTrue(RaspassBot.choose(listOf(low,high,off),trick,emptyList(),level) in listOf(low,high))
        }
    }
    @Test fun avoidsWinningWhenPossible() {
        val trick=listOf(PlayedCard(1,Card(Suit.SPADES,Rank.TEN)))
        for(level in listOf(Difficulty.MEDIUM,Difficulty.HARD))
            assertEquals(low,RaspassBot.choose(listOf(low,high),trick,emptyList(),level))
    }
    @Test fun forcedCard() {
        for(level in Difficulty.entries) assertEquals(off,RaspassBot.choose(listOf(off),emptyList(),emptyList(),level))
    }
}
