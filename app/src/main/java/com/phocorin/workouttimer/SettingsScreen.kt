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
    fun update(value: AppSettings) { app.task { app.settingsRepository.save(value) } }
    val voices by app.audio.voices.collectAsStateWithLifecycle()
    val status by app.audio.voiceStatus.collectAsStateWithLifecycle()
    LaunchedEffect(s.english) { app.audio.refreshVoices(s.english) }
    Txt(tr("設定","Settings"),size=22,bold=true)
    Toggle(tr("効果音","Sound"),s.sound) { update(s.copy(sound=it)) }
    Choice(tr("効果音の種類","Sound set"),s.soundSet.toString(),
        (if(en) listOf("Standard","High game","Low pulse","Retro 8-bit","Urgent alert")
        else listOf("① ピコピコ（標準）","② ゲーム音（高音）","③ パルス（低音）","④ レトロ（8bit）","⑤ アラート（緊迫感）"))
        .mapIndexed { i,text -> i.toString() to text }) { update(s.copy(soundSet=it.toInt())) }
    var volume by remember(s.volume) { mutableFloatStateOf(s.volume) }
    Txt(tr("音量","Volume")+" ${(volume*100).toInt()}%",bold=true)
    Slider(volume,{volume=it},onValueChangeFinished={update(s.copy(volume=volume))})
    Action(tr("選んだ効果音を試聴","Preview sound"),secondary=true) { app.audio.beep(s) }
    Toggle(tr("音声アシスト","Voice assistance"),s.voice) { update(s.copy(voice=it)) }
    Choice(tr("表示言語・音声案内","UI and voice language"),if(en) "en" else "ja",listOf("ja" to "日本語","en" to "English")) {
        update(s.copy(english=it=="en",voiceName=""))
    }
    // Engine-provided names only: Android does not provide reliable voice gender metadata.
    if(voices.isNotEmpty()) Choice(tr("端末の利用可能音声","Available device voices"),s.voiceName,
        listOf("" to tr("端末の標準音声","Device default"))+voices) { update(s.copy(voiceName=it)) }
    if(status.isNotEmpty()) Txt(status,size=14)
    var rate by remember(s.rate) { mutableFloatStateOf(s.rate) }
    Txt(tr("音声速度","Speech rate")+" %.1f".format(rate),bold=true)
    Slider(rate,{rate=it},valueRange=.6f..1.5f,onValueChangeFinished={update(s.copy(rate=rate))})
    Action(tr("音声試聴","Preview voice"),secondary=true) { app.audio.speak(tr("スタート","Start"),s) }
    Toggle(tr("開始前の音声カウントダウン","Spoken 3–2–1 countdown"),s.countdown) { update(s.copy(countdown=it)) }
    Toggle(tr("カチカチ音（残り5秒）","Ticks (last 5 seconds)"),s.ticks) { update(s.copy(ticks=it)) }
    Toggle(tr("バイブレーション","Vibration"),s.vibration) { update(s.copy(vibration=it)) }
    Toggle(tr("ライトモード","Light mode"),s.light) { update(s.copy(light=it)) }
    Action(tr("保存して戻る","Done"),action=onBack)
}
@Composable
fun Toggle(label: String,value: Boolean,change:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        Txt(label,Modifier.weight(1f).padding(top=12.dp))
        Switch(value,change)
    }
}
