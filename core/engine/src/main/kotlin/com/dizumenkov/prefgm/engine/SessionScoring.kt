package com.dizumenkov.prefgm.engine

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*

/** Preview only: explicit baseline policies, no pool closure or variant certification. */
object SessionScoring {
    fun preview(settings: GameSettings, results: List<RoundResult>): ScoreBoard? {
        if(settings.variant != GameVariant.SOCHI) return null
        var board=ScoreBoard((0 until settings.playerCount).map { PlayerScore(it) })
        for(result in results) {
            val changes=mutableMapOf<Int,PlayerScore>()
            fun change(id:Int,pool:Int=0,mountain:Int=0,against:Int?=null,whists:Int=0) {
                val old=changes[id] ?: board.players.single { it.playerId==id }
                val directed=if(against!=null && whists!=0) old.whists+(against to Math.addExact(old.whists[against] ?: 0,whists)) else old.whists
                changes[id]=old.copy(pulya=Math.addExact(old.pulya,pool),mountain=Math.addExact(old.mountain,mountain),whists=directed)
            }
            when(result) {
                is RoundResult.Raspass -> RaspassScoring.mountain(result.result.tricks,1,RaspassPolicy()).forEach { (id,n)->change(id,mountain=n) }
                is RoundResult.Misere -> {
                    val id=requireNotNull(result.result.declarer)
                    val delta=SochiScoring.misere(result.result.tricks.getValue(id))
                    change(id,delta.pulya,delta.mountain)
                }
                is RoundResult.Ordinary -> {
                    val d=result.result
                    val defenders=d.defenseChoices.keys.toList()
                    val tariff=SochiScoring.tariff(d.contract)
                    val half=d.defenseChoices.entries.singleOrNull { it.value==DefenseChoice.HALF_WHIST }?.key
                    val whister=d.defenseChoices.entries.singleOrNull { it.value==DefenseChoice.WHIST }?.key
                    val delta=when {
                        d.conceded && half!=null -> SingleWhistScoring.halfWhist(d.contract,half,defenders.single{it!=half})
                        d.conceded -> SingleWhistScoring.bothPass(d.contract,defenders)
                        whister!=null -> SingleWhistScoring.played(d.contract,d.declarer,whister,d.tricks,WhistResponsibility.FULL,WhistDistribution.GREEDY,tariff.value)
                        else -> DefenseScoring.calculate(d.contract,d.declarer,d.tricks,WhistResponsibility.FULL,
                            defenders.mapIndexed { i,id -> id to (tariff.defenseMinimum/2+if(i==0) tariff.defenseMinimum%2 else 0) }.toMap(),tariff.value)
                    }
                    change(d.declarer,delta.declarer.pulya,delta.declarer.mountain)
                    delta.defenders.forEach { (id,v)->change(id,mountain=v.mountain,against=d.declarer,whists=v.whists) }
                }
            }
            board=ScoreBoard(board.players.map { changes[it.playerId] ?: it },board.dealNumber+1)
        }
        return board
    }
}
