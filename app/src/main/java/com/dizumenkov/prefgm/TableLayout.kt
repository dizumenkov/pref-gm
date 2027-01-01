package com.dizumenkov.prefgm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.dizumenkov.prefgm.model.*

internal val advisorSettings = BotSettings("Советник",Difficulty.HARD,50,100)
internal val handCardOrder = compareBy<Card> { handSuitOrder(it.suit) }.thenByDescending { it.rank.ordinal }

@Composable
internal fun FixedTrickCards(played:List<com.dizumenkov.prefgm.rules.PlayedCard>,left:Int,right:Int,names:List<String>,textMode:Boolean,ink:Color) {
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        val w=minOf(48.dp,((maxWidth-8.dp)/3).coerceAtLeast(1.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.Top) {
            for(id in listOf(left,0,right)) Column(Modifier.width(w).padding(top=if(id==0) 18.dp else 0.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(names[id],color=ink,fontSize=13.sp,maxLines=1)
                val card=played.firstOrNull{it.playerId==id}?.card
                val first=played.firstOrNull()?.playerId==id
                val highlight=Modifier.border(3.dp,Color(0xFFFFD477),RoundedCornerShape(5.dp))
                Box(Modifier.size(w,if(textMode) 24.dp else w*1.375f),contentAlignment=Alignment.Center) {
                    if(card!=null) {
                        if(textMode) Text(cardLabel(card),color=if(first) Color(0xFFFFD477) else ink,fontWeight=if(first) FontWeight.Bold else FontWeight.Normal)
                        else TrainingCard(card,true,null,Modifier.fillMaxSize().then(if(first) highlight else Modifier))
                    }
                }
            }
        }
    }
}

@Composable
internal fun TableHand(cards:List<Card>, legal:List<Card>, selected:List<Card> = emptyList(),
                       textMode:Boolean, ink:Color, capacity:Int=12, normalFace:Boolean=false, slots:List<Card> = cards, onCard:(Card)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(66.dp),contentAlignment=Alignment.Center) {
        val width=minOf(48.dp, ((maxWidth-((capacity-1)*4+24).dp)/capacity).coerceAtLeast(1.dp))
        val sorted=(slots+cards).distinct().sortedWith(handCardOrder)
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically) {
            for((i,card) in sorted.withIndex()) {
                if(i>0 && sorted[i-1].suit!=card.suit) Spacer(Modifier.width(4.dp))
                val modifier=Modifier.size(width,width*1.375f).then(if(card in selected) Modifier.border(3.dp,Color(0xFFFFD477),RoundedCornerShape(5.dp)) else if(card in legal && normalFace) Modifier.border(2.dp,Color(0xFF79B99A),RoundedCornerShape(5.dp)) else Modifier)
                if(card !in cards) { Spacer(Modifier.size(width,width*1.375f));continue }
                if(textMode) Box(modifier.clickable(enabled=card in legal){onCard(card)}.semantics(mergeDescendants=true){contentDescription=cardDescription(card)},contentAlignment=Alignment.Center) {
                    Text((if(card in selected)"✓" else "")+cardLabel(card),color=ink,fontSize=(width.value*0.30f).coerceAtMost(13f).sp,maxLines=1)
                } else TrainingCard(card,normalFace || card in legal,if(card in legal) ({onCard(card)}) else null,modifier)
            }
        }
    }
}

@Composable
internal fun OpenTableHand(cards:List<Card>, legal:List<Card>, textMode:Boolean, ink:Color, recommended:Card?=null, onCard:(Card)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        val columns=if(maxWidth>=150.dp) 5 else 4
        val rows=((cards.size+columns-1)/columns).coerceAtLeast(1)
        val heightWidth=if(constraints.hasBoundedHeight) ((maxHeight-(rows-1).dp*3)/rows/1.375f).coerceAtLeast(1.dp) else 36.dp
        val width=minOf(36.dp,((maxWidth-(columns-1).dp*3)/columns).coerceAtLeast(1.dp),heightWidth)
        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)) {
            for(row in cards.sortedWith(handCardOrder).chunked(columns)) {
                Row(horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                    for(card in row) {
                        if(textMode) Box(Modifier.size(width,width*1.375f).clickable(enabled=card in legal){onCard(card)}.semantics(mergeDescendants=true){contentDescription=cardDescription(card)},contentAlignment=Alignment.Center) {
                            Text(cardLabel(card),color=ink,fontSize=(width.value*0.36f).sp,maxLines=1)
                        } else TrainingCard(card,true,if(card in legal) ({onCard(card)}) else null,Modifier.size(width,width*1.375f).then(if(card==recommended)Modifier.border(3.dp,Color(0xFFFFD477),RoundedCornerShape(5.dp)) else if(card in legal)Modifier.border(2.dp,Color(0xFF79B99A),RoundedCornerShape(5.dp)) else Modifier))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClosedTableHand(count:Int) {
    BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants=true){contentDescription="Закрытые карты: $count"},contentAlignment=Alignment.Center) {
    val width=minOf(9.dp,((maxWidth-(count-1).coerceAtLeast(0).dp*2)/count.coerceAtLeast(1)).coerceAtLeast(1.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
        repeat(count) { Box(Modifier.size(width,width*2).background(Color(0xFF284A80),RoundedCornerShape(3.dp)).border(1.dp,Color.White,RoundedCornerShape(3.dp))) }
    }
}
}

/** Compact speed selector shared by both game tables. */
@Composable
internal fun TableSpeed(speed:Int, onSpeedChange:(Int)->Unit, ink:Color) {
    var expanded by remember { mutableStateOf(false) }
    val labels=listOf("Быстрая","Обычная","Медленная","Ручная")
    Box {
        TextButton(onClick={expanded=true},contentPadding=PaddingValues(horizontal=6.dp,vertical=0.dp)) {
            Text(labels[speed.coerceIn(0,3)]+" ▾",color=ink,fontSize=14.sp,maxLines=1)
        }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
            for((index,label) in labels.withIndex()) {
                DropdownMenuItem(text={Text((if(index==speed)"✓  " else "    ")+label)},
                    onClick={expanded=false;onSpeedChange(index)})
            }
        }
    }
}

@Composable
internal fun ContinueSlot(visible:Boolean,onContinue:()->Unit) {
    val gold=Color(0xFFE8CE89)
    Box(Modifier.width(82.dp).height(66.dp),contentAlignment=Alignment.Center) {
        if(visible) Column(Modifier.fillMaxWidth().height(60.dp).border(1.5.dp,gold,RoundedCornerShape(9.dp)).clickable(onClick=onContinue).semantics{contentDescription="Продолжить"},
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(23.dp)) {
                val path=androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width*.22f,size.height*.12f);lineTo(size.width*.88f,size.height*.5f);lineTo(size.width*.22f,size.height*.88f);close()
                }
                drawPath(path,gold)
                drawPath(path,gold,style=androidx.compose.ui.graphics.drawscope.Stroke(width=1.5.dp.toPx(),join=androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            Text("Продолжить",color=gold,fontSize=11.sp,maxLines=1)
        }
    }
}
