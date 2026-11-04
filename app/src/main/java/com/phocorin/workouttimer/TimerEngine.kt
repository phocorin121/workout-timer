package com.phocorin.workouttimer

import java.time.LocalDate
import java.util.UUID
import kotlin.math.ceil

data class TimerConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "My Workout",
    val category: String = "hiit",
    val prep: Int = 10, val work: Int = 30, val rest: Int = 10,
    val cycleRest: Int = 30, val rounds: Int = 8, val cycles: Int = 1
) {
    fun valid() = prep in 0..300 && work in 1..3600 && rest in 0..1800 &&
        cycleRest in 0..1800 && rounds in 1..100 && cycles in 1..50 &&
        category in categories
    fun segments(): List<Segment> = plan
    private val plan: List<Segment> by lazy {
        require(valid())
        buildList {
            if (prep > 0) add(Segment(Phase.PREP, prep, 1, 1))
            for (c in 1..cycles) {
                for (r in 1..rounds) {
                    add(Segment(Phase.WORK, work, r, c))
                    if (r < rounds && rest > 0) add(Segment(Phase.REST, rest, r, c))
                }
                if (c < cycles && cycleRest > 0) add(Segment(Phase.CYCLE_REST, cycleRest, rounds, c))
            }
        }
    }
    private val suffixMs: LongArray by lazy {
        val steps=segments()
        LongArray(steps.size+1).also { result ->
            for(i in steps.indices.reversed()) result[i]=result[i+1]+steps[i].seconds*1000L
        }
    }
    fun remainingAfter(index: Int): Long = suffixMs[index+1]
    fun totalSeconds(): Int = prep + cycles * (rounds * work + (rounds - 1) * rest) + (cycles - 1) * cycleRest
}
val categories = listOf("hiit", "strength", "stretch", "tabata", "other")
val presets = listOf(
    TimerConfig(id="hiit", name="HIIT", rest=15),
    TimerConfig(id="tabata", name="TABATA", category="tabata", work=20),
    TimerConfig(id="strength", name="Strength", category="strength", work=45, rest=30, rounds=6),
    TimerConfig(id="stretch", name="Stretch", category="stretch", work=60, rest=15, rounds=5)
)
enum class Phase { PREP, WORK, REST, CYCLE_REST }
data class Segment(val phase: Phase, val seconds: Int, val round: Int, val cycle: Int)
data class Session(
    val config: TimerConfig, val token: String = UUID.randomUUID().toString(),
    val index: Int = 0, val deadline: Long, val leftMs: Long,
    val paused: Boolean = false, val startedAt: Long = System.currentTimeMillis()
) {
    val segments get() = config.segments()
    val segment get() = segments[index]
    val remainingMs get() = leftMs + config.remainingAfter(index)
}
data class Finish(val session: Session, val completed: Boolean)

/** All deadlines use elapsedRealtime, never the wall clock. Injected clock enables deterministic tests. */
class TimerEngine(private val now: () -> Long) {
    var session: Session? = null
        private set
    fun restore(value: Session) { require(value.config.valid() && value.index in value.segments.indices); session = value }
    fun start(config: TimerConfig) {
        val ms = config.segments().first().seconds * 1000L
        session = Session(config, deadline=now() + ms, leftMs=ms)
    }
    fun tick(): Finish? {
        var s = session ?: return null
        if (s.paused) return null
        val time = now()
        while (time >= s.deadline) {
            if (s.index == s.segments.lastIndex) {
                session = null
                return Finish(s.copy(leftMs=0), true)
            }
            val next = s.index + 1
            s = s.copy(index=next, deadline=s.deadline + s.segments[next].seconds * 1000L)
        }
        session = s.copy(leftMs=(s.deadline-time).coerceAtLeast(0))
        return null
    }
    fun pause() {
        val s = session ?: return
        session = if (s.paused) s.copy(paused=false, deadline=now()+s.leftMs)
        else s.copy(paused=true, leftMs=(s.deadline-now()).coerceAtLeast(0))
    }
    fun skip(): Finish? {
        val s = session ?: return null
        if (s.index == s.segments.lastIndex) { session=null; return Finish(s, false) }
        seek(s.index+1)
        return null
    }
    fun previous() { session?.let { seek((it.index-1).coerceAtLeast(0)) } }
    private fun seek(index: Int) {
        val s = session ?: return
        val ms = s.segments[index].seconds * 1000L
        session = s.copy(index=index, leftMs=ms, deadline=now()+ms)
    }
    fun reset() { session?.let { start(it.config) } }
    fun end(): Finish? = session?.let { session=null; Finish(it, false) }
}
fun formatTime(ms: Long): String {
    val sec = ceil(ms.coerceAtLeast(0)/1000.0).toLong()
    return "%02d:%02d".format(sec/60, sec%60)
}
fun streak(dates: Set<LocalDate>, today: LocalDate): Int {
    var date = if (today in dates) today else today.minusDays(1)
    var count=0
    while (date in dates) { count++; date=date.minusDays(1) }
    return count
}
