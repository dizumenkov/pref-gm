package com.dizumenkov.prefgm

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class SetupUiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()

    @Test fun setupHelpAndTabs() {
        compose.onNodeWithText("Новая игра").performClick()
        compose.onNodeWithText("Обычная партия").performClick()
        compose.onNodeWithText("Основные").assertExists()
        compose.onNodeWithContentDescription("Справка: Разновидность").performClick()
        compose.onNodeWithText("Понятно").performClick()
        compose.onNodeWithText("Правила",substring=false).performClick()
        compose.onNodeWithText("Сталинград (6♠)").assertExists()
        compose.onNodeWithText("Начать партию").assertExists()
    }

    @Test fun calculatorModeSwitchKeepsInput() {
        compose.onNodeWithText("Калькулятор").performClick()
        val field=compose.onAllNodes(hasSetTextAction())[0]
        field.performTextReplacement("17")
        compose.onNodeWithText("Ввод по раздачам").performClick()
        compose.onNodeWithText("Калькулятор — по раздачам").assertExists()
        compose.onNodeWithText("Назад").performClick()
        compose.onAllNodes(hasSetTextAction())[0].assertTextContains("17")
    }
}
