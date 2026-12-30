package com.dizumenkov.prefgm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.compose.runtime.*
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.engine.*

internal class PartyViewModel(application:Application):AndroidViewModel(application) {
    private val preferences=application.getSharedPreferences("interface_settings",android.content.Context.MODE_PRIVATE)
    val store=CheckpointStore(preferences)
    val savedParty = mutableStateOf(store.load())
    val saveError = mutableStateOf(false)
    val saving = mutableStateOf(false)
    val failedCheckpoint = mutableStateOf<PartySave?>(null)
    val recoveryError = mutableStateOf(store.hasCheckpoint() && savedParty.value==null)
    val confirmReplace = mutableStateOf(false)
    val screen = mutableStateOf("menu")
    val returnScreen = mutableStateOf("menu")
    val scorePolicy = mutableStateOf(SessionScorePolicy())
    val gameSettings = mutableStateOf<GameSettings?>(null)
    val controller = mutableStateOf<GameController?>(null)
    val confirmExit = mutableStateOf(false)
    val results = mutableStateOf(emptyList<RoundResult>())
    val accumulatedBoard = mutableStateOf<ScoreBoard?>(null)
    val round = mutableIntStateOf(1)
    val confirmFinish = mutableStateOf(false)
    val finished = mutableStateOf(false)
    val calculator=PoolCalculatorState(preferences)
    var training:TrainingState?=null
    private var tableController:GameController?=null
    private var table:OrdinaryTableState?=null
    fun tableStateFor(current:GameController?):OrdinaryTableState? {
        if(tableController!==current) {
            tableController=current
            table=current?.let{OrdinaryTableState(it)}
        }
        return table
    }
}
