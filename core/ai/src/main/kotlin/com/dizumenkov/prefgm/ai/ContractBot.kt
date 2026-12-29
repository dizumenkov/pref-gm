package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.random.Random

object ContractBot {
    fun strength(hand:List<Card>, strain:Strain):Double {
        val honors=hand.sumOf { when(it.rank) { Rank.ACE->1.0; Rank.KING->0.65; Rank.QUEEN->0.3; else->0.0 } }
        val trumps=hand.count { it.suit==strain.trump }
        return honors+trumps*0.55+(trumps-3).coerceAtLeast(0)*0.35
    }
    fun bid(hand:List<Card>, contracts:List<Contract>, difficulty:Difficulty):Contract? {
        val margin=when(difficulty){Difficulty.EASY->1.0;Difficulty.MEDIUM->0.5;Difficulty.HARD->0.2}
        return contracts.filter { strength(hand,it.strain)>=it.tricks-margin }.minOrNull()
    }
    fun discard(hand:List<Card>, contract:Contract?, misere:Boolean):List<Card> =
        hand.sortedBy { c ->
            if(misere) -c.rank.ordinal.toDouble()
            else c.rank.ordinal.toDouble()+if(c.suit==contract?.strain?.trump) 10.0 else 0.0
        }.take(2)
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
