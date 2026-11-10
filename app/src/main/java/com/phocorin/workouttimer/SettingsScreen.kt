package com.phocorin.workouttimer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(app: WorkoutApp,s: AppSettings,onBack:()->Unit) {
    val en=s.english
    fun tr(ja: String, english: String)=if(en) english else ja
    fun update(change: (AppSettings) -> AppSettings) { app.task { app.settingsRepository.update(change) } }
    val voices by app.audio.voices.collectAsStateWithLifecycle()
    val status by app.audio.voiceStatus.collectAsStateWithLifecycle()
    val audioStatus by app.audio.audioStatus.collectAsStateWithLifecycle()
    LaunchedEffect(s.voice,s.sound,s.volume) { app.audio.stop() }
    LaunchedEffect(s.english) { app.audio.refreshVoices(s.english) }
    Txt(tr("設定","Settings"),size=22,bold=true)
    Toggle(tr("効果音","Sound"),s.sound) { value -> update { it.copy(sound=value) } }
    Choice(tr("効果音の種類","Sound set"),s.soundSet.toString(),
        (if(en) listOf("Standard","High game","Low pulse","Retro 8-bit","Urgent alert")
        else listOf("① ピコピコ（標準）","② ゲーム音（高音）","③ パルス（低音）","④ レトロ（8bit）","⑤ アラート（緊迫感）"))
        .mapIndexed { i,text -> i.toString() to text }) { value -> update { it.copy(soundSet=value.toInt()) } }
    var volume by remember(s.volume) { mutableFloatStateOf(s.volume) }
    Txt(tr("音量","Volume")+" ${(volume*100).toInt()}%",bold=true)
    Slider(volume,{volume=it},onValueChangeFinished={update { it.copy(volume=volume) }})
    Action(tr("選んだ効果音を試聴","Preview sound"),secondary=true) { app.audio.beep(s) }
    Toggle(tr("音声アシスト","Voice assistance"),s.voice) { value -> update { it.copy(voice=value) } }
    Choice(tr("表示言語・音声案内","UI and voice language"),if(en) "en" else "ja",listOf("ja" to "日本語","en" to "English")) {
        val english=it=="en"
        update { it.copy(english=english,voiceName="") }
    }
    // Engine-provided names only: Android does not provide reliable voice gender metadata.
    if(voices.isNotEmpty()) Choice(tr("端末の利用可能音声","Available device voices"),s.voiceName,
        listOf("" to tr("端末の標準音声","Device default"))+voices) { value -> update { it.copy(voiceName=value) } }
    if(status.isNotEmpty()) Txt(when(status) {
        "TTS_UNAVAILABLE" -> tr("音声エンジンを利用できません。端末の音声設定を確認してください。","TTS is unavailable. Check your device's text-to-speech settings.")
        "NO_OFFLINE_VOICE" -> tr("対応するオフライン音声がありません。端末の音声設定から追加してください。","No offline voice installed. Add voice data in your device's text-to-speech settings.")
        else -> tr("音声データをインストールしてください。","Install voice data in your device's text-to-speech settings.")
    },size=14)
    if(audioStatus.isNotEmpty()) Txt(tr("効果音を再生できませんでした。音量・音声出力先を確認して再試聴してください。","Sound playback failed. Check the volume and audio output, then try the preview again."),size=14)
    var rate by remember(s.rate) { mutableFloatStateOf(s.rate) }
    Txt(tr("音声速度","Speech rate")+" %.1f".format(rate),bold=true)
    Slider(rate,{rate=it},valueRange=.6f..1.5f,onValueChangeFinished={update { it.copy(rate=rate) }})
    Action(tr("音声試聴","Preview voice"),secondary=true) { app.audio.speak(tr("スタート","Start"),s) }
    Toggle(tr("開始前の音声カウントダウン","Spoken 3–2–1 countdown"),s.countdown) { value -> update { it.copy(countdown=value) } }
    Toggle(tr("カチカチ音（残り5秒）","Ticks (last 5 seconds)"),s.ticks) { value -> update { it.copy(ticks=value) } }
    Toggle(tr("バイブレーション","Vibration"),s.vibration) { value -> update { it.copy(vibration=value) } }
    Toggle(tr("ライトモード","Light mode"),s.light) { value -> update { it.copy(light=value) } }
    Action(tr("保存して戻る","Done"),action=onBack)
}
@Composable
fun Toggle(label: String,value: Boolean,change:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        Txt(label,Modifier.weight(1f).padding(top=12.dp))
        Switch(value,change)
    }
}
