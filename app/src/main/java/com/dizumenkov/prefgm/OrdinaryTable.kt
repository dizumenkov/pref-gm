package com.dizumenkov.prefgm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dizumenkov.prefgm.engine.*
import com.dizumenkov.prefgm.ai.ContractBot
import androidx.compose.foundation.clickable
import kotlinx.coroutines.delay
import com.dizumenkov.prefgm.model.*

@Composable
internal fun OrdinaryTable(settings: GameSettings, controller: GameController, textMode: Boolean, moveDelay: Long, trickDelay: Long?, showContinue: Boolean, useHints: Boolean, round: Int, onCompleted: (RoundResult) -> Unit, onNext: () -> Unit, onBack: () -> Unit, onPool: () -> Unit) {
    var viewingTalon by remember(controller) { mutableStateOf(controller.phase==GamePhase.DISCARD) }
    var collecting by remember(controller) { mutableStateOf(false) }
    var lastCards by remember(controller) { mutableStateOf(emptyList<com.dizumenkov.prefgm.rules.PlayedCard>()) }
    var hint by remember(controller) { mutableStateOf<Card?>(null) }
    var revision by remember(controller) { mutableIntStateOf(0) }
    val observation=remember(controller,revision) { controller.observe(0) }
    var discard by remember(controller,revision) { mutableStateOf(emptyList<Card>()) }
    var contract by remember(controller,revision) { mutableStateOf(observation.minimumContract) }
    fun act(id:Int,action:DealAction) {
        val before=controller.observe(0)
        controller.dispatch(id,action)
        if(before.phase==GamePhase.AUCTION && controller.phase==GamePhase.DISCARD) viewingTalon=true
        hint=null
        if(action is DealAction.Play && before.trick.size==2) {
            lastCards=before.trick+com.dizumenkov.prefgm.rules.PlayedCard(requireNotNull(before.turn),action.card)
            collecting=true
        }
        revision++
        if(controller.phase==GamePhase.DEAL_COMPLETED) onCompleted(controller.result())
    }
    LaunchedEffect(controller,revision,collecting,viewingTalon) {
        if(viewingTalon) {
            if(trickDelay!=null) { delay(trickDelay); viewingTalon=false }
            return@LaunchedEffect
        }
        if(collecting) {
            if(trickDelay!=null) { delay(trickDelay); collecting=false }
            return@LaunchedEffect
        }
        val id=controller.actingPlayer() ?: return@LaunchedEffect
        if(id==0) return@LaunchedEffect
        delay(if(controller.canUndo(0)) maxOf(moveDelay,2000L) else moveDelay)
        val o=controller.observe(requireNotNull(controller.turn))
        val difficulty=settings.opponents[id-1].difficulty
        val action=when(o.phase) {
            GamePhase.AUCTION -> {
                val bid=ContractBot.bid(o.hand,o.legalAuctionActions.filterIsInstance<AuctionAction.Bid>().map { it.contract },difficulty)
                DealAction.Auction(if(bid!=null) AuctionAction.Bid(bid) else AuctionAction.Pass)
            }
            GamePhase.DISCARD -> {
                val cards=ContractBot.discard(o.hand,o.minimumContract,o.misere)
                if(o.misere) DealAction.OrderMisere(cards) else DealAction.Order(cards,requireNotNull(o.minimumContract))
            }
            GamePhase.WHISTING -> if(controller.awaitingDefenseMode()) DealAction.ChooseOpen(true) else DealAction.Defend(if(DefenseChoice.PASS in controller.legalDefenseChoices() && o.hand.count { it.rank==Rank.ACE || it.rank==Rank.KING }<2) DefenseChoice.PASS else DefenseChoice.WHIST)
            GamePhase.PLAYING -> DealAction.Play(ContractBot.choose(o.hand,o.trick,controller.publicTrickHistory(),if(o.misere)null else o.contract,o.declarer,o.playerId,difficulty,o.misere))
            else -> return@LaunchedEffect
        }
        act(id,action)
    }
    val counts=controller.publicHandCounts()
    val talon=controller.publicTalon()
    val myTurn=controller.actingPlayer()==0 && !collecting && !viewingTalon
    val activeCards=if(myTurn && observation.phase==GamePhase.PLAYING) controller.observe(requireNotNull(controller.turn)).legalCards else emptyList()
    val openHands=controller.openHands()
    val ordering=myTurn && observation.phase==GamePhase.DISCARD
    fun selectCard(card:Card) {
        if(ordering) {
            discard=if(card in discard) discard-card else if(discard.size<2) discard+card else discard
        } else if(myTurn && card in activeCards) act(0,DealAction.Play(card))
    }
    fun contractLabel(c:Contract):String = c.tricks.toString()+when(c.strain){Strain.SPADES->"♠";Strain.CLUBS->"♣";Strain.DIAMONDS->"♦";Strain.HEARTS->"♥";Strain.NO_TRUMP->"БК"}
    fun bidLabel(a:AuctionAction):String=when(a){AuctionAction.Pass->"Пас";AuctionAction.Misere->"Мизер";is AuctionAction.Bid->contractLabel(a.contract)}

    val names=(0 until settings.playerCount).map { opponentName(it) }
    val ink=if(textMode) MaterialTheme.colorScheme.onSurface else Color(0xFFF4F5E9)
    val background=if(textMode) MaterialTheme.colorScheme.surface else Color(0xFF174D38)
    val hand=observation.hand.sortedWith(compareBy({handSuitOrder(it.suit)},{it.rank.ordinal}))
    val variant=when(settings.variant){GameVariant.SOCHI->"Сочинка";GameVariant.LENINGRAD->"Ленинградка";GameVariant.ROSTOV->"Ростовка"}
    hint?.let { card ->
        AlertDialog(onDismissRequest={hint=null},title={Text("Рекомендуемый ход")},
            text={Text(cardLabel(card)+" — рекомендация ИИ на основании доступных карт и истории взяток.")},
            confirmButton={TextButton(onClick={hint=null}){Text("Понятно")}})
    }
    Column(Modifier.fillMaxSize().background(background,RoundedCornerShape(12.dp)).padding(8.dp),
        verticalArrangement=Arrangement.SpaceBetween) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("$variant • Раздача $round • Пуля ${settings.pulyaLimit}",color=ink)
            Spacer(Modifier.weight(1f))
            if(controller.canUndo(0) && !collecting) TextButton(onClick={
                controller.undo(0);hint=null;revision++
            }) { Text("Отмена хода",color=ink) }
            if(useHints && myTurn && observation.phase==GamePhase.PLAYING && activeCards.isNotEmpty()) TextButton(onClick={
                val o=controller.observe(requireNotNull(controller.turn))
                hint=ContractBot.choose(o.hand,o.trick,controller.publicTrickHistory(),if(o.misere)null else o.contract,o.declarer,o.playerId,Difficulty.HARD,o.misere)
            }) { Text("Подсказка",color=ink) }
            TextButton(onClick=onPool){Text("Пулька",color=ink)}
            TextButton(onClick=onBack){Text("Выход",color=ink)}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            for(id in 1 until settings.playerCount) {
                val sittingOut=settings.playerCount==4 && observation.dealer==id
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(names[id]+if(observation.dealer==id)" • сдаёт" else "",color=if(!collecting && controller.actingPlayer()==id) Color(0xFFE8CE89) else ink,fontSize=13.sp)
                    if(observation.phase==GamePhase.AUCTION || observation.phase==GamePhase.DISCARD) observation.auctionHistory.lastOrNull { it.first==id }?.let { Text(bidLabel(it.second),color=ink,fontSize=12.sp) }
                    observation.defenseChoices[id]?.let { Text(when(it){DefenseChoice.WHIST->"Вист";DefenseChoice.PASS->"Пас";DefenseChoice.HALF_WHIST->"Полвиста"},color=ink,fontSize=12.sp) }
                    if(sittingOut) Text("Не играет",color=ink,fontSize=12.sp)
                    else if(id in openHands) {
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                            for(card in openHands.getValue(id).sortedWith(compareBy({handSuitOrder(it.suit)},{it.rank.ordinal}))) {
                                val enabled=myTurn && observation.turn==id && card in activeCards
                                if(textMode) Text(cardLabel(card),color=ink,modifier=Modifier.clickable(enabled=enabled){selectCard(card)})
                                else TrainingCard(card,true,if(enabled) ({selectCard(card)}) else null,Modifier.size(28.dp,40.dp))
                            }
                        }
                    }
                    else if(textMode) Text("${counts.getValue(id)} закрытых карт",color=ink)
                    else Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                        repeat(counts.getValue(id)) { Box(Modifier.size(10.dp,19.dp).background(Color(0xFF284A80),RoundedCornerShape(3.dp)).border(1.dp,Color.White,RoundedCornerShape(3.dp))) }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            if(observation.phase==GamePhase.AUCTION) {
            Text("Прикуп",color=ink,fontSize=12.sp)
            if(textMode) Text("2 закрытые карты",color=ink)
            else Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                repeat(2) { Box(Modifier.size(26.dp,32.dp).background(Color(0xFF284A80),RoundedCornerShape(5.dp)).border(1.dp,Color.White,RoundedCornerShape(5.dp))) }
            }
            } else if(talon.isNotEmpty() && viewingTalon) {
                if(textMode) Text("Прикуп: "+talon.joinToString(" "){cardLabel(it)},color=ink)
                else Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("Прикуп",color=ink,fontSize=12.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        for(card in talon) TrainingCard(card,true,null,Modifier.size(48.dp,66.dp))
                    }
                }
            }
            Text(if(collecting) "Сбор взятки" else (if(controller.isOpenDefense()) "Открытый вист • " else "")+"Ход: "+(observation.turn?.let { names[it] } ?: "—"),color=ink)

            if(viewingTalon) {
                // Continue is placed in the lower control row.
            } else when(observation.phase) {
                GamePhase.AUCTION -> if(myTurn) {
                    var expanded by remember { mutableStateOf(false) }
                    Row {
                        TextButton(onClick={act(0,DealAction.Auction(AuctionAction.Pass))}) { Text("Пас",color=ink) }
                        if(AuctionAction.Misere in observation.legalAuctionActions) TextButton(onClick={act(0,DealAction.Auction(AuctionAction.Misere))}) { Text("Мизер",color=ink) }
                        Box {
                            Button(onClick={expanded=true},enabled=observation.legalAuctionActions.any { it is AuctionAction.Bid }) { Text("Заявка") }
                            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                                for(bid in observation.legalAuctionActions.filterIsInstance<AuctionAction.Bid>()) DropdownMenuItem(text={Text(bidLabel(bid))},onClick={expanded=false;act(0,DealAction.Auction(bid))})
                            }
                        }
                    }
                }
                GamePhase.DISCARD -> if(ordering) {
                    Text("Выберите две карты для сноса: ${discard.size}/2",color=ink)
                    if(discard.isNotEmpty()) Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text("Снос:",color=ink,fontSize=12.sp)
                        for(card in discard) {
                            if(textMode) Text(cardLabel(card),color=ink,modifier=Modifier.clickable { selectCard(card) })
                            else TrainingCard(card,true,{selectCard(card)},Modifier.size(48.dp,66.dp).border(2.dp,Color(0xFFFFD477),RoundedCornerShape(5.dp)))
                        }
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        if(!observation.misere) {
                            var expanded by remember { mutableStateOf(false) }
                            Box {
                                TextButton(onClick={expanded=true}) { Text(contract?.let{contractLabel(it)} ?: "Заказ",color=ink) }
                                DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                                    for(c in Contract.all().filter { it>=requireNotNull(observation.minimumContract) }) DropdownMenuItem(text={Text(contractLabel(c))},onClick={contract=c;expanded=false})
                                }
                            }
                        }
                        Button(colors=ButtonDefaults.buttonColors(disabledContainerColor=Color(0xFF426B59),disabledContentColor=Color(0xFFBBCBC2)),enabled=discard.size==2,onClick={
                            act(0,if(observation.misere) DealAction.OrderMisere(discard) else DealAction.Order(discard,requireNotNull(contract)))
                        }) { Text("Заказать") }
                    }
                }
                GamePhase.WHISTING -> if(myTurn && controller.awaitingDefenseMode()) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={act(0,DealAction.ChooseOpen(true))}) { Text("В открытую") }
                    Button(onClick={act(0,DealAction.ChooseOpen(false))}) { Text("В закрытую") }
                } else if(myTurn) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={act(0,DealAction.Defend(DefenseChoice.WHIST))}) { Text(if(controller.awaitingReturnWhist()) "Вернуть вист" else "Вист") }
                    if(DefenseChoice.HALF_WHIST in controller.legalDefenseChoices()) Button(onClick={act(0,DealAction.Defend(DefenseChoice.HALF_WHIST))}) { Text("Полвиста") }
                    if(DefenseChoice.PASS in controller.legalDefenseChoices()) Button(onClick={act(0,DealAction.Defend(DefenseChoice.PASS))}) { Text(if(controller.awaitingReturnWhist()) "Подтвердить полвиста" else "Пас") }
                }
                GamePhase.PLAYING -> {
                    Text(observation.contract?.let{contractLabel(it)} ?: if(observation.misere)"Мизер" else "Распасы",color=ink)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        for(played in if(collecting) lastCards else observation.trick) Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(names[played.playerId],color=ink,fontSize=11.sp)
                            if(textMode) Text(cardLabel(played.card),color=ink) else TrainingCard(played.card,true,null,Modifier.size(48.dp,66.dp))
                        }
                    }
                }
                GamePhase.DEAL_COMPLETED -> {
                    Text(if((controller.result() as? RoundResult.Ordinary)?.result?.conceded==true) if((controller.result() as? RoundResult.Ordinary)?.result?.defenseChoices?.containsValue(DefenseChoice.HALF_WHIST)==true) "Полвиста — игра принята" else "Оба пас — игра принята" else "Раздача завершена",color=ink)
                    if(!collecting) Button(onClick=onNext) { Text("Следующая раздача") }
                    if(collecting) Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        for(played in lastCards) Text(cardLabel(played.card),color=ink)
                    }
                }
                else -> Unit
            }
            if(observation.tricks.isNotEmpty()) Text(observation.tricks.entries.joinToString(" • "){names[it.key]+": "+it.value},color=ink,fontSize=12.sp)
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text("Вы"+if(observation.dealer==0)" • сдаёте" else "",color=if(myTurn) Color(0xFFE8CE89) else ink)
            Spacer(Modifier.weight(1f))

        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(66.dp),contentAlignment=Alignment.Center) {
        if(hand.isEmpty()) Text(if(settings.playerCount==4 && observation.dealer==0) "Вы сдающий, в этой раздаче не играете" else "Карты разыграны",color=ink)
        else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp,Alignment.CenterHorizontally)) {
            for((index,card) in hand.withIndex()) {
                if(index>0 && hand[index-1].suit!=card.suit) Spacer(Modifier.width(4.dp))
                val enabled=ordering || (myTurn && card in activeCards)
                val selected=card in discard
                val modifier=Modifier.size(48.dp,66.dp).then(if(selected) Modifier.border(3.dp,Color(0xFFFFD477),RoundedCornerShape(5.dp)) else Modifier)
                if(textMode) Text((if(selected)"✓ " else "")+cardLabel(card),color=ink,modifier=Modifier.clickable(enabled=enabled){selectCard(card)}.padding(6.dp))
                else Box {
                    TrainingCard(card,enabled || observation.phase==GamePhase.AUCTION,{selectCard(card)},modifier)
                    if(selected) Text("✓",color=Color(0xFFB51E32),modifier=Modifier.align(Alignment.Center))
                }
            }
        }
        }
        Box(Modifier.width(82.dp).height(66.dp),contentAlignment=Alignment.Center) {
                if((collecting || viewingTalon) && (showContinue || trickDelay==null)) Column(Modifier.fillMaxWidth().height(60.dp).border(1.5.dp,Color(0xFFE8CE89),RoundedCornerShape(9.dp)).clickable { if(viewingTalon) viewingTalon=false else collecting=false }.semantics { contentDescription="Продолжить" },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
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
