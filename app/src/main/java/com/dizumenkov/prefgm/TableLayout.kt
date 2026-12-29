package com.dizumenkov.prefgm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dizumenkov.prefgm.model.*

@Composable
internal fun TableHand(cards:List<Card>, legal:List<Card>, selected:List<Card> = emptyList(),
                       textMode:Boolean, ink:Color, capacity:Int=12, normalFace:Boolean=false, onCard:(Card)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(66.dp),contentAlignment=Alignment.Center) {
        val width=minOf(48.dp, ((maxWidth-((capacity-1)*4+24).dp)/capacity).coerceAtLeast(1.dp))
        val sorted=cards.sortedWith(compareBy({handSuitOrder(it.suit)},{it.rank.ordinal}))
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically) {
            for((i,card) in sorted.withIndex()) {
                if(i>0 && sorted[i-1].suit!=card.suit) Spacer(Modifier.width(4.dp))
                val modifier=Modifier.size(width,width*1.375f).then(if(card in selected) Modifier.border(2.dp,Color(0xFFE8CE89),RoundedCornerShape(5.dp)) else Modifier)
                if(textMode) Box(modifier.clickable(enabled=card in legal){onCard(card)},contentAlignment=Alignment.Center) {
                    Text((if(card in selected)"✓" else "")+cardLabel(card),color=ink,fontSize=(width.value*0.30f).coerceAtMost(13f).sp,maxLines=1)
                } else TrainingCard(card,normalFace || card in legal,if(card in legal) ({onCard(card)}) else null,modifier)
            }
        }
    }
}

@Composable
internal fun OpenTableHand(cards:List<Card>, legal:List<Card>, textMode:Boolean, ink:Color, onCard:(Card)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        val columns=if(maxWidth>=150.dp) 5 else 4
        val rows=((cards.size+columns-1)/columns).coerceAtLeast(1)
        val heightWidth=if(constraints.hasBoundedHeight) ((maxHeight-(rows-1).dp*3)/rows/1.375f).coerceAtLeast(1.dp) else 36.dp
        val width=minOf(36.dp,((maxWidth-(columns-1).dp*3)/columns).coerceAtLeast(1.dp),heightWidth)
        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)) {
            for(row in cards.sortedWith(compareBy({handSuitOrder(it.suit)},{it.rank.ordinal})).chunked(columns)) {
                Row(horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                    for(card in row) {
                        if(textMode) Box(Modifier.size(width,width*1.375f).clickable(enabled=card in legal){onCard(card)},contentAlignment=Alignment.Center) {
                            Text(cardLabel(card),color=ink,fontSize=(width.value*0.36f).sp,maxLines=1)
                        } else TrainingCard(card,true,if(card in legal) ({onCard(card)}) else null,Modifier.size(width,width*1.375f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClosedTableHand(count:Int) {
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
    val width=minOf(9.dp,((maxWidth-(count-1).coerceAtLeast(0).dp*2)/count.coerceAtLeast(1)).coerceAtLeast(1.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
        repeat(count) { Box(Modifier.size(width,width*2).background(Color(0xFF284A80),RoundedCornerShape(3.dp)).border(1.dp,Color.White,RoundedCornerShape(3.dp))) }
    }
}
}
