package com.phocorin.workouttimer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import kotlin.math.*

class AudioCue(private val context: Context) {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private var tts: TextToSpeech?=null
    private var ready=false
    private var english=false
    val voices=MutableStateFlow<List<Pair<String,String>>>(emptyList())
    val voiceStatus=MutableStateFlow("")
    val audioStatus=MutableStateFlow("")
    private var effect: Job?=null
    init {
        tts=TextToSpeech(context) { status ->
            // OnInit can run before the constructor returns; defer until tts is assigned.
            Handler(Looper.getMainLooper()).post {
                ready=status==TextToSpeech.SUCCESS
                if (ready) refreshVoices(english)
                else voiceStatus.value="TTS_UNAVAILABLE"
            }
        }
    }
    fun refreshVoices(english: Boolean) {
        this.english=english
        if (!ready) return
        val lang=if(english) "en" else "ja"
        voices.value=tts?.voices.orEmpty().filter { it.locale.language==lang && !it.isNetworkConnectionRequired }
            .sortedBy { it.name }.map { it.name to "${it.name} (${it.locale.displayName})" }
        voiceStatus.value=if(voices.value.isEmpty()) "NO_OFFLINE_VOICE" else ""
    }
    fun speak(text: String, s: AppSettings) {
        if (!s.voice || !ready) return
        val engine=tts ?: return
        val locale=if(s.english) Locale.US else Locale.JAPAN
        if (engine.isLanguageAvailable(locale)<TextToSpeech.LANG_AVAILABLE) {
            voiceStatus.value="INSTALL_VOICE_DATA"
            return
        }
        engine.language=locale
        engine.voices?.firstOrNull { it.name==s.voiceName && it.locale.language==locale.language }?.let { engine.voice=it }
        engine.setSpeechRate(s.rate)
        val params=Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,s.volume) }
        engine.speak(text,TextToSpeech.QUEUE_FLUSH,params,"cue")
    }
    fun beep(s: AppSettings, short: Boolean=false) {
        if (!s.sound || s.volume<=0f) return
        effect?.cancel()
        effect=scope.launch {
            var track: AudioTrack?=null
            try {
            val patterns=listOf(
                listOf(880 to 90,1320 to 100), listOf(1050 to 70,1450 to 70,1750 to 100),
                listOf(440 to 160,550 to 160), listOf(660 to 90,990 to 90,660 to 90),
                listOf(1200 to 100,800 to 100,1200 to 100))
            val notes=patterns[s.soundSet].let { if(short) it.take(1) else it }
            val sampleRate=22050
            val samples=notes.flatMap { (hz,ms) ->
                val n=sampleRate*ms/1000
                List(n+sampleRate*40/1000) { i ->
                    if (i>=n) 0.toShort() else {
                        val phase=i*hz.toDouble()/sampleRate
                        val sine=sin(2*PI*phase)
                        val wave=when(s.soundSet) {
                            0,1 -> if(sine>=0) 1.0 else -1.0
                            3 -> 2/PI*asin(sine)
                            4 -> 2*(phase-floor(phase)) - 1
                            else -> sine
                        }
                        val envelope=min(1.0,min(i/220.0,(n-i)/440.0))
                        (wave*envelope*s.volume*7000).toInt().toShort()
                    }
                }
            }.toShortArray()
            val player=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(samples.size*2).setTransferMode(AudioTrack.MODE_STATIC).build()
            track=player
            player.write(samples,0,samples.size); player.play()
            audioStatus.value=""
            delay(samples.size*1000L/sampleRate+30)
            } catch(e: CancellationException) { throw e
            } catch(e: RuntimeException) {
                audioStatus.value="PLAYBACK_FAILED"
            } finally {
                track?.let { player ->
                    try { player.stop() } catch(_: RuntimeException) { }
                    finally { player.release() }
                }
            }
        }
    }
    fun vibrate(s: AppSettings) {
        if(s.vibration) (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
            .vibrate(VibrationEffect.createWaveform(longArrayOf(0,100,50,100),-1))
    }
    fun stop() { effect?.cancel(); tts?.stop() }
    fun close() { stop(); scope.cancel(); tts?.shutdown() }
}
