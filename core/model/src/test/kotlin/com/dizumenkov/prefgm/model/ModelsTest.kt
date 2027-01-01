package com.dizumenkov.prefgm.model
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
class ModelsTest {
    @Test fun deckHas32UniqueCards() {
        assertEquals(32, Suit.entries.flatMap { s -> Rank.entries.map { Card(s, it) } }.toSet().size)
    }
    @Test fun invalidPlayerCountRejected() {
        assertFailsWith<IllegalArgumentException> { GameSettings(GameVariant.SOCHI, 2, 10, emptyList()) }
        assertFailsWith<IllegalArgumentException> { GameSettings(GameVariant.SOCHI, 4, 10, List(3){BotSettings("Bot",Difficulty.MEDIUM)}) }
    }
}
