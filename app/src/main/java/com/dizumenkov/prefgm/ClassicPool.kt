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

/** Traditional rectangular score sheet: outer whists, mountain, pool, central seat labels. */
@Composable
internal fun ClassicPool(board: ScoreBoard, names:List<String> = board.players.map { opponentName(it.playerId) }) {
    val ink=MaterialTheme.colorScheme.onSurface
    val paper=MaterialTheme.colorScheme.surface
    Canvas(Modifier.fillMaxWidth().height(260.dp)) {
        val players=board.players.sortedBy { it.playerId }
        val n=players.size
        val margin=10.dp.toPx()
        val w=size.width-2*margin
        val h=size.height-2*margin
        if(n !in 3..4 || w<=0f || h<=0f) return@Canvas
        fun at(x:Float,y:Float)=Offset(margin+w*x,margin+h*y)
        fun line(x1:Float,y1:Float,x2:Float,y2:Float) {
            drawLine(ink,at(x1,y1),at(x2,y2),1.dp.toPx())
        }
        val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color=ink.toArgb()
            textAlign=android.graphics.Paint.Align.CENTER
        }
        fun label(value:String,x:Float,y:Float,width:Float,height:Float,bold:Boolean=false) {
            paint.typeface=if(bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            paint.textSize=minOf(12.dp.toPx(),h*height*.75f)
            val measured=paint.measureText(value)
            val available=w*width-4.dp.toPx()
            if(measured>0f) paint.textSize*=minOf(1f,available.coerceAtLeast(1f)/measured)
            val point=at(x,y)
            drawContext.canvas.nativeCanvas.drawText(value,point.x,point.y-(paint.ascent()+paint.descent())/2,paint)
        }
        drawRect(paper,at(0f,0f),Size(w,h))
        drawRect(ink,at(0f,0f),Size(w,h),style=Stroke(1.dp.toPx()))
        // Three-seat sheet is the traditional U-shaped sheet rotated so the human is at the bottom.
        // Four-seat sheet has a closed set of concentric rectangles.
        for(d in listOf(.16f,.32f)) {
            line(d,if(n==3)0f else d,d,1f-d)
            line(d,1f-d,1f-d,1f-d)
            line(1f-d,1f-d,1f-d,if(n==3)0f else d)
            if(n==4) line(d,d,1f-d,d)
        }
        line(0f,1f,.5f,.5f)
        line(1f,1f,.5f,.5f)
        if(n==4) {
            line(0f,0f,.5f,.5f)
            line(1f,0f,.5f,.5f)
        } else line(.5f,0f,.5f,.5f)

        // Divide the outer whist strip into one cell per opposing seat.
        val splits=if(n==3) listOf(.5f) else listOf(.39f,.61f)
        for(t in splits) {
            line(0f,t,.16f,t)
            line(.84f,t,1f,t)
            line(t,.84f,t,1f)
            if(n==4) line(t,0f,t,.16f)
        }
        fun seat(index:Int,side:String) {
            val player=players[index]
            val name=names[player.playerId]
            val others=players.filter { it.playerId!=player.playerId }
            val positions=if(n==3) listOf(.29f,.71f) else listOf(.25f,.5f,.75f)
            when(side) {
                "left" -> {
                    label(name,.39f,if(n==3).32f else .45f,.15f,.11f,true)
                    label("П: ${player.pulya}",.385f,.55f,.12f,.10f)
                    label("Г: ${player.mountain}",.24f,.5f,.15f,.13f)
                }
                "right" -> {
                    label(name,.61f,if(n==3).32f else .5f,.15f,.11f,true)
                    label("П: ${player.pulya}",.615f,.55f,.12f,.10f)
                    label("Г: ${player.mountain}",.76f,.5f,.15f,.13f)
                }
                "bottom" -> {
                    label(name,.5f,.62f,.24f,.11f,true)
                    label("П: ${player.pulya}",.5f,.66f,.18f,.07f)
                    label("Г: ${player.mountain}",.5f,.79f,.40f,.08f)
                }
                "top" -> {
                    label(name,.5f,.38f,.24f,.11f,true)
                    label("П: ${player.pulya}",.5f,.34f,.18f,.07f)
                    label("Г: ${player.mountain}",.5f,.21f,.40f,.08f)
                }
            }
            for((j,other) in others.withIndex()) {
                val value="${names[other.playerId]}: ${player.whists[other.playerId] ?: 0}"
                val t=positions[j]
                when(side) {
                    "left" -> label(value,.08f,t,.155f,.12f)
                    "right" -> label(value,.92f,t,.155f,.12f)
                    "bottom" -> label(value,t,.92f,if(n==3).36f else .21f,.13f)
                    "top" -> label(value,t,.08f,.21f,.13f)
                }
            }
        }
        seat(0,"bottom")
        seat(1,"left")
        seat(2,"right")
        if(n==4) seat(3,"top")
        val center=at(.5f,.5f)
        val radius=minOf(13.dp.toPx(),h*.055f,w*.035f)
        drawCircle(paper,radius,center)
        drawCircle(ink,radius,center,style=Stroke(1.dp.toPx()))
        label(board.dealNumber.toString(),.5f,.5f,2*radius/w,2*radius/h,true)
    }
    Text("Г — гора, П — пуля, внешние сектора — направленные висты. В центре — число раздач.",style=MaterialTheme.typography.bodySmall)
}
