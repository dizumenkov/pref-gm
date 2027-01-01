package com.dizumenkov.prefgm.scoring

import com.dizumenkov.prefgm.model.ScoreBoard
import java.math.BigInteger

/** Exact rational amount in whist units; rounding belongs to a separate policy. */
data class ExactAmount(val numerator: Long, val denominator: Int) {
    init { require(denominator > 0) }
    fun decimal(): Double = numerator.toDouble() / denominator
}
data class SettlementResult(val balances: Map<Int, ExactAmount>)

object Settlement {
    /**
     * Linear settlement: one pool point offsets one mountain point by default.
     * Explicit coefficients permit other agreed valuation profiles.
     * Directed whists are claims of the recording player against the target.
     * No automatic pool closure, aid, or rounding is performed here.
     */
    fun calculate(board: ScoreBoard, poolWeight: Int = 10, mountainWeight: Int = 10): SettlementResult {
        require(poolWeight > 0 && mountainWeight > 0)
        val players = board.players
        val n = players.size
        val ids = players.map { it.playerId }.toSet()
        require(n == 3 && ids == setOf(0,1,2) && board.dealNumber >= 0)
        require(players.all { p -> p.pulya >= 0 && p.mountain >= 0 &&
            p.whists.all { (target, value) -> target in ids && target != p.playerId && value >= 0 } })
        val net = players.associate { p -> p.playerId to
            (BigInteger.valueOf(p.pulya.toLong()) * BigInteger.valueOf(poolWeight.toLong()) -
             BigInteger.valueOf(p.mountain.toLong()) * BigInteger.valueOf(mountainWeight.toLong())) }
        val total = net.values.fold(BigInteger.ZERO, BigInteger::add)
        val count = BigInteger.valueOf(n.toLong())
        val balances = players.associate { p ->
            val outgoing = p.whists.values.sumOf { it.toLong() }
            val incoming = players.sumOf { it.whists[p.playerId]?.toLong() ?: 0L }
            val numerator = net.getValue(p.playerId) * count - total +
                BigInteger.valueOf(outgoing - incoming) * count
            p.playerId to ExactAmount(numerator.longValueExact(), n)
        }
        check(balances.values.fold(BigInteger.ZERO) { sum, v -> sum + BigInteger.valueOf(v.numerator) } == BigInteger.ZERO)
        return SettlementResult(balances)
    }
}
