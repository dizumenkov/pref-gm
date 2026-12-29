package com.dizumenkov.prefgm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.dizumenkov.prefgm.model.ScoreBoard

@Composable
internal fun ClassicPool(board: ScoreBoard) {
    val ink=MaterialTheme.colorScheme.onSurface
    val paper=MaterialTheme.colorScheme.surface
    Canvas(Modifier.fillMaxWidth().height(260.dp)) {
        val n=board.players.size
        val margin=12.dp.toPx()
        val w=size.width-2*margin
        val h=size.height-2*margin
        if(w<=0 || h<=0 || n !in 3..4) return@Canvas
        val x=margin
        val y=margin
        val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color=ink.toArgb()
            textAlign=android.graphics.Paint.Align.CENTER
        }
        fun line(x1:Float,y1:Float,x2:Float,y2:Float) {
            drawLine(ink,Offset(x1,y1),Offset(x2,y2),1.dp.toPx())
        }
        fun label(value:String,cx:Float,cy:Float,maxWidth:Float,bold:Boolean=false,maxHeight:Float=Float.MAX_VALUE) {
            paint.typeface=if(bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            paint.textSize=minOf(12.dp.toPx(),maxHeight*.8f)
            val measured=paint.measureText(value)
            if(measured>maxWidth && measured>0f) paint.textSize*=maxWidth/measured
            drawContext.canvas.nativeCanvas.drawText(value,cx,cy-(paint.ascent()+paint.descent())/2,paint)
        }
        drawRect(paper,Offset(x,y),Size(w,h))
        drawRect(ink,Offset(x,y),Size(w,h),style=Stroke(1.dp.toPx()))
        fun panel(index:Int,left:Float,top:Float,pw:Float,ph:Float) {
            val player=board.players[index]
            val cx=left+pw/2
            val pad=8.dp.toPx()
            val a=top+ph*.22f
            val b=top+ph*.42f
            val c=top+ph*.62f
            label(opponentName(player.playerId),cx,top+ph*.11f,pw-pad,true)
            line(left,a,left+pw,a)
            label("Гора: ${player.mountain}",cx,(a+b)/2,pw-pad)
            line(left,b,left+pw,b)
            label("Пуля: ${player.pulya}",cx,(b+c)/2,pw-pad)
            line(left,c,left+pw,c)
            val others=board.players.filter { it.playerId!=player.playerId }
            val step=(top+ph-c)/others.size
            for((j,other) in others.withIndex()) {
                val value=player.whists[other.playerId] ?: 0
                label("${opponentName(other.playerId)}: $value",cx,c+step*(j+.5f),pw-pad,maxHeight=step)
            }
        }
        if(n==3) {
            // Two opponents above; the human seat spans the bottom.
            val topH=h*.53f
            line(x,y+topH,x+w,y+topH)
            line(x+w/2,y,x+w/2,y+topH)
            panel(1,x,y,w/2,topH)
            panel(2,x+w/2,y,w/2,topH)
            panel(0,x,y+topH,w,h-topH)
        } else {
            val halfW=w/2
            val halfH=h/2
            line(x+halfW,y,x+halfW,y+h)
            line(x,y+halfH,x+w,y+halfH)
            panel(1,x,y,halfW,halfH)
            panel(2,x+halfW,y,halfW,halfH)
            panel(0,x,y+halfH,halfW,halfH)
            panel(3,x+halfW,y+halfH,halfW,halfH)
        }
    }
    Text("Висты в каждом секторе записаны на указанного участника.",style=MaterialTheme.typography.bodySmall)
}
