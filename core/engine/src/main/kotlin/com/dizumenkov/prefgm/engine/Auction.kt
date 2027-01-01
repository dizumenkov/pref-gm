package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.Contract

sealed interface AuctionAction {
    data object Pass : AuctionAction
    data object Misere : AuctionAction
    data class Bid(val contract: Contract) : AuctionAction
}
sealed interface AuctionOutcome {
    data object Raspass : AuctionOutcome
    data class MisereWinner(val playerId: Int) : AuctionOutcome
    data class Winner(val playerId: Int, val contract: Contract) : AuctionOutcome
}
data class AuctionState private constructor(
    val order: List<Int>,
    val turn: Int,
    val passed: Set<Int> = emptySet(),
    val highest: Contract? = null,
    val leader: Int? = null,
    val outcome: AuctionOutcome? = null,
    val misereOverbiddable: Boolean = true,
    val misereHighest: Boolean = false,
    val bidders: Set<Int> = emptySet(),
    val misereBidders: Set<Int> = emptySet(),
    val minimumLevel: Int = 6
) {
    companion object {
        fun start(order: List<Int>, misereOverbiddable: Boolean = true, minimumLevel:Int=6): AuctionState {
            require(order.size == 3 && order.distinct().size == 3 && minimumLevel in 6..8)
            return AuctionState(order.toList(), order.first(), misereOverbiddable = misereOverbiddable, minimumLevel=minimumLevel)
        }
    }
    fun legalActions(): List<AuctionAction> {
        if (outcome != null) return emptyList()
        if(turn in misereBidders) return listOf(AuctionAction.Pass)
        val bids = Contract.all().filter { it.tricks>=minimumLevel }.filter { if (misereHighest) misereOverbiddable && it.tricks >= 9 else highest == null || it > highest ||
            (it == highest && order.indexOf(turn) < order.indexOf(requireNotNull(leader))) }
        val misere = if (turn !in bidders && !misereHighest && (highest?.tricks ?: 0) <= 8) listOf(AuctionAction.Misere) else emptyList()
        return listOf(AuctionAction.Pass) + bids.map { AuctionAction.Bid(it) } + misere
    }
    fun apply(player: Int, action: AuctionAction): AuctionState {
        require(outcome == null && player == turn && action in legalActions())
        val nextPassed = if (action == AuctionAction.Pass) passed + player else passed
        val nextMisere = when(action) { AuctionAction.Misere -> true; is AuctionAction.Bid -> false; else -> misereHighest }
        val nextHighest = when(action) { is AuctionAction.Bid -> action.contract; AuctionAction.Misere -> null; else -> highest }
        val nextLeader = if (action != AuctionAction.Pass) player else leader
        val remaining = order.filterNot { it in nextPassed }
        val result = when {
            remaining.isEmpty() -> AuctionOutcome.Raspass
            remaining.size == 1 && nextLeader == remaining.single() -> if (nextMisere) AuctionOutcome.MisereWinner(nextLeader) else AuctionOutcome.Winner(nextLeader, requireNotNull(nextHighest))
            else -> null
        }
        val nextTurn = if (result != null) player else (1..order.size)
            .map { order[(order.indexOf(player) + it) % order.size] }
            .first { it !in nextPassed && it != nextLeader }
        return copy(turn = nextTurn, passed = nextPassed, highest = nextHighest, leader = nextLeader, outcome = result, misereHighest = nextMisere, bidders = if (action == AuctionAction.Pass) bidders else bidders + player, misereBidders = if(action==AuctionAction.Misere) misereBidders+player else misereBidders)
    }
}
