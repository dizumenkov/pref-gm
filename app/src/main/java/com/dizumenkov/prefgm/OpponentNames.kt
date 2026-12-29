package com.dizumenkov.prefgm

internal fun opponentName(id:Int):String = listOf("Вы","Трус","Балбес","Бывалый")[id]

internal fun seatNames(bots:List<com.dizumenkov.prefgm.model.BotSettings>):List<String> = listOf("Вы")+bots.mapIndexed { index, bot ->
    if(bots.count{it.name==bot.name}>1) bot.name+" "+(index+1) else bot.name
}
