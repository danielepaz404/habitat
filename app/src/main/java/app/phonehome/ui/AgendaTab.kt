package app.phonehome.ui

import android.Manifest
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.phonehome.data.AgendaEvent
import app.phonehome.data.Task
import app.phonehome.data.Tasks
import app.phonehome.data.Game
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import androidx.activity.compose.BackHandler
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phonehome.HomeModel
import java.time.Duration
import java.time.format.DateTimeFormatter

private val HM = DateTimeFormatter.ofPattern("HH:mm")

private fun minutes(m: Long): String = when {
    m < 60 -> "$m min"
    m % 60 == 0L -> "${m / 60} h"
    else -> "${m / 60} h ${m % 60} min"
}

/** One row of the agenda: a calendar event or one of his tasks. */
private sealed interface Item {
    val key: String
    val allDay: Boolean
    val startMin: Int
}

private data class EventItem(val e: AgendaEvent) : Item {
    override val key = "e:" + e.key.ifEmpty { e.title + e.start }
    override val allDay = e.allDay
    override val startMin = e.start.hour * 60 + e.start.minute
}

private data class TaskItem(val t: Task, val lateSince: String?) : Item {
    override val key = "t:" + t.id
    override val allDay = t.time == null
    override val startMin = Tasks.minutes(t.time) ?: 0
}

private fun Tasks.Urgency.color(): Color? = when (this) {
    Tasks.Urgency.Soon -> Palette.Behind
    Tasks.Urgency.Late -> Palette.Late
    else -> null
}

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)

fun shortDate(ymd: String, today: String): String = when (ymd) {
    today -> "Today"
    Game.addDays(today, 1) -> "Tomorrow"
    Game.addDays(today, -1) -> "Yesterday"
    else -> LocalDate.parse(ymd).format(DAY)
}

@Composable
fun AgendaTab(model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val context = LocalContext.current
    val now = LocalNow.current
    val state by model.repo.state.collectAsStateWithLifecycle()
    var granted by remember { mutableStateOf(model.agenda.hasPermission()) }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        denied = !ok
    }
    // Re-read when the calendar provider reports a change (a sync, an edit in the calendar app).
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(granted) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { version++ }
        }
        if (granted) context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    // Permission can also be granted from system settings while the launcher sits in the back.
    LaunchedEffect(now) { granted = model.agenda.hasPermission() }
    val date = now.toLocalDate()
    val today = Game.ymd(date)
    // Another day picked on the month grid: shown as if it were today, to look at only.
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    var picking by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.from(date)) }
    val shown = picked?.takeIf { it != date } ?: date
    val preview = shown != date
    val shownYmd = Game.ymd(shown)
    BackHandler(enabled = picking || preview) { if (picking) picking = false else picked = null }
    var loaded by remember(shown) { mutableStateOf(false) }
    val events by produceState(emptyList<AgendaEvent>(), shown, granted, version) {
        value = withContext(Dispatchers.IO) { model.agenda.eventsOn(shown) }
        loaded = true
    }
    val nowMin = now.hour * 60 + now.minute

    // Swiped-away events are hidden; tasks show on their day and stay, in red, until done.
    val items: List<Item> = events.filter { !Tasks.eventDone(state, it.key, shownYmd) }.map { EventItem(it) } +
        if (preview) Tasks.onDay(state, shownYmd, today).map { TaskItem(it, null) }
        else Tasks.dueOn(state, today).map { TaskItem(it, it.next?.takeIf { n -> n < today }) }
    // Tasks left from earlier days sit on top, oldest first, above a separator (decided
    // 20 Nov 2026: A, they stay in red until he swipes them).
    val late = items.filter { (it as? TaskItem)?.lateSince != null }
        .sortedWith(compareBy({ (it as TaskItem).lateSince }, { !it.allDay }, { it.startMin }))
    val todays = items - late.toSet()
    val allDay = todays.filter { it.allDay }.sortedBy { it is EventItem }
    val timed = todays.filter { !it.allDay }.sortedBy { it.startMin }
    val rows = late + allDay + timed

    // The dots on the month grid: the six weeks it shows, events and tasks alike.
    val grid = gridDays(month)
    val eventDays by produceState(emptySet<LocalDate>(), month, granted, version) {
        value = withContext(Dispatchers.IO) { model.agenda.daysWithEvents(grid.first(), grid.last()) }
    }
    val busy = eventDays + Tasks.days(state, Game.ymd(grid.first()), Game.ymd(grid.last()), today).map { LocalDate.parse(it) }

    // Open on what is happening now, once a day, not after every swipe.
    val list = rememberLazyListState()
    var scrolledFor by remember { mutableStateOf<LocalDate?>(null) }
    LaunchedEffect(shown) { if (preview) list.scrollToItem(0) }
    LaunchedEffect(loaded, date, preview) {
        if (!loaded || preview || scrolledFor == date) return@LaunchedEffect
        scrolledFor = date
        val first = rows.indexOfFirst { !it.allDay && Tasks.urgency(it.startMin, end(it), nowMin) != Tasks.Urgency.Late }
        if (first > late.size + allDay.size) list.scrollToItem(first - 1)
    }

    val undo = model.undo
    LaunchedEffect(undo) { if (undo != null) { delay(5000); if (model.undo === undo) model.undo = null } }
    // Leaving the tab ends the chance to undo, so a stale copy is never put back later.
    DisposableEffect(Unit) { onDispose { model.undo = null } }

    Glass(Modifier.fillMaxSize(), radius = 24.dp) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    // Tap the day to open the month grid. With tasks left from earlier days the
                    // card starts on the oldest one's day.
                    val dayText = if (preview) shortDate(shownYmd, today)
                        else (late.firstOrNull() as? TaskItem)?.lateSince?.let { shortDate(it, today) } ?: "Today"
                    Row(
                        Modifier.clip(rounded(12.dp)).clickable(role = Role.Button, onClickLabel = if (picking) "Close the calendar" else "Open the calendar") {
                            if (!picking) month = YearMonth.from(shown)
                            picking = !picking
                        }.heightIn(min = 36.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Label(dayText, color = if (preview || picking) theme.accentLight else Muted)
                    }
                    if (preview) {
                        Text(
                            "Back to today",
                            style = txt(12.sp, 600, theme.accentLight),
                            modifier = Modifier.clip(rounded(12.dp)).clickable(role = Role.Button) { picked = null; picking = false }
                                .heightIn(min = 36.dp).padding(horizontal = 4.dp, vertical = 9.dp),
                        )
                    } else Label(if (rows.size == 1) "1 thing" else "${rows.size} things", Modifier.padding(horizontal = 4.dp))
                }
                if (picking) {
                    DayPicker(
                        month = month,
                        today = date,
                        selected = shown,
                        busy = busy,
                        onMonth = { month = it },
                        onPick = { picked = it.takeIf { d -> d != date }; picking = false },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Hairline))
                }
                Spacer(Modifier.height(4.dp))
                if (!granted) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Show the phone's calendar here too. It only reads, it never changes events.",
                            style = txt(13.sp, 400, Muted),
                        )
                        ActionPill(if (denied) "Open app settings" else "Allow calendar access", filled = true) {
                            if (denied) {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } else ask.launch(Manifest.permission.READ_CALENDAR)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (rows.isEmpty() && (loaded || !granted)) {
                    Text(if (preview) "Nothing on this day." else "Nothing left for today.", style = txt(14.sp, 400, Muted), modifier = Modifier.padding(8.dp))
                }
                LazyColumn(state = list, contentPadding = PaddingValues(bottom = 76.dp)) {
                    items(rows, key = { it.key }) { item ->
                        val divider = item === timed.firstOrNull() && allDay.isNotEmpty()
                        val todayStarts = late.isNotEmpty() && item === (allDay.firstOrNull() ?: timed.firstOrNull())
                        Column {
                            if (late.isNotEmpty() && item === late.first()) Label("Earlier", Modifier.padding(start = 4.dp, top = 2.dp, bottom = 4.dp), color = Palette.Late)
                            if (todayStarts) {
                                // Splits what is left from earlier days from today's own things.
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Label("Today", Modifier.padding(start = 4.dp, end = 10.dp))
                                    Box(Modifier.weight(1f).height(1.dp).background(Hairline))
                                }
                            }
                            if (divider) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(Hairline))
                            // Other days are to look at: no swipes, no colours, no "now"; a task still opens on tap.
                            if (preview) when (item) {
                                is EventItem -> if (item.allDay) AllDayRow(item.e.title, item.e.location, Tasks.Urgency.None) else EventRow(item.e, null, Tasks.Urgency.None)
                                is TaskItem -> if (item.allDay) {
                                    AllDayRow(item.t.title, repeatLabel(item.t), Tasks.Urgency.None, task = true) { model.taskSheet = item.t.id }
                                } else TaskRow(item.t, false, Tasks.Urgency.None, Int.MAX_VALUE) { model.taskSheet = item.t.id }
                            } else SwipeRow(
                                canMove = item is TaskItem,
                                onDone = {
                                    when (item) {
                                        is TaskItem -> model.taskDone(item.t.id)
                                        is EventItem -> model.eventDone(item.e.key)
                                    }
                                },
                                onMove = { if (item is TaskItem) model.taskTomorrow(item.t.id) },
                            ) {
                                val urgency = Tasks.urgency(if (item.allDay) null else item.startMin, end(item), nowMin, (item as? TaskItem)?.lateSince != null)
                                when (item) {
                                    is EventItem -> if (item.allDay) AllDayRow(item.e.title, item.e.location, urgency) else EventRow(item.e, now.toLocalTime(), urgency)
                                    is TaskItem -> if (item.allDay) {
                                        AllDayRow(item.t.title, repeatLabel(item.t), urgency, task = true) { model.taskSheet = item.t.id }
                                    } else TaskRow(item.t, item.lateSince != null, urgency, nowMin) { model.taskSheet = item.t.id }
                                }
                            }
                        }
                    }
                }
            }
            // Undo for the last swipe, bottom left; new task, bottom right.
            undo?.let { (label, back) ->
                Row(
                    Modifier.align(Alignment.BottomStart).padding(14.dp).clip(rounded(22.dp)).background(Palette.SlateDeep.copy(alpha = 0.92f))
                        .border(1.dp, Hairline, rounded(22.dp)).padding(start = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = txt(12.sp, 500))
                    Text(
                        "Undo",
                        style = txt(12.sp, 700, theme.accentLight),
                        modifier = Modifier.clickable(role = Role.Button) { back(); model.undo = null }.heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 13.dp),
                    )
                }
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(14.dp).size(52.dp).clip(circle()).background(theme.accentBrush)
                    .clickable(role = Role.Button, onClickLabel = "New task") { model.taskSheet = "" }
                    .semantics { contentDescription = "New task" },
                contentAlignment = Alignment.Center,
            ) { Text("+", style = txt(26.sp, 400, Palette.OnAccent)) }
        }
    }
}

private fun end(item: Item): Int? = when (item) {
    is EventItem -> if (item.e.end == LocalTime.MAX) 24 * 60 else item.e.end.hour * 60 + item.e.end.minute
    is TaskItem -> null
}

fun repeatLabel(t: Task): String {
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    return when (t.repeat) {
        Tasks.WEEKDAYS -> if (t.weekdays.size == 7) "Every day" else "Every " + t.weekdays.sorted().joinToString(", ") { days[it - 1] }
        Tasks.EVERY -> if (t.every == 1) "Every day" else "Every ${t.every} days"
        Tasks.MONTHLY -> "Day ${t.monthDay} of each month"
        Tasks.YEARLY -> t.yearDay.split("-").let { p -> runCatching { "Every year, ${p[1].toInt()} ${months[p[0].toInt() - 1]}" }.getOrDefault("Every year") }
        else -> ""
    }
}

/** Swipe left: done. Swipe right (tasks only): the next day, same time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(canMove: Boolean, onDone: () -> Unit, onMove: () -> Unit, content: @Composable () -> Unit) {
    val theme = LocalLauncherTheme.current
    // Plain remember, not the saveable default: the list keeps saved state by key, so a row
    // brought back by Undo would return already swiped and be marked done again.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val state = remember { androidx.compose.material3.SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, density, positionalThreshold = { it * 0.35f }) }
    // Acted on once it settles, not while dragging past the threshold.
    LaunchedEffect(state.currentValue) {
        when (state.currentValue) {
            SwipeToDismissBoxValue.EndToStart -> onDone()
            SwipeToDismissBoxValue.StartToEnd -> onMove()
            else -> {}
        }
    }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = canMove,
        modifier = Modifier.semantics {
            customActions = listOfNotNull(
                CustomAccessibilityAction("Mark done") { onDone(); true },
                if (canMove) CustomAccessibilityAction("Move to tomorrow") { onMove(); true } else null,
            )
        },
        backgroundContent = {
            val dir = state.dismissDirection
            if (dir == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val done = dir == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize().padding(vertical = 2.dp).clip(rounded(14.dp))
                    .background(if (done) theme.accent.copy(alpha = 0.30f) else Palette.Wash.copy(alpha = 0.10f))
                    .padding(horizontal = 16.dp),
                contentAlignment = if (done) Alignment.CenterEnd else Alignment.CenterStart,
            ) { Text(if (done) "Done" else "Tomorrow", style = txt(13.sp, 600)) }
        },
    ) {
        content()
    }
}

/** The tint for a row: yellow when close or now, red when past. */
@Composable
private fun Modifier.urgencyTint(u: Tasks.Urgency): Modifier {
    val c = u.color() ?: return this
    return this.clip(rounded(14.dp)).background(c.copy(alpha = 0.13f)).border(1.dp, c.copy(alpha = 0.45f), rounded(14.dp))
}

@Composable
private fun AllDayRow(title: String, sub: String, u: Tasks.Urgency, task: Boolean = false, onTap: (() -> Unit)? = null) {
    val c = u.color()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).urgencyTint(u)
            .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)
            .heightIn(min = 44.dp).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.width(62.dp).padding(top = 2.dp)) {
            Text("All day", style = txt(12.sp, 500, c ?: Muted))
            if (task) Text("task", style = txt(10.sp, 500, Faint))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = txt(15.sp, 500), maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, style = txt(12.sp, 400, Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TaskRow(t: Task, late: Boolean, u: Tasks.Urgency, nowMin: Int, onTap: () -> Unit) {
    val theme = LocalLauncherTheme.current
    val c = u.color()
    val at = Tasks.minutes(t.time) ?: 0
    Row(
        Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(vertical = 2.dp)
            .urgencyTint(u).clickable(onClick = onTap).heightIn(min = 56.dp).padding(horizontal = 4.dp),
    ) {
        Column(Modifier.width(48.dp).padding(vertical = 10.dp)) {
            Text(t.time?.let { Clock.show(it) } ?: "", style = txt(13.sp, 500, c ?: Palette.Text.copy(alpha = 0.85f)))
            Text("task", style = txt(10.sp, 500, Faint))
        }
        Box(Modifier.width(18.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(Hairline))
            // Tasks get a square mark, events a round one.
            Box(Modifier.padding(top = 16.dp).size(7.dp).clip(RoundedCornerShape(2.dp)).border(1.5.dp, c ?: theme.accentLight, RoundedCornerShape(2.dp)))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(t.title, style = txt(15.sp, 500), maxLines = 3, overflow = TextOverflow.Ellipsis)
            val sub = repeatLabel(t)
            if (sub.isNotEmpty()) Text(sub, style = txt(12.sp, 400, Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!late && at > nowMin) {
                Spacer(Modifier.height(2.dp))
                Text("in ${minutes((at - nowMin).toLong())}", style = txt(11.sp, 500, c ?: theme.accentLight))
            }
        }
    }
}

@Composable
private fun EventRow(e: AgendaEvent, t: LocalTime?, u: Tasks.Urgency) {
    val theme = LocalLauncherTheme.current
    val c = u.color()
    val nowIn = t != null && t >= e.start && t < e.end
    if (nowIn && t != null) {
        val total = Duration.between(e.start, e.end).toMinutes().coerceAtLeast(1)
        val left = Duration.between(t, e.end).toMinutes().coerceAtLeast(0)
        val tint = c ?: theme.accent
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(rounded(16.dp))
                .background(Brush.horizontalGradient(listOf(theme.card.copy(alpha = 0.30f), tint.copy(alpha = 0.16f))))
                .border(1.dp, tint.copy(alpha = 0.45f), rounded(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(rounded(8.dp)).background(tint).padding(horizontal = 7.dp, vertical = 2.dp)) {
                    Text("NOW", style = txt(10.sp, 700, Color(0xFF1C2029), 0.8.sp))
                }
                Spacer(Modifier.weight(1f))
                Text("${minutes(left)} left", style = txt(12.sp, 500, tint))
            }
            Spacer(Modifier.height(8.dp))
            Text(e.title, style = txt(17.sp, 600), maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (e.location.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(e.location, style = txt(12.sp, 400, Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (e.end == LocalTime.MAX) "until tomorrow" else "until ${Clock.show(e.end)}", style = txt(11.sp, 400, Muted))
                Spacer(Modifier.width(10.dp))
                Bar(1f - left / total.toFloat(), Modifier.weight(1f).height(3.dp))
            }
        }
        return
    }
    // Room for the whole event: titles wrap to three lines, with the end time and the place under them.
    Row(
        Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(vertical = 2.dp)
            .urgencyTint(u).heightIn(min = 56.dp).padding(horizontal = 4.dp),
    ) {
        Column(Modifier.width(48.dp).padding(vertical = 10.dp)) {
            Text(Clock.show(e.start), style = txt(13.sp, 500, c ?: Palette.Text.copy(alpha = 0.85f)))
            Text(if (e.end == LocalTime.MAX) (if (Clock.h24) "24:00" else "12:00 am") else Clock.show(e.end), style = txt(11.sp, 400, Faint))
        }
        Box(Modifier.width(18.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(Hairline))
            Box(Modifier.padding(top = 16.dp).size(6.dp).clip(circle()).background(c ?: theme.second))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(e.title, style = txt(15.sp, 500), maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (e.location.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(e.location, style = txt(12.sp, 400, Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (t != null && e.start > t) {
                val inMin = Duration.between(t, e.start).toMinutes()
                Spacer(Modifier.height(2.dp))
                Text("in ${minutes(inMin)}", style = txt(11.sp, 500, c ?: theme.accentLight))
            }
        }
    }
}
