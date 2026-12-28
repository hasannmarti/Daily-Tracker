@file:OptIn(ExperimentalMaterial3Api::class)
package com.daily.tracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

private val ORDINAL = listOf("الأول","الثاني","الثالث","الرابع","الخامس","السادس","السابع","الثامن","التاسع")
private val WEEK = listOf("الاثنين","الثلاثاء","الأربعاء","الخميس","الجمعة","السبت","الأحد")
private fun monthName(n: Int) = "الشهر " + (ORDINAL.getOrNull(n - 1) ?: n.toString())
fun fmt(d: LocalDate) = "%d/%02d/%02d".format(java.util.Locale.US, d.year, d.monthValue, d.dayOfMonth)

@Composable fun SetupScreen(onStart: (LocalDate) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = LocalDate.of(2027, 1, 1).toEpochDay() * 86_400_000)
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("مرحباً بك في متتبعي اليومي", style = MaterialTheme.typography.headlineSmall)
        Text("متى تريد بدء برنامجك؟")
        DatePicker(picker, title = null)
        Button(enabled = picker.selectedDateMillis != null, onClick = { onStart(LocalDate.ofEpochDay(picker.selectedDateMillis!! / 86_400_000)) },
            modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("بدء البرنامج") }
    }
}

@Composable fun App(s: UiState, vm: TrackerViewModel) {
    val today by vm.today.collectAsStateWithLifecycle()
    val everyDay by vm.allDays.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableIntStateOf(0) } // day number, 0 = none
    val grid = rememberLazyGridState()
    val statsList = androidx.compose.foundation.lazy.rememberLazyListState()
    val filter = rememberSaveable { mutableLongStateOf(0L) }
    val tabs = listOf("الأيام" to Icons.Default.CalendarMonth, "الإحصائيات" to Icons.Default.BarChart, "تأخيرات النوم" to Icons.Default.Bedtime, "الإعدادات" to Icons.Default.Settings)
    BackHandler(open != 0 || tab != 0) { if (open != 0) open = 0 else tab = 0 }
    Scaffold(bottomBar = {
        NavigationBar { tabs.forEachIndexed { i, (label, icon) ->
            NavigationBarItem(selected = tab == i, onClick = { tab = i; open = 0 }, icon = { Icon(icon, null) }, label = { Text(label, fontSize = 12.sp) })
        } }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val day = everyDay.find { it.number == open }
            when {
                tab == 3 -> Settings(s, vm)
                tab == 2 -> Delays(s, vm)
                tab == 1 && day == null -> Stats(s, vm, statsList, filter) { open = it }
                day != null -> key(day.id) { DayPage(day, s, vm) { open = it } }
                else -> DaysGrid(s, today, grid) { open = it }
            }
        }
    }
}

@Composable private fun DaysGrid(s: UiState, today: Long, grid: LazyGridState, open: (Int) -> Unit) {
    val months = remember(s.days) { s.days.groupBy { it.monthId }.values.toList() }
    val now = s.days.find { it.epochDay == today }
    Column {
        if (now != null) Button({ open(now.number) }, Modifier.fillMaxWidth().padding(12.dp).height(60.dp), shape = RoundedCornerShape(14.dp)) {
            Text("اليوم ${now.number}", fontSize = 22.sp); Spacer(Modifier.width(12.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
        } else Text(if (s.start!!.toEpochDay() > today) "يبدأ برنامجك في ${fmt(s.start)}" else if (today <= (s.days.lastOrNull()?.epochDay ?: 0L)) "يوم اليوم غير ضمن الأيام النشطة" else "انتهت الأيام المتاحة", Modifier.padding(16.dp))
        LazyVerticalGrid(GridCells.Adaptive(56.dp), state = grid, contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            months.forEachIndexed { i, days ->
                item(key = "m${days[0].monthId}", span = { GridItemSpan(maxLineSpan) }) {
                    Column { if (i > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp), thickness = 2.dp)
                        Text(label(days[0].epochDay), style = MaterialTheme.typography.titleMedium) }
                }
                items(days, key = { it.id }) { DayCard(it, today) { open(it.number) } }
            }
        }
    }
}

@Composable private fun DayCard(day: Day, today: Long, onClick: () -> Unit) {
    val status = day.status(today)
    val color = when (status) {
        Status.DONE -> Color(0xFF2E7D55); Status.PARTIAL -> Color(0xFFF2C14E); Status.MISSED -> Color(0xFFB9484E)
        Status.TODAY -> MaterialTheme.colorScheme.primaryContainer; Status.FUTURE -> MaterialTheme.colorScheme.surfaceVariant
    }
    val text = when (status) { Status.DONE, Status.MISSED -> Color.White; Status.PARTIAL -> Color.Black; else -> MaterialTheme.colorScheme.onSurface }
    Surface(onClick, Modifier.height(60.dp), color = color, contentColor = text, shape = RoundedCornerShape(10.dp),
        border = if (day.epochDay == today) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("${day.dayInMonth}" + if (status == Status.PARTIAL) " !" else "", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("(${day.number})", fontSize = 13.sp)
        }
    }
}

@Composable private fun DayPage(day: Day, s: UiState, vm: TrackerViewModel, go: (Int) -> Unit) {
    val total = s.days.size; val all = s.days
    val prev = neighbor(s.days, day, false); val next = neighbor(s.days, day, true)
    val month = all.map { it.monthId }.distinct().indexOf(day.monthId) + 1
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton({ go(prev!!.number) }, enabled = prev != null) { Text("السابق") }
            IconButton({ go(0) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "الرجوع إلى الأيام") }
            TextButton({ go(next!!.number) }, enabled = next != null) { Text("التالي") }
        }
        Text("${label(day.epochDay)}، اليوم ${day.dayInMonth}", style = MaterialTheme.typography.headlineSmall)
        Text("اليوم ${day.number} من البرنامج")
        Text("${WEEK[day.weekday - 1]} – ${fmt(LocalDate.ofEpochDay(day.epochDay))}")
        DaySections(day, s, vm)
    }
}

@Composable private fun Settings(s: UiState, vm: TrackerViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Group("البرنامج") {
            Text("تاريخ البداية: ${fmt(s.start!!)}")
            Text("الأشهر النشطة: ${s.days.distinctBy { it.monthId }.size}")
            Text("الأيام النشطة: ${s.days.size}")
        }
        Group("المظهر") {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("الوضع الداكن", Modifier.weight(1f)); Switch(s.dark, { vm.setDark(it) }) }
            Text("حجم الخط")
            Row { listOf("عادي" to 1f, "كبير" to 1.15f, "أكبر" to 1.3f).forEach { (n, v) -> FilterChip(s.scale == v, { vm.setScale(v) }, { Text(n) }, Modifier.padding(end = 8.dp)) } }
        }
        Group("إدارة الأشهر والأيام") { ManageMonths(vm) }
        Group("البيانات") { BackupButtons(vm) }
        Group("عن التطبيق") { Text("المتتبع اليومي، الإصدار 4.0") }
    }
}

@Composable private fun Group(title: String, body: @Composable ColumnScope.() -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(title, style = MaterialTheme.typography.titleMedium); body() }
}
