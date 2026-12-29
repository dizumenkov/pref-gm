package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.random.Random

object Lookahead {
    /** Only public history, own hand, and public seat order are accepted. */
    fun choose(hand:List<Card>, trick:List<PlayedCard>, history:List<List<PlayedCard>>,
        order:List<Int>, player:Int, contract:Contract?, declarer:Int?, misere:Boolean,
        settings:BotSettings, random:Random=Random.Default):Card? {
        val trump=if(misere)null else contract?.strain?.trump
        val legal=TrickRules.legalCards(hand,trick,trump)
        if(legal.size<=1)return legal.firstOrNull()
        if(settings.difficulty==Difficulty.EASY || settings.analysisDepth==0)return null
        if(order.size!=3 || order.distinct().size!=3 || player !in order)return null
        val public=history.flatten()+trick
        val seen=public.map{it.card}.toSet()+hand
        val unknown=Suit.entries.flatMap{s->Rank.entries.map{Card(s,it)}}.filter{it !in seen}
        val other=order.filter{it!=player}
        val sizes=other.associateWith{id->10-public.count{it.playerId==id}}
        if(sizes.values.any{it<0} || sizes.values.sum()+2!=unknown.size)return null
        val voids=mutableSetOf<Pair<Int,Suit>>()
        for(t in history+listOf(trick)) if(t.isNotEmpty()) {
            val lead=t.first().card.suit
            for(p in t.drop(1)) if(p.card.suit!=lead) {
                voids.add(p.playerId to lead)
                if(trump!=null && p.card.suit!=trump)voids.add(p.playerId to trump)
            }
        }
        val samples=if(settings.difficulty==Difficulty.HARD) 8+settings.analysisDepth*40/100 else 4+settings.analysisDepth*12/100
        val horizon=if(settings.difficulty==Difficulty.HARD) 2+settings.analysisDepth*4/100 else 1+settings.analysisDepth*2/100
        val totals=legal.associateWith{0.0}.toMutableMap()
        val squares=legal.associateWith{0.0}.toMutableMap()
        var accepted=0
        fun next(id:Int)=order[(order.indexOf(id)+1)%3]
        fun reward(winner:Int):Double = when {
            misere -> if(declarer==player) {if(winner==player)-1.0 else 0.0} else {if(winner==declarer)1.0 else 0.0}
            contract==null -> if(winner==player)-1.0 else 0.0
            player==declarer -> if(winner==player)1.0 else 0.0
            else -> if(winner!=declarer)1.0 else 0.0
        }
        repeat(samples*12) {
            if(accepted>=samples)return@repeat
            val shuffled=unknown.shuffled(random)
            val first=shuffled.take(sizes.getValue(other[0]))
            val second=shuffled.drop(first.size).take(sizes.getValue(other[1]))
            if(first.any{(other[0] to it.suit) in voids} || second.any{(other[1] to it.suit) in voids})return@repeat
            val world=mapOf(player to hand,other[0] to first,other[1] to second)
            accepted++
            for(candidate in legal) {
                val hands=world.mapValues{it.value.toMutableList()}
                var current=trick.toMutableList()
                var actor=player
                var completed=0
                var score=0.0
                var discount=1.0
                while(completed<horizon) {
                    val h=hands.getValue(actor)
                    if(h.isEmpty())break
                    val available=TrickRules.legalCards(h,current,trump)
                    val card=if(actor==player && completed==0 && current.size==trick.size) candidate
                    else {
                        val avoid=if(misere) actor==declarer else contract==null
                        val lead=current.firstOrNull()?.card?.suit
                        fun power(c:Card)=when{c.suit==trump->20+c.rank.ordinal;c.suit==lead->10+c.rank.ordinal;else->-1}
                        val high=current.maxByOrNull{power(it.card)}
                        if(avoid) {
                            val under=available.filter{high!=null && power(it)<power(high.card)}
                            if(under.isNotEmpty())under.maxBy{it.rank.ordinal} else available.minBy{it.rank.ordinal}
                        } else if(misere) available.minBy{it.rank.ordinal}
                        else {
                            val partner=high!=null && actor!=declarer && high.playerId!=declarer
                            val winning=available.filter{high==null || power(it)>power(high.card)}
                            if(partner)available.minBy{it.rank.ordinal}
                            else if(winning.isNotEmpty())winning.maxBy{it.rank.ordinal} else available.minBy{it.rank.ordinal}
                        }
                    }
                    h.remove(card);current.add(PlayedCard(actor,card))
                    if(current.size==3) {
                        val winner=TrickRules.winner(current,trump)
                        val value=reward(winner)
                        score+=discount*value
                        
                        discount*=.88;completed++;current=mutableListOf();actor=winner
                    } else actor=next(actor)
                }
                totals[candidate]=totals.getValue(candidate)+score
                squares[candidate]=squares.getValue(candidate)+score*score
            }
        }
        if(accepted==0)return null
        return legal.maxBy {
            val mean=totals.getValue(it)/accepted
            val spread=kotlin.math.sqrt((squares.getValue(it)/accepted-mean*mean).coerceAtLeast(0.0))
            mean+(settings.riskLevel-50)/100.0*spread
        }
    }
}
