package com.dizumenkov.prefgm.scoring

import com.dizumenkov.prefgm.model.Contract

enum class WhistDistribution { GREEDY, GENTLEMAN, GREEDY_INCOMPLETE, GREEDY_NONE }
object SingleWhistScoring {
    /** Provisional explicit policy: compensation is a total per undertrick.
     * Gentleman distribution splits the total on declarer failure only.
     * Odd remainder goes to the active whister.
     */
    fun played(contract: Contract, declarer: Int, whister: Int, tricks: Map<Int, Int>,
               responsibility: WhistResponsibility, distribution: WhistDistribution,
               compensationPerUndertrick: Int, legacyTen:Boolean=false): TwoWhistDelta {
        require(tricks.size == 3 && declarer in tricks && whister in tricks && declarer != whister)
        require(tricks.values.all { it in 0..10 } && tricks.values.sum() == 10)
        require(compensationPerUndertrick in 0..100)
        val passer = tricks.keys.single { it != declarer && it != whister }
        val tariff = SochiScoring.tariff(contract,legacyTen)
        val taken = tricks.getValue(declarer)
        val under = (contract.tricks - taken).coerceAtLeast(0)
        val defense = 10 - taken
        val total = defense * tariff.value + under * compensationPerUndertrick
        val passive = if (under > 0 && distribution == WhistDistribution.GENTLEMAN) total / 2 else 0
        val rate = if (responsibility == WhistResponsibility.FULL) tariff.value else tariff.value / 2
        val penalty = (tariff.defenseMinimum - defense).coerceAtLeast(0) * rate
        return TwoWhistDelta(SochiScoring.ordinary(contract,taken),
            mapOf(whister to DefenderDelta(total-passive,penalty), passer to DefenderDelta(passive,0)))
    }
    fun playedWithIndividualCompensation(contract:Contract,declarer:Int,whister:Int,tricks:Map<Int,Int>,
        responsibility:WhistResponsibility,distribution:WhistDistribution,compensationPerUndertrick:Int,legacyTen:Boolean=false):TwoWhistDelta {
        val base=played(contract,declarer,whister,tricks,responsibility,distribution,0,legacyTen)
        val under=(contract.tricks-tricks.getValue(declarer)).coerceAtLeast(0)
        val compensation=Math.multiplyExact(under,compensationPerUndertrick)
        return base.copy(defenders=base.defenders.mapValues{(id,delta)->
            val extra=when(distribution){WhistDistribution.GREEDY_NONE->0;WhistDistribution.GREEDY_INCOMPLETE->if(id==whister) compensation else 0;else->compensation}
            delta.copy(whists=Math.addExact(delta.whists,extra))
        })
    }
    fun bothPass(contract: Contract, defenders: List<Int>): TwoWhistDelta {
        require(defenders.size == 2 && defenders.distinct().size == 2)
        return TwoWhistDelta(DeclarerDelta(pulya=SochiScoring.tariff(contract).value),
            defenders.associateWith { DefenderDelta(0,0) })
    }
    /** Only six/seven contracts in this baseline. Caller must validate auction and return-whist rights. */
    fun halfWhist(contract: Contract, halfWhister: Int, passer: Int): TwoWhistDelta {
        require(halfWhister != passer && contract.tricks in 6..7)
        val tariff = SochiScoring.tariff(contract)
        return TwoWhistDelta(DeclarerDelta(pulya=tariff.value),
            mapOf(halfWhister to DefenderDelta(tariff.defenseMinimum / 2 * tariff.value,0),
                  passer to DefenderDelta(0,0)))
    }
}
