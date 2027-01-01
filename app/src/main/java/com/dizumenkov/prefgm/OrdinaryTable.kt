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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dizumenkov.prefgm.engine.*
import com.dizumenkov.prefgm.ai.ContractBot
import com.dizumenkov.prefgm.ai.Lookahead
import com.dizumenkov.prefgm.ai.RaspassBot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import kotlinx.coroutines.delay
import com.dizumenkov.prefgm.model.*

@Composable
internal fun OrdinaryTable(settings: GameSettings, controller: GameController, textMode: Boolean, trickDelay: Long?, showContinue: Boolean, useHints: Boolean, round: Int, onCompleted: (RoundResult) -> Unit, onNext: () -> Unit, onBack: () -> Unit, onPool: () -> Unit, speed:Int, onSpeedChange:(Int)->Unit, tableState:OrdinaryTableState,paused:Boolean=false) {
    var journal by tableState.journal
    var viewingTalon by tableState.viewingTalon
    var collecting by tableState.collecting
    var lastCards by tableState.lastCards
    var hint by tableState.hint
    var hintRequested by tableState.hintRequested
    var revision by tableState.revision
    var discard by tableState.discard
    var contract by tableState.contract
    var recommended by tableState.recommended
    var handSlots by tableState.handSlots
    val observation=remember(controller,revision) { controller.observe(0) }
    fun act(id:Int,action:DealAction) {
        val before=controller.observe(0)
        controller.dispatch(id,action)
        if(before.phase==GamePhase.AUCTION && controller.phase==GamePhase.DISCARD) { viewingTalon=true;handSlots=controller.observe(0).hand }
        hint=null;hintRequested=false;recommended=null;discard=emptyList();contract=controller.observe(0).minimumContract
        if(action is DealAction.Play && before.trick.size==2) {
            lastCards=before.trick+com.dizumenkov.prefgm.rules.PlayedCard(requireNotNull(before.turn),action.card)
            collecting=true
        }
        revision++
        if(controller.phase==GamePhase.DEAL_COMPLETED) onCompleted(controller.result())
    }
    LaunchedEffect(controller,revision,collecting,viewingTalon,trickDelay,paused,journal) {
        if(paused || journal)return@LaunchedEffect
        if(viewingTalon) {
            if(trickDelay!=null) { delay(trickDelay); viewingTalon=false }
            return@LaunchedEffect
        }
        if(collecting) {
            if(trickDelay!=null) { delay(trickDelay); collecting=false }
            return@LaunchedEffect
        }
    }
    LaunchedEffect(controller,revision,collecting,viewingTalon,paused,journal) {
        if(paused || journal || collecting || viewingTalon)return@LaunchedEffect
        val id=controller.actingPlayer() ?: return@LaunchedEffect
        if(id==0) return@LaunchedEffect
        val o=controller.observe(requireNotNull(controller.turn))
        val bot=settings.opponents[id-1]
        val difficulty=bot.difficulty
        val action=when(o.phase) {
            GamePhase.AUCTION -> {
                val advice=withContext(Dispatchers.Default) { ContractBot.auction(o.hand,o.legalAuctionActions.filterIsInstance<AuctionAction.Bid>().map{it.contract},AuctionAction.Misere in o.legalAuctionActions,bot) }
                DealAction.Auction(if(advice.misere) AuctionAction.Misere else advice.contract?.let{AuctionAction.Bid(it)} ?: AuctionAction.Pass)
            }
            GamePhase.DISCARD -> {
                val order=withContext(Dispatchers.Default) { ContractBot.order(o.hand,o.minimumContract,o.misere,bot) }
                if(o.misere) DealAction.OrderMisere(order.discard) else DealAction.Order(order.discard,requireNotNull(order.contract))
            }
            GamePhase.WHISTING -> if(controller.awaitingDefenseMode()) DealAction.ChooseOpen(preferOpen(o.hand,o.contract,bot)) else DealAction.Defend(recommendDefense(o.hand,o.contract,controller.legalDefenseChoices(),bot,controller.awaitingReturnWhist()))
            GamePhase.PLAYING -> {
                val order=(1..settings.playerCount).map{(o.dealer+it)%settings.playerCount}.filter{settings.playerCount==3 || it!=o.dealer}
                val history=controller.publicTrickHistory()
                val contract=if(o.misere)null else o.contract
                val visible=controller.openHands()
                val revealed=controller.revealedRaspassTalon()
                val forced=controller.currentRaspassTalon()
                val dead=controller.ownDiscard(id)+revealed
                val talon=controller.publicTalon()
                val card=withContext(Dispatchers.Default) {
                    if(forced!=null) RaspassBot.forcedLead(o.legalCards,o.trick,forced,settings.playerCount==4)
                    else Lookahead.choose(o.hand,o.trick,history,order,o.playerId,contract,o.declarer,o.misere,bot,knownHands=visible,knownDead=dead,knownTalon=talon,forcedHistory=revealed.map{it.suit})
                        ?: ContractBot.choose(o.hand,o.trick,history,contract,o.declarer,o.playerId,difficulty,o.misere)
                }
                DealAction.Play(card)
            }
            else -> return@LaunchedEffect
        }
        act(id,action)
    }
    val activeSeatId=if(collecting || viewingTalon || observation.phase==GamePhase.DEAL_COMPLETED) null else observation.turn
    val counts=controller.publicHandCounts()
    val talon=controller.publicTalon()
    val myTurn=controller.actingPlayer()==0 && !collecting && !viewingTalon && !journal && !paused
    val activeCards=if(myTurn && observation.phase==GamePhase.PLAYING) controller.observe(requireNotNull(controller.turn)).legalCards else emptyList()
    val openHands=controller.openHands()
    val ordering=myTurn && observation.phase==GamePhase.DISCARD
    fun selectCard(card:Card) {
        if(ordering) {
            discard=if(card in discard) discard-card else if(discard.size<2) discard+card else discard
        } else if(myTurn && card in activeCards) act(0,DealAction.Play(card))
    }
    fun bidLabel(a:AuctionAction):String=when(a){AuctionAction.Pass->"Пас";AuctionAction.Misere->"Мизер";is AuctionAction.Bid->contractLabel(a.contract)}

    val names=seatNames(settings.opponents)
    val winner=if(collecting)controller.lastTrickWinner() else null
    val ink=if(textMode) MaterialTheme.colorScheme.onSurface else Color(0xFFF4F5E9)
    val background=if(textMode) MaterialTheme.colorScheme.surface else Color(0xFF174D38)
    val hand=observation.hand.sortedWith(handCardOrder)
    val variant=when(settings.variant){GameVariant.SOCHI->"Сочинка";GameVariant.LENINGRAD->"Ленинградка";GameVariant.ROSTOV->"Ростовка"}
    LaunchedEffect(controller,revision,hintRequested,journal,paused) {
        if(!hintRequested || !useHints || !myTurn) return@LaunchedEffect
        val o=controller.observe(requireNotNull(controller.turn))
        val profile=advisorSettings
        val history=controller.publicTrickHistory()
        val defense=controller.legalDefenseChoices()
        val choosingMode=controller.awaitingDefenseMode()
        val order=(1..settings.playerCount).map{(o.dealer+it)%settings.playerCount}.filter{settings.playerCount==3 || it!=o.dealer}
        val visible=controller.openHands()
        val revealed=controller.revealedRaspassTalon()
        val forced=controller.currentRaspassTalon()
        val dead=controller.ownDiscard(0)+revealed
        val publicTalon=controller.publicTalon()
        val returning=controller.awaitingReturnWhist()
        var suggestedCard:Card?=null
        val advice=withContext(Dispatchers.Default) {
            when(o.phase) {
                GamePhase.AUCTION -> {
                    val choice=ContractBot.auction(o.hand,o.legalAuctionActions.filterIsInstance<AuctionAction.Bid>().map{it.contract},AuctionAction.Misere in o.legalAuctionActions,profile)
                    when {
                        choice.misere -> "Мизер. Низкая оценка риска взяток после моделирования прикупа; успех не гарантирован."
                        choice.contract!=null -> "Заявка: "+contractLabel(requireNotNull(choice.contract))+". Учтены возможные прикупы и варианты сноса."
                        else -> "Пас. По модели достаточно надёжной заявки не найдено."
                    }
                }
                GamePhase.DISCARD -> {
                    val result=ContractBot.order(o.hand,o.minimumContract,o.misere,profile)
                    "Снести: "+result.discard.joinToString(" "){cardLabel(it)}+". Заказать: "+(result.contract?.let{contractLabel(it)} ?: "Мизер")+". Рекомендация по перебору вариантов сноса."
                }
                GamePhase.WHISTING -> {
                    if(choosingMode) "Рекомендация: "+(if(preferOpen(o.hand,o.contract,profile))"в открытую" else "в закрытую")+". Оценка предварительная."
                    else {
                        val choice=recommendDefense(o.hand,o.contract,defense,profile,returning)
                        "Рекомендация: "+when(choice){DefenseChoice.WHIST->if(returning)"Вернуть вист" else "Вист";DefenseChoice.PASS->if(returning)"Подтвердить полвиста" else "Пас";DefenseChoice.HALF_WHIST->"Полвиста"}+". Учтены разрешённые действия и сила руки."
                    }
                }
                GamePhase.PLAYING -> {
                    val contract=if(o.misere)null else o.contract
                    val simulated=if(forced!=null)RaspassBot.forcedLead(o.legalCards,o.trick,forced,settings.playerCount==4) else Lookahead.choose(o.hand,o.trick,history,order,o.playerId,contract,o.declarer,o.misere,profile,knownHands=visible,knownDead=dead,knownTalon=publicTalon,forcedHistory=revealed.map{it.suit})
                    val card=simulated ?: ContractBot.choose(o.hand,o.trick,history,contract,o.declarer,o.playerId,profile.difficulty,o.misere)
                    suggestedCard=card
                    "Ход: "+cardLabel(card)+". "+if(forced!=null) "Учтена масть прикупа." else if(simulated!=null && o.legalCards.size>1) "Учтены возможные расклады и последующие взятки." else "Учтены допустимые ходы и история розыгрыша."
                }
                else -> null
            }
        }
        hint=advice;recommended=suggestedCard;hintRequested=false
    }
    if(journal) RoundJournal(names,observation.auctionHistory.map{(id,bid)->names[id]+" — "+bidLabel(bid)},controller.publicTrickHistory().lastOrNull().orEmpty(),controller.lastTrickWinner(),onDismiss={journal=false})
    hint?.let { advice ->
        AlertDialog(onDismissRequest={hint=null},title={Text("Рекомендация ИИ")},
            text={Text(advice)},
            confirmButton={TextButton(onClick={hint=null}){Text("Понятно")}})
    }
    Column(Modifier.fillMaxSize().background(background,RoundedCornerShape(12.dp)).padding(6.dp),
        verticalArrangement=Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth().height(44.dp),verticalAlignment=Alignment.CenterVertically) {
            Text("$variant • №$round • Пуля ${settings.pulyaLimit}",Modifier.weight(1f),color=ink,fontSize=14.sp,maxLines=2)
            // Header gives remaining width to controls.
            TextButton(onClick={journal=true},contentPadding=PaddingValues(horizontal=4.dp)) { Text("Журнал",color=ink) }
            if(controller.canUndo(0) && !collecting) TextButton(onClick={
                controller.undo(0);hint=null;recommended=null;hintRequested=false;revision++
            }) { Text("Отмена",color=ink) }
            if(useHints && myTurn && observation.phase in listOf(GamePhase.AUCTION,GamePhase.DISCARD,GamePhase.WHISTING,GamePhase.PLAYING)) TextButton(onClick={hintRequested=true},enabled=!hintRequested && hint==null) { Text(if(hintRequested)"Анализ…" else "Совет",color=ink) }
            TableSpeed(speed,onSpeedChange,ink)
            TextButton(onClick=onPool){Text("Пулька",color=ink)}
            TextButton(onClick=onBack){Text("Выход",color=ink)}
        }
        val opponents=(1 until settings.playerCount).filterNot { settings.playerCount==4 && observation.dealer==it }
        val sideOrder=if(opponents.size==3) opponents.sortedByDescending { it in openHands } else opponents
        val left=sideOrder.filterIndexed { index,_->index%2==0 }
        val right=sideOrder.filterIndexed { index,_->index%2==1 }
        Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(if(left.any{it in openHands})0.34f else 0.30f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                for(id in left) Box(Modifier.weight(if(id in openHands)2f else 1f).fillMaxWidth().activeSeat(activeSeatId==id),contentAlignment=Alignment.Center) {
                    OpponentPanel(id,names[id],observation,counts.getValue(id),openHands[id],myTurn,activeCards,collecting,activeSeatId,textMode,ink,::bidLabel,::selectCard,recommended,winner)
                }
            }
            Column(Modifier.weight(if(openHands.isEmpty())0.40f else 0.34f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp,Alignment.CenterVertically)) {
            if(observation.phase==GamePhase.AUCTION) {
            Text("Прикуп",color=ink,fontSize=14.sp)
            if(textMode) Text("2 закрытые карты",color=ink)
            else Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                repeat(2) { Box(Modifier.size(26.dp,32.dp).background(Color(0xFF284A80),RoundedCornerShape(5.dp)).border(1.dp,Color.White,RoundedCornerShape(5.dp))) }
            }
            } else if(talon.isNotEmpty() && viewingTalon) {
                if(textMode) Text("Прикуп: "+talon.joinToString(" "){cardLabel(it)},color=ink)
                else Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("Прикуп",color=ink,fontSize=14.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        for(card in talon) TrainingCard(card,true,null,Modifier.size(48.dp,66.dp))
                    }
                }
            }
            Text(if(collecting) "Взятку взял: "+(winner?.let{names[it]} ?: "—") else "Ход: "+(observation.turn?.let { names[it] } ?: "—"),color=ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
            if(!collecting) controller.currentRaspassTalon()?.let{Text("Прикуп: "+cardLabel(it)+" • масть хода",color=ink,fontSize=14.sp)}
            if(controller.isOpenDefense()) Text("Открытый вист",color=ink,fontSize=13.sp)

            if(viewingTalon) {
                // Continue is placed in the lower control row.
            } else when(observation.phase) {
                GamePhase.AUCTION -> if(myTurn) {
                    var expanded by remember { mutableStateOf(false) }
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        Button(onClick={act(0,DealAction.Auction(AuctionAction.Pass))}) { Text("Пас") }
                        Button(onClick={expanded=true}) { Text("Заявка") }
                    }
                    if(expanded) ContractGrid(observation.legalAuctionActions.filterIsInstance<AuctionAction.Bid>().map{it.contract},
                        AuctionAction.Misere in observation.legalAuctionActions, onDismiss={expanded=false}, onPass={expanded=false;act(0,DealAction.Auction(AuctionAction.Pass))},
                        onMisere={expanded=false;act(0,DealAction.Auction(AuctionAction.Misere))},
                        onBid={expanded=false;act(0,DealAction.Auction(AuctionAction.Bid(it)))})
                }
                GamePhase.DISCARD -> if(ordering) {
                    Text("Снос: ${discard.size}/2",color=ink,fontSize=13.sp)
                    if(discard.isNotEmpty()) Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text("Снос:",color=ink,fontSize=14.sp)
                        for(card in discard) {
                            if(textMode) Text(cardLabel(card),color=ink,modifier=Modifier.clickable { selectCard(card) })
                            else TrainingCard(card,true,{selectCard(card)},Modifier.size(48.dp,66.dp).border(2.dp,Color(0xFFFFD477),RoundedCornerShape(5.dp)))
                        }
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        if(!observation.misere) {
                            var expanded by remember { mutableStateOf(false) }
                            Box {
                                Button(onClick={expanded=true},contentPadding=PaddingValues(horizontal=10.dp,vertical=4.dp)) { Text((contract?.let{contractLabel(it)} ?: "Заказ")+" ▾",fontWeight=FontWeight.Bold) }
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
                GamePhase.WHISTING -> {
                    Text(observation.contract?.let{contractLabel(it)} ?: if(observation.misere)"Мизер" else "",color=Color(0xFFE8CE89),fontSize=18.sp,fontWeight=FontWeight.Bold)
                    if(myTurn) {
                    var expanded by remember { mutableStateOf(false) }
                    Button(onClick={expanded=true}) { Text("Защита ▾") }
                    DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                        if(controller.awaitingDefenseMode()) {
                            for(open in listOf(true,false)) DropdownMenuItem(text={Text(if(open)"В открытую" else "В закрытую")},onClick={expanded=false;act(0,DealAction.ChooseOpen(open))})
                        } else for(choice in controller.legalDefenseChoices()) {
                            val label=when(choice){
                                DefenseChoice.WHIST->if(controller.awaitingReturnWhist())"Вернуть вист" else "Вист"
                                DefenseChoice.PASS->if(controller.awaitingReturnWhist())"Подтвердить полвиста" else "Пас"
                                DefenseChoice.HALF_WHIST->"Полвиста"
                            }
                            DropdownMenuItem(text={Text(label)},onClick={expanded=false;act(0,DealAction.Defend(choice))})
                        }
                    }
                }
                    }
                GamePhase.PLAYING -> {
                    Text(observation.contract?.let{contractLabel(it)} ?: if(observation.misere)"Мизер" else "Распасы",color=Color(0xFFE8CE89),fontSize=18.sp,fontWeight=FontWeight.Bold)
                    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                        val w=minOf(48.dp,((maxWidth-8.dp)/3).coerceAtLeast(1.dp))
                        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            for(played in if(collecting) lastCards else observation.trick) Column(Modifier.width(w),horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(names[played.playerId],color=ink,fontSize=13.sp,maxLines=1)
                                if(textMode) Text(cardLabel(played.card),color=ink) else TrainingCard(played.card,true,null,Modifier.size(w,w*1.375f))
                            }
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
                        }
            Column(Modifier.weight(if(right.any{it in openHands})0.34f else 0.30f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                for(id in right) Box(Modifier.weight(if(id in openHands)2f else 1f).fillMaxWidth().activeSeat(activeSeatId==id),contentAlignment=Alignment.Center) {
                    OpponentPanel(id,names[id],observation,counts.getValue(id),openHands[id],myTurn,activeCards,collecting,activeSeatId,textMode,ink,::bidLabel,::selectCard,recommended,winner)
                }
                if(settings.playerCount==4 && observation.dealer!=0) Text(names[observation.dealer]+" • сдаёт"+(observation.tricks[observation.dealer]?.let{" • взятки: $it"} ?: ""),color=if(winner==observation.dealer)Color(0xFFE8CE89) else ink,fontSize=13.sp)
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text("Вы"+(if(observation.declarer==0 && observation.phase !in listOf(GamePhase.AUCTION,GamePhase.DISCARD)) " • "+(observation.contract?.let{contractLabel(it)} ?: if(observation.misere)"Мизер" else "") else "")+(observation.tricks[0]?.let{" • взятки: $it"} ?: "")+if(observation.dealer==0)" • сдаёте" else "",color=if(myTurn || winner==0) Color(0xFFE8CE89) else ink,fontSize=13.sp)
            Spacer(Modifier.weight(1f))

        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(66.dp).activeSeat(activeSeatId==0),contentAlignment=Alignment.Center) {
        if(hand.isEmpty()) Text(if(settings.playerCount==4 && observation.dealer==0) "Вы сдающий, в этой раздаче не играете" else "Карты разыграны",color=ink)
        else TableHand(if(ordering)hand-discard.toSet() else hand,if(ordering)hand-discard.toSet() else activeCards,listOfNotNull(recommended),textMode,ink,normalFace=true,slots=handSlots,onCard=::selectCard)
        }
        ContinueSlot((collecting || viewingTalon) && (showContinue || trickDelay==null)) { if(viewingTalon)viewingTalon=false else collecting=false }
        }
    }
}

@Composable
private fun OpponentPanel(id:Int,name:String,o:PlayerObservation,count:Int,cards:List<Card>?,myTurn:Boolean,
                          legal:List<Card>,collecting:Boolean,actor:Int?,textMode:Boolean,ink:Color,
                          bidLabel:(AuctionAction)->String,onCard:(Card)->Unit,recommended:Card?,winner:Int?) {
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)) {
        Text(name+if(o.dealer==id)" • сдаёт" else "",color=if((!collecting && actor==id) || winner==id) Color(0xFFE8CE89) else ink,fontSize=14.sp)
        val status=if(o.phase==GamePhase.AUCTION || o.phase==GamePhase.DISCARD) o.auctionHistory.lastOrNull{it.first==id}?.let{bidLabel(it.second)}
            else if(o.declarer==id) "Играет "+(o.contract?.let{contractLabel(it)} ?: if(o.misere)"мизер" else "") else o.defenseChoices[id]?.let{when(it){DefenseChoice.WHIST->"Вист";DefenseChoice.PASS->"Пас";DefenseChoice.HALF_WHIST->"Полвиста"}}
        if(cards!=null) OpenTableHand(cards,if(myTurn && o.turn==id) legal else emptyList(),textMode,ink,recommended,onCard)
        else if(textMode) Text("Карт: $count",color=ink,fontSize=14.sp)
        else ClosedTableHand(count)
        if(status!=null) Text(status,color=ink,fontSize=14.sp)
        o.tricks[id]?.let{Text("Взятки: $it",color=ink,fontSize=14.sp)}
    }
}

private fun preferOpen(hand:List<Card>,contract:Contract?,bot:BotSettings):Boolean =
    contract!=null && ContractBot.preferOpen(hand,contract,bot.riskLevel)

private fun recommendDefense(hand:List<Card>,contract:Contract?,legal:List<DefenseChoice>,bot:BotSettings,returning:Boolean):DefenseChoice {
    require(legal.isNotEmpty())
    if(legal.size==1)return legal.first()
    val c=requireNotNull(contract)
    val strength=ContractBot.defenseStrength(hand,c)
    val minimum=when(c.tricks){6->4;7->2;else->1}
    val threshold=minimum/2.0+(50-bot.riskLevel)/100.0+if(returning)0.25 else 0.0
    return when {
        strength>=threshold && DefenseChoice.WHIST in legal -> DefenseChoice.WHIST
        strength>=threshold*0.5 && DefenseChoice.HALF_WHIST in legal -> DefenseChoice.HALF_WHIST
        DefenseChoice.PASS in legal -> DefenseChoice.PASS
        else -> legal.first()
    }
}
