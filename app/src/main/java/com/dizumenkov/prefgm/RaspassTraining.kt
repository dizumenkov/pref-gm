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
import com.dizumenkov.prefgm.ai.Lookahead
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
internal fun RaspassTraining(policy: RaspassPolicy, textMode: Boolean, trickDelay: Long?, bots: List<BotSettings>, useHints: Boolean, showContinue: Boolean, speed:Int, onSpeedChange:(Int)->Unit, useTalon:Boolean=false, paused:Boolean=false, training:TrainingState, onBack: () -> Unit) {
    var journal by training.journal
    var dealer by training.dealer
    var round by training.round
    var state by training.state
    var undoState by training.undoState
    var hint by training.hint
    var recommended by training.recommended
    var hintRequested by training.hintRequested
    var collecting by training.collecting
    var lastTrick by training.lastTrick
    var history by training.history
    var lastCards by training.lastCards
    var showStats by training.showStats
    var results by training.results
    var totals by training.totals
    val names = seatNames(bots)
    if(journal) RoundJournal(names,emptyList(),history.lastOrNull().orEmpty(),state.lastWinner,onDismiss={journal=false})
    val handSlots=training.handSlots
    fun move(card: Card) {
        hint = null; hintRequested=false; recommended=null
        val old = state
        val next = old.play(old.turn,card)
        undoState = if (old.turn == 0 && next.completed == old.completed) old else null
        if (next.completed > old.completed) {
            collecting = true
            lastCards = old.trick + PlayedCard(old.turn,card)
            history = history + listOf(lastCards)
            lastTrick = (old.trick.map { cardLabel(it.card) } + cardLabel(card)).joinToString("  ") +
                " — взял: " + names[requireNotNull(next.lastWinner)]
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
        hint = null; recommended=null;hintRequested=false
        state = previous
    }
    LaunchedEffect(state, collecting, showStats, trickDelay,paused,journal) {
        if (showStats || paused || journal) return@LaunchedEffect
        if (collecting) {
            if (trickDelay != null) {
                delay(trickDelay)
                collecting = false
            }
            return@LaunchedEffect
        }
    }
    LaunchedEffect(state,collecting,showStats,paused,journal) {
        if(showStats || paused || journal || collecting)return@LaunchedEffect
        if (!state.complete && state.turn != 0) {
            val pending = state
            if (state !== pending || collecting || showStats) return@LaunchedEffect
            val bot=bots[pending.turn-1]
            val publicHistory=history
            val hand=pending.hands.getValue(pending.turn)
            val card=withContext(Dispatchers.Default) {
                if(pending.currentTalon!=null)RaspassBot.forcedLead(pending.legalCards(),pending.trick,requireNotNull(pending.currentTalon),false) else Lookahead.choose(hand,pending.trick,publicHistory,pending.order,pending.turn,null,null,false,bot,knownDead=pending.revealedTalon,forcedHistory=pending.revealedTalon.map{it.suit})
                    ?: RaspassBot.choose(hand,pending.trick,publicHistory,bot.difficulty)
            }
            if(state===pending && !collecting && !showStats) move(card)
        }
    }
    val legal = if (!journal && !paused && !collecting && !state.complete && state.turn == 0) state.legalCards() else emptyList()
    fun requestHint() {
        if (useHints && !collecting && !state.complete && state.turn == 0) {
            hintRequested=true
        }
    }
    LaunchedEffect(state,hintRequested,showStats,journal,paused) {
        if(!hintRequested || showStats || !useHints || legal.isEmpty()) return@LaunchedEffect
        val pending=state
        val publicHistory=history
        val suggestion=withContext(Dispatchers.Default) {
            val hand=pending.hands.getValue(0)
            val card=if(pending.currentTalon!=null)RaspassBot.forcedLead(pending.legalCards(),pending.trick,requireNotNull(pending.currentTalon),false) else Lookahead.choose(hand,pending.trick,publicHistory,pending.order,0,null,null,false,advisorSettings,knownDead=pending.revealedTalon,forcedHistory=pending.revealedTalon.map{it.suit})
            if(card==null) RaspassAdvisor.advise(hand,pending.trick,publicHistory)
            else {
                val lead=pending.currentTalon?.suit ?: pending.trick.firstOrNull()?.card?.suit
                val high=pending.trick.filter{it.card.suit==lead}.maxOfOrNull{it.card.rank.ordinal}
                val reason=when {
                    pending.legalCards().size==1 -> HintReason.FORCED
                    lead==null -> HintReason.LEAD_RISK
                    card.suit!=lead -> HintReason.DISCARD
                    high!=null && card.rank.ordinal<high -> HintReason.UNDERPLAY
                    else -> HintReason.FOLLOW_RISK
                }
                RaspassHint(card,reason)
            }
        }
        if(state===pending && !showStats) {hint=suggestion;recommended=suggestion.card}
        hintRequested=false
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
            Text("История: № / цена / взятки ("+names.joinToString(", ")+")")
            androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f)) {
                items(results.size) { index ->
                    val result=results[index]
                    Text("${index+1} / ${policy.price(index+1)} / "+(0..2).joinToString(" / "){result.getValue(it).toString()})
                }
            }
        }
        return
    }
    val ink=if(textMode) MaterialTheme.colorScheme.onSurface else Color(0xFFF4F5E9)
    val bg=if(textMode) MaterialTheme.colorScheme.surface else Color(0xFF174D38)
    val gold=Color(0xFFE8CE89)
    val activeSeatId=if(collecting || state.complete) null else state.turn
    fun nextRound() {
        dealer=Dealer.nextDealer(dealer,3);round++;lastTrick="";lastCards=emptyList();history=emptyList();undoState=null
        state=LowTrickPlay.raspass(Dealer.deal(3,dealer),if(useTalon)RaspassLeadPolicy.FIRST_TWO_TALON_SUITS else RaspassLeadPolicy.WINNER_LEADS)
        training.handSlots=state.hands.getValue(0)
    }
    Column(Modifier.fillMaxSize().background(bg,RoundedCornerShape(12.dp)).padding(6.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp),verticalAlignment=Alignment.CenterVertically) {
            Text("Распасы №$round • цена ${policy.price(round)}",Modifier.weight(1f),color=ink,fontSize=14.sp,maxLines=2)
            if(undoState!=null) TextButton(onClick={undoMove()}) { Text("Отмена",color=ink) }
            if(useHints) TextButton(onClick={requestHint()},enabled=legal.isNotEmpty() && hint==null && !hintRequested) { Text(if(hintRequested)"Анализ…" else "Совет",color=ink) }
            TextButton(onClick={journal=true},contentPadding=PaddingValues(horizontal=4.dp)){Text("Журнал",color=ink)}
            TextButton(onClick={showStats=true}) { Text("Статистика",color=ink) }
            TableSpeed(speed,onSpeedChange,ink)
            TextButton(onClick=onBack) { Text("Выход",color=ink) }
        }
        Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically) {
            @Composable fun Side(id:Int) {
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(names[id]+if(dealer==id)" • сдаёт" else "",color=if((!collecting && !state.complete && state.turn==id) || (collecting && state.lastWinner==id))gold else ink,fontSize=14.sp)
                    if(textMode) Text("Карт: ${state.hands.getValue(id).size}",color=ink,fontSize=14.sp) else ClosedTableHand(state.hands.getValue(id).size)
                    Text("Взятки: ${state.tricks.getValue(id)}",color=ink,fontSize=14.sp)
                    Text("Гора: ${totals.getValue(id)}",color=ink,fontSize=14.sp)
                }
            }
            Box(Modifier.weight(0.30f).fillMaxHeight().activeSeat(activeSeatId==1),contentAlignment=Alignment.Center) { Side(1) }
            Column(Modifier.weight(0.40f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp,Alignment.CenterVertically)) {
                Text(if(collecting) "Сбор взятки" else if(state.complete) "Раздача завершена" else "Ход: ${names[state.turn]}",color=gold,fontSize=15.sp,fontWeight=FontWeight.Bold)
                if(collecting) Text("Взятку взял: ${names[requireNotNull(state.lastWinner)]}",color=ink,fontSize=14.sp)
                if(!collecting) state.currentTalon?.let{Text("Прикуп: "+cardLabel(it)+" • масть хода",color=ink,fontSize=14.sp)}
                val shown=if(collecting)lastCards else state.trick
                if(!state.complete || collecting) Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    for(id in listOf(1,0,2)) Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(names[id],color=ink,fontSize=13.sp)
                        val card=shown.firstOrNull{it.playerId==id}?.card
                        if(card!=null) {
                            if(textMode) Text(cardLabel(card),color=ink) else TrainingCard(card,true,null,Modifier.size(48.dp,66.dp))
                        } else if(!textMode) Box(Modifier.size(48.dp,66.dp).border(1.dp,Color(0xFF62927B),RoundedCornerShape(5.dp)))
                    }
                }
                if(state.complete && !collecting) {
                    Text("Запись в гору: "+RaspassScoring.mountain(state.result().tricks,round,policy).entries.joinToString(" • "){names[it.key]+" +"+it.value},color=ink,fontSize=14.sp)
                    Button(onClick={nextRound()}) { Text("Следующие распасы") }
                }
            }
            Box(Modifier.weight(0.30f).fillMaxHeight().activeSeat(activeSeatId==2),contentAlignment=Alignment.Center) { Side(2) }
        }
        Text("Вы • взятки: ${state.tricks.getValue(0)} • гора: ${totals.getValue(0)}"+if(dealer==0)" • сдаёте" else "",color=if(legal.isNotEmpty())gold else ink,fontSize=13.sp)
        Row(Modifier.fillMaxWidth().height(66.dp),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f).fillMaxHeight().activeSeat(activeSeatId==0),contentAlignment=Alignment.Center) {
                TableHand(state.hands.getValue(0),legal,selected=listOfNotNull(recommended),textMode=textMode,ink=ink,capacity=10,normalFace=true,slots=handSlots,onCard={card->if(card in legal)move(card)})
            }
            ContinueSlot(collecting && (showContinue || trickDelay==null)) { collecting=false }
        }
    }
}

@Composable
internal fun TrainingCard(card: Card, enabled: Boolean, onClick: (() -> Unit)?, modifier: Modifier) {
    val shape=RoundedCornerShape(5.dp)
    val ink=if(card.suit==Suit.HEARTS || card.suit==Suit.DIAMONDS) Color(0xFFB51E32) else Color(0xFF171B20)
    val label=cardLabel(card)
    val action=if(onClick!=null) Modifier.clickable(enabled=enabled,onClick=onClick) else Modifier
    BoxWithConstraints(modifier.background(if(enabled) Color.White else Color(0xFFB4C0B8),shape)
        .border(1.dp,if(enabled) Color(0xFFDBC58A) else Color(0xFF85968B),shape).then(action).semantics(mergeDescendants=true){contentDescription=cardDescription(card)}) {
        val w=maxWidth.value
        val h=maxHeight.value
        val rank=label.dropLast(1)
        val suit=label.takeLast(1)+"\uFE0E"
        val rankSize=minOf(w*0.26f,h*0.19f)
        val suitSize=minOf(w*0.55f,h*0.42f)
        Text(rank,Modifier.align(Alignment.TopStart).padding((w*0.08f).dp),color=ink,fontSize=rankSize.sp,lineHeight=rankSize.sp,fontWeight=FontWeight.Bold,maxLines=1)
        Text(suit,Modifier.align(Alignment.Center),color=ink,fontSize=suitSize.sp,lineHeight=suitSize.sp,maxLines=1)
        Text(rank,Modifier.align(Alignment.BottomEnd).padding((w*0.08f).dp),color=ink,fontSize=(rankSize*0.85f).sp,lineHeight=rankSize.sp,maxLines=1)
    }
}

internal class TrainingState(useTalon:Boolean) {
    val journal=mutableStateOf(false)
    val dealer=mutableStateOf(2)
    val round=mutableStateOf(1)
    val state=mutableStateOf(LowTrickPlay.raspass(Dealer.deal(3,dealer.value),if(useTalon)RaspassLeadPolicy.FIRST_TWO_TALON_SUITS else RaspassLeadPolicy.WINNER_LEADS))
    val undoState=mutableStateOf<LowTrickPlay?>(null)
    val hint=mutableStateOf<RaspassHint?>(null)
    val recommended=mutableStateOf<Card?>(null)
    val hintRequested=mutableStateOf(false)
    val collecting=mutableStateOf(false)
    val lastTrick=mutableStateOf("")
    val history=mutableStateOf(emptyList<List<PlayedCard>>())
    val lastCards=mutableStateOf(emptyList<PlayedCard>())
    val showStats=mutableStateOf(false)
    val results=mutableStateOf(emptyList<Map<Int,Int>>())
    val totals=mutableStateOf(mapOf(0 to 0L,1 to 0L,2 to 0L))
    var handSlots=state.value.hands.getValue(0)
}
