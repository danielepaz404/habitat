package app.phonehome.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phonehome.HomeModel
import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Task
import app.phonehome.data.Tasks
import java.time.LocalDate

/* The sheet that adds or edits an agenda task, and the list of every task (20 Nov 2026). */

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

@Composable
private fun Segmented(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val theme = LocalLauncherTheme.current
    Row(Modifier.fillMaxWidth().clip(rounded(22.dp)).background(Palette.Wash.copy(alpha = 0.05f)).padding(3.dp)) {
        labels.forEachIndexed { i, label ->
            val on = selected == i
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(rounded(20.dp))
                    .then(if (on) Modifier.background(theme.accent.copy(alpha = 0.22f)).border(1.dp, theme.accent.copy(alpha = 0.45f), rounded(20.dp)) else Modifier)
                    .selectable(on, role = Role.RadioButton) { onPick(i) },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = txt(12.5.sp, if (on) 600 else 500, if (on) Palette.Text else Muted), textAlign = TextAlign.Center) }
        }
    }
}

/** A row that opens a picker: the label on the left, the value as a pill on the right. */
@Composable
private fun PickRow(label: String, value: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = txt(14.sp, 400), modifier = Modifier.weight(1f))
        ActionPill(value, filled = false, onClick = onClick)
    }
}

private fun pickDate(context: android.content.Context, current: String, onPick: (String) -> Unit) {
    val d = LocalDate.parse(current)
    DatePickerDialog(context, android.R.style.Theme_Material_Dialog, { _, y, m, day ->
        onPick(LocalDate.of(y, m + 1, day).toString())
    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
}

private fun pickTime(context: android.content.Context, current: String?, onPick: (String) -> Unit) {
    val m = Tasks.minutes(current) ?: (9 * 60)
    TimePickerDialog(context, android.R.style.Theme_Material_Dialog, { _, h, min ->
        onPick("%02d:%02d".format(h, min))
    }, m / 60, m % 60, android.text.format.DateFormat.is24HourFormat(context)).show()
}

@Composable
fun TaskSheet(existing: Task?, model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val context = LocalContext.current
    val today = Game.ymd(LocalNow.current.toLocalDate())
    val start = existing ?: Task(id = "", title = "", date = today, weekdays = listOf(LocalDate.parse(today).dayOfWeek.value),
        monthDay = LocalDate.parse(today).dayOfMonth, yearDay = today.substring(5))
    var t by remember(existing?.id) { mutableStateOf(start) }
    var confirmDelete by remember(existing?.id) { mutableStateOf(false) }
    val kinds = listOf(Tasks.WEEKDAYS, Tasks.EVERY, Tasks.MONTHLY, Tasks.YEARLY)
    val close = { model.taskSheet = null }
    Sheet(close) {
        Text(if (existing == null) "New task" else "Task", style = txt(20.sp, 500))
        val shape = rounded(16.dp)
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, shape).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (t.title.isEmpty()) Text("For example Take out the trash", style = txt(14.sp, 400, Faint))
            BasicTextField(
                value = t.title,
                onValueChange = { t = t.copy(title = it.take(60)) },
                singleLine = true,
                textStyle = txt(15.sp, 500),
                cursorBrush = SolidColor(theme.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Task name" },
            )
        }

        Segmented(listOf("One time", "Repeats"), if (t.repeat == Tasks.ONCE) 0 else 1) { i ->
            t = t.copy(repeat = if (i == 0) Tasks.ONCE else if (t.repeat == Tasks.ONCE) Tasks.WEEKDAYS else t.repeat)
        }
        if (t.repeat == Tasks.ONCE) {
            PickRow("Day", shortDate(t.date, today)) { pickDate(context, t.date) { t = t.copy(date = it) } }
        } else {
            Segmented(listOf("Weekdays", "N days", "Monthly", "Yearly"), kinds.indexOf(t.repeat)) { i ->
                t = t.copy(repeat = kinds[i], date = if (kinds[i] == Tasks.EVERY) t.date else today)
            }
            when (t.repeat) {
                Tasks.WEEKDAYS -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                        val iso = i + 1
                        val on = iso in t.weekdays
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(circle())
                                .then(if (on) Modifier.background(theme.accentBrush) else Modifier.border(1.2.dp, Faint, circle()))
                                .selectable(on, role = Role.Checkbox) { t = t.copy(weekdays = if (on) t.weekdays - iso else (t.weekdays + iso).sorted()) }
                                .semantics { contentDescription = names[i] },
                            contentAlignment = Alignment.Center,
                        ) { Text(d, style = txt(13.sp, 600, if (on) Palette.OnAccent else Palette.Text)) }
                    }
                }
                Tasks.EVERY -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Every", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                        Stepper("-", "One day less", t.every > 1) { t = t.copy(every = t.every - 1) }
                        Text(if (t.every == 1) "day" else "${t.every} days", style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
                        Stepper("+", "One day more", t.every < 365) { t = t.copy(every = t.every + 1) }
                    }
                    PickRow("Starting", shortDate(t.date, today)) { pickDate(context, t.date) { t = t.copy(date = it) } }
                }
                Tasks.MONTHLY -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Day of the month", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                        Stepper("-", "One day earlier", t.monthDay > 1) { t = t.copy(monthDay = t.monthDay - 1) }
                        Text("${t.monthDay}", style = txt(16.sp, 500), modifier = Modifier.width(60.dp), textAlign = TextAlign.Center)
                        Stepper("+", "One day later", t.monthDay < 31) { t = t.copy(monthDay = t.monthDay + 1) }
                    }
                    if (t.monthDay > 28) Text("Months without day ${t.monthDay} use their last day.", style = txt(12.sp, 400, Faint))
                }
                Tasks.YEARLY -> {
                    val (m, d) = t.yearDay.split("-").map { it.toInt() }
                    PickRow("Every year on", "$d ${MONTHS[m - 1]}") {
                        val y = LocalDate.parse(today).year
                        pickDate(context, runCatching { LocalDate.of(y, m, d).toString() }.getOrDefault(today)) { t = t.copy(yearDay = it.substring(5)) }
                    }
                }
            }
        }

        Segmented(listOf("All day", "At a time"), if (t.time == null) 0 else 1) { i ->
            if (i == 0) t = t.copy(time = null)
            else if (t.time == null) pickTime(context, null) { t = t.copy(time = it) }
        }
        t.time?.let { tm -> PickRow("Time", Clock.show(tm)) { pickTime(context, tm) { t = t.copy(time = it) } } }
        Text(
            "On the agenda: swipe left when done, swipe right to move it to the next day.",
            style = txt(12.sp, 400, Faint),
        )

        val valid = t.title.isNotBlank() && (t.repeat != Tasks.WEEKDAYS || t.weekdays.isNotEmpty())
        ActionPill(if (existing == null) "Add task" else "Save", filled = true, enabled = valid) {
            val clean = t.copy(title = t.title.trim())
            if (existing == null) model.addTask(clean) else model.editTask(clean)
            close()
        }
        if (existing != null) {
            if (!confirmDelete) {
                ActionPill("Delete task", filled = false) { confirmDelete = true }
            } else {
                Glass(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Delete ${existing.title}? It leaves the agenda for good.", style = txt(13.sp, 400))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionPill("Keep it", filled = false) { confirmDelete = false }
                            ActionPill("Delete", filled = true) { model.deleteTask(existing.id); close() }
                        }
                    }
                }
            }
        }
    }
}

/** Every task, by its next date. Tap one to edit it. */
@Composable
fun AllTasksSheet(s: AppState, model: HomeModel) {
    val today = Game.ymd(LocalNow.current.toLocalDate())
    val open = s.tasks.filter { it.next != null }.sortedWith(compareBy({ it.next }, { it.time ?: "" }))
    val finished = s.tasks.filter { it.next == null }.sortedByDescending { it.doneAt }
    Sheet({ model.showAllTasks = false }) {
        Text("Tasks", style = txt(20.sp, 500))
        if (s.tasks.isEmpty()) Text("No tasks yet. Add one with the + button on the agenda.", style = txt(13.sp, 400, Muted))
        open.forEach { t -> TaskLine(t, shortDate(t.next!!, today) + (t.time?.let { ", ${Clock.show(it)}" } ?: ""), t.next < today) { model.showAllTasks = false; model.taskSheet = t.id } }
        if (finished.isNotEmpty()) {
            Spacer(Modifier.heightIn(min = 4.dp))
            Label("Done")
            finished.take(10).forEach { t -> TaskLine(t, t.doneAt?.let { "Done ${shortDate(it, today).lowercase()}" } ?: "Done", false) { model.showAllTasks = false; model.taskSheet = t.id } }
        }
    }
}

@Composable
private fun TaskLine(t: Task, whenText: String, late: Boolean, onTap: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(rounded(14.dp)).clickable(role = Role.Button, onClick = onTap).heightIn(min = 52.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(t.title, style = txt(15.sp, 500), maxLines = 2, overflow = TextOverflow.Ellipsis)
            repeatLabel(t).takeIf { it.isNotEmpty() }?.let { Text(it, style = txt(12.sp, 400, Muted)) }
        }
        Spacer(Modifier.width(10.dp))
        Text(whenText, style = txt(12.sp, 500, if (late) Palette.Late else Muted))
    }
}
