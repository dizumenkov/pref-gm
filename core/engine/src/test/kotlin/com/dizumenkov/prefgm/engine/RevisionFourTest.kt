package com.dizumenkov.prefgm.engine

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*
import kotlin.random.Random
import kotlin.test.*

class RevisionFourTest {
    private fun settings(variant:GameVariant=GameVariant.SOCHI)=GameSettings(variant,3,10,List(2){BotSettings("Bot",Difficulty.HARD)})
    private val raspass=RoundResult.Raspass(LowTrickResult(LowTrickMode.RASPASS,null,mapOf(0 to 0,1 to 4,2 to 6)))
    private fun ordered(contract:Contract,check:Boolean=false,closed:Boolean=false,withdraw:Boolean=false,returnHigh:Boolean=false):GameController {
        val g=GameController(3,2,Random(14),tenCheck=check,firstMoveClosed=closed,allowWithdraw=withdraw,returnHighWhist=returnHigh)
        g.dispatch(0,DealAction.Auction(AuctionAction.Bid(contract)))
        g.dispatch(1,DealAction.Auction(AuctionAction.Pass))
        g.dispatch(2,DealAction.Auction(AuctionAction.Pass))
        return g
    }
    @Test fun tenCheckOpenWithClosedFirstMove() {
        val c=Contract(10,Strain.NO_TRUMP)
        val g=ordered(c,check=true,closed=true)
        g.dispatch(0,DealAction.Order(g.observe(0).hand.take(2),c))
        assertEquals(GamePhase.PLAYING,g.phase)
        assertTrue(g.isTenCheck())
        assertTrue(g.openHands().isEmpty())
        g.dispatch(0,DealAction.Play(g.observe(0).legalCards.first()))
        assertEquals(setOf(1,2),g.openHands().keys)
        assertFalse(g.canUndo(0))
        repeat(29){ val p=requireNotNull(g.actingPlayer()); g.dispatch(p,DealAction.Play(g.observe(requireNotNull(g.turn)).legalCards.first())) }
        val result=g.result()
        val policy=SessionScorePolicy(rulesRevision=4,tenCheck=true)
        SessionScoring.validate(result,policy)
        assertEquals(10,(result as RoundResult.Ordinary).result.tricks.values.sum())
    }
    @Test fun tenWhistAndCheckScoreDiffer() {
        val d=RoundResult.Ordinary(DealResult(0,Contract(10,Strain.NO_TRUMP),mapOf(0 to 10,1 to 0,2 to 0),mapOf(2 to DefenseChoice.WHIST,1 to DefenseChoice.WHIST)))
        val regular=SessionScoring.preview(settings(),listOf(d),SessionScorePolicy(rulesRevision=4))!!
        val check=SessionScoring.preview(settings(),listOf(d),SessionScorePolicy(rulesRevision=4,tenCheck=true))!!
        assertEquals(listOf(0,0,10),regular.players.map{it.mountain})
        assertEquals(listOf(0,0,0),check.players.map{it.mountain})
    }
    @Test fun withdrawAndReturnWhist() {
        val c=Contract(8,Strain.SPADES)
        val g=ordered(c,withdraw=true)
        assertTrue(g.canWithdraw())
        g.dispatch(0,DealAction.Withdraw)
        val policy=SessionScorePolicy(rulesRevision=4,allowWithdraw=true)
        assertEquals(18,SessionScoring.preview(settings(),listOf(g.result()),policy)!!.players[0].mountain)
        assertEquals(1,policy.raspassExit.series(listOf(raspass,g.result())))
        val h=ordered(c,returnHigh=true)
        h.dispatch(0,DealAction.Order(h.observe(0).hand.take(2),c))
        h.dispatch(1,DealAction.Defend(DefenseChoice.PASS))
        h.dispatch(2,DealAction.Defend(DefenseChoice.PASS))
        assertTrue(h.awaitingReturnWhist())
        h.dispatch(1,DealAction.Defend(DefenseChoice.WHIST))
        assertTrue(h.awaitingDefenseMode())
        h.dispatch(1,DealAction.ChooseOpen(false))
        assertEquals(GamePhase.PLAYING,h.phase)
    }
    @Test fun zeroExitsAfterScoringAndKeepsDealer() {
        val p=SessionScorePolicy(rulesRevision=4,raspass=RaspassPolicy(1,RaspassProgression.ARITHMETIC,3),
            raspassExit=RaspassExitPolicy(RaspassExit.HARD,zeroExits=true),keepRaspassDealer=true)
        val first=RoundResult.Raspass(LowTrickResult(LowTrickMode.RASPASS,null,mapOf(0 to 2,1 to 3,2 to 5)))
        val history=listOf(first,raspass)
        assertEquals(2,p.raspassExit.priceIndex(history))
        assertEquals(0,p.raspassExit.series(history))
        assertEquals(2,p.dealerAfter(2,raspass))
        val board=SessionScoring.preview(settings(),history,p)!!
        assertEquals(listOf(2,11,17),board.players.map{it.mountain})
        assertEquals(2,board.players[0].pulya)
        val len=SessionScoring.preview(settings(GameVariant.LENINGRAD),history,p)!!
        assertEquals(2,len.players[0].pulya)
        assertEquals(listOf(4,22,34),len.players.map{it.mountain})
    }
    @Test fun premiumSplitAndInvalidResultRejected() {
        val d=DealResult(0,Contract(6,Strain.SPADES),mapOf(0 to 6,1 to 2,2 to 2),mapOf(1 to DefenseChoice.WHIST,2 to DefenseChoice.WHIST),talonPremiumUnits=3)
        val p=SessionScorePolicy(rulesRevision=4,talonPremium=true)
        val board=SessionScoring.preview(settings(),listOf(RoundResult.Ordinary(d)),p)!!
        assertEquals(19,board.players[1].whists[0])
        assertEquals(19,board.players[2].whists[0])
        assertFailsWith<IllegalArgumentException>{ SessionScoring.validate(RoundResult.Ordinary(d.copy(tricks=mapOf(0 to 6,1 to 2,2 to 1))),p) }
        assertFailsWith<IllegalArgumentException>{ SessionScoring.validate(RoundResult.Ordinary(d.copy(defenseChoices=emptyMap())),p) }
        assertFailsWith<IllegalArgumentException>{ SessionScoring.validate(RoundResult.Ordinary(d),p.copy(talonPremium=false)) }
    }
    @Test fun exhaustiveContractLedger() {
        // 3 variants x 5 levels x 66 distributions x 2 responsibility modes = 1980 independent two-whist cases.
        for(v in GameVariant.entries) for(level in 6..10) for(a in 0..10) for(b in 0..10-a) for(resp in WhistResponsibility.entries) {
            val c=10-a-b
            val contract=Contract(level,Strain.SPADES)
            val p=SessionScorePolicy(responsibility=resp,rulesRevision=4)
            val d=RoundResult.Ordinary(DealResult(0,contract,mapOf(0 to a,1 to b,2 to c),mapOf(1 to DefenseChoice.WHIST,2 to DefenseChoice.WHIST)))
            val s=settings(v)
            val board=SessionScoring.preview(s,listOf(d),p)!!
            val cost=2*(level-5)
            val mult=if(v==GameVariant.LENINGRAD)2 else 1
            val comp=if(v==GameVariant.ROSTOV)10 else cost
            val deficit=(level-a).coerceAtLeast(0)
            val norm=when(level){6->4;7->2;else->1}
            val rate=if(resp==WhistResponsibility.FULL)cost else cost/2
            assertEquals(if(deficit==0)cost else 0,board.players[0].pulya)
            assertEquals(deficit*cost*mult,board.players[0].mountain)
            assertEquals((b*cost+deficit*comp)*mult,board.players[1].whists[0] ?: 0)
            assertEquals((c*cost+deficit*comp)*mult,board.players[2].whists[0] ?: 0)
            assertEquals(if(b+c>=norm)0 else (norm/2-b).coerceAtLeast(0)*rate*mult,board.players[1].mountain)
            assertEquals(if(b+c>=norm)0 else (norm-norm/2-c).coerceAtLeast(0)*rate*mult,board.players[2].mountain)
            assertEquals(0L,SessionScoring.settle(s,board,p).balances.values.sumOf{it.numerator})
        }
    }
}
