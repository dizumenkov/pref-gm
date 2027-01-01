package com.dizumenkov.prefgm.ai

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.*
import kotlin.random.Random
import kotlin.test.*

class EndgameTest {
    @Test fun hardEndgameMatchesIndependentMinimax() {
        val order=listOf(0,1,2)
        val contract=Contract(7,Strain.SPADES)
        val trump=contract.strain.trump
        val deck=Suit.entries.flatMap{s->Rank.entries.map{Card(s,it)}}
        val bot=BotSettings("Advisor",Difficulty.HARD,50,100)
        var checked=0
        for(seed in 0..11) {
            val shuffled=deck.shuffled(Random(seed))
            var hands=order.associateWith{shuffled.subList(it*10,it*10+10).toList()}
            val history=mutableListOf<List<PlayedCard>>()
            var turn=0
            repeat(8) {
                val t=mutableListOf<PlayedCard>()
                repeat(3) {
                    val card=TrickRules.legalCards(hands.getValue(turn),t,trump).first()
                    hands=hands+(turn to (hands.getValue(turn)-card))
                    t.add(PlayedCard(turn,card))
                    turn=(turn+1)%3
                }
                history.add(t.toList());turn=TrickRules.winner(t,trump)
            }
            fun solve(h:Map<Int,List<Card>>,trick:List<PlayedCard>,actor:Int):Int {
                if(h.values.all{it.isEmpty()})return 0
                val values=TrickRules.legalCards(h.getValue(actor),trick,trump).map{card->
                    val left=h+(actor to (h.getValue(actor)-card))
                    val next=trick+PlayedCard(actor,card)
                    if(next.size==3) {
                        val winner=TrickRules.winner(next,trump)
                        (if(winner==0)1 else 0)+solve(left,emptyList(),winner)
                    } else solve(left,next,(actor+1)%3)
                }
                return if(actor==0)values.max() else values.min()
            }
            val actor=turn
            val legal=hands.getValue(actor)
            val values=legal.associateWith{card->solve(hands+(actor to (legal-card)),listOf(PlayedCard(actor,card)),(actor+1)%3)}
            val chosen=Lookahead.choose(legal,emptyList(),history,order,actor,contract,0,false,bot,Random(seed),knownHands=hands,knownDead=shuffled.takeLast(2),budgetMillis=0)
            assertNotNull(chosen)
            assertEquals(if(actor==0)values.values.max() else values.values.min(),values[chosen])
            checked++
        }
        assertEquals(12,checked)
    }
}
