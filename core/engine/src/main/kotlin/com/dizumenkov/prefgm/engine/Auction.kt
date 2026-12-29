package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.Contract

sealed interface AuctionAction {
    data object Pass : AuctionAction
    data class Bid(val contract: Contract) : AuctionAction
}
sealed interface AuctionOutcome {
    data object Raspass : AuctionOutcome
    data class Winner(val playerId: Int, val contract: Contract) : AuctionOutcome
}
data class AuctionState private constructor(
    val order: List<Int>,
    val turn: Int,
    val passed: Set<Int> = emptySet(),
    val highest: Contract? = null,
    val leader: Int? = null,
    val outcome: AuctionOutcome? = null
) {
    companion object {
        fun start(order: List<Int>): AuctionState {
            require(order.size == 3 && order.distinct().size == 3)
            return AuctionState(order.toList(), order.first())
        }
    }
    fun legalActions(): List<AuctionAction> {
        if (outcome != null) return emptyList()
        val bids = Contract.all().filter { highest == null || it > highest ||
            (it == highest && order.indexOf(turn) < order.indexOf(requireNotNull(leader))) }
        return listOf(AuctionAction.Pass) + bids.map { AuctionAction.Bid(it) }
    }
    fun apply(player: Int, action: AuctionAction): AuctionState {
        require(outcome == null && player == turn && action in legalActions())
        val nextPassed = if (action == AuctionAction.Pass) passed + player else passed
        val nextHighest = if (action is AuctionAction.Bid) action.contract else highest
        val nextLeader = if (action is AuctionAction.Bid) player else leader
        val remaining = order.filterNot { it in nextPassed }
        val result = when {
            remaining.isEmpty() -> AuctionOutcome.Raspass
            remaining.size == 1 && nextLeader == remaining.single() -> AuctionOutcome.Winner(nextLeader, requireNotNull(nextHighest))
            else -> null
        }
        val nextTurn = if (result != null) player else (1..order.size)
            .map { order[(order.indexOf(player) + it) % order.size] }
            .first { it !in nextPassed && it != nextLeader }
        return copy(turn = nextTurn, passed = nextPassed, highest = nextHighest, leader = nextLeader, outcome = result)
    }
}
