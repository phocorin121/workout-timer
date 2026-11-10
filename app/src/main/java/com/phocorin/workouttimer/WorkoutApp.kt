package com.phocorin.workouttimer

import android.app.Application
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.util.UUID

class WorkoutApp : Application() {
    val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    val database by lazy { Room.databaseBuilder(this,WorkoutDatabase::class.java,"workouts.db").build() }
    val settingsRepository by lazy { SettingsRepository(this) }
    val settings by lazy { settingsRepository.settings.stateIn(scope,SharingStarted.Eagerly,AppSettings()) }
    val saved by lazy { database.dao().timers().stateIn(scope,SharingStarted.Eagerly,emptyList()) }
    val history by lazy { database.dao().history().stateIn(scope,SharingStarted.Eagerly,emptyList()) }
    val audio by lazy { AudioCue(this) }
    val controller by lazy { TimerController(this) }
    val error=MutableStateFlow<String?>(null)
    fun task(block: suspend () -> Unit) { scope.launch { try { block() } catch(e: Exception) {
        if(e is CancellationException) throw e
        error.value="保存に失敗しました / Could not save: ${e.localizedMessage}"
    } } }
    fun save(config: TimerConfig) = task {
        database.withTransaction {
            val timers=database.dao().timers().first()
            val existing=timers.firstOrNull { it.id==config.id }
            database.dao().save(SavedTimer(config.id,config.json().toString(),
                existing?.position ?: (timers.maxOfOrNull { it.position } ?: -1)+1))
        }
    }
    fun duplicate(timer: SavedTimer) {
        val t=configFrom(org.json.JSONObject(timer.json))
        save(t.copy(id=UUID.randomUUID().toString(),name=t.name+if(settings.value.english) " Copy" else " コピー"))
    }
    fun move(timer: SavedTimer, delta: Int) = task {
        database.withTransaction {
        val list=database.dao().timers().first().toMutableList()
        val i=list.indexOfFirst { it.id==timer.id }; val j=i+delta
        if(i>=0 && j in list.indices) {
            java.util.Collections.swap(list,i,j)
            database.dao().saveTimers(list.mapIndexed { index,t -> t.copy(position=index) })
        }
        }
    }
}
class TimerController(private val app: WorkoutApp) {
    private val engine=TimerEngine(SystemClock::elapsedRealtime)
    private val checkpoint=SessionCheckpoint(app)
    val state=MutableStateFlow<Session?>(null)
    val completed=MutableStateFlow(false)
    private var lastCue: Pair<Int,Int>?=null
    init {
        checkpoint.load()?.let { engine.restore(it); state.value=it }
        persistPending()
    }
    private fun persistPending() { app.task {
        checkpoint.pending().forEach { record ->
            app.database.dao().record(record)
            checkpoint.acknowledge(record.token)
        }
    } }
    fun start(config: TimerConfig) {
        if(engine.session!=null) return
        engine.start(config); completed.value=false; lastCue=null
        publish(); cuePhase()
        ContextCompat.startForegroundService(app,Intent(app,TimerService::class.java))
    }
    fun tick() {
        val old=engine.session
        val finish=engine.tick()
        if(finish!=null) finish(finish)
        else {
            state.value=engine.session
            val s=engine.session ?: return
            if(old?.index!=s.index) cuePhase()
            val second=kotlin.math.ceil(s.leftMs/1000.0).toInt()
            val key=s.index to second
            if(!s.paused && key!=lastCue) {
                lastCue=key
                val settings=app.settings.value
                if(second in 1..5 && settings.ticks) app.audio.beep(settings,true)
                if(second in 1..3 && settings.countdown) app.audio.speak(second.toString(),settings)
            }
        }
    }
    private fun publish() { state.value=engine.session; checkpoint.save(engine.session) }
    fun pause() { tick(); engine.pause(); if(engine.session?.paused==true) app.audio.stop(); publish() }
    fun skip() { tick(); val result=engine.skip(); if(result!=null) finish(result) else { publish(); cuePhase() } }
    fun previous() { tick(); engine.previous(); publish(); cuePhase() }
    fun reset() { engine.reset(); completed.value=false; publish(); cuePhase() }
    fun end() { engine.end()?.let { finish(it) } }
    private fun finish(result: Finish) {
        app.audio.stop()
        state.value=null
        val s=result.session
        // Unique token + IGNORE makes a retried completion idempotent.
        val finishedAt=System.currentTimeMillis() - if(result.completed)
            (SystemClock.elapsedRealtime()-s.deadline).coerceAtLeast(0) else 0
        val date=java.time.Instant.ofEpochMilli(finishedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        checkpoint.enqueue(WorkoutRecord(s.token,s.config.name,s.config.category,date.toString(),
            result.completed,((finishedAt-s.startedAt)/1000).coerceAtLeast(0),
            if(result.completed) s.config.rounds else s.segment.round,
            if(result.completed) s.config.cycles else s.segment.cycle))
        persistPending()
        completed.value=result.completed
        if(result.completed) {
            app.audio.beep(app.settings.value)
            app.audio.speak(if(app.settings.value.english) "Workout complete" else "トレーニング完了",app.settings.value)
        }
        app.stopService(Intent(app,TimerService::class.java))
    }
    private fun cuePhase() {
        val s=engine.session ?: return
        val settings=app.settings.value
        val message=when(s.segment.phase) {
            Phase.PREP -> if(settings.english) "Get ready" else "準備してください"
            Phase.WORK -> if(settings.english) "Start" else "スタート"
            Phase.REST -> if(settings.english) "Rest" else "休憩です"
            Phase.CYCLE_REST -> if(settings.english) "Cycle break" else "サイクル間休憩"
        }
        app.audio.beep(settings); app.audio.vibrate(settings); app.audio.speak(message,settings)
        lastCue=null
    }
}
