package com.dizumenkov.prefgm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dizumenkov.prefgm.rules.PlayedCard
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.dizumenkov.prefgm.engine.*
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*
import kotlinx.coroutines.delay
import com.dizumenkov.prefgm.ai.RaspassBot
import com.dizumenkov.prefgm.ai.RaspassAdvisor
import com.dizumenkov.prefgm.ai.RaspassHint
import com.dizumenkov.prefgm.ai.HintReason

internal fun handSuitOrder(suit: Suit): Int = when(suit) {
    Suit.SPADES -> 0
    Suit.DIAMONDS -> 1
    Suit.CLUBS -> 2
    Suit.HEARTS -> 3
}

internal fun cardLabel(c: Card): String =
    listOf("7","8","9","10","В","Д","К","Т")[c.rank.ordinal] +
    when(c.suit) { Suit.SPADES -> "♠"; Suit.CLUBS -> "♣"; Suit.DIAMONDS -> "♦"; Suit.HEARTS -> "♥" }

@Composable
fun RaspassTraining(policy: RaspassPolicy, textMode: Boolean, moveDelay: Long, trickDelay: Long?, difficulties: List<Difficulty>, useHints: Boolean, showContinue: Boolean, onBack: () -> Unit) {
    var dealer by remember { mutableStateOf(2) }
    var round by remember { mutableStateOf(1) }
    var state by remember { mutableStateOf(LowTrickPlay.raspass(Dealer.deal(3,dealer),RaspassLeadPolicy.WINNER_LEADS)) }
    var undoState by remember { mutableStateOf<LowTrickPlay?>(null) }
    var hint by remember { mutableStateOf<RaspassHint?>(null) }
    var collecting by remember { mutableStateOf(false) }
    var lastTrick by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(emptyList<List<PlayedCard>>()) }
    var lastCards by remember { mutableStateOf(emptyList<PlayedCard>()) }
    var showStats by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(emptyList<Map<Int,Int>>()) }
    var totals by remember { mutableStateOf(mapOf(0 to 0L,1 to 0L,2 to 0L)) }
    val names = (0..2).map { opponentName(it) }
    fun move(card: Card) {
        hint = null
        val old = state
        val next = old.play(old.turn,card)
        undoState = if (old.turn == 0 && next.completed == old.completed) old else null
        if (next.completed > old.completed) {
            collecting = true
            lastCards = old.trick + PlayedCard(old.turn,card)
            history = history + listOf(lastCards)
            lastTrick = (old.trick.map { cardLabel(it.card) } + cardLabel(card)).joinToString("  ") +
                " — взял: " + names[next.turn]
        }
        state = next
        if (next.complete) {
            results = results + listOf(next.result().tricks.toMap())
            val delta = RaspassScoring.mountain(next.result().tricks,round,policy)
            totals = totals.mapValues { (id,value) -> value + delta.getValue(id) }
        }
    }
    fun undoMove() {
        val previous = undoState ?: return
        undoState = null
        hint = null
        state = previous
    }
    LaunchedEffect(state, collecting, showStats) {
        if (showStats) return@LaunchedEffect
        if (collecting) {
            if (trickDelay != null) {
                delay(trickDelay)
                collecting = false
            }
            return@LaunchedEffect
        }
        if (!state.complete && state.turn != 0) {
            val pending = state
            delay(if (undoState != null) maxOf(moveDelay, 2000L) else moveDelay)
            if (state !== pending || collecting || showStats) return@LaunchedEffect
            move(RaspassBot.choose(state.hands.getValue(state.turn), state.trick, history, difficulties[state.turn-1]))
        }
    }
    val legal = if (!collecting && !state.complete && state.turn == 0) state.legalCards() else emptyList()
    fun requestHint() {
        if (useHints && !collecting && !state.complete && state.turn == 0) {
            hint = RaspassAdvisor.advise(state.hands.getValue(0),state.trick,history)
        }
    }
    val currentHint = hint
    if (currentHint != null && currentHint.card in legal) {
        AlertDialog(onDismissRequest={ hint=null },
            title={ Text("Рекомендуемый ход: " + cardLabel(currentHint.card)) },
            text={ Text(when(currentHint.reason) {
                HintReason.FORCED -> "Это единственная разрешённая карта."
                HintReason.DISCARD -> "Нет масти хода. Можно сбросить эту карту, не забирая текущую взятку."
                HintReason.UNDERPLAY -> "Карта младше уже сыгранной старшей карты масти. Она не заберёт эту взятку."
                HintReason.FORCED_TRICK -> "Вы ходите последним, и все разрешённые карты забирают взятку. Совет учитывает опасность оставшихся карт."
                HintReason.LEAD_RISK -> "По открытым картам эта карта имеет низкую оценку риска. Результат зависит от ответов соперников."
                HintReason.FOLLOW_RISK -> "Совет учитывает сыгранные карты и риск взятки. Ответ соперника неизвестен."
            }) },
            confirmButton={ TextButton(onClick={hint=null}) { Text("Понятно") } })
    }
    if (showStats) {
        androidx.activity.compose.BackHandler { showStats=false }
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Статистика распасов",style=MaterialTheme.typography.titleLarge)
                Spacer(Modifier.weight(1f))
                TextButton(onClick={showStats=false}) { Text("Назад к игре") }
            }
            Text("Завершено раздач: ${results.size}")
            Row(Modifier.fillMaxWidth()) {
                Text("Показатель",Modifier.weight(1.5f))
                for(name in names) Text(name,Modifier.weight(1f))
            }
            val metrics = listOf(
                "Взятки" to (0..2).map { id -> results.sumOf { it.getValue(id).toLong() }.toString() },
                "Среднее" to (0..2).map { id -> if(results.isEmpty()) "—" else String.format(java.util.Locale.getDefault(),"%.2f",results.map { it.getValue(id) }.average()) },
                "Без взяток" to (0..2).map { id -> results.count { it.getValue(id)==0 }.toString() },
                "Гора" to (0..2).map { id -> totals.getValue(id).toString() }
            )
            for((label,values) in metrics) Row(Modifier.fillMaxWidth()) {
                Text(label,Modifier.weight(1.5f))
                for(value in values) Text(value,Modifier.weight(1f))
            }
            Text("История: № / цена / взятки (вы, соперник 1, соперник 2)")
            androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f)) {
                items(results.size) { index ->
                    val result=results[index]
                    Text("${index+1} / ${policy.price(index+1)} / "+(0..2).joinToString(" / "){result.getValue(it).toString()})
                }
            }
        }
        return
    }
    if (textMode) {
        Column(Modifier.fillMaxSize(), verticalArrangement=Arrangement.SpaceBetween) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Распасы №$round • цена ${policy.price(round)}")
                Spacer(Modifier.weight(1f))
                
                if (undoState != null) TextButton(onClick={undoMove()}) { Text("Отменить ход") }
                if (useHints) TextButton(onClick={requestHint()},enabled=legal.isNotEmpty() && hint==null) { Text("Подсказка") }
                TextButton(onClick=onBack) { Text("Выход") }
            }
            Text((0..2).joinToString("   ") { id -> "${names[id]}: ${state.tricks.getValue(id)} вз. / гора ${totals.getValue(id)}" })
            Text("Сдаёт: ${names[dealer]} • " + if(collecting) "Сбор взятки" else if(state.complete) "Раздача завершена" else "Ход: ${names[state.turn]}")
            Text("Стол: " + (if(collecting) lastCards else state.trick).joinToString("   ") { "${names[it.playerId]}: ${cardLabel(it.card)}" })
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Последняя взятка: $lastTrick",Modifier.weight(1f))
                TextButton(onClick={showStats=true}) { Text("Статистика") }
                
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
            if(state.complete) {
                Text("Запись в гору: " + RaspassScoring.mountain(state.result().tricks,round,policy).entries.joinToString("   ") { "${names[it.key]} +${it.value}" })
                Button(enabled=!collecting,onClick={
                    dealer=Dealer.nextDealer(dealer,3)
                    round++
                    lastTrick=""
                    lastCards=emptyList()
                    history=emptyList()
                    undoState=null
                    state=LowTrickPlay.raspass(Dealer.deal(3,dealer),RaspassLeadPolicy.WINNER_LEADS)
                }) { Text("Следующие распасы") }
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    val sortedHand = state.hands.getValue(0).sortedWith(compareBy({handSuitOrder(it.suit)},{it.rank.ordinal}))
                    for((index,card) in sortedHand.withIndex()) {
                        if(index > 0 && sortedHand[index-1].suit != card.suit) Spacer(Modifier.width(4.dp))
                        OutlinedButton(onClick={ if(!collecting && !state.complete && state.turn==0 && card in state.legalCards()) move(card) },enabled=card in legal,contentPadding=PaddingValues(8.dp)) { Text(cardLabel(card)) }
                    }
                }
            }
            }
            Box(Modifier.width(82.dp).height(66.dp),contentAlignment=Alignment.Center) {
                if(collecting && (showContinue || trickDelay==null)) Column(Modifier.fillMaxWidth().height(60.dp).border(1.5.dp,Color(0xFFE8CE89),RoundedCornerShape(9.dp)).clickable { collecting=false }.semantics { contentDescription="Продолжить" },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                    androidx.compose.foundation.Canvas(Modifier.size(23.dp)) {
                        val path=androidx.compose.ui.graphics.Path().apply { moveTo(size.width*0.22f,size.height*0.12f);lineTo(size.width*0.88f,size.height*0.5f);lineTo(size.width*0.22f,size.height*0.88f);close() }
                        drawPath(path,Color(0xFFE8CE89))
                        drawPath(path,Color(0xFFE8CE89),style=androidx.compose.ui.graphics.drawscope.Stroke(width=1.5.dp.toPx(),join=androidx.compose.ui.graphics.StrokeJoin.Round))
                    }
                    Text("Продолжить",color=Color(0xFFE8CE89),fontSize=9.sp,maxLines=1)
                }
            }
            }
        }
        return
    }
    val white = Color(0xFFF4F5E9)
    Column(Modifier.fillMaxSize().background(Color(0xFF174D38),RoundedCornerShape(16.dp)).padding(8.dp),
        verticalArrangement=Arrangement.SpaceBetween) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Распасы №$round • цена ${policy.price(round)}",color=white, fontWeight=FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(if(collecting) "Сбор взятки" else if(state.complete) "Раздача завершена" else "Ход: ${names[state.turn]}",color=Color(0xFFFFD477))
            
            if (undoState != null) TextButton(onClick={undoMove()}) { Text("Отменить ход") }
                if (useHints) TextButton(onClick={requestHint()},enabled=legal.isNotEmpty() && hint==null) { Text("Подсказка",color=if(legal.isNotEmpty()) white else Color.Gray) }
            TextButton(onClick=onBack) { Text("Выход",color=white) }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            for(id in 1..2) {
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(names[id] + if(dealer==id) " • сдаёт" else "",color=white,fontSize=13.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                        repeat(state.hands.getValue(id).size) {
                            Box(Modifier.size(12.dp,20.dp).background(Color(0xFF284A80),RoundedCornerShape(3.dp)).border(1.dp,white,RoundedCornerShape(3.dp)))
                        }
                    }
                    Text("Взятки: ${state.tricks.getValue(id)} • гора: ${totals.getValue(id)}",color=white,fontSize=12.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
            val shown = if(collecting) lastCards else state.trick
            for(id in listOf(1,0,2)) {
                Column(Modifier.width(86.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(names[id],color=white,fontSize=11.sp)
                    val card=shown.firstOrNull { it.playerId==id }?.card
                    if(card!=null) TrainingCard(card, true, null, Modifier.size(44.dp,60.dp))
                    else Box(Modifier.size(44.dp,60.dp).border(1.dp,Color(0xFF62927B),RoundedCornerShape(5.dp)))
                }
            }
        }
        Text(if(state.trick.isEmpty()) lastTrick else "Взятка ${state.completed+1} из 10",color=white,fontSize=12.sp)
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Вы • взятки: ${state.tricks.getValue(0)} • гора: ${totals.getValue(0)}" + if(dealer==0) " • сдаёте" else "",color=white,fontSize=13.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick={showStats=true}) { Text("Статистика",color=white) }
            
            if(state.complete) Button(enabled=!collecting,onClick={
                dealer=Dealer.nextDealer(dealer,3)
                round++
                lastTrick=""
                lastCards=emptyList()
                    history=emptyList()
                    undoState=null
                state=LowTrickPlay.raspass(Dealer.deal(3,dealer),RaspassLeadPolicy.WINNER_LEADS)
            }) { Text("Следующие распасы") }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(66.dp),contentAlignment=Alignment.Center) {
        if(!state.complete) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp,Alignment.CenterHorizontally)) {
                val sortedHand = state.hands.getValue(0).sortedWith(compareBy({handSuitOrder(it.suit)},{it.rank.ordinal}))
                    for((index,card) in sortedHand.withIndex()) {
                        if(index > 0 && sortedHand[index-1].suit != card.suit) Spacer(Modifier.width(4.dp))
                    TrainingCard(card,card in legal,{ if(!collecting && !state.complete && state.turn==0 && card in state.legalCards()) move(card) },Modifier.size(48.dp,66.dp))
                }
            }
        } else {
            Text("Запись в гору: " + RaspassScoring.mountain(state.result().tricks,round,policy).entries.joinToString("   ") { "${names[it.key]} +${it.value}" },color=white)
        }
        }
        Box(Modifier.width(82.dp).height(66.dp),contentAlignment=Alignment.Center) {
                if(collecting && (showContinue || trickDelay==null)) Column(Modifier.fillMaxWidth().height(60.dp).border(1.5.dp,Color(0xFFE8CE89),RoundedCornerShape(9.dp)).clickable { collecting=false }.semantics { contentDescription="Продолжить" },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                    androidx.compose.foundation.Canvas(Modifier.size(23.dp)) {
                        val path=androidx.compose.ui.graphics.Path().apply { moveTo(size.width*0.22f,size.height*0.12f);lineTo(size.width*0.88f,size.height*0.5f);lineTo(size.width*0.22f,size.height*0.88f);close() }
                        drawPath(path,Color(0xFFE8CE89))
                        drawPath(path,Color(0xFFE8CE89),style=androidx.compose.ui.graphics.drawscope.Stroke(width=1.5.dp.toPx(),join=androidx.compose.ui.graphics.StrokeJoin.Round))
                    }
                    Text("Продолжить",color=Color(0xFFE8CE89),fontSize=9.sp,maxLines=1)
                }
            }
        }
    }
}

@Composable
internal fun TrainingCard(card: Card, enabled: Boolean, onClick: (() -> Unit)?, modifier: Modifier) {
    val shape=RoundedCornerShape(5.dp)
    val ink=if(card.suit==Suit.HEARTS || card.suit==Suit.DIAMONDS) Color(0xFFB51E32) else Color(0xFF171B20)
    val label=cardLabel(card)
    val action=if(onClick!=null) Modifier.clickable(enabled=enabled,onClick=onClick) else Modifier
    Box(modifier.background(if(enabled) Color.White else Color(0xFFB4C0B8),shape)
        .border(1.dp,if(enabled) Color(0xFFDBC58A) else Color(0xFF85968B),shape).then(action).padding(4.dp)) {
        Text(label,Modifier.align(Alignment.TopStart),color=ink,fontSize=12.sp,fontWeight=FontWeight.Bold)
        Text(label.takeLast(1),Modifier.align(Alignment.Center),color=ink,fontSize=24.sp)
        Text(label,Modifier.align(Alignment.BottomEnd),color=ink,fontSize=10.sp)
    }
}
