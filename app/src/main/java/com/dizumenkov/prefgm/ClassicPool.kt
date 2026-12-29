package com.dizumenkov.prefgm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.dizumenkov.prefgm.model.ScoreBoard
import kotlin.math.*

@Composable
internal fun ClassicPool(board: ScoreBoard) {
    val ink=MaterialTheme.colorScheme.onSurface
    val paper=MaterialTheme.colorScheme.surface
    Canvas(Modifier.fillMaxWidth().height(260.dp)) {
        val n=board.players.size
        val center=Offset(size.width/2,size.height/2)
        val radius=minOf(size.width,size.height)*0.46f
        val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color=ink.toArgb()
            textAlign=android.graphics.Paint.Align.CENTER
            textSize=12.dp.toPx()
        }
        fun point(angle:Double,r:Float)=Offset(center.x+cos(angle).toFloat()*r,center.y+sin(angle).toFloat()*r)
        fun label(value:String,at:Offset) {
            drawContext.canvas.nativeCanvas.drawText(value,at.x,at.y+paint.textSize/3,paint)
        }
        drawCircle(paper,radius,center)
        for(f in listOf(1f,.70f,.38f)) drawCircle(ink,radius*f,center,style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        for((i,player) in board.players.withIndex()) {
            val angle=PI/2+2*PI*i/n
            val boundary=angle+PI/n
            drawLine(ink,point(boundary,radius*.38f),point(boundary,radius),1.dp.toPx())
            label(if(player.playerId==0)"Вы" else opponentName(player.playerId),point(angle,radius*1.05f))
            label("Г: ${player.mountain}",point(angle,radius*.84f))
            label("П: ${player.pulya}",point(angle,radius*.54f))
            val others=board.players.filter { it.playerId!=player.playerId }
            for((j,other) in others.withIndex()) {
                val a=angle+(j-(others.size-1)/2.0)*(PI/n)*.62
                label("${opponentName(other.playerId)}: ${player.whists[other.playerId] ?: 0}",point(a,radius*.27f))
            }
        }
    }
    Text("Г — гора, П — пуля; висты указаны на соответствующего соперника (С0 — Вы).",style=MaterialTheme.typography.bodySmall)
}
