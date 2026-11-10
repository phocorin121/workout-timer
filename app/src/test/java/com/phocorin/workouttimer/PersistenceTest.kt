package com.phocorin.workouttimer

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],application=Application::class)
class PersistenceTest {
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    @Test fun roomReopensTimersAndDeduplicatesCompletion()=runBlocking {
        val name="persistence-test.db"
        context.deleteDatabase(name)
        var db=Room.databaseBuilder(context,WorkoutDatabase::class.java,name).allowMainThreadQueries().build()
        val config=TimerConfig(name="Saved HIIT")
        db.dao().save(SavedTimer(config.id,config.json().toString(),0))
        val record=WorkoutRecord("token","HIIT","hiit","2026-11-05",true,320,8,1)
        db.dao().record(record); db.dao().record(record)
        db.close()
        db=Room.databaseBuilder(context,WorkoutDatabase::class.java,name).allowMainThreadQueries().build()
        assertEquals(config,configFrom(org.json.JSONObject(db.dao().timers().first().single().json)))
        assertEquals(1,db.dao().history().first().size)
        db.dao().delete(config.id)
        assertTrue(db.dao().timers().first().isEmpty())
        db.close(); context.deleteDatabase(name)
        Unit
    }
    @Test fun settingsPersistAllAudioAndAppearanceOptions()=runBlocking {
        val repo=SettingsRepository(context)
        val value=AppSettings(sound=false,soundSet=4,volume=.3f,voice=false,voiceName="voice",
            rate=.8f,countdown=false,ticks=false,vibration=false,light=true,english=true)
        repo.save(value)
        assertEquals(value,SettingsRepository(context).settings.first())
    }
    @Test fun checkpointRoundTripsAndRejectsOtherBoot() {
        android.provider.Settings.Global.putInt(context.contentResolver,"boot_count",7)
        val store=SessionCheckpoint(context)
        val s=Session(TimerConfig(),deadline=123456,leftMs=1234,paused=true)
        store.save(s)
        assertEquals(s,store.load())
        android.provider.Settings.Global.putInt(context.contentResolver,"boot_count",8)
        assertNull(SessionCheckpoint(context).load())
    }
    @Test fun pendingCompletionSurvivesAndDoesNotClearNewSession() {
        android.provider.Settings.Global.putInt(context.contentResolver,"boot_count",7)
        val store=SessionCheckpoint(context)
        val record=WorkoutRecord("queued","HIIT","hiit","2026-11-05",true,320,8,1)
        store.enqueue(record)
        val next=Session(TimerConfig(),deadline=9999,leftMs=8888)
        store.save(next)
        assertEquals(record,SessionCheckpoint(context).pending().single())
        store.acknowledge(record.token)
        assertTrue(store.pending().isEmpty())
        assertEquals(next,store.load())
    }
    @Test fun notificationHasSilentChannelImmutableControlsAndPauseResumeLabels() {
        TimerNotifications.createChannel(context)
        val manager=context.getSystemService(NotificationManager::class.java)
        assertNotNull(manager.getNotificationChannel(TimerNotifications.CHANNEL))
        assertNull(manager.getNotificationChannel(TimerNotifications.CHANNEL).sound)
        val s=Session(TimerConfig(),deadline=10000,leftMs=10000)
        val running=TimerNotifications.build(context,s,true)
        assertEquals("Pause",running.actions.single().title)
        assertTrue(running.actions.single().actionIntent.isImmutable)
        val paused=TimerNotifications.build(context,s.copy(paused=true),true)
        assertEquals("Resume",paused.actions.single().title)
    }

    @Test fun concurrentSettingsChangesDoNotOverwriteOtherFields()=runBlocking {
        val repo=SettingsRepository(context)
        repo.save(AppSettings())
        coroutineScope {
            launch { repo.update { it.copy(light=true) } }
            launch { repo.update { it.copy(english=true) } }
            launch { repo.update { it.copy(volume=.2f) } }
            launch { repo.update { it.copy(soundSet=4) } }
        }
        val restored=SettingsRepository(context).settings.first()
        assertTrue(restored.light)
        assertTrue(restored.english)
        assertEquals(.2f,restored.volume)
        assertEquals(4,restored.soundSet)
    }
    @Test fun notificationsLocalizeAllPhases() {
        TimerNotifications.createChannel(context)
        val config=TimerConfig(prep=1,work=1,rest=1,rounds=2,cycles=2,cycleRest=1)
        config.segments().forEachIndexed { index, segment ->
            val s=Session(config,index=index,deadline=1000,leftMs=1000)
            val ja=TimerNotifications.build(context,s,false).extras.getCharSequence("android.text").toString()
            assertTrue(ja.startsWith(TimerNotifications.phaseLabel(segment.phase,false)))
            assertFalse(ja.contains(segment.phase.name))
        }
    }
}
