package com.dizumenkov.prefgm.scoring

enum class RaspassProgression { CONSTANT, ARITHMETIC, GEOMETRIC }
data class RaspassPolicy(val initial: Int = 1, val progression: RaspassProgression = RaspassProgression.CONSTANT,
                         val maximum: Int = 100) {
    init { require(initial in 1..maximum && maximum <= Int.MAX_VALUE / 10) }
    fun price(consecutive: Int): Int {
        require(consecutive >= 1)
        return when(progression) {
            RaspassProgression.CONSTANT -> initial
            RaspassProgression.ARITHMETIC -> (initial.toLong() * consecutive).coerceAtMost(maximum.toLong()).toInt()
            RaspassProgression.GEOMETRIC -> {
                var value = initial.toLong()
                var remaining = consecutive - 1
                while (remaining > 0 && value < maximum) { value = (value * 2).coerceAtMost(maximum.toLong()); remaining-- }
                value.toInt()
            }
        }
    }
}
object RaspassScoring {
    /** Explicit mountain-only profile, not a complete variant-specific settlement. */
    fun mountain(tricks: Map<Int, Int>, consecutive: Int, policy: RaspassPolicy): Map<Int, Int> {
        require(tricks.keys == setOf(0,1,2) && tricks.values.all { it in 0..10 } && tricks.values.sum() == 10)
        val price = policy.price(consecutive)
        return tricks.mapValues { it.value * price }
    }
}
