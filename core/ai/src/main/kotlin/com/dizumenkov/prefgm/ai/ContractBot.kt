package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.random.Random

object ContractBot {
    fun strength(hand:List<Card>, strain:Strain):Double {
        val honors=Suit.entries.sumOf { suit ->
            val cards=hand.filter{it.suit==suit}
            val ranks=cards.map{it.rank}
            (if(Rank.ACE in ranks)1.0 else 0.0)+(if(Rank.KING in ranks)if(cards.size>=2)0.65 else 0.25 else 0.0)+(if(Rank.QUEEN in ranks && cards.size>=3)0.3 else 0.0)
        }
        if(strain==Strain.NO_TRUMP) {
            val estimate=Suit.entries.sumOf { suit ->
                val ranks=hand.filter{it.suit==suit}.map{it.rank.ordinal}.toSet()
                val top=Rank.ACE.ordinal
                val run=(top downTo 0).takeWhile{it in ranks}.size
                val length=ranks.size
                val missingHigher=(top downTo (ranks.minOrNull() ?: top)).count{it !in ranks}
                val develop=(length-run).coerceAtLeast(0)*when {
                    length==8 -> 1.0
                    length>=6 && missingHigher<=2 -> 0.85
                    length>=5 && run>=2 -> 0.75
                    length>=4 && missingHigher<=2 -> 0.55
                    else -> 0.15
                }
                run+develop
            }
            return estimate.coerceIn(0.0,10.0)
        }
        val trumpCards=hand.filter{it.suit==strain.trump}
        val trumps=trumpCards.size
        val trumpHonors=trumpCards.sumOf{when(it.rank){Rank.ACE->1.0;Rank.KING->if(trumps>=2)0.65 else 0.25;Rank.QUEEN->if(trumps>=3)0.3 else 0.0;else->0.0}}
        val topTrumps=(Rank.ACE.ordinal downTo 0).takeWhile{rank->trumpCards.any{it.rank.ordinal==rank}}.size
        val trumpStrength=maxOf(topTrumps.toDouble(),(trumps*0.60+(trumps-3).coerceAtLeast(0)*0.32+trumpHonors*0.25).coerceAtMost(trumps.toDouble()))
        return (honors-trumpHonors+trumpStrength).coerceIn(0.0,10.0)
    }
    fun bid(hand:List<Card>, contracts:List<Contract>, difficulty:Difficulty,risk:Int=50):Contract? {
        val margin=when(difficulty){Difficulty.EASY->1.0;Difficulty.MEDIUM->0.5;Difficulty.HARD->0.2}
        return contracts.filter { strength(hand,it.strain)>=it.tricks-margin-(risk-50)/100.0 }.minOrNull()
    }
    data class AuctionAdvice(val contract:Contract?=null,val misere:Boolean=false)
    fun auction(hand:List<Card>, contracts:List<Contract>, misereAllowed:Boolean, settings:BotSettings, random:Random=Random.Default):AuctionAdvice {
        if(settings.difficulty==Difficulty.EASY || settings.analysisDepth==0)
            return AuctionAdvice(bid(hand,contracts,settings.difficulty,settings.riskLevel))
        val unknown=Suit.entries.flatMap{s->Rank.entries.map{Card(s,it)}}.filter{it !in hand}
        val trials=4+settings.analysisDepth/10
        val strains=contracts.map{it.strain}.distinct()
        val estimates=strains.associateWith{mutableListOf<Double>()}
        var safeMisere=0
        repeat(trials) {
            val twelve=hand+unknown.shuffled(random).take(2)
            val remainingHands=twelve.indices.flatMap{i->(i+1 until twelve.size).map{j->twelve.filterIndexed{k,_->k!=i && k!=j}}}
            for(strain in strains) estimates.getValue(strain).add(remainingHands.maxOf{strength(it,strain)})
            if(misereAllowed && remainingHands.minOf{misereDanger(it)}<=2.0)safeMisere++
        }
        val threshold=0.72-(settings.riskLevel-50)*0.004
        val selected=contracts.filter{c->estimates.getValue(c.strain).count{it>=c.tricks}.toDouble()/trials>=threshold}.minOrNull()
        val misere=misereAllowed && safeMisere.toDouble()/trials>=maxOf(0.8,threshold) && (selected==null || selected.tricks<=7)
        return if(misere)AuctionAdvice(misere=true) else AuctionAdvice(selected)
    }
    private fun misereDanger(cards:List<Card>):Double=Suit.entries.sumOf { suit ->
        val ranks=cards.filter{it.suit==suit}.map{it.rank.ordinal}.sorted()
        ranks.mapIndexed{i,v->(v-i).coerceAtLeast(0).toDouble()}.sum()
    }
    fun preferOpen(hand:List<Card>,contract:Contract,risk:Int):Boolean {
        val norm=when(contract.tricks){6->4;7->2;else->1}
        val strength=defenseStrength(hand,contract)
        val threshold=norm/2.0+0.55+(50-risk.coerceIn(0,100))/100.0
        return strength<threshold
    }
    fun defenseStrength(hand:List<Card>,contract:Contract):Double = strength(hand,contract.strain)
    fun discard(hand:List<Card>, contract:Contract?, misere:Boolean):List<Card> =
        hand.sortedBy { c ->
            if(misere) -c.rank.ordinal.toDouble()
            else c.rank.ordinal.toDouble()+if(c.suit==contract?.strain?.trump) 10.0 else 0.0
        }.take(2)
    data class Order(val contract:Contract?,val discard:List<Card>)
    fun order(hand:List<Card>, minimum:Contract?, misere:Boolean, settings:BotSettings):Order {
        require(hand.size==12)
        if(settings.difficulty==Difficulty.EASY) return Order(minimum,discard(hand,minimum,misere))
        val pairs=hand.indices.flatMap{i->(i+1 until hand.size).map{j->listOf(hand[i],hand[j])}}
        if(misere) {
            return Order(null,pairs.minBy{misereDanger(hand-it.toSet())})
        }
        val base=requireNotNull(minimum)
        val contracts=Contract.all().filter{it>=base}
        var best=Order(base,discard(hand,base,false))
        var score=Double.NEGATIVE_INFINITY
        for(pair in pairs) {
            val remaining=hand-pair.toSet()
            for(c in contracts) {
                val expected=strength(remaining,c.strain)
                if(c!=base && expected<c.tricks+(50-settings.riskLevel)/100.0)continue
                val tariff=(c.tricks-5)*2.0
                val slack=expected-c.tricks
                val success=(0.5+slack/3.0).coerceIn(0.0,1.0)
                val value=tariff*(success-(1-success)*maxOf(1.0,-slack)) + slack*.1
                if(value>score){score=value;best=Order(c,pair)}
            }
        }
        return best
    }
    fun choose(hand:List<Card>, trick:List<PlayedCard>, history:List<List<PlayedCard>>,
               contract:Contract?, declarer:Int?, player:Int, difficulty:Difficulty,
               misere:Boolean=false, random:Random=Random.Default):Card {
        val legal=TrickRules.legalCards(hand,trick,contract?.strain?.trump)
        require(legal.isNotEmpty())
        if(difficulty==Difficulty.EASY) return legal.random(random)
        if(contract==null && (!misere || player==declarer))
            return RaspassBot.choose(hand,trick,history,difficulty,random)
        val trump=contract?.strain?.trump
        val lead=trick.firstOrNull()?.card?.suit
        fun power(c:Card)=when { c.suit==trump->20+c.rank.ordinal; c.suit==lead->10+c.rank.ordinal; else->-1 }
        val high=trick.maxByOrNull { power(it.card) }
        val partnerWinning=high!=null && declarer!=null && player!=declarer && high.playerId!=declarer
        val winners=legal.filter { high==null || power(it)>power(high.card) }
        val seen=(history.flatten()+trick).map { it.card }.toSet()+hand
        fun outstandingHigher(c:Card)=Rank.entries.count { it.ordinal>c.rank.ordinal && Card(c.suit,it) !in seen }
        if(misere && declarer!=null && player!=declarer) {
            // Defenders cooperate to force the declarer to take a trick.
            if(high?.playerId==declarer) {
                val under=legal.filter { power(it)<power(high.card) }
                if(under.isNotEmpty()) return under.maxBy { it.rank.ordinal }
            }
            if(lead==null) return legal.minBy { it.rank.ordinal }
            return legal.minBy { power(it) }
        }
        if(partnerWinning) {
            val under=legal.filter { power(it)<power(requireNotNull(high).card) }
            if(under.isNotEmpty()) return under.minBy { it.rank.ordinal }
        }
        if(trick.isNotEmpty() && winners.isNotEmpty()) return if(trick.size==2) winners.minBy { power(it) } else winners.maxBy { power(it) }
        if(trick.isNotEmpty() && legal.all{power(it)<0}) return legal.minBy{it.rank.ordinal}
        if(trick.isNotEmpty()) return legal.minBy { power(it) }
        return if(difficulty==Difficulty.HARD) legal.minWith(compareBy({outstandingHigher(it)},{-it.rank.ordinal})) else legal.maxBy { it.rank.ordinal }
    }
}
