package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*

enum class HintReason { FORCED, DISCARD, UNDERPLAY, FORCED_TRICK, LEAD_RISK, FOLLOW_RISK }
data class RaspassHint(val card: Card, val reason: HintReason)

object RaspassAdvisor {
    fun advise(hand: List<Card>, trick: List<PlayedCard>, history: List<List<PlayedCard>>): RaspassHint {
        val legal = TrickRules.legalCards(hand,trick,null)
        val card = RaspassBot.choose(hand,trick,history,Difficulty.HARD)
        val lead = trick.firstOrNull()?.card?.suit
        val high = trick.filter { it.card.suit == lead }.maxOfOrNull { it.card.rank.ordinal }
        val reason = when {
            legal.size == 1 -> HintReason.FORCED
            lead == null -> HintReason.LEAD_RISK
            card.suit != lead -> HintReason.DISCARD
            card.rank.ordinal < requireNotNull(high) -> HintReason.UNDERPLAY
            trick.size == 2 -> HintReason.FORCED_TRICK
            else -> HintReason.FOLLOW_RISK
        }
        return RaspassHint(card,reason)
    }
}
