package com.dizumenkov.prefgm.engine

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*

enum class RaspassExit(val cap:Int) {
    SIMPLE(6), DIFFICULT(7), HARD(8);
    fun minimum(series:Int):Int = (6+series.coerceAtLeast(0).coerceAtMost(2)).coerceAtMost(cap)
}
data class RaspassExitPolicy(val level:RaspassExit=RaspassExit.SIMPLE,val requireMade:Boolean=false,
    val requireWhist:Boolean=false,val misereExits:Boolean=true,val zeroExits:Boolean=false) {
    fun advance(series:Int,result:RoundResult):Int = when(result) {
        is RoundResult.Raspass -> if(zeroExits && result.result.tricks.values.any{it==0}) 0 else series+1
        is RoundResult.Misere -> if(misereExits && (!requireMade || result.result.misereMade==true)) 0 else series
        is RoundResult.Ordinary -> if(!result.result.withdrawn && (!requireMade || result.result.made) && (!requireWhist || !result.result.conceded)) 0 else series
    }
    fun series(results:List<RoundResult>):Int = results.fold(0,::advance)
    fun priceIndex(results:List<RoundResult>):Int = if(results.lastOrNull() is RoundResult.Raspass) series(results.dropLast(1))+1 else 0
}
enum class HighWhistRule { SECOND, BOTH_FULL }

/** Explicit versioned scoring and house conventions. */
data class SessionScorePolicy(val responsibility: WhistResponsibility = WhistResponsibility.FULL, val distribution: WhistDistribution = WhistDistribution.GREEDY, val raspass: RaspassPolicy = RaspassPolicy(), val experimentalClosure: Boolean = false, val finishAtLimit:Boolean = experimentalClosure, val rulesRevision:Int=1, val raspassExit:RaspassExitPolicy=RaspassExitPolicy(), val highWhist:HighWhistRule=HighWhistRule.SECOND, val tenCheck:Boolean=false, val keepRaspassDealer:Boolean=false, val talonPremium:Boolean=false, val allowWithdraw:Boolean=false, val firstMoveClosed:Boolean=false, val returnHighWhist:Boolean=false) {
    init { require(rulesRevision in 1..4) }
    val tenNeedsWhist:Boolean get()=rulesRevision<3 || (rulesRevision>=4 && !tenCheck)
    fun newController(settings:GameSettings,dealer:Int,results:List<RoundResult>):GameController =
        GameController(settings.playerCount,dealer,misereOverbiddable=settings.misereOverbiddable,stalingrad=settings.stalingrad,
            raspassTalon=settings.raspassTalon,minimumLevel=raspassExit.level.minimum(raspassExit.series(results)),
            tenCheck=tenCheck,allowWithdraw=allowWithdraw,talonPremium=talonPremium,firstMoveClosed=firstMoveClosed,returnHighWhist=returnHighWhist)
    fun dealerAfter(dealer:Int,result:RoundResult):Int = if(keepRaspassDealer && result is RoundResult.Raspass) dealer else Dealer.nextDealer(dealer,3)
}

object SessionScoring {
    fun validate(result:RoundResult,policy:SessionScorePolicy) {
        val seats=setOf(0,1,2)
        fun full(tricks:Map<Int,Int>) { require(tricks.keys==seats && tricks.values.all{it in 0..10} && tricks.values.sum()==10) }
        when(result) {
            is RoundResult.Raspass -> { require(result.result.mode==LowTrickMode.RASPASS && result.result.declarer==null);full(result.result.tricks) }
            is RoundResult.Misere -> { require(result.result.mode==LowTrickMode.MISERE && result.result.declarer in seats);full(result.result.tricks) }
            is RoundResult.Ordinary -> {
                val d=result.result
                require(d.declarer in seats && d.talonPremiumUnits in 0..3 && (policy.talonPremium || d.talonPremiumUnits==0))
                if(d.withdrawn) require(policy.allowWithdraw && !d.conceded && d.tricks.isEmpty() && d.defenseChoices.isEmpty() && d.talonPremiumUnits==0)
                else {
                    require(d.defenseChoices.keys==seats-d.declarer)
                    val choices=d.defenseChoices.values
                    if(d.conceded) {
                        require(d.tricks.isEmpty() && DefenseChoice.WHIST !in choices && choices.count{it==DefenseChoice.HALF_WHIST}<=1)
                        if(DefenseChoice.HALF_WHIST in choices) require(d.contract.tricks in 6..7)
                        require(!(policy.tenCheck && d.contract.tricks==10))
                    } else {
                        full(d.tricks)
                        require(DefenseChoice.WHIST in choices && DefenseChoice.HALF_WHIST !in choices)
                        if(policy.tenCheck && d.contract.tricks==10)require(choices.all{it==DefenseChoice.WHIST})
                    }
                }
            }
        }
    }
    fun isFinished(settings:GameSettings,board:ScoreBoard?,policy:SessionScorePolicy):Boolean =
        board!=null && policy.finishAtLimit && (if(policy.rulesRevision>=2 && settings.variant==GameVariant.LENINGRAD) board.players.sumOf{it.pulya.toLong()}>=settings.pulyaLimit.toLong()*settings.playerCount else PoolClosure.complete(board,settings.pulyaLimit))

    fun settle(settings:GameSettings,board:ScoreBoard,policy:SessionScorePolicy):SettlementResult =
        Settlement.calculate(board,poolWeight=if(policy.rulesRevision>=2 && settings.variant==GameVariant.LENINGRAD)20 else 10)

    fun preview(settings: GameSettings, results: List<RoundResult>, policy: SessionScorePolicy = SessionScorePolicy()): ScoreBoard? {
        if(settings.variant == GameVariant.ROSTOV && policy.rulesRevision<2) return null
        var board=ScoreBoard((0 until settings.playerCount).map { PlayerScore(it) })
        var consecutive=0
        for(result in results) {
            board=append(settings,board,result,if(result is RoundResult.Raspass) consecutive+1 else 0,policy)
            consecutive=policy.raspassExit.advance(consecutive,result)
        }
        return board
    }

    fun append(settings:GameSettings,board:ScoreBoard,result:RoundResult,consecutive:Int,policy:SessionScorePolicy):ScoreBoard {
            require(settings.variant!=GameVariant.ROSTOV || policy.rulesRevision>=2)
            validate(result,policy)
            require(board.players.map{it.playerId}.toSet()==setOf(0,1,2) && board.players.size==3)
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
                        if(policy.rulesRevision>=2) for((id,n) in tricks)if(n==0)change(id,pool=Math.multiplyExact(policy.raspass.price(consecutive),if(policy.rulesRevision>=4)1 else multiplier))
                    }
                }
                is RoundResult.Misere -> {
                    val id=requireNotNull(result.result.declarer)
                    val delta=SochiScoring.misere(result.result.tricks.getValue(id))
                    change(id,delta.pulya,delta.mountain)
                }
                is RoundResult.Ordinary -> {
                    val d=result.result
                    if(d.withdrawn) {
                        require(policy.allowWithdraw && d.tricks.isEmpty() && d.defenseChoices.isEmpty() && !d.conceded)
                        change(d.declarer,mountain=3*SochiScoring.tariff(d.contract).value)
                    } else {
                    val defenders=if(policy.rulesRevision>=4)(1..2).map{(d.declarer+it)%3} else d.defenseChoices.keys.toList()
                    val tariff=SochiScoring.tariff(d.contract,legacyTen=policy.tenNeedsWhist)
                    val compensation=if(settings.variant==GameVariant.ROSTOV)10 else tariff.value
                    val half=d.defenseChoices.entries.singleOrNull { it.value==DefenseChoice.HALF_WHIST }?.key
                    val whister=d.defenseChoices.entries.singleOrNull { it.value==DefenseChoice.WHIST }?.key
                    val delta=when {
                        d.conceded && half!=null -> SingleWhistScoring.halfWhist(d.contract,half,defenders.single{it!=half})
                        d.conceded -> SingleWhistScoring.bothPass(d.contract,defenders)
                        whister!=null -> if(policy.rulesRevision>=2) SingleWhistScoring.playedWithIndividualCompensation(d.contract,d.declarer,whister,d.tricks,policy.responsibility,policy.distribution,compensation,legacyTen=policy.tenNeedsWhist) else SingleWhistScoring.played(d.contract,d.declarer,whister,d.tricks,policy.responsibility,policy.distribution,tariff.value,legacyTen=true)
                        else -> DefenseScoring.calculate(d.contract,d.declarer,d.tricks,policy.responsibility,
                            defenders.mapIndexed { i,id -> id to (tariff.defenseMinimum/2+if(i==(if(policy.rulesRevision>=2)1 else 0)) tariff.defenseMinimum%2 else 0) }.toMap(),compensation,legacyTen=policy.tenNeedsWhist,bothFull=policy.rulesRevision>=3 && policy.highWhist==HighWhistRule.BOTH_FULL && d.contract.tricks in 8..9)
                    }
                    change(d.declarer,delta.declarer.pulya,delta.declarer.mountain)
                    delta.defenders.forEach { (id,v)->change(id,mountain=v.mountain,against=d.declarer,whists=v.whists) }
                    if(policy.talonPremium && d.talonPremiumUnits>0) {
                        val recipients=defenders.filter{d.defenseChoices[it]==DefenseChoice.WHIST || d.defenseChoices[it]==DefenseChoice.HALF_WHIST}
                        val total=10*d.talonPremiumUnits
                        recipients.forEachIndexed { i,id -> change(id,against=d.declarer,whists=total/recipients.size+if(i<total%recipients.size)1 else 0) }
                    }
                    }

                }
            }
            val next=ScoreBoard(board.players.map { changes[it.playerId] ?: it },board.dealNumber+1)
            return if(policy.experimentalClosure && (policy.rulesRevision<2 || settings.variant!=GameVariant.LENINGRAD)) PoolClosure.apply(next,settings.pulyaLimit,10*multiplier,largestFirst=policy.rulesRevision>=2) else next
    }
}
