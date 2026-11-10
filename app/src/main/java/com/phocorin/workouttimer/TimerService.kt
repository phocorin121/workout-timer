package com.phocorin.workouttimer

import android.annotation.SuppressLint
import android.app.*
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

object TimerNotifications {
    const val CHANNEL="workout_timer"
    const val ID=10
    fun createChannel(context: Context) {
        val manager=context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,"Workout timer",NotificationManager.IMPORTANCE_LOW)
            .apply { setSound(null,null); enableVibration(false) })
    }
    fun phaseLabel(phase: Phase,english: Boolean)=when(phase) {
        Phase.PREP -> if(english) "Get ready" else "準備"
        Phase.WORK -> if(english) "Workout" else "運動"
        Phase.REST -> if(english) "Rest" else "休憩"
        Phase.CYCLE_REST -> if(english) "Cycle break" else "サイクル間休憩"
    }
    fun build(context: Context, s: Session?, english: Boolean): Notification {
        val open=PendingIntent.getActivity(context,0,Intent(context,MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pause=PendingIntent.getService(context,1,Intent(context,TimerService::class.java).setAction("pause"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(context,CHANNEL).setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(s?.config?.name ?: "Workout Timer")
            .setContentText(s?.let { "${phaseLabel(it.segment.phase,english)} ${formatTime(it.leftMs)} · ${it.segment.round}/${it.config.rounds} · ${it.segment.cycle}/${it.config.cycles}" } ?: "")
            .setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true)
            .addAction(0,if(s?.paused==true) { if(english) "Resume" else "再開" } else { if(english) "Pause" else "一時停止" },pause)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).build()
    }
}
class TimerService : Service() {
    private val app get()=application as WorkoutApp
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock?=null
    override fun onBind(intent: Intent?): IBinder?=null
    override fun onCreate() {
        super.onCreate()
        TimerNotifications.createChannel(this)
        startForeground(TimerNotifications.ID,TimerNotifications.build(this,app.controller.state.value,app.settings.value.english))
        scope.launch {
            var lastNotification=""
            while(isActive) {
                app.controller.tick()
                val s=app.controller.state.value
                if(s==null) { stopSelf(); break }
                updateWakeLock(!s.paused)
                val key="${s.index}:${s.paused}:${s.leftMs/1000}:${app.settings.value.english}"
                if(key!=lastNotification && (Build.VERSION.SDK_INT<33 ||
                    ContextCompat.checkSelfPermission(this@TimerService,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)) {
                    getSystemService(NotificationManager::class.java).notify(TimerNotifications.ID,
                        TimerNotifications.build(this@TimerService,s,app.settings.value.english))
                    lastNotification=key
                }
                delay(100)
            }
        }
    }
    // The service owns this lock only during an actively running, user-started timer.
    @SuppressLint("WakelockTimeout")
    private fun updateWakeLock(running: Boolean) {
        if(running && wakeLock?.isHeld!=true) {
            wakeLock=(getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"WorkoutTimer:active")
                .apply { acquire() }
        } else if(!running) releaseLock()
    }
    private fun releaseLock() { wakeLock?.let { if(it.isHeld) it.release() }; wakeLock=null }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if(intent?.action=="pause") app.controller.pause()
        return START_STICKY
    }
    override fun onDestroy() { scope.cancel(); releaseLock(); super.onDestroy() }
}
