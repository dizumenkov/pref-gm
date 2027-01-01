package com.dizumenkov.prefgm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.Settlement

@Composable
internal fun PoolCalculator(onBack:()->Unit,state:PoolCalculatorState) {
    var byDeal by state.byDeal
    val count=3
    val values=state.values
    var result by state.result
    var classic by state.classic
    var error by state.error
    fun reset() { for(i in values.indices) values[i]="0";result=null;error=false }
    fun name(i:Int)="Игрок ${i+1}"
    val dealState=state.dealState
    androidx.activity.compose.BackHandler(byDeal) { byDeal=false }
    LaunchedEffect(values.toList(),classic,byDeal) { state.persist() }
    if(byDeal) { DealCalculator(onBack={byDeal=false},state=dealState,onSave={state.persist()}); return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Калькулятор пульки",style=MaterialTheme.typography.titleLarge)
        TextButton(onClick={byDeal=true}) { Text("Ввод по раздачам") }
        Text("Введите окончательные записи пули, горы и вистов. Без автоматической помощи и правил отдельных разновидностей.")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {

            TextButton(onClick={reset()}){Text("Очистить")}
            TextButton(onClick=onBack){Text("Назад")}
        }
        for(i in 0 until count) {
            Text(name(i),style=MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                for(j in 0 until count+2) {
                    if(j==i+2) continue
                    val index=i*6+j
                    OutlinedTextField(value=values[index],onValueChange={v->
                        if(v.length<=9 && v.all{it in '0'..'9'}) {values[index]=v;result=null;error=false}
                    },modifier=Modifier.weight(1f),singleLine=true,
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
                        label={Text(when(j){0->"Пуля";1->"Гора";else->"На ${j-1}"})})
                }
            }
        }
        Button(onClick={
            val board=ScoreBoard((0 until count).map { i->
                PlayerScore(i,values[i*6].toIntOrNull()?:0,values[i*6+1].toIntOrNull()?:0,
                    (0 until count).filter{it!=i}.associateWith { j->values[i*6+j+2].toIntOrNull()?:0 })
            })
            error=runCatching { Settlement.calculate(board) }.isFailure
            result=if(error)null else board
        }) { Text("Рассчитать") }
        if(error) Text("Не удалось рассчитать введённые значения",color=MaterialTheme.colorScheme.error)
        result?.let { board->
            val settlement=Settlement.calculate(board)
            Text("Итог в вистах",style=MaterialTheme.typography.titleLarge)
            for((id,amount) in settlement.balances) Row(Modifier.fillMaxWidth()) {
                Text(name(id),Modifier.weight(1f))
                val value=scoreLabel(amount)
                Text((if(amount.numerator>0)"+" else "")+value)
            }
            Text("Контрольная сумма: 0. Вес пули и горы: 10.")
            FilterChip(selected=classic,onClick={classic=!classic},label={Text("Графическая пуля")})
            if(classic) { ClassicPool(board,board.players.map{ name(it.playerId) }) }
        }
    }
}

internal class PoolCalculatorState(private val preferences:android.content.SharedPreferences) {
    val byDeal=mutableStateOf(false)
    val values=mutableStateListOf<String>().apply {
        val raw=if(preferences.getInt("calc_count",3)==3) preferences.getString("calc_values","").orEmpty().split(",") else emptyList()
        repeat(18){i->add(raw.getOrNull(i)?.takeIf{it.length<=9 && it.all(Char::isDigit)} ?: "0")}
    }
    val result=mutableStateOf<ScoreBoard?>(null)
    val classic=mutableStateOf(preferences.getBoolean("calc_classic",false))
    val error=mutableStateOf(false)
    val dealState=DealCalculatorState().apply {
        PartySave.decode(preferences.getString("calc_history",null),allowEmpty=true)?.let { saved ->
            variant.value=saved.settings.variant
            dealer.intValue=saved.nextDealer
            responsibility.value=saved.policy.responsibility
            distribution.value=saved.policy.distribution
            highWhist.value=saved.policy.highWhist
            revision.intValue=if(saved.results.isEmpty())4 else saved.policy.rulesRevision
            tenCheck.value=if(saved.results.isEmpty() && saved.policy.rulesRevision<4)true else saved.policy.tenCheck
            talonPremium.value=saved.policy.talonPremium
            allowWithdraw.value=saved.policy.allowWithdraw
            exit.value=saved.policy.raspassExit
            progression.value=saved.policy.raspass.progression
            price.intValue=saved.policy.raspass.initial
            cap.intValue=saved.policy.raspass.maximum
            results.value=saved.results
        }
    }
    fun persist() {
        val d=dealState
        val n=3
        val settings=GameSettings(d.variant.value,n,10,(1 until n).map{BotSettings("Игрок "+(it+1),Difficulty.MEDIUM)})
        val policy=com.dizumenkov.prefgm.engine.SessionScorePolicy(d.responsibility.value,d.distribution.value,
            com.dizumenkov.prefgm.scoring.RaspassPolicy(d.price.intValue,d.progression.value,d.cap.intValue),rulesRevision=d.revision.intValue,highWhist=d.highWhist.value,tenCheck=d.tenCheck.value,talonPremium=d.talonPremium.value,allowWithdraw=d.allowWithdraw.value,raspassExit=d.exit.value)
        preferences.edit().putInt("calc_count",3).putString("calc_values",values.joinToString(","))
            .putBoolean("calc_classic",classic.value).putString("calc_history",PartySave(settings,policy,d.results.value,d.dealer.intValue).encode()).apply()
    }
}
