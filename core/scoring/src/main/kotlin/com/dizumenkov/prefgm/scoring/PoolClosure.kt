package com.dizumenkov.prefgm.scoring

import com.dizumenkov.prefgm.model.ScoreBoard

/** Experimental aid: fill the smallest unfinished pool first; ties by seat.
 * Each transferred point earns ten directed whists. Excess after closure remains as pool credit.
 */
object PoolClosure {
    fun apply(board: ScoreBoard, limit: Int, whistsPerPoint:Int=10, largestFirst:Boolean=false): ScoreBoard {
        require(limit > 0 && whistsPerPoint>0)
        val players=board.players.associateBy { it.playerId }.toMutableMap()
        for(id in players.keys.sorted()) {
            var donor=players.getValue(id)
            var excess=(donor.pulya-limit).coerceAtLeast(0)
            if(excess==0) continue
            donor=donor.copy(pulya=limit)
            while(excess>0) {
                val eligible=players.values.filter { it.playerId!=id && it.pulya<limit }
                val target=eligible.minWithOrNull(if(largestFirst) compareBy({-it.pulya},{(it.playerId-id+players.size)%players.size}) else compareBy({it.pulya},{it.playerId})) ?: break
                val amount=minOf(excess,limit-target.pulya)
                players[target.playerId]=target.copy(pulya=target.pulya+amount)
                donor=donor.copy(whists=donor.whists+(target.playerId to Math.addExact(donor.whists[target.playerId] ?: 0,Math.multiplyExact(amount,whistsPerPoint))))
                excess-=amount
            }
            // Preserve remaining credit rather than silently discard it.
            players[id]=donor.copy(pulya=Math.addExact(donor.pulya,excess))
        }
        return board.copy(players=board.players.map { players.getValue(it.playerId) })
    }
    fun complete(board: ScoreBoard, limit:Int): Boolean = board.players.all { it.pulya>=limit }
}
