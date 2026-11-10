package com.phocorin.workouttimer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(history: List<WorkoutRecord>,en: Boolean) {
    fun tr(ja: String, english: String)=if(en) english else ja
    var monthString by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month=YearMonth.parse(monthString)
    var selected by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val done=history.filter { it.completed }
    val byDay=done.groupBy { it.date }
    val dates=byDay.keys.map { LocalDate.parse(it) }.toSet()
    Txt(tr("トレーニングカレンダー","Workout calendar"),size=20,bold=true)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
        Metric(tr("表示月の完了回数","Monthly completions"),done.count { it.date.startsWith(monthString) }.toString(),"monthly",Modifier.weight(1f))
        Metric(tr("連続達成日数","Day streak"),streak(dates,LocalDate.now()).toString(),"streak",Modifier.weight(1f))
    }
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Action(tr("‹ 前月","‹ Previous"),secondary=true) { monthString=month.minusMonths(1).toString(); selected="" }
        Txt(if(en) month.toString() else "${month.year}年 ${month.monthValue}月",bold=true)
        Action(tr("翌月 ›","Next ›"),secondary=true) { monthString=month.plusMonths(1).toString(); selected="" }
    }
    Row(Modifier.fillMaxWidth()) {
        (if(en) listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat") else listOf("日","月","火","水","木","金","土")).forEach {
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center) { Txt(it,size=13,bold=true) }
        }
    }
    val offset=month.atDay(1).dayOfWeek.value%7
    val cells=((offset+month.lengthOfMonth()+6)/7)*7
    for(row in 0 until cells/7) {
        Row(Modifier.fillMaxWidth()) {
            for(col in 0..6) {
                val day=row*7+col-offset+1
                if(day !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f).height(58.dp))
                else {
                    val date=month.atDay(day).toString()
                    val entries=byDay[date].orEmpty()
                    val cats=entries.map { it.category }.distinct()
                    val border=if(date==LocalDate.now().toString()) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.background
                    Column(Modifier.weight(1f).heightIn(min=58.dp).clip(RoundedCornerShape(10.dp))
                        .background(if(selected==date) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background)
                        .border(1.dp,border,RoundedCornerShape(10.dp))
                        .clickable { selected=date }
                        .semantics { contentDescription="$date ${entries.size} "+tr("回完了","completed")+" "+cats.joinToString { categoryName(it,en) } },
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        Txt(day.toString())
                        Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                            cats.forEach { Dot(it,6) }
                        }
                    }
                }
            }
        }
    }
    categories.forEach { category ->
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            Dot(category); Txt(categoryName(category,en),size=14)
        }
    }
    Txt(tr("※トレーニングは完了しないと丸は付きません。","Only completed workouts receive a calendar mark."),size=13)
    Txt(tr("終了・最終区間のスキップでは付きません。","Early exit and skipping the final interval do not earn a completion."),size=13)
    if(selected.isNotEmpty()) {
        HorizontalDivider()
        Txt(selected+" · "+tr("完了 ","Completed ")+byDay[selected].orEmpty().size,bold=true)
        val entries=history.filter { it.date==selected }
        if(entries.isEmpty()) Txt(tr("この日の記録はありません。","No workouts on this date."))
        entries.forEach { item ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Dot(item.category)
                Column {
                    Txt(item.name,bold=true)
                    Txt(categoryName(item.category,en)+" · "+if(item.completed) tr("○ 完了","○ Complete") else tr("途中終了","Ended early"),size=14)
                    Txt("${item.rounds}R × ${item.cycles}C · ${formatTime(item.seconds*1000)}",size=14)
                }
            }
        }
    }
}
@Composable
fun Dot(category: String,size: Int=12) { Box(Modifier.size(size.dp).clip(CircleShape).background(categoryColor(category))) }
