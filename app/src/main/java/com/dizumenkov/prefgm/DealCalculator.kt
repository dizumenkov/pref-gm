package com.dizumenkov.prefgm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.engine.*
import com.dizumenkov.prefgm.scoring.*

@Composable
private fun <T> Choice(label:String, value:T, options:List<T>, format:(T)->String, change:(T)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick={expanded=true}) { Text("$label: ${format(value)}") }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
            for(option in options) DropdownMenuItem(text={Text(format(option))},onClick={change(option);expanded=false})
        }
    }
}

@Composable
internal fun DealCalculator(onBack:()->Unit,state:DealCalculatorState,onSave:()->Unit) {
    val count=3
    var variant by state.variant
    var dealer by state.dealer
    var declarer by state.declarer
    var kind by state.kind
    var contract by state.contract
    var defense by state.defense
    var responsibility by state.responsibility
    var distribution by state.distribution
    var highWhist by state.highWhist
    var revision by state.revision
    var tenCheck by state.tenCheck
    var premium by state.talonPremium
    var premiumUnits by state.premiumUnits
    var exit by state.exit
    var allowWithdraw by state.allowWithdraw
    var progression by state.progression
    var price by state.price
    var cap by state.cap
    var results by state.results
    val taken=state.taken
    LaunchedEffect(variant,dealer,responsibility,distribution,highWhist,revision,tenCheck,premium,exit,allowWithdraw,progression,price,cap,results) { onSave() }
    val active=(1..count).map{(dealer+it)%count}
    val player=declarer.takeIf{it in active} ?: active.first()
    val defenders=(1..2).map{(player+it)%3}
    val withdrawn=kind==0 && defense==5
    val conceded=kind==0 && defense in 3..4
    val valid=withdrawn || conceded || active.sumOf{taken[it]}==10
    val settings=GameSettings(variant,count,10,(1 until count).map{BotSettings("Игрок ${it+1}",Difficulty.MEDIUM)})
    val policy=SessionScorePolicy(responsibility,distribution,RaspassPolicy(price,progression,cap),rulesRevision=revision,highWhist=highWhist,tenCheck=tenCheck,talonPremium=premium,raspassExit=exit,allowWithdraw=allowWithdraw)
    val board=SessionScoring.preview(settings,results,policy)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text("Калькулятор — по раздачам",style=MaterialTheme.typography.titleLarge)
        Text("Предварительные правила счёта, без закрытия пули и помощи.")
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            TextButton(onClick=onBack){Text("Назад")}

            if(results.isEmpty()) Choice("Вид",variant,GameVariant.entries,{when(it){GameVariant.SOCHI->"Сочинка";GameVariant.LENINGRAD->"Ленинградка";GameVariant.ROSTOV->"Ростовка"}},{variant=it;responsibility=if(it==GameVariant.SOCHI)WhistResponsibility.FULL else WhistResponsibility.HALF;distribution=if(it==GameVariant.SOCHI)WhistDistribution.GREEDY else WhistDistribution.GENTLEMAN})
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            if(results.isEmpty()) Choice("Вист",responsibility,WhistResponsibility.entries,{if(it==WhistResponsibility.FULL)"Ответственный" else "Полуответственный"},{responsibility=it})
            if(results.isEmpty()) Choice("Висты",distribution,WhistDistribution.entries,::whistDistributionLabel,{distribution=it})
            if(results.isEmpty()) Choice("8–9",highWhist,HighWhistRule.entries,{if(it==HighWhistRule.SECOND)"Второй" else "Оба"},{highWhist=it})
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            if(results.isEmpty()) Choice("Распасы",progression,RaspassProgression.entries,{when(it){RaspassProgression.CONSTANT->"Постоянная";RaspassProgression.ARITHMETIC->"1–2–3";RaspassProgression.GEOMETRIC->"1–2–4"}},{progression=it})
            if(results.isEmpty()) Choice("Цена",price,(1..10).filter{it<=cap},{it.toString()},{price=it})
            if(results.isEmpty()) Choice("Максимум",cap,listOf(10,20,50,100).filter{it>=price},{it.toString()},{cap=it})
        }
        if(results.isEmpty()) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                FilterChip(selected=tenCheck,onClick={tenCheck=!tenCheck;defense=0},label={Text("10 проверяется")})
                FilterChip(selected=premium,onClick={premium=!premium},label={Text("Премия прикупа")})
                FilterChip(selected=allowWithdraw,onClick={allowWithdraw=!allowWithdraw;defense=0},label={Text("Без трёх")})
            }
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                FilterChip(selected=exit.requireMade,onClick={exit=exit.copy(requireMade=!exit.requireMade)},label={Text("Без подсада")})
                FilterChip(selected=exit.requireWhist,onClick={exit=exit.copy(requireWhist=!exit.requireWhist)},label={Text("Вистованная")})
            }
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                FilterChip(selected=exit.misereExits,onClick={exit=exit.copy(misereExits=!exit.misereExits)},label={Text("Мизер — выход")})
                FilterChip(selected=exit.zeroExits,onClick={exit=exit.copy(zeroExits=!exit.zeroExits)},label={Text("Ноль — выход")})
            }
        }
        if(results.isNotEmpty()) Text("Правила зафиксированы до очистки истории.")
        HorizontalDivider()
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Choice("Сдающий",dealer,(0 until count).toList(),{(it+1).toString()},{dealer=it})
            Choice("Игра",kind,listOf(0,1,2),{listOf("Контракт","Мизер","Распасы")[it]},{kind=it;defense=0})
            if(kind!=2) Choice("Играющий",player,active,{(it+1).toString()},{declarer=it})
        }
        if(kind==0) {
            Choice("Контракт",contract,Contract.all(),::contractLabel,{contract=it;defense=0})
            val labels=listOf("Оба вист","Вист игрока ${defenders[0]+1}","Вист игрока ${defenders[1]+1}","Оба пас","Полвиста игрока ${defenders[1]+1}","Без трёх")
            val options=(if(tenCheck && contract.tricks==10)listOf(0) else if(contract.tricks<=7)(0..4).toList() else (0..3).toList())+if(allowWithdraw)listOf(5) else emptyList()
            Choice("Защита",defense,options,{labels[it]},{defense=it})
            if(premium && !withdrawn && defense!=3) Choice("Премия",premiumUnits,(0..3).toList(),{(it*10).toString()},{premiumUnits=it})
        }
        if(!conceded && !withdrawn) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for(id in active) Choice("Взятки ${id+1}",taken[id],(0..10).toList(),{it.toString()},{taken[id]=it})
        }
        if(!valid) Text("Сумма взяток должна быть 10",color=MaterialTheme.colorScheme.error)
        Button(enabled=valid,onClick={
            val tricks=active.associateWith{taken[it]}
            val result=when(kind) {
                1->RoundResult.Misere(LowTrickResult(LowTrickMode.MISERE,player,tricks))
                2->RoundResult.Raspass(LowTrickResult(LowTrickMode.RASPASS,null,tricks))
                else->{
                    val choices=defenders.mapIndexed{i,id->id to when(defense){0->DefenseChoice.WHIST;1,2->if(i==defense-1)DefenseChoice.WHIST else DefenseChoice.PASS;4->if(i==1)DefenseChoice.HALF_WHIST else DefenseChoice.PASS;else->DefenseChoice.PASS}}.toMap()
                    RoundResult.Ordinary(DealResult(player,contract,if(conceded || withdrawn)emptyMap() else tricks,if(withdrawn)emptyMap() else choices,conceded,withdrawn,if(premium && !withdrawn && defense!=3)premiumUnits else 0))
                }
            }
            results=results+result;dealer=(dealer+1)%count;premiumUnits=0;for(i in taken.indices)taken[i]=0;onSave()
        }) { Text("Добавить раздачу") }
        Text("Раздач: ${results.size}")
        Row {
            TextButton(enabled=results.isNotEmpty(),onClick={results=results.dropLast(1);dealer=(dealer+count-1)%count;onSave()}){Text("Удалить последнюю")}
            TextButton(onClick={results=emptyList();dealer=0;revision=4;onSave()}){Text("Очистить")}
        }
        for((i,r) in results.withIndex()) Text("${i+1}. "+when(r){is RoundResult.Ordinary->contractLabel(r.result.contract)+" "+r.result.tricks;is RoundResult.Misere->"Мизер "+r.result.tricks;is RoundResult.Raspass->"Распасы "+r.result.tricks})
        if(board!=null) {
            HorizontalDivider()
            val balances=SessionScoring.settle(settings,board,policy).balances
            for(p in board.players) Text("Игрок ${p.playerId+1}: пуля ${p.pulya}, гора ${p.mountain}, итог ${scoreLabel(balances.getValue(p.playerId))}")
            ClassicPool(board,board.players.map{"Игрок "+(it.playerId+1)})
        }
    }
}

internal class DealCalculatorState {
    val variant=mutableStateOf(GameVariant.SOCHI)
    val dealer=mutableIntStateOf(0)
    val declarer=mutableIntStateOf(0)
    val kind=mutableIntStateOf(0)
    val contract=mutableStateOf(Contract(6,Strain.SPADES))
    val defense=mutableIntStateOf(0)
    val responsibility=mutableStateOf(WhistResponsibility.FULL)
    val distribution=mutableStateOf(WhistDistribution.GREEDY)
    val highWhist=mutableStateOf(HighWhistRule.SECOND)
    val revision=mutableIntStateOf(4)
    val tenCheck=mutableStateOf(true)
    val talonPremium=mutableStateOf(false)
    val premiumUnits=mutableIntStateOf(0)
    val allowWithdraw=mutableStateOf(false)
    val exit=mutableStateOf(RaspassExitPolicy())
    val progression=mutableStateOf(RaspassProgression.CONSTANT)
    val price=mutableIntStateOf(1)
    val cap=mutableIntStateOf(100)
    val results=mutableStateOf(emptyList<RoundResult>())
    val taken=mutableStateListOf(0,0,0)
}
