package com.phocorin.workouttimer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

val DarkBackground=Color(0xFF101010)
val BrightWhite=Color.White
val Lime=Color(0xFFA5F45A)
fun categoryColor(category: String)=when(category) {
    "hiit" -> Color(0xFF42DA86); "strength" -> Color(0xFFFFCB45)
    "stretch" -> Color(0xFF5FAAFF); "tabata" -> Color(0xFFD19BFF)
    else -> Color(0xFFFF889F)
}
fun categoryName(c: String,en: Boolean)=when(c) {
    "hiit" -> "HIIT"; "strength" -> if(en) "Strength" else "筋トレ"
    "stretch" -> if(en) "Stretch" else "ストレッチ"; "tabata" -> if(en) "Tabata" else "タバタ"
    else -> if(en) "Other" else "その他"
}
@Composable
fun WorkoutTheme(light: Boolean=false, content: @Composable () -> Unit) {
    val scheme=if(light) lightColorScheme(primary=Color(0xFF286000),onPrimary=Color.White,
        background=Color(0xFFF0F4F8),onBackground=Color(0xFF102032),surface=Color.White,
        onSurface=Color(0xFF102032),onSurfaceVariant=Color(0xFF102032))
    else darkColorScheme(primary=Lime,onPrimary=Color(0xFF101B12),background=DarkBackground,
        onBackground=BrightWhite,surface=Color(0xFF191F26),onSurface=BrightWhite,onSurfaceVariant=BrightWhite)
    MaterialTheme(colorScheme=scheme,content=content)
}
@Composable
fun Txt(text: String, modifier: Modifier=Modifier, size: Int=16, bold: Boolean=false, color: Color=MaterialTheme.colorScheme.onBackground) {
    Text(text,modifier,color=color,fontSize=size.sp,fontWeight=if(bold) FontWeight.Bold else FontWeight.Normal)
}
@Composable
fun Action(text: String, modifier: Modifier=Modifier, secondary: Boolean=false, action: () -> Unit) {
    Button(onClick=action,modifier=modifier.heightIn(min=48.dp),shape=RoundedCornerShape(12.dp),
        colors=if(secondary) ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.surface,
            contentColor=MaterialTheme.colorScheme.onSurface) else ButtonDefaults.buttonColors()) { Text(text) }
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app=application as WorkoutApp
        if(app.controller.state.value!=null) ContextCompat.startForegroundService(this,Intent(this,TimerService::class.java))
        setContent { WorkoutScreen(app) }
    }
}
val timerConfigSaver=androidx.compose.runtime.saveable.Saver<TimerConfig?,String>(
    save={ it?.json()?.toString() ?: "" },
    restore={ if(it.isEmpty()) null else configFrom(JSONObject(it)) })

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(app: WorkoutApp) {
    val settings by app.settings.collectAsStateWithLifecycle()
    val session by app.controller.state.collectAsStateWithLifecycle()
    val saved by app.saved.collectAsStateWithLifecycle()
    val history by app.history.collectAsStateWithLifecycle()
    val completed by app.controller.completed.collectAsStateWithLifecycle()
    val error by app.error.collectAsStateWithLifecycle()
    val scroll=rememberScrollState()
    val en=settings.english
    fun tr(ja: String, english: String)=if(en) english else ja
    var tab by rememberSaveable { mutableStateOf("timer") }
    var editor by rememberSaveable(stateSaver=timerConfigSaver) {
        mutableStateOf<TimerConfig?>(null)
    }
    var confirm by remember { mutableStateOf<Pair<String,()->Unit>?>(null) }
    var confirmLabel by remember { mutableStateOf("") }
    var notificationDenied by remember { mutableStateOf(false) }
    var pendingStart by rememberSaveable(stateSaver=timerConfigSaver) { mutableStateOf<TimerConfig?>(null) }
    val notificationPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationDenied=!granted
        pendingStart?.let { app.controller.start(it) }; pendingStart=null; tab="timer"; editor=null
    }
    fun start(config: TimerConfig) {
        if(pendingStart!=null) return
        val launch: () -> Unit = {
            if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(app,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {
                pendingStart=config; notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else { app.controller.start(config); tab="timer"; editor=null }
        }
        if(session!=null) {
            confirmLabel=tr("終了して開始","End and start")
            confirm=tr("現在のタイマーを終了して開始しますか？","End the current timer and start this one?") to { app.controller.end(); launch() }
        } else launch()
    }
    LaunchedEffect(tab,editor?.id) { scroll.scrollTo(0) }
    BackHandler(tab!="timer" || editor!=null) { editor=null; tab="timer" }
    LaunchedEffect(completed) { if(completed) { tab="calendar"; editor=null } }
    WorkoutTheme(settings.light) {
        Scaffold(containerColor=MaterialTheme.colorScheme.background,bottomBar={
            Row(Modifier.fillMaxWidth().navigationBarsPadding(),horizontalArrangement=Arrangement.SpaceEvenly) {
                Action(tr("タイマー","Timer"),secondary=tab!="timer") { tab="timer"; editor=null }
                Action(tr("カレンダー","Calendar"),secondary=tab!="calendar") { tab="calendar"; editor=null }
            }
        }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(scroll).padding(18.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                    Txt("Workout Timer",Modifier.weight(1f),size=24,bold=true)
                    Action("⚙",Modifier.semantics { contentDescription=tr("設定","Settings") },secondary=true) { tab="settings"; editor=null }
                }
                if(notificationDenied) Txt(tr("通知はオフです。設定から許可すると操作通知を表示できます。","Notifications are off. Enable them in Android settings for timer controls."),size=14)
                when {
                    editor!=null -> Editor(editor!!,en,onBack={editor=null},onSave={app.save(it); editor=null},onStart={start(it)})
                    tab=="settings" -> SettingsScreen(app,settings) { tab="timer" }
                    tab=="calendar" -> CalendarScreen(history,en)
                    session!=null -> Runner(session!!,en,
                        pause={app.controller.pause()},skip={app.controller.skip()},previous={app.controller.previous()},
                        reset={confirmLabel=tr("リセット","Reset"); confirm=tr("最初からやり直しますか？","Reset the timer to the beginning?") to { app.controller.reset() }},
                        end={confirmLabel=tr("終了","End"); confirm=tr("トレーニングを終了しますか？","End this workout?") to { app.controller.end() }})
                    else -> {
                        Spacer(Modifier.height(12.dp))
                        Txt("QUICK START",bold=true)
                        Txt("Workout Timer",size=21,bold=true)
                        Txt(tr("30 秒 運動","30 s WORK"),size=52,bold=true,color=MaterialTheme.colorScheme.primary)
                        Txt(tr("準備 10秒 ・ 休憩 10秒","10 s preparation · 10 s rest"))
                        Txt(tr("8 ラウンド ・ 1 サイクル","8 rounds · 1 cycle"))
                        Action(tr("▶ スタート","▶ START"),Modifier.fillMaxWidth().heightIn(min=64.dp).testTag("start")) { start(TimerConfig(name=tr("クイックタイマー","Quick Timer"))) }
                        Action(tr("＋ 新しいタイマーを作成","+ Create timer"),secondary=true) { editor=TimerConfig(name=tr("マイワークアウト","My Workout"),category="strength") }
                        Txt(tr("プリセット","Presets"),Modifier.fillMaxWidth(),bold=true)
                        presets.forEach { preset ->
                            val t=preset.copy(name=categoryName(preset.category,en))
                            TimerCard(t,en,{start(t)})
                        }
                        Txt(tr("保存済みタイマー","Saved timers"),Modifier.fillMaxWidth(),bold=true)
                        if(saved.isEmpty()) Txt(tr("まだ保存されたタイマーはありません。","No saved timers yet."))
                        saved.forEach { item ->
                            val config=configFrom(JSONObject(item.json))
                            TimerCard(config,en,{start(config)}) {
                                FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                    Action(tr("編集","Edit"),secondary=true) { editor=config }
                                    Action(tr("複製","Copy"),secondary=true) { app.duplicate(item) }
                                }
                                FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                    Action("↑",secondary=true) { app.move(item,-1) }
                                    Action("↓",secondary=true) { app.move(item,1) }
                                    Action(tr("削除","Delete"),secondary=true) {
                                        confirmLabel=tr("削除","Delete")
                                        confirm=tr("このタイマーを削除しますか？","Delete this timer?") to { app.task { app.database.dao().delete(item.id) } }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        confirm?.let { (message,action) ->
            AlertDialog(onDismissRequest={confirm=null},title={Txt(message)},
                confirmButton={TextButton(onClick={confirm=null; action()}) { Text(confirmLabel) }},
                dismissButton={TextButton(onClick={confirm=null}) { Text(tr("キャンセル","Cancel")) }})
        }
        if(error!=null) AlertDialog(onDismissRequest={app.error.value=null},title={Txt(tr("保存エラー","Storage error"))},
            text={Txt(error!!)},confirmButton={TextButton(onClick={app.error.value=null}) { Text("OK") }})
    }
}
@Composable
fun TimerCard(t: TimerConfig,en: Boolean,start: () -> Unit, extras: @Composable ColumnScope.() -> Unit={}) {
    Surface(shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Txt(t.name,bold=true)
            Txt(if(en) "${t.work}s work · ${t.rest}s rest · ${t.rounds}R × ${t.cycles}C" else "${t.work}秒運動 · ${t.rest}秒休憩 · ${t.rounds}R × ${t.cycles}C",size=14)
            Txt(formatTime(t.totalSeconds()*1000L),bold=true)
            Action(if(en) "Start" else "開始",action=start)
            extras()
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Runner(s: Session,en: Boolean,pause:()->Unit,skip:()->Unit,previous:()->Unit,reset:()->Unit,end:()->Unit) {
    val p=s.segment
    val color=when(p.phase) { Phase.WORK -> if(MaterialTheme.colorScheme.background==DarkBackground) Lime else Color(0xFF286000)
        Phase.PREP -> Color(0xFFFFAE4B); else -> Color(0xFF55B6FF) }
    val phase=when(p.phase) {
        Phase.PREP -> if(en) "GET READY" else "準備"; Phase.WORK -> if(en) "WORKOUT" else "運動"
        Phase.REST -> if(en) "REST" else "休憩"; Phase.CYCLE_REST -> if(en) "CYCLE BREAK" else "サイクル間休憩"
    }
    Txt(s.config.name,size=20,bold=true)
    Txt(phase,bold=true,color=MaterialTheme.colorScheme.onBackground)
    val measurer=rememberTextMeasurer()
    val density=LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        val diameter=minOf(260.dp,maxWidth)
        val available=with(density) { (diameter-24.dp).toPx() }
        val time=formatTime(s.leftMs)
        val timeSize=(58 downTo 18).firstOrNull { size ->
            measurer.measure(time,TextStyle(fontSize=size.sp,fontWeight=FontWeight.Bold),
                softWrap=false,maxLines=1).size.width<=available
        } ?: 18
        Box(Modifier.size(diameter),contentAlignment=Alignment.Center) {
        CircularProgressIndicator(progress={s.leftMs.toFloat()/(p.seconds*1000)},modifier=Modifier.fillMaxSize(),
            color=color,trackColor=MaterialTheme.colorScheme.surfaceVariant,strokeWidth=10.dp)
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Txt(time,Modifier.testTag("countdown"),size=timeSize,bold=true)
            Txt(if(s.paused) { if(en) "PAUSED" else "一時停止中" } else when(p.phase) {
                Phase.WORK -> if(en) "KEEP GOING" else "その調子"; Phase.PREP -> if(en) "GET READY" else "準備してください"; else -> if(en) "RECOVER" else "呼吸を整えましょう"
            },bold=true)
        }
    }
    }
    // Deliberately unboxed, full-opacity metadata. Never use disabled content colors.
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
        Metric("ROUND","${p.round} / ${s.config.rounds}","round",Modifier.weight(1f))
        Metric("CYCLE","${p.cycle} / ${s.config.cycles}","cycle",Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
        Metric(if(en) "Remaining rounds" else "残りラウンド",(s.config.rounds-p.round).toString(),"remainingRounds",Modifier.weight(1f))
        Metric(if(en) "Remaining cycles" else "残りサイクル",(s.config.cycles-p.cycle).toString(),"remainingCycles",Modifier.weight(1f))
    }
    Txt((if(en) "Total remaining " else "全体残り ")+formatTime(s.remainingMs),Modifier.testTag("totalRemaining"),bold=true)
    Txt((if(en) "Progress " else "進捗 ")+((1-s.remainingMs/(s.config.totalSeconds()*1000.0))*100).toInt()+"%",bold=true)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Action(if(s.paused) {if(en) "Resume" else "再開"} else {if(en) "Pause" else "一時停止"},action=pause)
        Action(if(en) "Skip ≫" else "スキップ ≫",secondary=true,action=skip)
    }
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Action(if(en) "≪ Previous" else "≪ 戻る",secondary=true,action=previous)
        Action(if(en) "Reset" else "リセット",secondary=true,action=reset)
        Action(if(en) "End" else "終了",secondary=true,action=end)
    }
}
@Composable
fun Metric(label: String,value: String,tag: String,modifier: Modifier=Modifier) {
    Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=modifier.padding(vertical=10.dp)) {
        Txt(label,Modifier.testTag(tag+"Label"),size=15,bold=true)
        Txt(value,Modifier.testTag(tag),size=27,bold=true)
    }
}
