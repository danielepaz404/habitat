package app.phonehome.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import app.phonehome.data.Habit
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.phonehome.HomeModel
import app.phonehome.Tab
import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Seed
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(model: HomeModel) {
    val theme = Themes.byId(model.themeId)
    val state by model.repo.state.collectAsStateWithLifecycle()
    val now = rememberNow()
    CompositionLocalProvider(LocalLauncherTheme provides theme, LocalNow provides now) {
        Box(Modifier.fillMaxSize().glowBackground(theme)) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // While an app is dragged, the whole top block becomes one big trash card of
                // the same size, so nothing below moves.
                Box {
                    Column(
                        Modifier.alpha(if (model.dragging != null || model.draggingFolder != null) 0f else 1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Hero(model, onLongPress = { model.showSettings = true })
                        HabitsCard(state, model)
                        TabBar(model, quests = model.questsOn && questsNeedAttention(state))
                    }
                    if (model.dragging != null || model.draggingFolder != null) {
                        TrashCard(model.appDrag, folder = model.draggingFolder != null, Modifier.matchParentSize())
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (model.tab) {
                        Tab.Agenda -> AgendaTab(model)
                        Tab.Quests -> if (model.questsOn) QuestsTab(state, model) else AgendaTab(model)
                        Tab.Apps -> AppsTab(model)
                    }
                }
            }
            model.habitSheet?.let { id -> state.habits.firstOrNull { it.id == id }?.let { HabitSheet(it, state, model) } }
            if (model.addingHabit) AddHabitSheet(model)
            if (model.showAllTasks) AllTasksSheet(state, model)
            model.taskSheet?.let { id -> if (id.isEmpty()) TaskSheet(null, model) else state.tasks.firstOrNull { it.id == id }?.let { TaskSheet(it, model) } }
            model.folderIconFor?.let { FolderIconSheet(it, model) }
            model.costFor?.let { id -> state.quests.firstOrNull { it.id == id }?.let { CostSheet(it, model) } }
            model.questSheet?.let { id -> if (id.isEmpty()) QuestSheet(null, state, model) else state.quests.firstOrNull { it.id == id }?.let { QuestSheet(it, state, model) } }
            if (model.showSettings) SettingsScreen(model)
            // The morning question: on the first look at a new habit day, one last chance to
            // tick what was left unfinished the day before.
            val habitDay = Game.habitDay(now, state.config)
            LaunchedEffect(habitDay) { model.checkYesterday(habitDay) }
            model.asking.firstOrNull()?.let { id -> state.habits.firstOrNull { it.id == id }?.let { YesterdaySheet(it, state, model) } }
        }
    }
}

private fun questsNeedAttention(s: AppState) =
    Game.queue(s).any { Game.canUnlock(s, it) || Game.canStart(s, it) }

/** The current time for the whole home screen. */
val LocalNow = staticCompositionLocalOf<LocalDateTime> { LocalDateTime.now() }

/**
 * Refreshed by the system minute tick, by clock, date and time zone changes, and on every
 * resume. A coroutine delay alone pauses in deep sleep, which left the clock and the day
 * stale after waking the phone or crossing midnight.
 */
@Composable
fun rememberNow(): LocalDateTime {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    DisposableEffect(context, owner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { now = LocalDateTime.now() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) now = LocalDateTime.now() }
        owner.lifecycle.addObserver(observer)
        onDispose {
            context.unregisterReceiver(receiver)
            owner.lifecycle.removeObserver(observer)
        }
    }
    return now
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Hero(model: HomeModel, onLongPress: () -> Unit) {
    val theme = LocalLauncherTheme.current
    val now = LocalNow.current
    val w by model.weather.weather.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var located by remember { mutableStateOf(model.weather.hasLocationPermission()) }
    var locationDenied by remember { mutableStateOf(false) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        located = ok
        locationDenied = !ok
        if (ok) model.weather.refreshIfStale(force = true)
    }
    // Runs on every minute tick and on resume; the repository only fetches when stale or moved.
    LaunchedEffect(now) {
        located = model.weather.hasLocationPermission()
        model.weather.refreshIfStale()
    }
    val apps by model.apps.apps.collectAsStateWithLifecycle()
    val weatherApp = model.currentWeatherApp(apps)
    val fahrenheit = model.fahrenheit()
    // 12 or 24 hour, as the phone is set (his is 24 hour). Read again on every minute tick.
    val h24 = remember(now) { android.text.format.DateFormat.is24HourFormat(context).also { Clock.h24 = it } }
    // Tap opens his weather app (chosen in Settings). The location line asks for the location.
    val onWeatherTap = {
        if (weatherApp != null) model.apps.launch(weatherApp) else model.weather.refreshIfStale(force = true)
    }
    val onLocationTap = {
        when {
            located -> model.weather.refreshIfStale(force = true)
            locationDenied -> context.startActivity(
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            else -> askLocation.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    Glass(
        Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = onLongPress, onLongClickLabel = "Open settings"),
        radius = 28.dp,
        brush = theme.heroBrush(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // Tap the time for the alarms, the date for the calendar. Holding either still
                // opens Settings.
                // Always one line: the largest size up to 62 sp at which the widest times
                // ("00:00", "08:08") fit, so it never wraps and does not jump between minutes.
                val clockMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
                BoxWithConstraints {
                    // In 12 hour time the small am or pm needs room beside the digits.
                    val suffix = with(androidx.compose.ui.platform.LocalDensity.current) { if (h24) 0 else 30.dp.roundToPx() }
                    val maxW = constraints.maxWidth - suffix
                    val clockSize = remember(maxW, theme.id) {
                        var sz = 62f
                        while (sz > 36f && listOf("00:00", "08:08", "20:20").any {
                                clockMeasurer.measure(it, txt(sz.sp, 300, spacing = theme.clockSpacing), maxLines = 1, softWrap = false).size.width > maxW
                            }) sz -= 2f
                        sz
                    }
                    Row(
                        Modifier.clip(rounded(16.dp)).combinedClickable(
                            onClickLabel = "Open alarms", onLongClickLabel = "Open settings",
                            onClick = { openAlarms(context) }, onLongClick = onLongPress,
                        ),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            now.format(DateTimeFormatter.ofPattern(if (h24) "HH:mm" else "h:mm")),
                            style = txt(clockSize.sp, 300, spacing = theme.clockSpacing),
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (!h24) Text(
                            now.format(DateTimeFormatter.ofPattern("a", Locale.ENGLISH)).lowercase(),
                            style = txt(14.sp, 500, Muted),
                            modifier = Modifier.padding(start = 4.dp, bottom = (clockSize * 0.18f).dp),
                        )
                    }
                }
                // One line always: the full weekday when it fits, "Wed, 30 September" when it
                // does not (Montserrat on his 361 dp phone). Measured before drawing.
                val dateStyle = txt(14.sp, 400, Palette.Text.copy(alpha = 0.85f))
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                BoxWithConstraints {
                    // The longest form that fits: wide fonts (Matrix's monospace) get "Sun, 29 Nov".
                    val shown = listOf("EEEE, d MMMM", "EEE, d MMMM", "EEE, d MMM")
                        .map { now.format(DateTimeFormatter.ofPattern(it, Locale.ENGLISH)) }
                        .firstOrNull { measurer.measure(it, dateStyle, maxLines = 1, softWrap = false).size.width <= constraints.maxWidth }
                        ?: now.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
                    Text(
                        shown,
                        style = dateStyle,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.clip(rounded(8.dp)).combinedClickable(
                            onClickLabel = "Open calendar", onLongClickLabel = "Open settings",
                            onClick = { openCalendar(context) }, onLongClick = onLongPress,
                        ).padding(vertical = 4.dp),
                    )
                }
            }
            Box(Modifier.width(1.dp).height(64.dp).background(Hairline))
            Column(
                Modifier
                    .padding(start = 8.dp)
                    .clip(rounded(16.dp))
                    .clickable(onClickLabel = weatherApp?.let { "Open ${it.label}" } ?: "Refresh weather") { onWeatherTap() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.End,
            ) {
                val weather = w
                if (weather != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(LineIcons.sky(weather.kind, weather.isDay), weather.condition, Modifier.size(26.dp), tint = Palette.Text.copy(alpha = 0.9f))
                        Spacer(Modifier.width(6.dp))
                        Text("${app.phonehome.data.OpenMeteo.shown(weather.tempC, fahrenheit)}°", style = txt(30.sp, 300))
                    }
                    Text(weather.condition, style = txt(13.sp, 500))
                    Text(
                        "${app.phonehome.data.OpenMeteo.shown(weather.minC, fahrenheit)}° to ${app.phonehome.data.OpenMeteo.shown(weather.maxC, fahrenheit)}°, ${weather.city}",
                        style = txt(11.sp, 400, Muted),
                    )
                    if (!located) Text(
                        "Tap to use your location",
                        style = txt(10.sp, 500, theme.accentLight),
                        modifier = Modifier.clickable(onClickLabel = "Use this phone's location for the weather") { onLocationTap() }.padding(vertical = 4.dp),
                    )
                } else if (!located) {
                    Icon(LineIcons.sky(app.phonehome.data.Sky.PartlyCloudy, true), null, Modifier.size(26.dp), tint = Palette.Text.copy(alpha = 0.9f))
                    Text("Weather", style = txt(13.sp, 500))
                    Text(
                        "Tap to use your location",
                        style = txt(10.sp, 500, theme.accentLight),
                        modifier = Modifier.clickable(onClickLabel = "Use this phone's location for the weather") { onLocationTap() }.padding(vertical = 4.dp),
                    )
                } else {
                    Text("Weather", style = txt(13.sp, 500, Muted))
                    Text("Loading", style = txt(11.sp, 400, Faint))
                }
            }
        }
    }
}

/**
 * The clock app. On his OnePlus "show alarms" lands on a blank compatibility stub
 * (AlarmClockCTS), so ask which app handles alarms and open that app normally.
 */
private fun openAlarms(context: Context) {
    val pm = context.packageManager
    val show = Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
    val pkg = pm.queryIntentActivities(show, 0).firstOrNull()?.activityInfo?.packageName
    val launch = pkg?.let { pm.getLaunchIntentForPackage(it) }
    runCatching {
        context.startActivity((launch ?: show).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * The phone's calendar app. Asking for "the calendar app" is what works on his OnePlus: no
 * calendar there answers the open-at-a-date link, so that showed a chooser with Messages.
 */
private fun openCalendar(context: Context) {
    runCatching {
        context.startActivity(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/**
 * One card, one round button per active habit. Quick press runs the habit's quick action,
 * hold opens its window (decided 16 Nov 2026).
 */
@Composable
private fun HabitsCard(state: AppState, model: HomeModel) {
    val today = Game.habitDay(LocalNow.current, state.config)
    val habits = Game.visible(state)
    Glass(Modifier.fillMaxWidth().height(70.dp), radius = 22.dp) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val n = habits.size.coerceAtLeast(1)
            val pad = 12.dp
            // Spread the buttons across the card; past about seven habits the row scrolls.
            val gap = ((maxWidth - pad * 2 - 44.dp * n) / (n - 1).coerceAtLeast(1)).coerceIn(8.dp, 40.dp)
            val inner = maxWidth - pad * 2
            Row(
                Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(horizontal = pad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                if (habits.isEmpty()) Text(
                    "No habits yet. Tap to add one. Hold the clock for Settings.",
                    style = txt(13.sp, 400, Muted),
                    // Wraps inside the card instead of running along the scrolling row.
                    modifier = Modifier.width(inner).clip(rounded(12.dp)).clickable(role = Role.Button) { model.addingHabit = true }.padding(8.dp),
                )
                habits.forEach { h ->
                    HabitButton(h, state, today, onTap = { model.quick(h.id) }, onHold = { model.habitSheet = h.id })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitButton(h: Habit, state: AppState, today: String, onTap: () -> Unit, onHold: () -> Unit) {
    val theme = LocalLauncherTheme.current
    val haptics = LocalHapticFeedback.current
    val day = state.days[today]
    val done = Game.hit(h, day)
    val due = Game.scheduled(h) && Game.isDue(h, state.days, today)
    val target = Game.targetOn(h, day).coerceAtLeast(1)
    val have = if (h.kind == "amount") Game.amountOf(h, day) else Game.countOf(h, day)
    val showRing = !done && (h.kind == "amount" || target > 1) && have > 0
    val week = if (h.days.isEmpty() && h.perWeek != null) "${Game.hitsThisWeek(h, state.days, today)}/${h.perWeek}" else null
    val label = buildString {
        append(h.title).append(", ")
        append(if (h.kind == "amount") "$have of $target ml" else if (target > 1) "$have of $target today" else if (done) "done" else "not done")
        if (due) append(", due today")
        if (week != null) append(", $week this week")
    }
    val tapLabel = if (h.kind == "amount") "Add ${h.quick} ml" else if (done) "Undo" else "Mark done"
    val now = LocalNow.current.toLocalTime()
    val pace = Game.pace(h, day, now.hour * 60 + now.minute, state.config)
    val paceColor = when (pace) { Game.Pace.Behind -> Palette.Behind; Game.Pace.Late -> Palette.Late; else -> null }
    val paceLabel = when (pace) { Game.Pace.Behind -> ", behind pace"; Game.Pace.Late -> ", late"; else -> "" }
    Box(
        Modifier.size(44.dp).drawBehind {
            // A soft halo around the button when the habit falls behind its pace.
            if (paceColor != null) {
                val r = size.minDimension * 0.85f
                drawCircle(
                    Brush.radialGradient(listOf(paceColor.copy(alpha = 0.55f), paceColor.copy(alpha = 0.18f), Color.Transparent), center, r),
                    r, center,
                )
            }
        },
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(circle())
                .then(
                    when {
                        done -> Modifier.background(theme.accentBrush)
                        paceColor != null -> Modifier.background(Palette.Ink.copy(alpha = 0.6f)).border(2.dp, paceColor, circle())
                        due -> Modifier.border(2.dp, theme.accent, circle())
                        showRing -> Modifier
                        else -> Modifier.border(1.4.dp, Palette.Text.copy(alpha = 0.32f), circle())
                    }
                )
                .combinedClickable(
                    onClickLabel = tapLabel,
                    onLongClickLabel = "Open ${h.title} options",
                    onClick = onTap,
                    onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onHold() },
                )
                .semantics { contentDescription = label + paceLabel },
            contentAlignment = Alignment.Center,
        ) {
            if (showRing) Ring(have / target.toFloat(), Modifier.size(44.dp), stroke = 3.dp)
            Icon(
                LineIcons.habit(h.icon), null, Modifier.size(21.dp),
                tint = when { done -> Palette.OnAccent; paceColor != null -> paceColor; due -> theme.accentLight; else -> Palette.Text.copy(alpha = 0.8f) },
            )
        }
        if (done) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp).size(16.dp).clip(circle()).background(Palette.Ink).border(1.dp, theme.accentLight, circle()),
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Check, null, Modifier.size(9.dp), tint = theme.accentLight) }
        }
        val badge = week ?: if (!done && target > 1 && h.kind != "amount") "$have/$target" else null
        if (badge != null) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-8).dp).clip(rounded(8.dp)).background(Palette.Ink).border(1.dp, Hairline, rounded(8.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
            ) { Text(badge, style = txt(9.sp, 600, if (due) theme.accentLight else Muted)) }
        }
    }
}

/** The drop target for deleting an app: one card over the clock, habits and tabs. */
@Composable
private fun TrashCard(drag: AppDrag, folder: Boolean, modifier: Modifier) {
    val theme = LocalLauncherTheme.current
    val over = drag.hover == TRASH
    val shape = rounded(28.dp)
    DisposableEffect(Unit) { onDispose { drag.targets.remove(TRASH) } }
    Box(
        modifier
            .onGloballyPositioned { drag.targets[TRASH] = it.boundsInRoot() }
            .clip(shape)
            .background(Palette.SlateDeep.copy(alpha = 0.92f))
            .background(if (over) theme.accent.copy(alpha = 0.30f) else Palette.Wash.copy(alpha = 0.04f))
            .border(if (over) 2.dp else 1.5.dp, if (over) theme.accent else Palette.Text.copy(alpha = 0.22f), shape)
            .semantics { contentDescription = "Trash" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                LineIcons.Trash, null, Modifier.size(if (over) 64.dp else 52.dp),
                tint = if (over) theme.accentLight else Palette.Text.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    folder && over -> "Release to delete the folder"
                    folder -> "Drop here to delete the folder"
                    over -> "Release to choose"
                    else -> "Drop here to remove or uninstall"
                }, style = txt(14.sp, 500, if (over) theme.accentLight else Muted))
        }
    }
}

@Composable
private fun theme() = LocalLauncherTheme.current


@Composable
private fun TabBar(model: HomeModel, quests: Boolean) {
    val theme = LocalLauncherTheme.current
    val shape = rounded(24.dp)
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(shape).background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, shape).padding(3.dp),
    ) {
        Tab.entries.filter { it != Tab.Quests || model.questsOn }.forEach { t ->
            val selected = model.tab == t
            val pill = rounded(21.dp)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(pill)
                    .then(if (selected) Modifier.background(theme.cardBrush()).background(theme.accent.copy(alpha = 0.10f)).border(1.dp, theme.accent.copy(alpha = 0.35f), pill) else Modifier)
                    .clickable(role = Role.Tab) { model.tab = t; model.letter = null; model.appQuery = "" }
                    .semantics { this.selected = selected; contentDescription = t.name + if (t == Tab.Quests && quests) ", a goal is ready" else "" },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.name, style = txt(13.sp, if (selected) 600 else 500, if (selected) Palette.Text else Muted), maxLines = 1, overflow = TextOverflow.Clip)
                    if (t == Tab.Quests && quests) {
                        Spacer(Modifier.width(5.dp))
                        Box(Modifier.size(6.dp).clip(circle()).background(theme.accent))
                    }
                }
            }
        }
    }
}
