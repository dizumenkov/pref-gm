package com.dizumenkov.prefgm

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.ExactAmount
import java.math.BigInteger

internal fun contractLabel(c:Contract):String=c.tricks.toString()+when(c.strain) {
    Strain.SPADES->"♠";Strain.CLUBS->"♣";Strain.DIAMONDS->"♦";Strain.HEARTS->"♥";Strain.NO_TRUMP->" БК"
}
internal fun scoreLabel(a:ExactAmount):String {
    val n=BigInteger.valueOf(a.numerator)
    val d=BigInteger.valueOf(a.denominator.toLong())
    val gcd=n.gcd(d)
    val reducedN=n/gcd
    val reducedD=d/gcd
    if(reducedD==BigInteger.ONE)return reducedN.toString()
    return try { java.math.BigDecimal(reducedN).divide(java.math.BigDecimal(reducedD)).stripTrailingZeros().toPlainString().replace('.',',') }
    catch(_:ArithmeticException) { "$reducedN/$reducedD" }
}
internal fun cardDescription(card:Card):String =
    listOf("Семёрка","Восьмёрка","Девятка","Десятка","Валет","Дама","Король","Туз")[card.rank.ordinal]+" "+when(card.suit) {
        Suit.SPADES->"пик";Suit.CLUBS->"треф";Suit.DIAMONDS->"бубен";Suit.HEARTS->"червей"
    }
