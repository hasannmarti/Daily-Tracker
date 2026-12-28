@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.daily.tracker

import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.util.Locale

private val GREEN = Color(0xFF2E7D55)
private val RED = Color(0xFFB9484E)

@Composable private fun rememberConfirm(): (Boolean, () -> Unit) -> Unit {
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    pending?.let { action ->
        AlertDialog(onDismissRequest = { pending = null }, text = { Text("سيتم مسح بيانات مكتوبة. هل تريد المتابعة؟") },
            confirmButton = { TextButton({ action(); pending = null }) { Text("نعم، امسح") } },
            dismissButton = { TextButton({ pending = null }) { Text("إلغاء") } })
    }
    return { needed, action -> if (needed) pending = action else action() }
}

@Composable private fun Field(value: String, save: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), numeric: Boolean = false) {
    var text by remember { mutableStateOf(value) }
    OutlinedTextField(text, { text = if (numeric) it.filter(Char::isDigit).trimStart('0').take(4) else it; save(text) }, modifier,
        singleLine = numeric, keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text))
}

@Composable private fun Title(text: String, add: (() -> Unit)? = null) {
    HorizontalDivider()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (add != null) IconButton(add) { Icon(Icons.Default.Add, "إضافة") }
    }
}

@Composable private fun Tick(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(text); Spacer(Modifier.width(8.dp)); Icon(Icons.Default.Check, null, tint = GREEN) }
}

@Composable private fun YesNo(value: Boolean?, pick: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(value == true, { pick(true) }, { Text("اي") })
        FilterChip(value == false, { pick(false) }, { Text("لا") })
    }
}

@Composable private fun Amount(value: String, hours: Boolean, setValue: (String) -> Unit, setHours: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Field(value, setValue, Modifier.width(84.dp), numeric = true)
        FilterChip(!hours, { setHours(false) }, { Text("دقيقة") })
        FilterChip(hours, { setHours(true) }, { Text("ساعة") })
    }
}

@Composable private fun TaskRow(name: String, task: Task?, edit: ((Task) -> Task) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val state = task?.state ?: 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            Box(Modifier.size(48.dp).border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                .combinedClickable(onLongClick = { menu = true }) { edit { it.copy(state = if (it.state == 0) 1 else 0) } }, Alignment.Center) {
                if (state == 1) Icon(Icons.Default.Check, "منجزة", tint = GREEN)
                if (state == 2) Icon(Icons.Default.Close, "غير منجزة", tint = RED)
            }
            DropdownMenu(menu, { menu = false }) {
                listOf("سويت المهمة" to 1, "ما سويت المهمة" to 2).forEach { (label, v) ->
                    DropdownMenuItem({ Text(label) }, { menu = false; edit { it.copy(state = v) } })
                }
            }
        }
        Text(name, Modifier.padding(start = 12.dp))
    }
    Field(task?.note ?: "", { v -> edit { it.copy(note = v) } })
}

/** Shared by sins, errors and achievements. */
@Composable private fun Lines(title: String, kind: Int, day: Day, items: List<Item>, flag: Boolean?, flagLabel: String, vm: TrackerViewModel) {
    val confirm = rememberConfirm()
    val mine = items.filter { it.kind == kind }
    val count = mine.count { it.text.isNotBlank() }
    Title("$title ($count)", if (flag == true) null else ({ vm.write { addItem(day, kind) } }))
    if (flag != true) mine.forEachIndexed { i, item -> key(item.id) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}-", Modifier.width(32.dp))
            Field(item.text, { v -> vm.write { editItem(day, item.id) { it.copy(text = v) } } }, Modifier.weight(1f))
            IconButton({ confirm(item.text.isNotBlank()) { vm.write { deleteItem(day, item) } } }) { Icon(Icons.Default.Delete, "حذف") }
        }
    } }
    if (flag != null) FilterChip(flag, { if (flag) vm.write { setNone(day, kind, false) } else confirm(count > 0) { vm.write { setNone(day, kind, true) } } },
        { Text(flagLabel) }, trailingIcon = { if (flag) Icon(Icons.Default.Check, null, tint = GREEN) })
}

@Composable private fun TimeSection(day: Day, log: DayLog, items: List<Item>, vm: TrackerViewModel) {
    val confirm = rememberConfirm()
    val rows = items.filter { it.kind == TIME }
    Title("الوقت", if (log.wasted == true) ({ vm.write { addItem(day, TIME) } }) else null)
    Text("ضيعت وقت؟")
    YesNo(log.wasted) { yes -> confirm(!yes && rows.any { it.text.isNotEmpty() }) { vm.write { setWasted(day, yes) } } }
    if (log.wasted == true) {
        rows.forEachIndexed { i, item -> key(item.id) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}-", Modifier.width(28.dp))
                Amount(item.text, item.hours, { v -> vm.write { editItem(day, item.id) { it.copy(text = v) } } },
                    { h -> vm.write { editItem(day, item.id) { it.copy(hours = h) } } })
                IconButton({ confirm(item.text.isNotEmpty()) { vm.write { deleteItem(day, item) } } }) { Icon(Icons.Default.Delete, "حذف") }
            }
        } }
        Text("الإجمالي: " + duration(rows.sumOf { minutes(it.text, it.hours) }))
    }
    if (log.wasted == false) Tick("ما ضيعت وقت اليوم")
}

private fun clock(t: Int) = "%d:%02d %s".format(Locale.US, (t / 60 + 11) % 12 + 1, t % 60, if (t < 720) "ص" else "م")

@Composable private fun SleepSection(day: Day, log: DayLog, vm: TrackerViewModel) {
    val context = LocalContext.current
    val confirm = rememberConfirm()
    Title("النوم")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("الساعة بيش نمت؟", Modifier.weight(1f))
        OutlinedButton({
            val t = log.sleepAt ?: (23 * 60)
            TimePickerDialog(context, { _, h, m -> vm.write { editLog(day) { it.copy(sleepAt = h * 60 + m) } } }, t / 60, t % 60, false).show()
        }) { Text(log.sleepAt?.let(::clock) ?: "اختر") }
        if (log.sleepAt != null) IconButton({ vm.write { editLog(day) { it.copy(sleepAt = null) } } }) { Icon(Icons.Default.Close, "مسح وقت النوم") }
    }
    Text("تأخرت نومتي عن اليوم القبلة؟")
    YesNo(log.late) { yes ->
        confirm(!yes && (log.lateAmount.isNotEmpty() || log.lateReason.isNotBlank())) {
            vm.write { editLog(day) { if (yes) it.copy(late = true) else it.copy(late = false, lateAmount = "", lateHours = false, lateReason = "") } }
        }
    }
    if (log.late == true) DelayFields(day, log, vm)
    if (log.late == false) Tick("ما تأخرت نومتي")
}

@Composable private fun DelayFields(day: Day, log: DayLog, vm: TrackerViewModel) {
    if (log.lateAmount.isEmpty()) Text("تفاصيل التأخير تحتاج إلى إدخال", color = MaterialTheme.colorScheme.error)
    Text("شكد تأخرت؟")
    Amount(log.lateAmount, log.lateHours, { v -> vm.write { editLog(day) { it.copy(lateAmount = v) } } },
        { h -> vm.write { editLog(day) { it.copy(lateHours = h) } } })
    Text("السبب:")
    Field(log.lateReason, { v -> vm.write { editLog(day) { it.copy(lateReason = v) } } })
}

@Composable private fun ScoreSection(day: Day, log: DayLog, items: List<Item>, tasks: List<Task>) {
    Title("التقييم اليومي")
    if (!day.hasData) { Text("لم يبدأ تدوين هذا اليوم بعد."); Text("—", fontSize = 32.sp); return }
    val r = scoreOf(day, log, items, tasks)
    Text("نسبة إنجاز المهام: ${r.percent}%")
    LinearProgressIndicator({ r.percent / 100f }, Modifier.fillMaxWidth().height(8.dp))
    Text("نقاط المهام: ${r.tasks}\nخصم الذنوب: ${r.sins}\nخصم الأخطاء: ${r.errors}\nخصم تأخير النوم: ${r.late}\nنقاط الإنجازات: ${r.wins}")
    Text("${r.total} / 100", style = MaterialTheme.typography.displaySmall)
}

@Composable fun DaySections(day: Day, s: UiState, vm: TrackerViewModel) {
    val log = s.logs[day.id] ?: DayLog(day.id)
    val items = s.items.filter { it.dayId == day.id }
    val tasks = s.tasks.filter { it.dayId == day.id }
    Title("المهام")
    TASKS[day.weekday - 1].forEach { name -> TaskRow(name, tasks.find { it.name == name }) { f -> vm.write { editTask(day, name, f) } } }
    Lines("الذنوب", SIN, day, items, log.noSins, "ما سويت ذنوب اليوم", vm)
    Lines("الأخطاء", ERR, day, items, log.noErrors, "ما سويت أخطاء اليوم", vm)
    TimeSection(day, log, items, vm)
    SleepSection(day, log, vm)
    Lines("الإنجازات", WIN, day, items, null, "", vm)
    ScoreSection(day, log, items, tasks)
}

@Composable fun Delays(s: UiState, vm: TrackerViewModel) {
    var editing by remember { mutableLongStateOf(0L) }
    val confirm = rememberConfirm()
    val rows = s.days.sortedByDescending { it.epochDay }.mapNotNull { d ->
        s.logs[d.id]?.takeIf { it.late == true && minutes(it.lateAmount, false) > 0 }?.let { d to it }
    }
    if (rows.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text("لا توجد تأخيرات نوم مسجلة حتى الآن.") }
    else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(rows, key = { it.first.id }) { (d, l) ->
            Card({ editing = d.id }, Modifier.fillMaxWidth()) {
                Text("التاريخ: ${fmt(LocalDate.ofEpochDay(d.epochDay))}\nاليوم: ${d.number}\nمدة التأخير: ${duration(minutes(l.lateAmount, l.lateHours))}\nالسبب: ${l.lateReason}", Modifier.padding(14.dp))
            }
        }
    }
    val day = s.days.find { it.id == editing }
    val log = s.logs[editing]
    if (day != null && log != null) AlertDialog(onDismissRequest = { editing = 0 },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { DelayFields(day, log, vm) } },
        confirmButton = { TextButton({ editing = 0 }) { Text("تم") } },
        dismissButton = { TextButton({ confirm(true) { vm.write { editLog(day) { it.copy(lateAmount = "", lateReason = "") } }; editing = 0 } }) { Text("حذف السجل") } })
}
