package com.dizumenkov.prefgm.scoring

import com.dizumenkov.prefgm.model.Contract

/** Provisional configurable recording convention, not a certified rules profile.
 * Apply once to baseline deltas, never to an accumulated scoreboard.
 */
data class LeningradWeights(val mountain: Int = 2, val whists: Int = 2) {
    init { require(mountain > 0 && whists > 0) }
}
class LeningradScoring(private val weights: LeningradWeights = LeningradWeights()) {
    fun declarer(delta: DeclarerDelta): DeclarerDelta =
        delta.copy(mountain = Math.multiplyExact(delta.mountain, weights.mountain))
    fun ordinary(contract: Contract, taken: Int): DeclarerDelta =
        declarer(SochiScoring.ordinary(contract, taken))
    fun misere(taken: Int): DeclarerDelta = declarer(SochiScoring.misere(taken))
    fun defense(delta: TwoWhistDelta): TwoWhistDelta =
        TwoWhistDelta(declarer(delta.declarer), delta.defenders.mapValues { (_, d) ->
            DefenderDelta(Math.multiplyExact(d.whists, weights.whists),
                Math.multiplyExact(d.mountain, weights.mountain))
        })
    fun raspass(tricks: Map<Int, Int>, consecutive: Int, policy: RaspassPolicy): Map<Int, Int> =
        RaspassScoring.mountain(tricks, consecutive, policy).mapValues {
            Math.multiplyExact(it.value, weights.mountain)
        }
}
