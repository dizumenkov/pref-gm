package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*
import kotlin.test.*

class ConventionTest {
    private val raspass=RoundResult.Raspass(LowTrickResult(LowTrickMode.RASPASS,null,mapOf(0 to 0,1 to 4,2 to 6)))
    private val c=Contract(6,Strain.SPADES)
    private fun game(taken:Int)=RoundResult.Ordinary(DealResult(0,c,mapOf(0 to taken,1 to 10-taken,2 to 0),mapOf(1 to DefenseChoice.WHIST,2 to DefenseChoice.PASS)))
    private val accepted=RoundResult.Ordinary(DealResult(0,c,emptyMap(),mapOf(1 to DefenseChoice.PASS,2 to DefenseChoice.PASS),true))
    private val misere=RoundResult.Misere(LowTrickResult(LowTrickMode.MISERE,0,mapOf(0 to 0,1 to 4,2 to 6)))
    private fun settings(v:GameVariant)=GameSettings(v,3,10,List(2){BotSettings("Bot",Difficulty.MEDIUM)})
    @Test fun minimumAuctionLevels() {
        assertEquals(listOf(6,6,6,6), (0..3).map{RaspassExit.SIMPLE.minimum(it)})
        assertEquals(listOf(6,7,7,7), (0..3).map{RaspassExit.DIFFICULT.minimum(it)})
        assertEquals(listOf(6,7,8,8), (0..3).map{RaspassExit.HARD.minimum(it)})
        val auction=AuctionState.start(listOf(0,1,2),minimumLevel=8)
        assertTrue(auction.legalActions().filterIsInstance<AuctionAction.Bid>().all{it.contract.tricks>=8})
        assertFailsWith<IllegalArgumentException>{auction.apply(0,AuctionAction.Bid(c))}
        val g=GameController(3,2,minimumLevel=7)
        assertEquals(7,g.observe(0).legalAuctionActions.filterIsInstance<AuctionAction.Bid>().minOf{it.contract.tricks})
    }
    @Test fun exitConditionsAndPrice() {
        val exit=RaspassExitPolicy(RaspassExit.HARD,true,true,false)
        val history=listOf(raspass,game(5),accepted,misere,raspass)
        assertEquals(2,exit.series(history))
        assertEquals(0,exit.series(history+game(6)))
        val policy=SessionScorePolicy(raspass=RaspassPolicy(1,RaspassProgression.ARITHMETIC,3),rulesRevision=3,raspassExit=exit)
        val board=SessionScoring.preview(settings(GameVariant.SOCHI),history,policy)!!
        assertEquals(12,board.players[1].mountain)
        assertEquals(18,board.players[2].mountain)
    }
    @Test fun tenContractNoDefensePenalty() {
        val result=RoundResult.Ordinary(DealResult(0,Contract(10,Strain.SPADES),mapOf(0 to 10,1 to 0,2 to 0),mapOf(1 to DefenseChoice.WHIST,2 to DefenseChoice.WHIST)))
        val b=SessionScoring.preview(settings(GameVariant.SOCHI),listOf(result),SessionScorePolicy(rulesRevision=3))!!
        assertEquals(10,b.players[0].pulya)
        assertEquals(0,b.players[1].mountain)
        assertEquals(0,b.players[2].mountain)
        val old=SessionScoring.preview(settings(GameVariant.SOCHI),listOf(result),SessionScorePolicy(rulesRevision=2))!!
        assertEquals(10,old.players[2].mountain)
    }
    @Test fun variantReferenceExample() {
        val expected=mapOf(GameVariant.SOCHI to listOf(2,12,2),GameVariant.LENINGRAD to listOf(4,24,4),GameVariant.ROSTOV to listOf(2,20,10))
        for((variant,v) in expected) {
            val b=SessionScoring.preview(settings(variant),listOf(game(5)),SessionScorePolicy(rulesRevision=3))!!
            assertEquals(v[0],b.players[0].mountain)
            assertEquals(v[1],b.players[1].whists[0])
            assertEquals(v[2],b.players[2].whists[0])
            assertEquals(0L,SessionScoring.settle(settings(variant),b,SessionScorePolicy(rulesRevision=3)).balances.values.sumOf{it.numerator})
        }
    }
}
