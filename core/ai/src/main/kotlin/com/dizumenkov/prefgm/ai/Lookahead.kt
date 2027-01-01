package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.random.Random

object Lookahead {
    /** Only public history, own hand, and public seat order are accepted. */
    fun choose(hand:List<Card>, trick:List<PlayedCard>, history:List<List<PlayedCard>>,
        order:List<Int>, player:Int, contract:Contract?, declarer:Int?, misere:Boolean,
        settings:BotSettings, random:Random=Random.Default,
        knownHands:Map<Int,List<Card>> = emptyMap(), knownDead:List<Card> = emptyList(),
        knownTalon:List<Card> = emptyList(), forcedHistory:List<Suit> = emptyList(), budgetMillis:Long=if(settings.difficulty==Difficulty.HARD)1500L else 500L):Card? {
        val start=System.nanoTime()
        val trump=if(misere)null else contract?.strain?.trump
        val forced=forcedHistory.getOrNull(history.size)
        val legal=if(forced!=null) hand.filter{it.suit==forced}.ifEmpty{hand} else TrickRules.legalCards(hand,trick,trump)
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
        for((index,t) in (history+listOf(trick)).withIndex()) if(t.isNotEmpty()) {
            val lead=forcedHistory.getOrNull(index) ?: t.first().card.suit
            for(p in if(index<forcedHistory.size)t else t.drop(1)) if(p.card.suit!=lead) {
                voids.add(p.playerId to lead)
                if(trump!=null && p.card.suit!=trump)voids.add(p.playerId to trump)
            }
        }
        val fixed=other.associateWith{knownHands[it].orEmpty()}
        val fixedCards=fixed.values.flatten()+knownDead
        if(fixedCards.distinct().size!=fixedCards.size || fixedCards.any{it !in unknown})return null
        val free=unknown.filter{it !in fixedCards}
        val limits=intArrayOf(sizes.getValue(other[0])-fixed.getValue(other[0]).size,
            sizes.getValue(other[1])-fixed.getValue(other[1]).size,2-knownDead.size)
        if(limits.any{it<0} || limits.sum()!=free.size)return null
        fun allowed(card:Card,slot:Int):Boolean {
            if(slot==2)return true
            val id=other[slot]
            return (id to card.suit) !in voids && (card !in knownTalon || id==declarer)
        }
        if(other.any{id->fixed.getValue(id).any{(id to it.suit) in voids || (it in knownTalon && id!=declarer)}})return null
        val memo=mutableMapOf<List<Int>,Long>()
        fun ways(index:Int,a:Int,b:Int,c:Int):Long {
            if(index==free.size)return if(a==0&&b==0&&c==0)1L else 0L
            val key=listOf(index,a,b,c)
            return memo.getOrPut(key) {
                val slots=intArrayOf(a,b,c)
                (0..2).sumOf{slot->
                    if(slots[slot]==0 || !allowed(free[index],slot))0L
                    else {val n=slots.copyOf();n[slot]--;ways(index+1,n[0],n[1],n[2])}
                }
            }
        }
        if(ways(0,limits[0],limits[1],limits[2])==0L)return null
        fun sample():Map<Int,List<Card>> {
            val groups=other.map{fixed.getValue(it).toMutableList()}
            val slots=limits.copyOf()
            for((index,card) in free.withIndex()) {
                val weights=(0..2).map{slot->
                    if(slots[slot]==0 || !allowed(card,slot))0L else {
                        val n=slots.copyOf();n[slot]--;ways(index+1,n[0],n[1],n[2])
                    }
                }
                var pick=random.nextLong(weights.sum())
                var slot=0
                while(pick>=weights[slot]){pick-=weights[slot];slot++}
                slots[slot]--
                if(slot<2)groups[slot].add(card)
            }
            return mapOf(player to hand,other[0] to groups[0],other[1] to groups[1])
        }
        val samples=if(settings.difficulty==Difficulty.HARD) 8+settings.analysisDepth*40/100 else 4+settings.analysisDepth*12/100
        val horizon=if(contract!=null || misere) 10 else if(settings.difficulty==Difficulty.HARD && settings.analysisDepth==100) 10 else if(settings.difficulty==Difficulty.HARD) 2+settings.analysisDepth*4/100 else 1+settings.analysisDepth*2/100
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
        val already=history.count{it.size==3 && TrickRules.winner(it,trump)==declarer}
        // Perfect-information search inside a sampled world only, not access to real hidden hands.
        // Each simulated player optimizes its own goal (partners cooperate on contract/misere).
        fun endgame(world:Map<Int,List<Card>>,candidate:Card):Double {
            val taken=order.associateWith{id->history.count{t->t.size==3 && TrickRules.winner(t,trump)==id}}
            fun utility(id:Int,counts:Map<Int,Int>):Double {
                if(declarer==null)return -counts.getValue(id).toDouble()
                val d=counts.getValue(declarer)
                if(misere)return (if(id==declarer)-1 else 1)*(d.toDouble()+if(d>0)8.0 else -8.0)
                val c=requireNotNull(contract)
                val value=d.toDouble()+if(d>=c.tricks)8.0 else -8.0
                return if(id==declarer)value else -value
            }
            fun search(hands:Map<Int,List<Card>>,current:List<PlayedCard>,actor:Int,counts:Map<Int,Int>,forcedCard:Card?=null):Map<Int,Int> {
                if(hands.values.all{it.isEmpty()})return counts
                val available=if(forcedCard!=null) listOf(forcedCard) else TrickRules.legalCards(hands.getValue(actor),current,trump)
                var best:Map<Int,Int>?=null
                var bestValue=Double.NEGATIVE_INFINITY
                for(card in available) {
                    val remaining=hands+(actor to (hands.getValue(actor)-card))
                    val played=current+PlayedCard(actor,card)
                    val outcome=if(played.size==3) {
                        val winner=TrickRules.winner(played,trump)
                        search(remaining,emptyList(),winner,counts+(winner to counts.getValue(winner)+1))
                    } else search(remaining,played,next(actor),counts)
                    val value=utility(actor,outcome)
                    if(value>bestValue) { bestValue=value;best=outcome }
                }
                return requireNotNull(best)
            }
            return utility(player,search(world,trick,player,taken,candidate))
        }
        for(sampleIndex in 0 until samples) {
            // Finish the whole sample so every candidate sees identical worlds.
            if(sampleIndex>0 && budgetMillis>0 && (System.nanoTime()-start)/1_000_000>=budgetMillis)break
            val world=sample()
            accepted++
            for(candidate in legal) {
                if(settings.difficulty==Difficulty.HARD && hand.size<=3 && history.size>=7 && forced==null) {
                    val score=endgame(world,candidate)
                    totals[candidate]=totals.getValue(candidate)+score
                    squares[candidate]=squares.getValue(candidate)+score*score
                    continue
                }
                val hands=world.mapValues{it.value.toMutableList()}
                var current=trick.toMutableList()
                var actor=player
                var completed=0
                var score=0.0
                var discount=1.0
                var declarerTaken=already
                while(completed<horizon) {
                    val h=hands.getValue(actor)
                    if(h.isEmpty())break
                    val forcedSuit=forcedHistory.getOrNull(history.size+completed)
                    val available=if(forcedSuit!=null)h.filter{it.suit==forcedSuit}.ifEmpty{h} else TrickRules.legalCards(h,current,trump)
                    val card=if(actor==player && completed==0 && current.size==trick.size) candidate
                    else {
                        val avoid=if(misere) actor==declarer else contract==null
                        val lead=forcedSuit ?: current.firstOrNull()?.card?.suit
                        fun power(c:Card)=when{c.suit==trump->20+c.rank.ordinal;c.suit==lead->10+c.rank.ordinal;else->-1}
                        val high=current.filter{power(it.card)>=0}.maxByOrNull{power(it.card)}
                        if(avoid) {
                            val under=available.filter{high!=null && power(it)<power(high.card)}
                            if(under.isNotEmpty())under.maxBy{it.rank.ordinal} else if(current.isNotEmpty() && available.all{power(it)<0})available.maxBy{it.rank.ordinal} else available.minBy{it.rank.ordinal}
                        } else if(misere) {
                            val under=available.filter{high!=null && high.playerId==declarer && power(it)<power(high.card)}
                            if(under.isNotEmpty())under.maxBy{it.rank.ordinal} else available.minBy{it.rank.ordinal}
                        }
                        else {
                            val partner=high!=null && actor!=declarer && high.playerId!=declarer
                            val winning=available.filter{high==null || power(it)>power(high.card)}
                            if(partner)available.minBy{it.rank.ordinal}
                            else if(current.isEmpty()) available.maxWith(compareBy<Card>{c->if(c.suit==trump) 1 else 0}.thenBy{it.rank.ordinal})
                            else if(winning.isNotEmpty()) { if(current.size==2)winning.minBy{power(it)} else winning.maxBy{power(it)} } else available.minBy{it.rank.ordinal}
                        }
                    }
                    h.remove(card);current.add(PlayedCard(actor,card))
                    if(current.size==3) {
                        val winner=if(forcedSuit==null)TrickRules.winner(current,trump) else current.filter{it.card.suit==forcedSuit}.maxByOrNull{it.card.rank.ordinal}?.playerId ?: TrickRules.winner(current,null)
                        if(winner==declarer)declarerTaken++
                        val value=reward(winner)
                        score+=discount*value
                        
                        discount*=.88;completed++;current=mutableListOf();actor=if(forcedSuit!=null) order.first() else winner
                    } else actor=next(actor)
                }
                if(contract!=null) {
                    val made=declarerTaken>=contract.tricks
                    score+=if((player==declarer)==made) 8.0 else -8.0
                } else if(misere) {
                    score+=if((player==declarer)==(declarerTaken==0)) 8.0 else -8.0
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
