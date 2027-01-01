package com.dizumenkov.prefgm.scoring

import com.dizumenkov.prefgm.model.Contract

enum class WhistResponsibility { FULL, HALF }
data class DefenderDelta(val whists: Int, val mountain: Int)
data class TwoWhistDelta(val declarer: DeclarerDelta, val defenders: Map<Int, DefenderDelta>)

/** Explicit provisional two-whist policy; no implicit choice of house rules. */
object DefenseScoring {
    fun calculate(contract: Contract, declarer: Int, tricks: Map<Int, Int>,
                  responsibility: WhistResponsibility,
                  obligations: Map<Int, Int>,
                  compensationPerUndertrick: Int,legacyTen:Boolean=false,bothFull:Boolean=false): TwoWhistDelta {
        require(tricks.size == 3 && declarer in tricks && tricks.values.all { it in 0..10 } && tricks.values.sum() == 10)
        val defenders = tricks.keys - declarer
        val tariff = SochiScoring.tariff(contract,legacyTen)
        require(obligations.keys == defenders && obligations.values.all { it in 0..10 } &&
            obligations.values.sum() == tariff.defenseMinimum)
        require(compensationPerUndertrick in 0..100)
        val taken = tricks.getValue(declarer)
        val under = (contract.tricks - taken).coerceAtLeast(0)
        val totalDefense = 10 - taken
        val penaltyRate = if (responsibility == WhistResponsibility.FULL) tariff.value else tariff.value / 2
        val deltas = defenders.associateWith { id ->
            val won = tricks.getValue(id)
            val shortage = if (bothFull && totalDefense<tariff.defenseMinimum) tariff.defenseMinimum else if (totalDefense >= tariff.defenseMinimum) 0 else
                (obligations.getValue(id) - won).coerceAtLeast(0)
            DefenderDelta(won * tariff.value + under * compensationPerUndertrick, shortage * penaltyRate)
        }
        return TwoWhistDelta(SochiScoring.ordinary(contract, taken), deltas)
    }
}
