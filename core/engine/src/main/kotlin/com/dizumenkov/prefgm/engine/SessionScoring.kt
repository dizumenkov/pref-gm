package com.dizumenkov.prefgm.engine

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*

enum class RaspassExit(val cap:Int) {
    SIMPLE(6), DIFFICULT(7), HARD(8);
    fun minimum(series:Int):Int = (6+series.coerceAtLeast(0).coerceAtMost(2)).coerceAtMost(cap)
}
data class RaspassExitPolicy(val level:RaspassExit=RaspassExit.SIMPLE,val requireMade:Boolean=false,
    val requireWhist:Boolean=false,val misereExits:Boolean=true) {
    fun advance(series:Int,result:RoundResult):Int = when(result) {
        is RoundResult.Raspass -> series+1
        is RoundResult.Misere -> if(misereExits && (!requireMade || result.result.misereMade==true)) 0 else series
        is RoundResult.Ordinary -> if((!requireMade || result.result.made) && (!requireWhist || !result.result.conceded)) 0 else series
    }
    fun series(results:List<RoundResult>):Int = results.fold(0,::advance)
}
enum class HighWhistRule { SECOND, BOTH_FULL }

/** Explicit versioned scoring and house conventions. */
data class SessionScorePolicy(val responsibility: WhistResponsibility = WhistResponsibility.FULL, val distribution: WhistDistribution = WhistDistribution.GREEDY, val raspass: RaspassPolicy = RaspassPolicy(), val experimentalClosure: Boolean = false, val finishAtLimit:Boolean = experimentalClosure, val rulesRevision:Int=1, val raspassExit:RaspassExitPolicy=RaspassExitPolicy(), val highWhist:HighWhistRule=HighWhistRule.SECOND)

object SessionScoring {
    fun isFinished(settings:GameSettings,board:ScoreBoard?,policy:SessionScorePolicy):Boolean =
        board!=null && policy.finishAtLimit && (if(policy.rulesRevision>=2 && settings.variant==GameVariant.LENINGRAD) board.players.sumOf{it.pulya.toLong()}>=settings.pulyaLimit.toLong()*settings.playerCount else PoolClosure.complete(board,settings.pulyaLimit))

    fun settle(settings:GameSettings,board:ScoreBoard,policy:SessionScorePolicy):SettlementResult =
        Settlement.calculate(board,poolWeight=if(policy.rulesRevision>=2 && settings.variant==GameVariant.LENINGRAD)20 else 10)

    fun preview(settings: GameSettings, results: List<RoundResult>, policy: SessionScorePolicy = SessionScorePolicy()): ScoreBoard? {
        if(settings.variant == GameVariant.ROSTOV && policy.rulesRevision<2) return null
        var board=ScoreBoard((0 until settings.playerCount).map { PlayerScore(it) })
        var consecutive=0
        for(result in results) {
            consecutive=policy.raspassExit.advance(consecutive,result)
            board=append(settings,board,result,consecutive,policy)
        }
        return board
    }

    fun append(settings:GameSettings,board:ScoreBoard,result:RoundResult,consecutive:Int,policy:SessionScorePolicy):ScoreBoard {
            require(settings.variant!=GameVariant.ROSTOV || policy.rulesRevision>=2)
            val multiplier=if(settings.variant==GameVariant.LENINGRAD)2 else 1
            val changes=mutableMapOf<Int,PlayerScore>()
            fun change(id:Int,pool:Int=0,mountain:Int=0,against:Int?=null,whists:Int=0) {
                val old=changes[id] ?: board.players.single { it.playerId==id }
                val directed=if(against!=null && whists!=0) old.whists+(against to Math.addExact(old.whists[against] ?: 0,Math.multiplyExact(whists,multiplier))) else old.whists
                changes[id]=old.copy(pulya=Math.addExact(old.pulya,pool),mountain=Math.addExact(old.mountain,Math.multiplyExact(mountain,multiplier)),whists=directed)
            }
            when(result) {
                is RoundResult.Raspass -> {
                    val tricks=result.result.tricks
                    if(policy.rulesRevision>=2 && settings.variant==GameVariant.ROSTOV) {
                        val min=tricks.values.min()
                        val winners=tricks.filterValues{it==min}.keys.sorted()
                        for((id,n) in tricks) if(id !in winners) {
                            val total=Math.multiplyExact(n,5)
                            winners.forEachIndexed{i,winner->change(winner,against=id,whists=total/winners.size+if(i<total%winners.size)1 else 0)}
                        }
                        for((id,n) in tricks) if(n==0)change(id,pool=1)
                    } else {
                        RaspassScoring.mountain(tricks,consecutive,policy.raspass).forEach { (id,n)->change(id,mountain=n) }
                        if(policy.rulesRevision>=2) for((id,n) in tricks)if(n==0)change(id,pool=Math.multiplyExact(policy.raspass.price(consecutive),multiplier))
                    }
                }
                is RoundResult.Misere -> {
                    val id=requireNotNull(result.result.declarer)
                    val delta=SochiScoring.misere(result.result.tricks.getValue(id))
                    change(id,delta.pulya,delta.mountain)
                }
                is RoundResult.Ordinary -> {
                    val d=result.result
                    val defenders=d.defenseChoices.keys.toList()
                    val tariff=SochiScoring.tariff(d.contract,legacyTen=policy.rulesRevision<3)
                    val compensation=if(settings.variant==GameVariant.ROSTOV)10 else tariff.value
                    val half=d.defenseChoices.entries.singleOrNull { it.value==DefenseChoice.HALF_WHIST }?.key
                    val whister=d.defenseChoices.entries.singleOrNull { it.value==DefenseChoice.WHIST }?.key
                    val delta=when {
                        d.conceded && half!=null -> SingleWhistScoring.halfWhist(d.contract,half,defenders.single{it!=half})
                        d.conceded -> SingleWhistScoring.bothPass(d.contract,defenders)
                        whister!=null -> if(policy.rulesRevision>=2) SingleWhistScoring.playedWithIndividualCompensation(d.contract,d.declarer,whister,d.tricks,policy.responsibility,policy.distribution,compensation,legacyTen=policy.rulesRevision<3) else SingleWhistScoring.played(d.contract,d.declarer,whister,d.tricks,policy.responsibility,policy.distribution,tariff.value,legacyTen=true)
                        else -> DefenseScoring.calculate(d.contract,d.declarer,d.tricks,policy.responsibility,
                            defenders.mapIndexed { i,id -> id to (tariff.defenseMinimum/2+if(i==(if(policy.rulesRevision>=2)1 else 0)) tariff.defenseMinimum%2 else 0) }.toMap(),compensation,legacyTen=policy.rulesRevision<3,bothFull=policy.rulesRevision>=3 && policy.highWhist==HighWhistRule.BOTH_FULL && d.contract.tricks in 8..9)
                    }
                    change(d.declarer,delta.declarer.pulya,delta.declarer.mountain)
                    delta.defenders.forEach { (id,v)->change(id,mountain=v.mountain,against=d.declarer,whists=v.whists) }

                }
            }
            val next=ScoreBoard(board.players.map { changes[it.playerId] ?: it },board.dealNumber+1)
            return if(policy.experimentalClosure && (policy.rulesRevision<2 || settings.variant!=GameVariant.LENINGRAD)) PoolClosure.apply(next,settings.pulyaLimit,10*multiplier,largestFirst=policy.rulesRevision>=2) else next
    }
}
