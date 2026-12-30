package com.dizumenkov.prefgm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.PlayedCard

@Composable
internal fun ContractGrid(legal:List<Contract>,misere:Boolean,onDismiss:()->Unit,onPass:()->Unit,onMisere:()->Unit,onBid:(Contract)->Unit) {
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(shape=MaterialTheme.shapes.large,modifier=Modifier.widthIn(max=560.dp).fillMaxWidth(.85f)) {
            Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Text("Торговля",style=MaterialTheme.typography.titleMedium)
                for(n in 6..10) Row(horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                    for(strain in Strain.entries) {
                        val c=Contract(n,strain)
                        OutlinedButton(onClick={onBid(c)},enabled=c in legal,modifier=Modifier.weight(1f).heightIn(min=44.dp),
                            contentPadding=PaddingValues(horizontal=2.dp,vertical=0.dp)) { Text(contractLabel(c),maxLines=1) }
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick=onPass,modifier=Modifier.weight(1f)){Text("Пас")}
                    if(misere) Button(onClick=onMisere,modifier=Modifier.weight(1f)){Text("Мизер")}
                    TextButton(onClick=onDismiss){Text("Назад")}
                }
            }
        }
    }
}
@Composable
internal fun RoundJournal(names:List<String>,auction:List<String>,last:List<PlayedCard>,winner:Int?,onDismiss:()->Unit) {
    AlertDialog(onDismissRequest=onDismiss,title={Text("История раздачи")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("Торговля",style=MaterialTheme.typography.titleSmall)
            if(auction.isEmpty())Text("Нет заявок") else auction.forEach{Text(it)}
            HorizontalDivider()
            Text("Последняя завершённая взятка",style=MaterialTheme.typography.titleSmall)
            if(last.isEmpty())Text("Нет завершённых взяток") else {
                last.forEach { Text(names[it.playerId]+" — "+cardLabel(it.card)) }
                winner?.let{Text("Взял: "+names[it])}
            }
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("К столу")}})
}
