package com.phocorin.workouttimer

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

@Entity(tableName="timers")
data class SavedTimer(@PrimaryKey val id: String, val json: String, val position: Int)
@Entity(tableName="workouts")
data class WorkoutRecord(
    @PrimaryKey val token: String, val name: String, val category: String, val date: String,
    val completed: Boolean, val seconds: Long, val rounds: Int, val cycles: Int
)
@Dao
interface WorkoutDao {
    @Query("SELECT * FROM timers ORDER BY position") fun timers(): Flow<List<SavedTimer>>
    @Query("SELECT * FROM workouts ORDER BY date DESC") fun history(): Flow<List<WorkoutRecord>>
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun save(timer: SavedTimer)
    @Query("DELETE FROM timers WHERE id=:id") suspend fun delete(id: String)
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveTimers(timers: List<SavedTimer>)
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun record(record: WorkoutRecord)
}
@Database(entities=[SavedTimer::class, WorkoutRecord::class], version=1, exportSchema=true)
abstract class WorkoutDatabase : RoomDatabase() { abstract fun dao(): WorkoutDao }

fun TimerConfig.json(): JSONObject = JSONObject().put("id",id).put("name",name).put("category",category)
    .put("prep",prep).put("work",work).put("rest",rest).put("cycleRest",cycleRest).put("rounds",rounds).put("cycles",cycles)
fun configFrom(o: JSONObject) = TimerConfig(o.getString("id"),o.getString("name"),o.getString("category"),
    o.getInt("prep"),o.getInt("work"),o.getInt("rest"),o.getInt("cycleRest"),o.getInt("rounds"),o.getInt("cycles"))
data class AppSettings(
    val sound: Boolean=true, val soundSet: Int=0, val volume: Float=.6f,
    val voice: Boolean=true, val voiceName: String="", val rate: Float=1f,
    val countdown: Boolean=true, val ticks: Boolean=true, val vibration: Boolean=true,
    val light: Boolean=false, val english: Boolean=false
) {
    fun json() = JSONObject().put("sound",sound).put("soundSet",soundSet).put("volume",volume.toDouble())
        .put("voice",voice).put("voiceName",voiceName).put("rate",rate.toDouble())
        .put("countdown",countdown).put("ticks",ticks).put("vibration",vibration).put("light",light).put("english",english)
    companion object {
        fun from(raw: String): AppSettings {
            val o=JSONObject(raw)
            return AppSettings(o.optBoolean("sound",true),o.optInt("soundSet",0).coerceIn(0,4),
                o.optDouble("volume",.6).toFloat().coerceIn(0f,1f),o.optBoolean("voice",true),
                o.optString("voiceName",""),o.optDouble("rate",1.0).toFloat().coerceIn(.6f,1.5f),
                o.optBoolean("countdown",true),o.optBoolean("ticks",true),o.optBoolean("vibration",true),
                o.optBoolean("light"),o.optBoolean("english"))
        }
    }
}
private val Context.settingsStore by preferencesDataStore("settings")
class SettingsRepository(context: Context) {
    private val store=context.settingsStore
    private val key=stringPreferencesKey("settings")
    val settings = store.data.map { AppSettings.from(it[key] ?: "{}") }
    suspend fun save(settings: AppSettings) { store.edit { it[key]=settings.json().toString() } }
    suspend fun update(change: (AppSettings) -> AppSettings) {
        store.edit { prefs -> prefs[key]=change(AppSettings.from(prefs[key] ?: "{}")).json().toString() }
    }
}

/** A small synchronous checkpoint preserves the monotonic deadline through process recreation.
 * Reboot invalidates elapsedRealtime, so checkpoints from a different boot are discarded. */
class SessionCheckpoint(context: Context) {
    private val prefs=context.getSharedPreferences("active_session",Context.MODE_PRIVATE)
    private val boot=android.provider.Settings.Global.getInt(context.contentResolver,"boot_count",-1)
    fun save(s: Session?) {
        val raw=s?.let { JSONObject().put("config",it.config.json()).put("token",it.token)
            .put("index",it.index).put("deadline",it.deadline).put("left",it.leftMs)
            .put("paused",it.paused).put("started",it.startedAt).put("boot",boot).toString() }
        prefs.edit().putString("session",raw).commit()
    }
    fun enqueue(record: WorkoutRecord) {
        val o=JSONObject().put("token",record.token).put("name",record.name).put("category",record.category)
            .put("date",record.date).put("completed",record.completed).put("seconds",record.seconds)
            .put("rounds",record.rounds).put("cycles",record.cycles)
        prefs.edit().putString("pending_"+record.token,o.toString()).remove("session").commit()
    }
    fun pending(): List<WorkoutRecord> = prefs.all.filterKeys { it.startsWith("pending_") }.values.mapNotNull { raw ->
        runCatching {
            val o=JSONObject(raw as String)
            WorkoutRecord(o.getString("token"),o.getString("name"),o.getString("category"),o.getString("date"),
                o.getBoolean("completed"),o.getLong("seconds"),o.getInt("rounds"),o.getInt("cycles"))
        }.getOrNull()
    }
    fun acknowledge(token: String) { prefs.edit().remove("pending_"+token).commit() }
    fun load(): Session? = runCatching {
        val o=JSONObject(prefs.getString("session",null) ?: return null)
        if (boot < 0 || o.getInt("boot")!=boot) { save(null); return null }
        Session(configFrom(o.getJSONObject("config")),o.getString("token"),o.getInt("index"),
            o.getLong("deadline"),o.getLong("left"),o.getBoolean("paused"),o.getLong("started"))
    }.getOrNull()
}
