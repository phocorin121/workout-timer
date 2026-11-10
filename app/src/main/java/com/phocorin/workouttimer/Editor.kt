package com.phocorin.workouttimer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun Editor(initial: TimerConfig,en: Boolean,onBack:()->Unit,onSave:(TimerConfig)->Unit,onStart:(TimerConfig)->Unit) {
    fun tr(ja: String, english: String)=if(en) english else ja
    var name by rememberSaveable(initial.id) { mutableStateOf(initial.name) }
    var category by rememberSaveable(initial.id) { mutableStateOf(initial.category) }
    var fields by rememberSaveable(initial.id) { mutableStateOf(listOf(initial.prep.toString(),initial.work.toString(),initial.rest.toString(),
        initial.cycleRest.toString(),initial.rounds.toString(),initial.cycles.toString())) }
    val values=fields
    val ranges=listOf(0..300,1..3600,0..1800,0..1800,1..100,1..50)
    val labels=listOf(tr("準備（秒）","Preparation (s)"),tr("運動（秒）","Workout (s)"),tr("休憩（秒）","Rest (s)"),
        tr("サイクル間休憩（秒）","Cycle break (s)"),tr("ラウンド数","Rounds"),tr("サイクル数","Cycles"))
    var submitted by remember { mutableStateOf(false) }
    fun config(): TimerConfig? {
        val numbers=values.map { it.toIntOrNull() }
        if(numbers.indices.any { numbers[it]==null || (numbers[it] ?: -1) !in ranges[it] }) return null
        return initial.copy(name=name.trim().ifEmpty { tr("マイワークアウト","My Workout") },category=category,
            prep=numbers[0]!!,work=numbers[1]!!,rest=numbers[2]!!,cycleRest=numbers[3]!!,rounds=numbers[4]!!,cycles=numbers[5]!!)
    }
    Txt(tr("タイマーを作成・編集","Create / edit timer"),bold=true,size=20)
    OutlinedTextField(name,{name=it.take(45)},Modifier.fillMaxWidth(),label={Txt(tr("タイマー名","Name"))},singleLine=true)
    Choice(tr("トレーニングの種類","Category"),category,categories.map { it to categoryName(it,en) }) { category=it }
    values.indices.forEach { i ->
        val valid=values[i].toIntOrNull()?.let { it in ranges[i] }==true
        OutlinedTextField(values[i],{ text -> fields=fields.toMutableList().also { it[i]=text.take(6) } },Modifier.fillMaxWidth(),
            label={Txt(labels[i])},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
            singleLine=true,isError=submitted && !valid,
            supportingText={Txt("${ranges[i].first}–${ranges[i].last}",size=13)})
    }
    config()?.let { Txt(tr("予定時間：約 ","Estimated duration: ")+formatTime(it.totalSeconds()*1000L),bold=true) }
    if(submitted && config()==null) Txt(tr("範囲内の整数を入力してください。","Enter whole numbers within each range."))
    Action(tr("保存する","Save")) { submitted=true; config()?.let(onSave) }
    Action(tr("今すぐ開始","Start now")) { submitted=true; config()?.let(onStart) }
    Action(tr("戻る","Back"),secondary=true,action=onBack)
}
@Composable
fun Choice(label: String,value: String,options: List<Pair<String,String>>,onChoose:(String)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Txt(label,bold=true)
        Box {
            Action(options.firstOrNull { it.first==value }?.second ?: value,secondary=true) { expanded=true }
            DropdownMenu(expanded,{expanded=false}) {
                options.forEach { (id,text) -> DropdownMenuItem(text={Txt(text)},onClick={expanded=false;onChoose(id)}) }
            }
        }
    }
}
