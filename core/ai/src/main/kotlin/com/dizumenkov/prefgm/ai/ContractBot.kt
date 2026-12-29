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
        val trumps=hand.count { it.suit==strain.trump }
        return honors+trumps*0.55+(trumps-3).coerceAtLeast(0)*0.35
    }
    fun bid(hand:List<Card>, contracts:List<Contract>, difficulty:Difficulty,risk:Int=50):Contract? {
        val margin=when(difficulty){Difficulty.EASY->1.0;Difficulty.MEDIUM->0.5;Difficulty.HARD->0.2}
        return contracts.filter { strength(hand,it.strain)>=it.tricks-margin-(risk-50)/100.0 }.minOrNull()
    }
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
            fun danger(cards:List<Card>):Double=Suit.entries.sumOf { suit ->
                val ranks=cards.filter{it.suit==suit}.map{it.rank.ordinal}.sorted()
                ranks.mapIndexed{i,v->(v-i).coerceAtLeast(0).toDouble()}.sum()
            }
            return Order(null,pairs.minBy{danger(hand-it.toSet())})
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
                val value=expected-c.tricks+(c.tricks-base.tricks)*.35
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
        if(trick.isNotEmpty()) return legal.minBy { power(it) }
        return if(difficulty==Difficulty.HARD) legal.minWith(compareBy({outstandingHigher(it)},{-it.rank.ordinal})) else legal.maxBy { it.rank.ordinal }
    }
}
