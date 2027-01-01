package com.dizumenkov.prefgm.engine

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.PlayedCard
import kotlin.random.Random

sealed interface DealAction {
    data class Auction(val action: AuctionAction): DealAction
    data class Order(val discard: List<Card>, val contract: Contract): DealAction
    data class OrderMisere(val discard: List<Card>): DealAction
    data object Withdraw : DealAction
    data class Defend(val choice: DefenseChoice): DealAction
    data class ChooseOpen(val open: Boolean): DealAction
    data class Play(val card: Card): DealAction
}
data class PlayerObservation(
    val phase: GamePhase, val playerId: Int, val turn: Int?,
    val hand: List<Card>, val contract: Contract?,
    val declarer: Int?, val trick: List<PlayedCard>,
    val tricks: Map<Int, Int>, val auctionHistory: List<Pair<Int,AuctionAction>>,
    val legalAuctionActions: List<AuctionAction>, val legalCards: List<Card>,
    val minimumContract: Contract?, val dealer: Int,
    val defenseChoices: Map<Int,DefenseChoice>, val misere: Boolean
)
sealed interface RoundResult {
    data class Ordinary(val result: DealResult): RoundResult
    data class Raspass(val result: LowTrickResult): RoundResult
    data class Misere(val result: LowTrickResult): RoundResult
}
class GameController(private val players: Int, dealer: Int, random: Random = Random.Default, misereOverbiddable: Boolean = true, private val stalingrad: Boolean = false, private val raspassTalon:Boolean=false, minimumLevel:Int=6, private val tenCheck:Boolean=false, private val allowWithdraw:Boolean=false, private val talonPremium:Boolean=false, private val firstMoveClosed:Boolean=false, private val returnHighWhist:Boolean=false) {
    private val deal = Dealer.deal(players, dealer, random)
    private var auction = AuctionState.start(deal.hands.keys.toList(), misereOverbiddable, minimumLevel)
    private val history = mutableListOf<Pair<Int,AuctionAction>>()
    private var miserePlayer: Int? = null
    private var misereDiscard:List<Card> = emptyList()
    fun ownDiscard(player:Int):List<Card> = when(player) { ordered?.playerId -> ordered!!.discard.toList(); miserePlayer -> misereDiscard.toList(); else -> emptyList() }
    private var selection: TalonSelection? = null
    private var ordered: OrderedHand? = null
    private var defense: DefenseState? = null
    private var conceded: DealResult? = null
    private var returnWhist = false
    private var chooseOpen = false
    private var openDefense = false
    fun awaitingDefenseMode(): Boolean = chooseOpen
    fun isOpenDefense(): Boolean = openDefense
    fun isTenCheck():Boolean = tenCheck && ordered?.contract?.tricks==10
    fun canWithdraw():Boolean=allowWithdraw && phase==GamePhase.DISCARD && selection!=null
    private fun premiumUnits():Int=if(talonPremium) com.dizumenkov.prefgm.scoring.SochiScoring.talonPremiumUnits(deal.talon) else 0
    private fun whister(): Int? = defense?.choices?.entries?.singleOrNull { it.value==DefenseChoice.WHIST }?.key
    fun actingPlayer(): Int? = if(openDefense && phase==GamePhase.PLAYING && defense?.choices?.get(turn)==DefenseChoice.PASS) whister() else turn
    fun openHands(): Map<Int,List<Card>> = if(openDefense && !(firstMoveClosed && play?.completedTricks?.isEmpty()==true && play?.trick?.isEmpty()==true && play?.turn==ordered?.playerId)) play?.hands.orEmpty().filterKeys { it != ordered?.playerId }.mapValues { it.value.toList() } else emptyMap()
    fun awaitingReturnWhist(): Boolean = returnWhist
    fun legalDefenseChoices(): List<DefenseChoice> {
        if(phase != GamePhase.WHISTING || chooseOpen) return emptyList()
        val contract=requireNotNull(ordered).contract
        if(com.dizumenkov.prefgm.rules.DefensePolicy.mandatoryClosedWhist(contract,stalingrad)) return listOf(DefenseChoice.WHIST)
        val d=requireNotNull(defense)
        return if(!returnWhist && contract.tricks in 6..7 && d.choices[d.defenders.first()]==DefenseChoice.PASS && d.turn==d.defenders.last())
            listOf(DefenseChoice.WHIST,DefenseChoice.PASS,DefenseChoice.HALF_WHIST)
        else listOf(DefenseChoice.WHIST,DefenseChoice.PASS)
    }
    private var play: PlayState? = null
    private var undoPlay: PlayState? = null
    private var undoLow: LowTrickPlay? = null
    private var undoOwner: Int? = null
    fun canUndo(player:Int): Boolean = phase==GamePhase.PLAYING && undoOwner==player
    fun undo(player:Int) {
        require(canUndo(player))
        play=undoPlay; low=undoLow
        undoOwner=null; undoPlay=null; undoLow=null
    }
    private val playedHistory=mutableListOf<List<PlayedCard>>()
    fun publicTrickHistory(): List<List<PlayedCard>> = playedHistory.map { it.toList() }
    private var low: LowTrickPlay? = null
    var phase: GamePhase = GamePhase.AUCTION
        private set
    val turn: Int? get() = when(phase) {
        GamePhase.AUCTION -> auction.turn
        GamePhase.DISCARD -> selection?.playerId ?: miserePlayer
        GamePhase.WHISTING -> if(chooseOpen) whister() else if(returnWhist) defense?.defenders?.first() else defense?.turn
        GamePhase.PLAYING -> play?.turn ?: low?.turn
        else -> null
    }
    fun publicHandCounts(): Map<Int,Int> = (0 until players).associateWith { id ->
        when {
            play != null -> play!!.hands[id].orEmpty().size
            low != null -> low!!.hands[id].orEmpty().size
            ordered?.playerId == id -> ordered!!.cards.size
            selection?.playerId == id || miserePlayer == id -> 12
            else -> deal.hands[id].orEmpty().size
        }
    }
    fun currentRaspassTalon():Card? = low?.currentTalon
    fun revealedRaspassTalon():List<Card> = low?.revealedTalon.orEmpty()
    fun lastTrickWinner():Int? = low?.lastWinner ?: playedHistory.lastOrNull()?.let{com.dizumenkov.prefgm.rules.TrickRules.winner(it,ordered?.contract?.strain?.trump)}
    fun publicTalon(): List<Card> = if (selection != null || miserePlayer != null) deal.talon.toList() else emptyList()
    fun observe(player: Int): PlayerObservation {
        require(player in 0 until players)
        val hand = when {
            play != null -> play!!.hands[player].orEmpty()
            low != null -> low!!.hands[player].orEmpty()
            ordered?.playerId == player -> ordered!!.cards
            selection?.playerId == player -> selection!!.cards
            miserePlayer == player -> deal.hands.getValue(player) + deal.talon
            else -> deal.hands[player].orEmpty()
        }
        return PlayerObservation(phase, player, turn, hand.toList(), if(low!=null) null else ordered?.contract ?: auction.highest,
            ordered?.playerId ?: selection?.playerId ?: miserePlayer, (play?.trick ?: low?.trick).orEmpty().toList(),
            (play?.tricks ?: low?.tricks).orEmpty().toMap(), history.toList(),
            if (phase == GamePhase.AUCTION && turn == player) auction.legalActions() else emptyList(),
            if (phase == GamePhase.PLAYING && turn == player) (play?.legalCards() ?: low?.legalCards()).orEmpty() else emptyList(),
            if (phase == GamePhase.DISCARD && turn == player) selection?.minimum else null,
            deal.dealer, defense?.choices.orEmpty().toMap(), auction.misereHighest)
    }
    fun dispatch(player: Int, action: DealAction) {
        require(player == actingPlayer())
        when(action) {
            is DealAction.Auction -> {
                require(phase == GamePhase.AUCTION)
                auction = auction.apply(player, action.action)
                history.add(player to action.action)
                when(val outcome = auction.outcome) {
                    is AuctionOutcome.Winner -> { selection = TalonSelection.take(deal,outcome); phase = GamePhase.DISCARD }
                    is AuctionOutcome.MisereWinner -> { miserePlayer = outcome.playerId; phase = GamePhase.DISCARD }
                    AuctionOutcome.Raspass -> { low = LowTrickPlay.raspass(deal,if(raspassTalon)RaspassLeadPolicy.FIRST_TWO_TALON_SUITS else RaspassLeadPolicy.WINNER_LEADS); phase = GamePhase.PLAYING }
                    null -> Unit
                }
            }
            is DealAction.Order -> {
                require(phase == GamePhase.DISCARD)
                val hand = requireNotNull(selection).finish(action.discard,action.contract)
                ordered = hand
                defense = DefenseState(player,(1 until players).map{(player+it)%players})
                if(isTenCheck()) {
                    val d=requireNotNull(defense)
                    defense=d.choose(d.defenders[0],DefenseChoice.WHIST).choose(d.defenders[1],DefenseChoice.WHIST)
                    openDefense=true
                    play=PlayState.start(deal,hand,requireNotNull(defense))
                    phase=GamePhase.PLAYING
                } else phase = GamePhase.WHISTING
            }
            DealAction.Withdraw -> {
                require(canWithdraw())
                val s=requireNotNull(selection)
                conceded=DealResult(s.playerId,s.minimum,emptyMap(),withdrawn=true)
                phase=GamePhase.DEAL_COMPLETED
            }
            is DealAction.OrderMisere -> {
                require(phase == GamePhase.DISCARD && player == miserePlayer)
                low = LowTrickPlay.misere(deal, player, action.discard)
                misereDiscard=action.discard.toList()
                phase = GamePhase.PLAYING
            }
            is DealAction.Defend -> {
                require(phase == GamePhase.WHISTING)
                require(action.choice in legalDefenseChoices())
                val previous=requireNotNull(defense)
                val wasReturning=returnWhist
                val next=if(returnWhist) {
                    returnWhist=false
                    if(action.choice==DefenseChoice.WHIST) previous.copy(choices=mapOf(previous.defenders.first() to DefenseChoice.WHIST,previous.defenders.last() to DefenseChoice.PASS)) else previous
                } else previous.choose(player,action.choice)
                if(action.choice==DefenseChoice.HALF_WHIST) {
                    defense=next
                    returnWhist=true
                    return
                }
                if (next.complete) {
                    if(returnHighWhist && !wasReturning && requireNotNull(ordered).contract.tricks in 8..9 && next.choices.values.all{it==DefenseChoice.PASS}) {
                        defense=next;returnWhist=true;return
                    }
                    if(DefenseChoice.WHIST !in next.choices.values) {
                        val hand=requireNotNull(ordered)
                        conceded=DealResult(hand.playerId,hand.contract,emptyMap(),next.choices,true,talonPremiumUnits=premiumUnits())
                        phase=GamePhase.DEAL_COMPLETED
                    } else {
                        if(next.choices.values.count { it==DefenseChoice.WHIST }==1) chooseOpen=true
                        else { play = PlayState.start(deal,requireNotNull(ordered),next); phase = GamePhase.PLAYING }
                    }
                }
                defense = next
            }
            is DealAction.ChooseOpen -> {
                require(phase==GamePhase.WHISTING && chooseOpen)
                openDefense=action.open
                chooseOpen=false
                play=PlayState.start(deal,requireNotNull(ordered),requireNotNull(defense))
                phase=GamePhase.PLAYING
            }
            is DealAction.Play -> {
                require(phase == GamePhase.PLAYING)
                val before=(play?.trick ?: low?.trick).orEmpty()
                val seat=requireNotNull(turn)
                require(action.card in (play?.legalCards() ?: low?.legalCards()).orEmpty())
                undoOwner=null; undoPlay=null; undoLow=null
                val revealsDefense=openDefense && firstMoveClosed && before.isEmpty() && play?.completedTricks?.isEmpty()==true && seat==ordered?.playerId
                if(before.size<2 && !revealsDefense) { undoOwner=player; undoPlay=play; undoLow=low }
                if (play != null) {
                    play = play!!.play(requireNotNull(turn),action.card)
                    if (play!!.complete) phase = GamePhase.DEAL_COMPLETED
                } else {
                    low = requireNotNull(low).play(player,action.card)
                    if (low!!.complete) phase = GamePhase.DEAL_COMPLETED
                }
                if(before.size==2) playedHistory.add(before+PlayedCard(seat,action.card))
            }
        }
    }
    fun result(): RoundResult {
        check(phase == GamePhase.DEAL_COMPLETED)
        conceded?.let { return RoundResult.Ordinary(it) }
        return play?.let { RoundResult.Ordinary(it.result().copy(defenseChoices=requireNotNull(defense).choices,talonPremiumUnits=premiumUnits())) } ?: requireNotNull(low).result().let { if (it.mode == LowTrickMode.MISERE) RoundResult.Misere(it) else RoundResult.Raspass(it) }
    }
}
