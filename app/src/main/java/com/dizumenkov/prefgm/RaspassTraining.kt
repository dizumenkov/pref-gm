package com.dizumenkov.prefgm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dizumenkov.prefgm.engine.*
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*
import kotlinx.coroutines.delay

private fun cardLabel(c: Card): String =
    listOf("7","8","9","10","В","Д","К","Т")[c.rank.ordinal] +
    when(c.suit) { Suit.SPADES -> "♠"; Suit.CLUBS -> "♣"; Suit.DIAMONDS -> "♦"; Suit.HEARTS -> "♥" }

@Composable
fun RaspassTraining(onBack: () -> Unit) {
    var dealer by remember { mutableStateOf(2) }
    var round by remember { mutableStateOf(1) }
    var state by remember { mutableStateOf(LowTrickPlay.raspass(Dealer.deal(3,dealer),RaspassLeadPolicy.WINNER_LEADS)) }
    var lastTrick by remember { mutableStateOf("") }
    var totals by remember { mutableStateOf(mapOf(0 to 0,1 to 0,2 to 0)) }
    val policy = remember { RaspassPolicy() }
    val names = listOf("Вы","Соперник 1","Соперник 2")
    fun move(card: Card) {
        val old = state
        val next = old.play(old.turn,card)
        if (next.completed > old.completed) {
            lastTrick = (old.trick.map { cardLabel(it.card) } + cardLabel(card)).joinToString("  ") +
                " — взял: " + names[next.turn]
        }
        state = next
        if (next.complete) {
            val delta = RaspassScoring.mountain(next.result().tricks,round,policy)
            totals = totals.mapValues { (id,value) -> value + delta.getValue(id) }
        }
    }
    LaunchedEffect(state) {
        if (!state.complete && state.turn != 0) {
            delay(650)
            val legal = state.legalCards()
            move(legal.minBy { it.rank.ordinal })
        }
    }
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.SpaceBetween) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Распасы • тренировка №$round",style=MaterialTheme.typography.titleLarge)
            Text("Цена взятки: ${policy.price(round)}")
            Spacer(Modifier.weight(1f))
            TextButton(onClick=onBack) { Text("Выход") }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(24.dp)) {
            for (id in 0..2) Text("${names[id]}: ${state.tricks.getValue(id)} вз. / гора ${totals.getValue(id)}")
        }
        Text(if(state.complete) "Раздача завершена" else "Ход: ${names[state.turn]}")
        Text("Стол: " + state.trick.joinToString("   ") { "${names[it.playerId]}: ${cardLabel(it.card)}" })
        Text("Последняя взятка: $lastTrick")
        if(state.complete) {
            Text("Результат: " + RaspassScoring.mountain(state.result().tricks,round,policy).entries.joinToString("   ") { "${names[it.key]} +${it.value}" })
            Button(onClick={
                dealer=Dealer.nextDealer(dealer,3)
                round++
                lastTrick=""
                state=LowTrickPlay.raspass(Dealer.deal(3,dealer),RaspassLeadPolicy.WINNER_LEADS)
            }) { Text("Следующие распасы") }
        } else {
            val legal = if(state.turn==0) state.legalCards() else emptyList()
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                for(card in state.hands.getValue(0).sortedWith(compareBy({it.suit.ordinal},{it.rank.ordinal}))) {
                    OutlinedButton(onClick={move(card)},enabled=card in legal,contentPadding=PaddingValues(8.dp)) { Text(cardLabel(card)) }
                }
            }
        }
    }
}
