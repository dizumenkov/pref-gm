package com.dizumenkov.prefgm

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import android.app.Activity
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.engine.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import com.dizumenkov.prefgm.scoring.WhistResponsibility
import com.dizumenkov.prefgm.scoring.WhistDistribution
import com.dizumenkov.prefgm.scoring.PoolClosure
import com.dizumenkov.prefgm.scoring.Settlement
import com.dizumenkov.prefgm.scoring.RaspassPolicy
import com.dizumenkov.prefgm.scoring.RaspassProgression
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope

private val defaultBotRisks = listOf(30,70,20)
private val defaultBotDepths = listOf(60,50,80)

private val screenTimeoutOptions = listOf(0 to "Как в системе", 15 to "15 секунд", 30 to "30 секунд", 60 to "1 минута", 120 to "2 минуты", 300 to "5 минут", 600 to "10 минут", 1800 to "30 минут", -1 to "Никогда")

class MainActivity : ComponentActivity() {
    private val screenHandler = Handler(Looper.getMainLooper())
    private val releaseScreen = Runnable { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    private var screenTimeout = 0
    private var foreground = false

    internal fun setScreenTimeout(seconds:Int) {
        screenTimeout = seconds
        refreshScreenTimeout()
    }

    private fun refreshScreenTimeout() {
        screenHandler.removeCallbacks(releaseScreen)
        if (!foreground || screenTimeout == 0) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (screenTimeout > 0) screenHandler.postDelayed(releaseScreen, screenTimeout * 1000L)
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        refreshScreenTimeout()
    }

    override fun onPause() {
        foreground = false
        refreshScreenTimeout()
        super.onPause()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        refreshScreenTimeout()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screenTimeout = getSharedPreferences("interface_settings", MODE_PRIVATE).getInt("screen_timeout",0).takeIf { value -> screenTimeoutOptions.any { it.first == value } } ?: 0
        enableEdgeToEdge()
        val session=androidx.lifecycle.ViewModelProvider(this)[PartyViewModel::class.java]
        setContent { MaterialTheme { PrefApp(session) } }
    }
}

@Composable
internal fun PrefApp(session:PartyViewModel) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("interface_settings", android.content.Context.MODE_PRIVATE) }
    val store=session.store
    val scope=session.viewModelScope
    var savedParty by session.savedParty
    var saveError by session.saveError
    var saving by session.saving
    var failedCheckpoint by session.failedCheckpoint
    fun saveCheckpoint(checkpoint:PartySave) {
        if(saving)return
        saving=true
        scope.launch {
            if(store.save(checkpoint)){savedParty=checkpoint;failedCheckpoint=null}
            else {failedCheckpoint=checkpoint;saveError=true}
            saving=false
        }
    }
    var recoveryError by session.recoveryError
    var confirmReplace by session.confirmReplace
    fun clearCheckpoint():Boolean { val ok=store.clear(); if(ok)savedParty=null else saveError=true; return ok }
    var classicPool by remember { mutableStateOf(preferences.getBoolean("classic_pool",false)) }
    var useHints by remember { mutableStateOf(preferences.getBoolean("use_hints", true)) }
    var screenTimeout by remember { mutableIntStateOf(preferences.getInt("screen_timeout",0).takeIf { value -> screenTimeoutOptions.any { it.first == value } } ?: 0) }
    var textMode by remember { mutableStateOf(preferences.getBoolean("text_mode", false)) }
    var speed by remember { mutableStateOf(preferences.getInt("speed", 1).coerceIn(0,3)) }
    var bot1 by remember { mutableStateOf(preferences.getInt("bot1",1).coerceIn(0,2)) }
    var bot2 by remember { mutableStateOf(preferences.getInt("bot2",1).coerceIn(0,2)) }
    var screen by session.screen
    DisposableEffect(screen) {
        val activity=context as? Activity
        val bars=activity?.let { WindowCompat.getInsetsController(it.window,it.window.decorView) }
        if(screen=="game" || screen=="raspass") bars?.hide(WindowInsetsCompat.Type.statusBars()) else bars?.show(WindowInsetsCompat.Type.statusBars())
        onDispose { bars?.show(WindowInsetsCompat.Type.statusBars()) }
    }
    var returnScreen by session.returnScreen
    var initial by rememberSaveable { mutableStateOf(preferences.getString("raspass_initial","1") ?: "1") }
    var maximum by rememberSaveable { mutableStateOf(preferences.getString("raspass_maximum","100") ?: "100") }
    var progression by rememberSaveable { mutableStateOf(preferences.getString("raspass_progression",RaspassProgression.CONSTANT.name) ?: RaspassProgression.CONSTANT.name) }
    var variant by rememberSaveable { mutableStateOf(preferences.getString("setup_variant",GameVariant.SOCHI.name) ?: GameVariant.SOCHI.name) }
    val playerCount=3
    var poolLimit by rememberSaveable { mutableStateOf(preferences.getString("setup_poolLimit","10") ?: "10") }
    var stalingrad by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_stalingrad",false)) }
    var misereOverbiddable by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_misereOverbiddable",true)) }
    var bot3 by remember { mutableStateOf(preferences.getInt("bot3",2).coerceIn(0,2)) }
    val risks=remember { mutableStateListOf<Int>().apply { for(i in 1..3)add(preferences.getInt("risk$i",defaultBotRisks[i-1]).coerceIn(0,100)) } }
    val depths=remember { mutableStateListOf<Int>().apply { for(i in 1..3)add(preferences.getInt("depth$i",defaultBotDepths[i-1]).coerceIn(0,100)) } }
    fun botSettings(id:Int)=BotSettings(opponentName(id),Difficulty.entries[when(id){1->bot1;2->bot2;else->bot3}],risks[id-1],depths[id-1])
    val partyProfiles=remember { mutableStateListOf<Int>().apply { for(id in 1..2)add(preferences.getInt("party_profile$id",id).coerceIn(1,3)) } }
    val trainingProfiles=remember { mutableStateListOf<Int>().apply { for(id in 1..2)add(preferences.getInt("training_profile$id",id).coerceIn(1,3)) } }
    var responsibility by rememberSaveable { mutableStateOf(preferences.getString("setup_responsibility",WhistResponsibility.FULL.name) ?: WhistResponsibility.FULL.name) }
    var distribution by rememberSaveable { mutableStateOf(preferences.getString("setup_distribution",WhistDistribution.GREEDY.name) ?: WhistDistribution.GREEDY.name) }
    var exitLevel by rememberSaveable { mutableStateOf(preferences.getString("setup_exitLevel",RaspassExit.SIMPLE.name) ?: RaspassExit.SIMPLE.name) }
    var exitMade by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_exitMade",false)) }
    var exitWhist by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_exitWhist",false)) }
    var exitMisere by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_exitMisere",true)) }
    var tenCheck by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_tenCheck",true)) }
    var keepDealer by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_keepDealer",false)) }
    var zeroExits by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_zeroExits",false)) }
    var talonPremium by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_talonPremium",false)) }
    var allowWithdraw by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_allowWithdraw",false)) }
    var firstMoveClosed by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_firstMoveClosed",false)) }
    var returnHighWhist by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_returnHighWhist",false)) }
    var highWhist by rememberSaveable { mutableStateOf(preferences.getString("setup_highWhist",HighWhistRule.SECOND.name) ?: HighWhistRule.SECOND.name) }
    var gameRaspassInitial by rememberSaveable { mutableStateOf(preferences.getInt("setup_gameRaspassInitial",1)) }
    var gameRaspassMax by rememberSaveable { mutableStateOf(preferences.getInt("setup_gameRaspassMax",100)) }
    var gameRaspassProgression by rememberSaveable { mutableStateOf(preferences.getString("setup_gameRaspassProgression",RaspassProgression.CONSTANT.name) ?: RaspassProgression.CONSTANT.name) }
    var experimentalClosure by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_experimentalClosure",false)) }
    var raspassTalon by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_raspassTalon",false)) }
    var trainingTalon by rememberSaveable { mutableStateOf(preferences.getBoolean("training_talon",false)) }
    var finishAtLimit by rememberSaveable { mutableStateOf(preferences.getBoolean("setup_finishAtLimit",true)) }
    LaunchedEffect(variant,poolLimit,tenCheck,keepDealer,zeroExits,talonPremium,allowWithdraw,firstMoveClosed,returnHighWhist,exitLevel,exitMade,exitWhist,exitMisere,highWhist,stalingrad,misereOverbiddable,responsibility,distribution,gameRaspassInitial,gameRaspassMax,gameRaspassProgression,experimentalClosure,raspassTalon,finishAtLimit) {
        preferences.edit()
            .putString("setup_variant",variant)
            .remove("setup_playerCount").remove("party_profile3")
            .putString("setup_poolLimit",poolLimit)
            .putBoolean("setup_stalingrad",stalingrad)
            .putBoolean("setup_misereOverbiddable",misereOverbiddable)
            .putString("setup_responsibility",responsibility)
            .putString("setup_distribution",distribution)
            .putString("setup_exitLevel",exitLevel).putBoolean("setup_exitMade",exitMade)
            .putBoolean("setup_exitWhist",exitWhist).putBoolean("setup_exitMisere",exitMisere)
            .putString("setup_highWhist",highWhist)
            .putBoolean("setup_tenCheck",tenCheck).putBoolean("setup_keepDealer",keepDealer)
            .putBoolean("setup_zeroExits",zeroExits).putBoolean("setup_talonPremium",talonPremium)
            .putBoolean("setup_allowWithdraw",allowWithdraw).putBoolean("setup_firstMoveClosed",firstMoveClosed)
            .putBoolean("setup_returnHighWhist",returnHighWhist)
            .putInt("setup_gameRaspassInitial",gameRaspassInitial)
            .putInt("setup_gameRaspassMax",gameRaspassMax)
            .putString("setup_gameRaspassProgression",gameRaspassProgression)
            .putBoolean("setup_experimentalClosure",experimentalClosure)
            .putBoolean("setup_raspassTalon",raspassTalon)
            .putBoolean("setup_finishAtLimit",finishAtLimit)
            .apply()
    }
    var scorePolicy by session.scorePolicy
    var gameSettings by session.gameSettings
    fun partyName(id:Int)=gameSettings?.let{seatNames(it.opponents).getOrNull(id)} ?: opponentName(id)
    var controller by session.controller
    val tableState=session.tableStateFor(controller)
    var confirmExit by session.confirmExit
    var results by session.results
    var accumulatedBoard by session.accumulatedBoard
    var round by session.round
    var confirmFinish by session.confirmFinish
    var finished by session.finished
    fun back() { if(saving || failedCheckpoint!=null){if(!saving)saveError=true;return}; if(screen=="game" && controller?.phase!=GamePhase.DEAL_COMPLETED && !finished || screen=="raspass") { confirmExit=true; return }; screen = if (screen == "settlement") "menu" else if (screen == "bots") "settings" else if (screen == "pulya") returnScreen else if (screen == "game") "menu" else if (screen == "gameSetup" || screen == "raspass" || screen == "raspassSetup" || screen == "game") "newgame" else "menu" }
    BackHandler(screen != "menu") { back() }
    Scaffold { padding ->
        if(confirmExit) AlertDialog(onDismissRequest={confirmExit=false},title={Text("Выйти из игры?")},text={Text(if(screen=="raspass")"Текущая тренировка и её статистика будут потеряны." else "Незавершённая раздача будет потеряна. Сохраняются только завершённые раздачи.")},confirmButton={TextButton(onClick={confirmExit=false;screen=if(screen=="raspass")"newgame" else "menu"}){Text("Выйти")}},dismissButton={TextButton(onClick={confirmExit=false}){Text("Остаться")}})
        if(recoveryError) AlertDialog(onDismissRequest={recoveryError=false},title={Text("Ошибка восстановления")},text={Text("Сохранение повреждено или относится к неподдерживаемой версии. Можно попытаться восстановить предыдущую копию.")},confirmButton={TextButton(onClick={
            val recovered=store.restoreBackup()
            if(recovered!=null)savedParty=recovered else saveError=true
            recoveryError=false
        }){Text("Восстановить")}},dismissButton={TextButton(onClick={recoveryError=false}){Text("Закрыть")}})
        if(saving) AlertDialog(onDismissRequest={},title={Text("Сохранение партии")},text={LinearProgressIndicator()},confirmButton={})
        if(saveError && !saving) AlertDialog(onDismissRequest={saveError=false},title={Text("Ошибка сохранения")},text={Text("Не удалось обновить локальное сохранение.")},confirmButton={TextButton(onClick={saveError=false;failedCheckpoint?.let{saveCheckpoint(it)}}){Text(if(failedCheckpoint!=null)"Повторить" else "Понятно")}},dismissButton={if(failedCheckpoint!=null)TextButton(onClick={failedCheckpoint=null;saveError=false}){Text("Без сохранения")}})
        Column(Modifier.fillMaxSize().padding(padding).padding(if(screen=="game" || screen=="raspass") 2.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            when (screen) {
                "menu" -> {
                    Text(androidx.compose.ui.res.stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                    Text("Версия 1.0.0-rc1",style=MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { screen = "newgame" }) { Text("Новая игра") }
                        Button(enabled=savedParty!=null,onClick={
                            savedParty?.let { saved ->
                                gameSettings=saved.settings;scorePolicy=saved.policy;results=saved.results;round=results.size+1
                                val board=SessionScoring.preview(saved.settings,results,scorePolicy)
                                accumulatedBoard=board
                                finished=SessionScoring.isFinished(saved.settings,board,scorePolicy)
                                controller=if(finished)null else saved.policy.newController(saved.settings,saved.nextDealer,results)
                                screen=if(finished)"settlement" else "game"
                                if(finished)clearCheckpoint()
                            }
                        }) { Text("Продолжить") }
                        Button(onClick = { screen = "settings" }) { Text("Настройки") }
                        Button(onClick = { screen = "calculator" }) { Text("Калькулятор") }
                    }
                }
                "newgame" -> {
                    Text("Новая игра", style = MaterialTheme.typography.headlineMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { screen = "gameSetup" }) { Text("Обычная партия") }
                        Button(onClick = { screen = "raspassSetup" }) { Text("Распасы") }
                        Button(onClick = { back() }) { Text("Назад") }
                    }
                }
                "gameSetup" -> {
                    var setupTab by rememberSaveable { mutableIntStateOf(0) }
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("Новая партия",style=MaterialTheme.typography.headlineSmall)
                        ScrollableTabRow(selectedTabIndex=setupTab,edgePadding=0.dp) {
                            listOf("Основные","Правила","Счёт","Распасы","ИИ").forEachIndexed { index,label -> Tab(selected=setupTab==index,onClick={setupTab=index},text={Text(label)}) }
                        }
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            if(setupTab==0) SetupSection("Основные параметры") {
                                SetupOption("Разновидность","Сочинка: ответственный и жлобский вист. Ленинградка: двойная запись горы и вистов, общая пуля без помощи. Ростовка: распасы в вистах по 5 за взятку. Профили расчёта требуют приёмки.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for((kind,label) in listOf(GameVariant.SOCHI to "Сочинка",GameVariant.LENINGRAD to "Ленинградка",GameVariant.ROSTOV to "Ростовка"))
                                            FilterChip(selected=variant==kind.name,onClick={variant=kind.name;responsibility=if(kind==GameVariant.SOCHI)WhistResponsibility.FULL.name else WhistResponsibility.HALF.name;distribution=if(kind==GameVariant.SOCHI)WhistDistribution.GREEDY.name else WhistDistribution.GENTLEMAN.name;if(kind==GameVariant.LENINGRAD)experimentalClosure=false;if(kind==GameVariant.ROSTOV)raspassTalon=false},label={Text(label)})
                                    }
                                }
                                SetupOption("Размер пули","Целевое число очков в пуле каждого игрока. Автоматическое завершение можно включить отдельно от помощи.") {
                                    OutlinedTextField(poolLimit,{poolLimit=it},Modifier.fillMaxWidth(),singleLine=true,isError=poolLimit.toIntOrNull()?.let{it<=0} ?: true)
                                }
                            }
                            if(setupTab==1) SetupSection("Правила игры") {
                                SetupOption("Сталинград (6♠)","При контракте шесть пик оба защитника обязаны вистовать в закрытую.") { Switch(checked=stalingrad,onCheckedChange={stalingrad=it}) }
                                SetupOption("Десятерная проверяется","При включении защитники автоматически открывают руки и проверяют контракт, без штрафа за отсутствие взяток. Иначе обычное вистование с нормой 1.") { Switch(checked=tenCheck,onCheckedChange={tenCheck=it}) }
                                SetupOption("Уход без трёх","После прикупа до заказа можно завершить раздачу: три тарифа выигранной заявки в гору, без вистов и выхода из распасов.") { Switch(checked=allowWithdraw,onCheckedChange={allowWithdraw=it}) }
                                SetupOption("Первый ход в закрытую","При открытой защите первый ход разыгрывающего выполняется до открытия рук защитников.") { Switch(checked=firstMoveClosed,onCheckedChange={firstMoveClosed=it}) }
                                SetupOption("Пас–пас–вист на 8–9","После двух пасов первый защитник может вернуть вист на восьмерной или девятерной.") { Switch(checked=returnHighWhist,onCheckedChange={returnHighWhist=it}) }
                                SetupOption("Перебиваемый мизер","Если включено, мизер можно перебить контрактом на девять или десять взяток. Если выключено, мизер не перебивается.") { Switch(checked=misereOverbiddable,onCheckedChange={misereOverbiddable=it}) }
                            }
                            if(setupTab==2) SetupSection("Подсчёт очков") {
                                SetupOption("Закрытие пули и помощь","Излишек пули передаётся игроку с наибольшей незакрытой пулей, за очко помощи начисляется 10 вистов. Автоматическое завершение включается отдельной настройкой. Правила расчёта пока предварительные.") { Switch(checked=experimentalClosure && variant!=GameVariant.LENINGRAD.name,enabled=variant!=GameVariant.LENINGRAD.name,onCheckedChange={experimentalClosure=it}) }
                                SetupOption("Завершать при заполнении пуль","Если включено, партия заканчивается, когда каждый игрок достиг размера пули; в Ленинградке — когда достигнут общий лимит пуль. Иначе завершить партию можно вручную.") { Switch(checked=finishAtLimit,onCheckedChange={finishAtLimit=it}) }
                                SetupOption("Ответственность виста","Ответственный вист: полный штраф за недобор обязательных взяток. Полуответственный: уменьшенный штраф согласно текущему предварительному расчёту.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for((v,label) in listOf(WhistResponsibility.FULL to "Ответственный",WhistResponsibility.HALF to "Полуответственный"))
                                            FilterChip(selected=responsibility==v.name,onClick={responsibility=v.name},label={Text(label)})
                                    }
                                }
                                SetupOption("Распределение вистов","Жлобский: взятки активному, консоляция обоим. Джентльменский: при ремизе взятки пополам и консоляция каждому. Неполная консоляция: только вистующему. Без консоляции: только висты за взятки при одном вистующем.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for(v in WhistDistribution.entries.take(2)) FilterChip(selected=distribution==v.name,onClick={distribution=v.name},label={Text(whistDistributionLabel(v))})
                                    }
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for(v in WhistDistribution.entries.drop(2)) FilterChip(selected=distribution==v.name,onClick={distribution=v.name},label={Text(whistDistributionLabel(v))})
                                    }
                                }
                                SetupOption("Премия за прикуп","Туз или марьяж — 10, туз и король одной масти — 20, два туза — 30 вистов. Делятся между вистующими (включая полвиста); без виста и на мизере премии нет. Ленинградская запись удваивается.") { Switch(checked=talonPremium,onCheckedChange={talonPremium=it}) }
                                SetupOption("Ответственность на 8–9","При недоборе общей нормы: штраф только второму вистующему или обоим по полной норме с учётом выбранной ответственности.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for(v in HighWhistRule.entries) FilterChip(selected=highWhist==v.name,onClick={highWhist=v.name},label={Text(if(v==HighWhistRule.SECOND)"Второй" else "Оба")})
                                    }
                                }
                            }
                            if(setupTab==3) SetupSection("Распасы") {
                                SetupOption("Выход из распасов","Минимальный контракт до распасов и после первых и вторых распасов: 6–6–6, 6–7–7 или 6–7–8. Далее уровень не растёт.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for(v in RaspassExit.entries) FilterChip(selected=exitLevel==v.name,onClick={exitLevel=v.name},label={Text(when(v){RaspassExit.SIMPLE->"6–6–6";RaspassExit.DIFFICULT->"6–7–7";RaspassExit.HARD->"6–7–8"})})
                                    }
                                }
                                SetupOption("Сдача не переходит","После распасов сдаёт тот же игрок; после других раздач сдача переходит по кругу.") { Switch(checked=keepDealer,onCheckedChange={keepDealer=it}) }
                                SetupOption("Ноль взяток прерывает распасы","Если кто-либо не взял ни одной взятки, следующая серия начинается заново. Текущая раздача оценивается по прежней цене.") { Switch(checked=zeroExits,onCheckedChange={zeroExits=it}) }
                                SetupOption("Только сыгранная игра","При ремизе серия распасов сохраняется.") { Switch(checked=exitMade,onCheckedChange={exitMade=it}) }
                                SetupOption("Только вистованная игра","Принятый без розыгрыша контракт не прерывает серию.") { Switch(checked=exitWhist,onCheckedChange={exitWhist=it}) }
                                SetupOption("Мизер прерывает распасы","Если выключено, мизер не сбрасывает серию. При требовании сыгранной игры пойманный мизер также не сбрасывает её.") { Switch(checked=exitMisere,onCheckedChange={exitMisere=it}) }
                                if(variant==GameVariant.ROSTOV.name) Text("Ростовка: 5 вистов за взятку, без прогрессии и открытия прикупа.") else {
                                SetupOption("Первые ходы по прикупу","В первых двух взятках масть задаёт открываемая карта прикупа. Третий ход делает первая рука.") { Switch(checked=raspassTalon,onCheckedChange={raspassTalon=it}) }
                                SetupOption("Прогрессия","Цена взятки в последовательных распасах: постоянная, арифметическая (1–2–3) или геометрическая (1–2–4), умноженная на начальную цену и ограниченная максимумом.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for((v,label) in listOf(RaspassProgression.CONSTANT to "Постоянная",RaspassProgression.ARITHMETIC to "1–2–3",RaspassProgression.GEOMETRIC to "1–2–4"))
                                            FilterChip(selected=gameRaspassProgression==v.name,onClick={gameRaspassProgression=v.name},label={Text(label)})
                                    }
                                }
                                for(isInitial in listOf(true,false)) SetupOption(if(isInitial)"Начальная цена" else "Максимальная цена",if(isInitial)"Очки в гору за одну взятку в первых распасах." else "Верхний предел цены одной взятки при росте стоимости распасов.") {
                                    var expanded by remember { mutableStateOf(false) }
                                    Box {
                                        OutlinedButton(onClick={expanded=true}) { Text((if(isInitial)gameRaspassInitial else gameRaspassMax).toString()) }
                                        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                                            for(n in listOf(1,2,3,4,5,6,8,10,12,16,20,24,32,50,64,100))
                                                DropdownMenuItem(text={Text(n.toString())},enabled=if(isInitial)n<=gameRaspassMax else n>=gameRaspassInitial,onClick={
                                                    if(isInitial)gameRaspassInitial=n else gameRaspassMax=n
                                                    expanded=false
                                                })
                                        }
                                    }
                                }
                            }
                            }
                            if(setupTab==4) SetupSection("Соперники") {
                                for(id in 1 until playerCount) SetupOption("Соперник $id","Выберите профиль ИИ. Один профиль можно назначить нескольким игрокам. Сложность, риск и глубина задаются в настройках ИИ.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for(profile in 1..3) FilterChip(selected=partyProfiles[id-1]==profile,onClick={
                                            partyProfiles[id-1]=profile
                                            preferences.edit().putInt("party_profile$id",profile).apply()
                                        },label={Text(opponentName(profile))})
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        val limit=poolLimit.toIntOrNull()
                        fun startParty() {
                                gameSettings=GameSettings(GameVariant.valueOf(variant),playerCount,requireNotNull(limit),
                                    partyProfiles.map{botSettings(it)},stalingrad,misereOverbiddable,raspassTalon && variant!=GameVariant.ROSTOV.name)
                                scorePolicy=SessionScorePolicy(WhistResponsibility.valueOf(responsibility),WhistDistribution.valueOf(distribution),RaspassPolicy(gameRaspassInitial,RaspassProgression.valueOf(gameRaspassProgression),gameRaspassMax),experimentalClosure,finishAtLimit,rulesRevision=4,raspassExit=RaspassExitPolicy(RaspassExit.valueOf(exitLevel),exitMade,exitWhist,exitMisere,zeroExits),highWhist=HighWhistRule.valueOf(highWhist),tenCheck=tenCheck,keepRaspassDealer=keepDealer,talonPremium=talonPremium,allowWithdraw=allowWithdraw,firstMoveClosed=firstMoveClosed,returnHighWhist=returnHighWhist)
                                finished=false
                                results=emptyList()
                                accumulatedBoard=ScoreBoard((0 until playerCount).map{PlayerScore(it)})
                                round=1
                                controller=scorePolicy.newController(requireNotNull(gameSettings),2,results)
                                screen="game"
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(enabled=limit!=null && limit>0,onClick={if(savedParty!=null)confirmReplace=true else startParty()}) { Text("Начать партию") }
                            if(confirmReplace) AlertDialog(onDismissRequest={confirmReplace=false},title={Text("Начать новую партию?")},text={Text("Предыдущее сохранение будет заменено после первой завершённой раздачи новой партии.")},confirmButton={TextButton(onClick={confirmReplace=false;startParty()}){Text("Начать")}},dismissButton={TextButton(onClick={confirmReplace=false}){Text("Отмена")}})
                            TextButton(onClick={back()}) { Text("Назад") }
                        }
                    }
                }
                "game" -> {
                    val settings=gameSettings
                    val current=controller
                    if(finished) { Button(onClick={screen="settlement"}) { Text("Итоги партии") } }
                    else if(settings!=null && current!=null) OrdinaryTable(settings,current,textMode,listOf(800L,2000L,3600L,null)[speed],speed!=0,useHints,round,
                        onCompleted={ result -> if(results.size<round) {
                            results=results+result
                            val consecutive=scorePolicy.raspassExit.priceIndex(results)
                            accumulatedBoard=accumulatedBoard?.let{SessionScoring.append(settings,it,result,consecutive,scorePolicy)} ?: SessionScoring.preview(settings,results,scorePolicy)
                            val checkpoint=PartySave(settings,scorePolicy,results,scorePolicy.dealerAfter(current.observe(0).dealer,result))
                            saveCheckpoint(checkpoint)
                        } },
                        onNext={ if(!saving && failedCheckpoint==null && current.phase==GamePhase.DEAL_COMPLETED && results.size==round) {
                            val board=accumulatedBoard
                            if(SessionScoring.isFinished(settings,board,scorePolicy)) {
                                if(clearCheckpoint()){finished=true;controller=null;screen="settlement"}
                            } else {
                            controller=scorePolicy.newController(settings,scorePolicy.dealerAfter(current.observe(0).dealer,results.last()),results)
                            round++
                            }
                        } },
                        onBack={back()},onPool={if(!saving && failedCheckpoint==null){returnScreen="game";screen="pulya"}},speed=speed,onSpeedChange={speed=it;preferences.edit().putInt("speed",it).apply()},tableState=requireNotNull(tableState),paused=confirmExit || saving || failedCheckpoint!=null)
                    else {
                        Text("Партия не сохранена")
                        Button(onClick={back()}) { Text("К настройкам партии") }
                    }
                }
                "pulya" -> {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("Результаты завершённых раздач",style=MaterialTheme.typography.titleLarge)
                        TextButton(onClick={back()}) { Text("К столу") }
                        Text("Завершено: ${results.size}")
                        val board=accumulatedBoard
                        if(board==null) Text("Расчёт этой разновидности ещё не подключён.")
                        else {
                            Text(if(scorePolicy.experimentalClosure) "Расчёт по выбранным правилам — с помощью" else "Расчёт по выбранным правилам — без помощи")
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                for((classic,label) in listOf(false to "Табличная",true to "Классическая")) FilterChip(selected=classicPool==classic,onClick={classicPool=classic;preferences.edit().putBoolean("classic_pool",classic).apply()},label={Text(label)})
                            }
                            if(classicPool) ClassicPool(board,board.players.map{partyName(it.playerId)}) else {
                            Row(Modifier.fillMaxWidth()) {
                                for(label in listOf("Игрок","Пуля","Гора")+(board.players.map { "На "+(if(it.playerId==0)"Вас" else partyName(it.playerId)) })) Text(label,Modifier.weight(1f))
                            }
                            for(player in board.players) Row(Modifier.fillMaxWidth()) {
                                Text(if(player.playerId==0)"Вы" else partyName(player.playerId),Modifier.weight(1f))
                                Text(player.pulya.toString(),Modifier.weight(1f))
                                Text(player.mountain.toString(),Modifier.weight(1f))
                                for(other in board.players) Text(if(other.playerId==player.playerId)"—" else (player.whists[other.playerId] ?: 0).toString(),Modifier.weight(1f))
                            }
                            }
                            HorizontalDivider()
                            Button(enabled=results.isNotEmpty() && !finished,onClick={confirmFinish=true}) { Text("Завершить партию и рассчитать") }
                            if(confirmFinish) AlertDialog(onDismissRequest={confirmFinish=false},
                                title={Text("Завершить партию?")},
                                text={Text("Будут учтены только завершённые раздачи. Текущая незавершённая раздача будет отброшена. Расчёт предварительный.")},
                                confirmButton={TextButton(onClick={confirmFinish=false;if(clearCheckpoint()){finished=true;controller=null;screen="settlement"}}){Text("Завершить")}},
                                dismissButton={TextButton(onClick={confirmFinish=false}){Text("Отмена")}})
                        }
                        for((index,result) in results.withIndex()) {
                            val tricks=when(result){is RoundResult.Ordinary->result.result.tricks;is RoundResult.Misere->result.result.tricks;is RoundResult.Raspass->result.result.tricks}
                            val label=when(result){is RoundResult.Ordinary->contractLabel(result.result.contract);is RoundResult.Misere->"Мизер";is RoundResult.Raspass->"Распасы"}
                            Text("${index+1}. $label • "+(if(result is RoundResult.Ordinary && result.result.withdrawn) "Без трёх" else if(result is RoundResult.Ordinary && result.result.conceded) (if(DefenseChoice.HALF_WHIST in result.result.defenseChoices.values) "Полвиста" else "Оба пас") else "")+tricks.entries.sortedBy{it.key}.joinToString(" | "){(id,n)->(partyName(id))+": $n"})
                        }
                    }
                }
                "settlement" -> {
                    val board=accumulatedBoard
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("Итоги партии",style=MaterialTheme.typography.titleLarge)
                        Text("Завершено раздач: ${results.size}")
                        Text(if(scorePolicy.experimentalClosure) "Взаиморасчёт с помощью" else "Взаиморасчёт в вистах, без помощи")
                        if(board!=null) {
                            val settlement=SessionScoring.settle(requireNotNull(gameSettings),board,scorePolicy)
                            for((id,amount) in settlement.balances) {
                                val value=scoreLabel(amount)
                                Row(Modifier.fillMaxWidth()) {
                                    Text(partyName(id),Modifier.weight(1f))
                                    Text((if(amount.numerator>0)"+" else "")+value)
                                }
                            }
                            Text("Контрольная сумма: 0")
                        }
                        Button(onClick={screen="menu"}) { Text("Главное меню") }
                    }
                }
                "raspassSetup" -> {
                    var setupTab by rememberSaveable { mutableIntStateOf(0) }
                    val start=initial.toIntOrNull()
                    val cap=maximum.toIntOrNull()
                    val valid=start!=null && cap!=null && start in 1..cap && cap<=100
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("Распасы — настройки",style=MaterialTheme.typography.headlineSmall)
                        ScrollableTabRow(selectedTabIndex=setupTab,edgePadding=0.dp) {
                            listOf("Правила","Счёт","ИИ").forEachIndexed { index,label ->
                                Tab(selected=setupTab==index,onClick={setupTab=index},text={Text(label)})
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            if(setupTab==0) SetupSection("Правила распасов") {
                                SetupOption("Первые ходы по прикупу","Первые две взятки разыгрываются по масти карты прикупа, третий ход делает первая рука.") {
                                    Switch(checked=trainingTalon,onCheckedChange={trainingTalon=it;preferences.edit().putBoolean("training_talon",it).apply()})
                                }
                            }
                            if(setupTab==1) SetupSection("Подсчёт очков") {
                                SetupOption("Прогрессия","Цена взятки в последовательных распасах: постоянная, арифметическая (1–2–3) или геометрическая (1–2–4), умноженная на начальную цену и ограниченная максимумом.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for((kind,label) in listOf(RaspassProgression.CONSTANT to "Постоянная",RaspassProgression.ARITHMETIC to "1–2–3",RaspassProgression.GEOMETRIC to "1–2–4"))
                                            FilterChip(selected=progression==kind.name,onClick={progression=kind.name},label={Text(label)})
                                    }
                                }
                                SetupOption("Начальная цена","Очки в гору за одну взятку в первых распасах.") {
                                    OutlinedTextField(initial,{initial=it},singleLine=true,isError=start==null || start !in 1..100)
                                }
                                SetupOption("Максимальная цена","Верхний предел цены одной взятки при росте стоимости распасов.") {
                                    var expanded by remember { mutableStateOf(false) }
                                    Box {
                                        OutlinedButton(onClick={expanded=true}) { Text(maximum) }
                                        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                                            for(n in listOf(1,2,3,4,5,6,8,10,12,16,20,24,32,50,64,100))
                                                DropdownMenuItem(text={Text(n.toString())},enabled=start!=null && n>=start,onClick={maximum=n.toString();expanded=false})
                                        }
                                    }
                                }
                                if(valid) {
                                    val policy=RaspassPolicy(requireNotNull(start),RaspassProgression.valueOf(progression),requireNotNull(cap))
                                    Text("Цена по раздачам: "+(1..6).joinToString(" – "){policy.price(it).toString()})
                                }
                            }
                            if(setupTab==2) SetupSection("Соперники") {
                                for(id in 1..2) SetupOption("Соперник $id","Выберите профиль ИИ. Один профиль можно назначить нескольким игрокам. Сложность, риск и глубина задаются в настройках ИИ.") {
                                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                        for(profile in 1..3) FilterChip(selected=trainingProfiles[id-1]==profile,onClick={
                                            trainingProfiles[id-1]=profile
                                            preferences.edit().putInt("training_profile$id",profile).apply()
                                        },label={Text(opponentName(profile))})
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        if(!valid) Text("Введите целые числа: 1 ≤ цена ≤ максимум ≤ 100",color=MaterialTheme.colorScheme.error)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(enabled=valid,onClick={
                                preferences.edit().putString("raspass_initial",initial)
                                    .putString("raspass_maximum",maximum)
                                    .putString("raspass_progression",progression).apply()
                                session.training=null
                                screen="raspass"
                            }) { Text("Начать тренировку") }
                            TextButton(onClick={back()}) { Text("Назад") }
                        }
                    }
                }
                "raspass" -> RaspassTraining(RaspassPolicy(initial.toInt(), RaspassProgression.valueOf(progression), maximum.toInt()), textMode,  listOf(800L,2000L,3600L,null)[speed], trainingProfiles.map{botSettings(it)}, useHints, speed != 0, speed, {speed=it;preferences.edit().putInt("speed",it).apply()}, trainingTalon, confirmExit, session.training ?: TrainingState(trainingTalon).also{session.training=it}) { back() }
                "settings" -> {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text("Настройки", style = MaterialTheme.typography.headlineMedium)
                    Text("Интерфейс")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((mode,label) in listOf(false to "Графический", true to "Текстовый")) {
                            FilterChip(selected = textMode == mode, onClick = {
                                textMode = mode
                                preferences.edit().putBoolean("text_mode", mode).apply()
                            }, label = { Text(label) })
                        }
                    }
                    TextButton(onClick={ screen="bots" }) { Text("Настройки ИИ соперников") }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("Использовать подсказку")
                        Switch(checked=useHints,onCheckedChange={
                            useHints=it
                            preferences.edit().putBoolean("use_hints",it).apply()
                        })
                    }
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("Затухание экрана")
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick={expanded=true}) {
                                Text(screenTimeoutOptions.first{it.first==screenTimeout}.second+" ▾")
                            }
                            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                                screenTimeoutOptions.forEach { (seconds,label) ->
                                    DropdownMenuItem(text={Text(label)},onClick={
                                        expanded=false
                                        screenTimeout=seconds
                                        preferences.edit().putInt("screen_timeout",seconds).apply()
                                        (context as? MainActivity)?.setScreenTimeout(seconds)
                                    })
                                }
                            }
                        }
                    }
                    Text("Скорость показа карт")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((index,label) in listOf("Быстрая","Обычная","Медленная","Ручная").withIndex()) {
                            FilterChip(selected = speed == index, onClick = {
                                speed = index
                                preferences.edit().putInt("speed", index).apply()
                            }, label = { Text(label) })
                        }
                    }
                    TextButton(onClick = { back() }) { Text("Назад") }
                }
                    }
                "calculator" -> PoolCalculator(onBack={back()},state=session.calculator)
                "bots" -> {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text("Настройки ИИ соперников",style=MaterialTheme.typography.titleLarge)
                        for(id in 1..3) {
                            Text(opponentName(id),style=MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                for((index,label) in listOf("Лёгкий","Средний","Сложный").withIndex()) FilterChip(
                                    selected=botSettings(id).difficulty.ordinal==index,onClick={
                                        when(id){1->bot1=index;2->bot2=index;else->bot3=index}
                                        preferences.edit().putInt("bot$id",index).apply()
                                    },label={Text(label)})
                            }
                            Text("Риск: ${risks[id-1]}%")
                            Slider(value=risks[id-1].toFloat(),onValueChange={risks[id-1]=it.toInt()},valueRange=0f..100f,onValueChangeFinished={preferences.edit().putInt("risk$id",risks[id-1]).apply()})
                            Text("Глубина анализа: ${depths[id-1]}%")
                            Slider(value=depths[id-1].toFloat(),onValueChange={depths[id-1]=it.toInt()},valueRange=0f..100f,onValueChangeFinished={preferences.edit().putInt("depth$id",depths[id-1]).apply()})
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick={
                                val editor=preferences.edit()
                                for(id in 1..3) {
                                    risks[id-1]=defaultBotRisks[id-1]
                                    depths[id-1]=defaultBotDepths[id-1]
                                    editor.putInt("risk$id",risks[id-1]).putInt("depth$id",depths[id-1])
                                }
                                editor.apply()
                            }) { Text("Риск и анализ по умолчанию") }
                            TextButton(onClick={screen="settings"}) { Text("Назад") }
                        }
                    }
                }
                else -> {
                    Text(when(screen) {
                        "game" -> "Игровой стол"
                        "settings" -> "Настройки игры и счёта"
                        "calculator" -> "Калькулятор пульки"
                        else -> "Пулька"
                    }, style = MaterialTheme.typography.headlineMedium)
                    if(screen=="game") gameSettings?.let { settings ->
                        Text("Игроков: ${settings.playerCount} • Пуля: ${settings.pulyaLimit}")
                    }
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

@Composable
private fun SetupSection(title:String,content:@Composable ColumnScope.()->Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(title,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun SetupOption(title:String,help:String,content:@Composable ()->Unit) {
    var showHelp by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(title,style=MaterialTheme.typography.titleSmall)
            content()
        }
        OutlinedIconButton(onClick={showHelp=true}) {
            Text("?",style=MaterialTheme.typography.titleMedium,modifier=Modifier.semantics { contentDescription="Справка: $title" })
        }
    }
    if(showHelp) AlertDialog(onDismissRequest={showHelp=false},title={Text(title)},text={Text(help)},confirmButton={TextButton(onClick={showHelp=false}){Text("Понятно")}})
}

internal fun whistDistributionLabel(v:WhistDistribution):String=when(v) {
    WhistDistribution.GREEDY -> "Жлобский"
    WhistDistribution.GENTLEMAN -> "Джентльменский"
    WhistDistribution.GREEDY_INCOMPLETE -> "Неполная консоляция"
    WhistDistribution.GREEDY_NONE -> "Без консоляции"
}
