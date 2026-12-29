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
    val completed: Int, private val forcedTalon: List<Card>, private val talonDealer:Int?, val lastWinner:Int?=null
) {
    val complete get() = completed == 10
    val currentTalon:Card? get()=forcedTalon.getOrNull(completed)
    val revealedTalon:List<Card> get()=forcedTalon.take((completed+1).coerceAtMost(forcedTalon.size))
    fun legalCards(): List<Card> {
        if (complete) return emptyList()
        val hand = hands.getValue(turn)
        val forced = currentTalon?.suit
        if (forced != null) return hand.filter { it.suit == forced }.ifEmpty { hand.toList() }
        return TrickRules.legalCards(hand, trick, null)
    }
    fun play(player: Int, card: Card): LowTrickPlay {
        require(!complete && player == turn && card in legalCards())
        val remaining = hands + (player to hands.getValue(player).filterNot { it == card })
        val current = trick + PlayedCard(player, card)
        if (current.size < 3) return LowTrickPlay(mode, declarer, order, remaining,
            order[(order.indexOf(player)+1)%3], current, tricks, completed, forcedTalon,talonDealer,lastWinner)
        val forced = currentTalon?.suit
        val winner = if (forced == null) TrickRules.winner(current, null) else {
            val eligible = current.filter { it.card.suit == forced }
            val best=eligible.maxByOrNull{it.card.rank.ordinal}
            if(talonDealer!=null && (best==null || requireNotNull(currentTalon).rank>best.card.rank))talonDealer
            else best?.playerId ?: TrickRules.winner(current,null)
        }
        val next=if(completed<forcedTalon.size)order.first() else winner
        return LowTrickPlay(mode, declarer, order, remaining, next, emptyList(),
            tricks + (winner to (tricks.getValue(winner)+1)), completed+1, forcedTalon,talonDealer,winner)
    }
    fun result(): LowTrickResult {
        check(complete)
        return LowTrickResult(mode, declarer, tricks.toMap())
    }
    companion object {
        private fun start(mode: LowTrickMode, declarer: Int?, hands: Map<Int,List<Card>>, forced: List<Card>, talonDealer:Int?=null): LowTrickPlay {
            require(hands.size == 3 && hands.values.all { it.size == 10 } && hands.values.flatten().distinct().size == 30)
            val order = hands.keys.toList()
            return LowTrickPlay(mode, declarer, order, hands.mapValues { it.value.toList() }, order.first(), emptyList(), (order+listOfNotNull(talonDealer)).associateWith { 0 }, 0, forced,talonDealer)
        }
        fun misere(deal: Deal, declarer: Int, discard: List<Card>): LowTrickPlay {
            val twelve = deal.hands.getValue(declarer) + deal.talon
            require(twelve.size == 12 && twelve.distinct().size == 12)
            require(discard.size == 2 && discard.distinct().size == 2 && twelve.containsAll(discard))
            return start(LowTrickMode.MISERE, declarer, deal.hands + (declarer to twelve.filterNot { it in discard }), emptyList())
        }
        fun raspass(deal: Deal, policy: RaspassLeadPolicy): LowTrickPlay {
            val forced=if(policy==RaspassLeadPolicy.FIRST_TWO_TALON_SUITS)deal.talon else emptyList()
            return start(LowTrickMode.RASPASS, null, deal.hands, forced,if(forced.isNotEmpty() && deal.dealer !in deal.hands)deal.dealer else null)
        }
    }
}
