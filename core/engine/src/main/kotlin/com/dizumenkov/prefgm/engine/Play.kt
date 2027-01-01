package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*

data class DealResult(val declarer: Int, val contract: Contract, val tricks: Map<Int, Int>, val defenseChoices: Map<Int,DefenseChoice> = emptyMap(), val conceded: Boolean = false, val withdrawn:Boolean=false, val talonPremiumUnits:Int=0) {
    val made: Boolean get() = !withdrawn && (conceded || tricks.getValue(declarer) >= contract.tricks)
}
class PlayState private constructor(
    val order: List<Int>,
    val declarer: Int,
    val contract: Contract,
    val hands: Map<Int, List<Card>>,
    val turn: Int,
    val trick: List<PlayedCard>,
    val tricks: Map<Int, Int>,
    val completedTricks: List<List<PlayedCard>>
) {
    val complete: Boolean get() = completedTricks.size == 10
    fun legalCards(): List<Card> = if (complete) emptyList() else TrickRules.legalCards(hands.getValue(turn), trick, contract.strain.trump)
    fun play(player: Int, card: Card): PlayState {
        require(!complete && player == turn && card in legalCards())
        val newHands = hands + (player to hands.getValue(player).filterNot { it == card })
        val current = trick + PlayedCard(player, card)
        if (current.size == 3) {
            val winner = TrickRules.winner(current, contract.strain.trump)
            return PlayState(order, declarer, contract, newHands, winner, emptyList(),
                tricks + (winner to (tricks.getValue(winner) + 1)), completedTricks + listOf(current))
        }
        return PlayState(order, declarer, contract, newHands, order[(order.indexOf(player) + 1) % 3], current, tricks, completedTricks)
    }
    fun result(): DealResult {
        check(complete)
        return DealResult(declarer, contract, tricks.toMap())
    }
    companion object {
        fun start(deal: Deal, ordered: OrderedHand, defense: DefenseState): PlayState {
            val order = deal.hands.keys.toList()
            require(order.size == 3 && ordered.playerId in order)
            require(defense.declarer == ordered.playerId && defense.defenders.toSet() == order.filterNot { it == ordered.playerId }.toSet())
            require(defense.complete && DefenseChoice.WHIST in defense.choices.values)
            val original = deal.hands.getValue(ordered.playerId) + deal.talon
            require(ordered.cards.size == 10 && ordered.discard.size == 2 &&
                (ordered.cards + ordered.discard).size == (ordered.cards + ordered.discard).distinct().size &&
                (ordered.cards + ordered.discard).toSet() == original.toSet())
            val hands = deal.hands.mapValues { (id, cards) -> if (id == ordered.playerId) ordered.cards.toList() else cards.toList() }
            require(hands.values.all { it.size == 10 } && hands.values.flatten().distinct().size == 30)
            return PlayState(order, ordered.playerId, ordered.contract, hands, order.first(), emptyList(), order.associateWith { 0 }, emptyList())
        }
    }
}
