package com.dizumenkov.prefgm.engine
import com.dizumenkov.prefgm.model.Card
import com.dizumenkov.prefgm.model.Contract

data class TalonSelection(val playerId: Int, val cards: List<Card>, val minimum: Contract) {
    init { require(cards.size == 12 && cards.distinct().size == 12) }
    fun finish(discard: List<Card>, contract: Contract): OrderedHand {
        require(discard.size == 2 && discard.distinct().size == 2 && cards.containsAll(discard))
        require(contract >= minimum)
        return OrderedHand(playerId, cards.filterNot { it in discard }, discard.toList(), contract)
    }
    companion object {
        fun take(deal: Deal, winner: AuctionOutcome.Winner): TalonSelection =
            TalonSelection(winner.playerId, deal.hands.getValue(winner.playerId) + deal.talon, winner.contract)
    }
}
data class OrderedHand(val playerId: Int, val cards: List<Card>, val discard: List<Card>, val contract: Contract)
