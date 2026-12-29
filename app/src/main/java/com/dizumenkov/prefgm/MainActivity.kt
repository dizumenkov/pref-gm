package com.dizumenkov.prefgm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { PrefApp() } }
    }
}

@Composable
fun PrefApp() {
    var screen by rememberSaveable { mutableStateOf("menu") }
    var returnScreen by rememberSaveable { mutableStateOf("menu") }
    fun back() { screen = if (screen == "pulya") returnScreen else if (screen == "raspass" || screen == "game") "newgame" else "menu" }
    BackHandler(screen != "menu") { back() }
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            when (screen) {
                "menu" -> {
                    Text(androidx.compose.ui.res.stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { screen = "newgame" }) { Text("Новая игра") }
                        Button(onClick = {}, enabled = false) { Text("Продолжить") }
                        Button(onClick = { screen = "settings" }) { Text("Настройки") }
                        Button(onClick = { screen = "calculator" }) { Text("Калькулятор") }
                    }
                }
                "newgame" -> {
                    Text("Новая игра", style = MaterialTheme.typography.headlineMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { screen = "game" }) { Text("Обычная партия") }
                        Button(onClick = { screen = "raspass" }) { Text("Распасы") }
                        Button(onClick = { back() }) { Text("Назад") }
                    }
                }
                "raspass" -> RaspassTraining { back() }
                else -> {
                    Text(when(screen) {
                        "game" -> "Игровой стол"
                        "settings" -> "Настройки игры и счёта"
                        "calculator" -> "Калькулятор пульки"
                        else -> "Пулька"
                    }, style = MaterialTheme.typography.headlineMedium)
                    Text("Раздел в разработке")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (screen == "game") Button(onClick = { returnScreen = screen; screen = "pulya" }) { Text("Пулька") }
                        Button(onClick = { back() }) { Text("Назад") }
                    }
                }
            }
        }
    }
}
