package com.dizumenkov.prefgm.engine

enum class DefenseChoice { WHIST, PASS, HALF_WHIST }
data class DefenseState(val declarer: Int, val defenders: List<Int>, val choices: Map<Int, DefenseChoice> = emptyMap()) {
    init { require(defenders.size == 2 && defenders.distinct().size == 2 && declarer !in defenders && choices.keys.all { it in defenders }) }
    val turn: Int? get() = defenders.firstOrNull { it !in choices }
    val complete: Boolean get() = turn == null
    val bothWhist: Boolean get() = complete && choices.values.all { it == DefenseChoice.WHIST }
    fun choose(player: Int, choice: DefenseChoice): DefenseState {
        require(player == turn)
        return copy(choices = choices + (player to choice))
    }
}
