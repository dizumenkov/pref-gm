package com.dizumenkov.prefgm.engine

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.PlayedCard
import kotlin.random.Random

sealed interface DealAction {
    data class Auction(val action: AuctionAction): DealAction
    data class Order(val discard: List<Card>, val contract: Contract): DealAction
    data class Defend(val choice: DefenseChoice): DealAction
    data class Play(val card: Card): DealAction
}
data class PlayerObservation(
    val phase: GamePhase, val playerId: Int, val turn: Int?,
    val hand: List<Card>, val contract: Contract?,
    val declarer: Int?, val trick: List<PlayedCard>,
    val tricks: Map<Int, Int>, val auctionHistory: List<Pair<Int,AuctionAction>>,
    val legalAuctionActions: List<AuctionAction>, val legalCards: List<Card>,
    val minimumContract: Contract?, val dealer: Int,
    val defenseChoices: Map<Int,DefenseChoice>
)
sealed interface RoundResult {
    data class Ordinary(val result: DealResult): RoundResult
    data class Raspass(val result: LowTrickResult): RoundResult
}
class GameController(private val players: Int, dealer: Int, random: Random = Random.Default) {
    private val deal = Dealer.deal(players, dealer, random)
    private var auction = AuctionState.start(deal.hands.keys.toList())
    private val history = mutableListOf<Pair<Int,AuctionAction>>()
    private var selection: TalonSelection? = null
    private var ordered: OrderedHand? = null
    private var defense: DefenseState? = null
    private var play: PlayState? = null
    private var low: LowTrickPlay? = null
    var phase: GamePhase = GamePhase.AUCTION
        private set
    val turn: Int? get() = when(phase) {
        GamePhase.AUCTION -> auction.turn
        GamePhase.DISCARD -> selection?.playerId
        GamePhase.WHISTING -> defense?.turn
        GamePhase.PLAYING -> play?.turn ?: low?.turn
        else -> null
    }
    fun observe(player: Int): PlayerObservation {
        require(player in 0 until players)
        val hand = when {
            play != null -> play!!.hands[player].orEmpty()
            low != null -> low!!.hands[player].orEmpty()
            ordered?.playerId == player -> ordered!!.cards
            selection?.playerId == player -> selection!!.cards
            else -> deal.hands[player].orEmpty()
        }
        return PlayerObservation(phase, player, turn, hand.toList(), ordered?.contract ?: auction.highest,
            ordered?.playerId ?: selection?.playerId, (play?.trick ?: low?.trick).orEmpty().toList(),
            (play?.tricks ?: low?.tricks).orEmpty().toMap(), history.toList(),
            if (phase == GamePhase.AUCTION && turn == player) auction.legalActions() else emptyList(),
            if (phase == GamePhase.PLAYING && turn == player) (play?.legalCards() ?: low?.legalCards()).orEmpty() else emptyList(),
            if (phase == GamePhase.DISCARD && turn == player) selection?.minimum else null,
            deal.dealer, defense?.choices.orEmpty().toMap())
    }
    fun dispatch(player: Int, action: DealAction) {
        require(player == turn)
        when(action) {
            is DealAction.Auction -> {
                require(phase == GamePhase.AUCTION)
                auction = auction.apply(player, action.action)
                history.add(player to action.action)
                when(val outcome = auction.outcome) {
                    is AuctionOutcome.Winner -> { selection = TalonSelection.take(deal,outcome); phase = GamePhase.DISCARD }
                    AuctionOutcome.Raspass -> { low = LowTrickPlay.raspass(deal,RaspassLeadPolicy.WINNER_LEADS); phase = GamePhase.PLAYING }
                    null -> Unit
                }
            }
            is DealAction.Order -> {
                require(phase == GamePhase.DISCARD)
                val hand = requireNotNull(selection).finish(action.discard,action.contract)
                ordered = hand
                defense = DefenseState(player,deal.hands.keys.filterNot { it == player })
                phase = GamePhase.WHISTING
            }
            is DealAction.Defend -> {
                require(phase == GamePhase.WHISTING)
                // Do not accept unsupported branches until their rules are implemented.
                require(action.choice == DefenseChoice.WHIST) { "Only two-whist play is supported" }
                val next = requireNotNull(defense).choose(player,action.choice)
                if (next.complete) {
                    play = PlayState.start(deal,requireNotNull(ordered),next)
                    phase = GamePhase.PLAYING
                }
                defense = next
            }
            is DealAction.Play -> {
                require(phase == GamePhase.PLAYING)
                if (play != null) {
                    play = play!!.play(player,action.card)
                    if (play!!.complete) phase = GamePhase.DEAL_COMPLETED
                } else {
                    low = requireNotNull(low).play(player,action.card)
                    if (low!!.complete) phase = GamePhase.DEAL_COMPLETED
                }
            }
        }
    }
    fun result(): RoundResult {
        check(phase == GamePhase.DEAL_COMPLETED)
        return play?.let { RoundResult.Ordinary(it.result()) } ?: RoundResult.Raspass(requireNotNull(low).result())
    }
}
