package com.dizumenkov.prefgm

import androidx.compose.runtime.*
import com.dizumenkov.prefgm.engine.GameController
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.rules.PlayedCard

internal class OrdinaryTableState(controller:GameController) {
    val journal=mutableStateOf(false)
    val viewingTalon=mutableStateOf(controller.phase==GamePhase.DISCARD)
    val collecting=mutableStateOf(false)
    val lastCards=mutableStateOf(emptyList<PlayedCard>())
    val hint=mutableStateOf<String?>(null)
    val hintRequested=mutableStateOf(false)
    val revision=mutableIntStateOf(0)
    val discard=mutableStateOf(emptyList<Card>())
    val contract=mutableStateOf(controller.observe(0).minimumContract)
    val handSlots=mutableStateOf(controller.observe(0).hand)
    val recommended=mutableStateOf<Card?>(null)
}
