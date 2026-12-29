package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*
import kotlin.random.Random
import kotlin.test.*

class AuditRegressionTest {
    private fun settings(variant:GameVariant,n:Int=3)=GameSettings(variant,n,10,List(n-1){BotSettings("Bot",Difficulty.MEDIUM)})
    @Test fun rostovRaspassTie() {
        val result=RoundResult.Raspass(LowTrickResult(LowTrickMode.RASPASS,null,mapOf(0 to 2,1 to 2,2 to 6)))
        val board=SessionScoring.preview(settings(GameVariant.ROSTOV),listOf(result),SessionScorePolicy(rulesRevision=2))!!
        assertEquals(15,board.players[0].whists[2])
        assertEquals(15,board.players[1].whists[2])
        assertEquals(0,board.players.sumOf{it.mountain})
    }
    @Test fun revisedLeningradFinishesAtCombinedLimit() {
        val setting=settings(GameVariant.LENINGRAD)
        val board=ScoreBoard(listOf(PlayerScore(0,8),PlayerScore(1,12),PlayerScore(2,10)))
        val p=SessionScorePolicy(finishAtLimit=true,rulesRevision=2)
        assertTrue(SessionScoring.isFinished(setting,board,p))
        assertFalse(SessionScoring.isFinished(setting,board,p.copy(finishAtLimit=false)))
        assertEquals(-40.0,SessionScoring.settle(setting,board,p).balances.getValue(0).decimal())
    }
    @Test fun finishDependsOnFinishAtLimitNotOnClosure() {
        val setting=settings(GameVariant.SOCHI)
        val full=ScoreBoard(listOf(PlayerScore(0,10),PlayerScore(1,10),PlayerScore(2,10)))
        for(closure in listOf(false,true)) {
            val p=SessionScorePolicy(experimentalClosure=closure,finishAtLimit=true,rulesRevision=2)
            assertTrue(SessionScoring.isFinished(setting,full,p))
            assertFalse(SessionScoring.isFinished(setting,full,p.copy(finishAtLimit=false)))
        }
    }
    @Test fun leningradStaleClosureFlagStillUsesCombinedLimit() {
        val setting=settings(GameVariant.LENINGRAD)
        val uneven=ScoreBoard(listOf(PlayerScore(0,20),PlayerScore(1,10),PlayerScore(2,0)))
        val short=ScoreBoard(listOf(PlayerScore(0,20),PlayerScore(1,9),PlayerScore(2,0)))
        val p=SessionScorePolicy(experimentalClosure=true,finishAtLimit=true,rulesRevision=2)
        assertTrue(SessionScoring.isFinished(setting,uneven,p))
        assertFalse(SessionScoring.isFinished(setting,short,p))
    }
    @Test fun revisedCompensationAndSecondWhistObligation() {
        val setting=settings(GameVariant.SOCHI)
        val c=Contract(6,Strain.SPADES)
        val result=RoundResult.Ordinary(DealResult(0,c,mapOf(0 to 5,1 to 5,2 to 0),mapOf(1 to DefenseChoice.WHIST,2 to DefenseChoice.PASS)))
        val p=SessionScorePolicy(distribution=WhistDistribution.GENTLEMAN,rulesRevision=2)
        val b=SessionScoring.preview(setting,listOf(result),p)!!
        assertEquals(7,b.players[1].whists[0])
        assertEquals(7,b.players[2].whists[0])
        val high=RoundResult.Ordinary(DealResult(0,Contract(8,Strain.SPADES),mapOf(0 to 10,1 to 0,2 to 0),mapOf(1 to DefenseChoice.WHIST,2 to DefenseChoice.WHIST)))
        val after=SessionScoring.append(setting,b,high,0,p)
        assertEquals(0,after.players[1].mountain)
        assertEquals(6,after.players[2].mountain)
        assertEquals(SessionScoring.preview(setting,listOf(result,high),p),after)
    }
    @Test fun talonFirstTwoAndThirdLeadForThreeAndFour() {
        for(n in 3..4) {
            val deal=Dealer.deal(n,n-1,Random(11))
            var play=LowTrickPlay.raspass(deal,RaspassLeadPolicy.FIRST_TWO_TALON_SUITS)
            assertEquals(listOf(deal.talon.first()),play.revealedTalon)
            repeat(2){i->
                assertEquals(deal.talon[i],play.currentTalon)
                assertEquals(play.order.first(),play.turn)
                repeat(3) {
                    val h=play.hands.getValue(play.turn)
                    val expected=h.filter{it.suit==deal.talon[i].suit}.ifEmpty{h}
                    assertEquals(expected.toSet(),play.legalCards().toSet())
                    play=play.play(play.turn,play.legalCards().first())
                }
            }
            assertNull(play.currentTalon)
            assertEquals(play.order.first(),play.turn)
            repeat(24){play=play.play(play.turn,play.legalCards().first())}
            assertTrue(play.complete)
            assertEquals(10,play.result().tricks.values.sum())
            assertEquals(n,play.result().tricks.size)
        }
    }
    @Test fun revisedAidFillsLargestUnfinishedPool() {
        val b=ScoreBoard(listOf(PlayerScore(0,12),PlayerScore(1,7),PlayerScore(2,4)))
        val next=PoolClosure.apply(b,10,largestFirst=true)
        assertEquals(9,next.players[1].pulya)
        assertEquals(20,next.players[0].whists[1])
    }
}
