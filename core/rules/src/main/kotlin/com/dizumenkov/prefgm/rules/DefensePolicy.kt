package com.dizumenkov.prefgm.rules
import com.dizumenkov.prefgm.model.*
object DefensePolicy {
    fun mandatoryClosedWhist(contract: Contract, stalingrad: Boolean): Boolean =
        stalingrad && contract.tricks == 6 && contract.strain == Strain.SPADES
}
