package com.dizumenkov.prefgm.engine

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*

enum class LowTrickMode { MISERE, RASPASS }
data class LowTrickResult(val mode: LowTrickMode, val declarer: Int?, val tricks: Map<Int, Int>) {
    val misereMade: Boolean? get() = if (mode == LowTrickMode.MISERE) tricks.getValue(requireNotNull(declarer)) == 0 else null
}

/** Explicit lead policy: talon suit constraints are supplied by the selected rules profile. */
enum class RaspassLeadPolicy { WINNER_LEADS, FIRST_TWO_TALON_SUITS }

class LowTrickPlay private constructor(
    val mode: LowTrickMode, val declarer: Int?, val order: List<Int>,
    val hands: Map<Int, List<Card>>, val turn: Int,
    val trick: List<PlayedCard>, val tricks: Map<Int, Int>,
    val completed: Int, private val forcedSuits: List<Suit>
) {
    val complete get() = completed == 10
    fun legalCards(): List<Card> {
        if (complete) return emptyList()
        val hand = hands.getValue(turn)
        val forced = forcedSuits.getOrNull(completed)
        if (forced != null) return hand.filter { it.suit == forced }.ifEmpty { hand.toList() }
        return TrickRules.legalCards(hand, trick, null)
    }
    fun play(player: Int, card: Card): LowTrickPlay {
        require(!complete && player == turn && card in legalCards())
        val remaining = hands + (player to hands.getValue(player).filterNot { it == card })
        val current = trick + PlayedCard(player, card)
        if (current.size < 3) return LowTrickPlay(mode, declarer, order, remaining,
            order[(order.indexOf(player)+1)%3], current, tricks, completed, forcedSuits)
        val forced = forcedSuits.getOrNull(completed)
        val winner = if (forced == null) TrickRules.winner(current, null) else {
            val eligible = current.filter { it.card.suit == forced }
            if (eligible.isEmpty()) TrickRules.winner(current, null) else eligible.maxBy { it.card.rank.ordinal }.playerId
        }
        return LowTrickPlay(mode, declarer, order, remaining, winner, emptyList(),
            tricks + (winner to (tricks.getValue(winner)+1)), completed+1, forcedSuits)
    }
    fun result(): LowTrickResult {
        check(complete)
        return LowTrickResult(mode, declarer, tricks.toMap())
    }
    companion object {
        private fun start(mode: LowTrickMode, declarer: Int?, hands: Map<Int,List<Card>>, forced: List<Suit>): LowTrickPlay {
            require(hands.size == 3 && hands.values.all { it.size == 10 } && hands.values.flatten().distinct().size == 30)
            val order = hands.keys.toList()
            return LowTrickPlay(mode, declarer, order, hands.mapValues { it.value.toList() }, order.first(), emptyList(), order.associateWith { 0 }, 0, forced)
        }
        fun misere(deal: Deal, declarer: Int, discard: List<Card>): LowTrickPlay {
            val twelve = deal.hands.getValue(declarer) + deal.talon
            require(twelve.size == 12 && twelve.distinct().size == 12)
            require(discard.size == 2 && discard.distinct().size == 2 && twelve.containsAll(discard))
            return start(LowTrickMode.MISERE, declarer, deal.hands + (declarer to twelve.filterNot { it in discard }), emptyList())
        }
        fun raspass(deal: Deal, policy: RaspassLeadPolicy): LowTrickPlay {
            // Only the common winner-leads profile is enabled until talon rules are approved.
            require(policy == RaspassLeadPolicy.WINNER_LEADS) { "Talon lead rules not approved yet" }
            return start(LowTrickMode.RASPASS, null, deal.hands, emptyList())
        }
    }
}
