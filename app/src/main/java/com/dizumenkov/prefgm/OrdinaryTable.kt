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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dizumenkov.prefgm.engine.GameController
import com.dizumenkov.prefgm.model.*

@Composable
internal fun OrdinaryTable(settings: GameSettings, controller: GameController, textMode: Boolean, onBack: () -> Unit, onPool: () -> Unit) {
    val observation=controller.observe(0)
    val names=listOf("Вы")+settings.opponents.map { it.name }
    val ink=if(textMode) MaterialTheme.colorScheme.onSurface else Color(0xFFF4F5E9)
    val background=if(textMode) MaterialTheme.colorScheme.surface else Color(0xFF174D38)
    val hand=observation.hand.sortedWith(compareBy({handSuitOrder(it.suit)},{it.rank.ordinal}))
    val variant=when(settings.variant){GameVariant.SOCHI->"Сочинка";GameVariant.LENINGRAD->"Ленинградка";GameVariant.ROSTOV->"Ростовка"}
    Column(Modifier.fillMaxSize().background(background,RoundedCornerShape(12.dp)).padding(8.dp),
        verticalArrangement=Arrangement.SpaceBetween) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("$variant • Пуля ${settings.pulyaLimit}",color=ink)
            Spacer(Modifier.weight(1f))
            TextButton(onClick=onPool){Text("Пулька",color=ink)}
            TextButton(onClick=onBack){Text("Выход",color=ink)}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            for(id in 1 until settings.playerCount) {
                val sittingOut=settings.playerCount==4 && observation.dealer==id
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(names[id]+if(observation.dealer==id)" • сдаёт" else "",color=ink,fontSize=13.sp)
                    if(sittingOut) Text("Не играет",color=ink,fontSize=12.sp)
                    else if(textMode) Text("10 закрытых карт",color=ink)
                    else Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                        repeat(10) { Box(Modifier.size(10.dp,19.dp).background(Color(0xFF284A80),RoundedCornerShape(3.dp)).border(1.dp,Color.White,RoundedCornerShape(3.dp))) }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Text("Прикуп",color=ink)
            if(textMode) Text("2 закрытые карты",color=ink)
            else Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                repeat(2) { Box(Modifier.size(36.dp,48.dp).background(Color(0xFF284A80),RoundedCornerShape(5.dp)).border(1.dp,Color.White,RoundedCornerShape(5.dp))) }
            }
            Text("Первый ход в торговле: "+(observation.turn?.let { names[it] } ?: "—"),color=ink)
            Text("Торговля — следующий этап",color=ink,fontSize=12.sp)
        }
        Text("Вы"+if(observation.dealer==0)" • сдаёте" else "",color=ink)
        if(hand.isEmpty()) Text("Вы сдающий, в этой раздаче не играете",color=ink)
        else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp,Alignment.CenterHorizontally)) {
            for((index,card) in hand.withIndex()) {
                if(index>0 && hand[index-1].suit!=card.suit) Spacer(Modifier.width(4.dp))
                if(textMode) Text(cardLabel(card),color=ink,modifier=Modifier.padding(6.dp))
                else TrainingCard(card,true,null,Modifier.size(48.dp,66.dp))
            }
        }
    }
}
