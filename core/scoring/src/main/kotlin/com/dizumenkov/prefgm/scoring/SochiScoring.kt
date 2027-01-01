package com.dizumenkov.prefgm.scoring

import com.dizumenkov.prefgm.model.*

data class ContractTariff(val value: Int, val defenseMinimum: Int)
data class DeclarerDelta(val pulya: Int = 0, val mountain: Int = 0)

/** Baseline tariff; defense settlement and pool closure are separate policies. */
object SochiScoring {
    fun tariff(contract: Contract,legacyTen:Boolean=false): ContractTariff = ContractTariff(
        (contract.tricks - 5) * 2,
        when (contract.tricks) { 6 -> 4; 7 -> 2; 10 -> if(legacyTen) 1 else 0; else -> 1 }
    )
    fun ordinary(contract: Contract, taken: Int): DeclarerDelta {
        require(taken in 0..10)
        val value = tariff(contract).value
        return if (taken >= contract.tricks) DeclarerDelta(pulya = value)
        else DeclarerDelta(mountain = (contract.tricks - taken) * value)
    }
    fun misere(taken: Int): DeclarerDelta {
        require(taken in 0..10)
        return if (taken == 0) DeclarerDelta(pulya = 10)
        else DeclarerDelta(mountain = taken * 10)
    }
}
