package app.phonehome.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phonehome.HomeModel
import app.phonehome.data.Game
import app.phonehome.data.Seed
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(model: HomeModel) {
    val theme = Themes.byId(model.themeId)
    val context = LocalContext.current
    CompositionLocalProvider(LocalLauncherTheme provides theme) {
        Box(
            Modifier
                .fillMaxSize()
                .glowBackground(theme)
                // Swallow taps so nothing underneath reacts.
                .clickable(remember { MutableInteractionSource() }, null) {},
        ) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(circle()).clickable(role = Role.Button, onClickLabel = "Back") { model.showSettings = false },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LineIcons.Back, "Back", Modifier.size(22.dp), tint = Palette.Text) }
                    Spacer(Modifier.width(6.dp))
                    Text("Settings", style = txt(24.sp, 400))
                }
                ThemeSettings(theme, model)
                QuestsSettings(model)
                SyncSettings(model)
                WeatherAppSettings(model)
                DaySettings(model)
                HabitsSettings(model)
                Label("Home app", Modifier.padding(start = 6.dp, top = 10.dp))
                Glass(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Make this the phone's home screen", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                        ActionPill("Choose", filled = false) {
                            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                }
                Text(
                    "Long press the clock to open Settings from anywhere.",
                    style = txt(12.sp, 400, Faint),
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/**
 * The current theme as one tile, with a button that opens every theme in a window, so the
 * 26 tiles no longer push the other settings down (asked for on 30 Nov 2026).
 */
@Composable
private fun ThemeSettings(theme: LauncherTheme, model: HomeModel) {
    var open by remember { mutableStateOf(false) }
    Label("Theme", Modifier.padding(start = 6.dp, top = 6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        ThemeTile(theme, false, Modifier.weight(1f)) { open = true }
        Spacer(Modifier.width(10.dp))
        ActionPill("Change", filled = false) { open = true }
    }
    if (open) Sheet({ open = false }) {
        Text("Theme", style = txt(20.sp, 500))
        ThemeGrid(Themes.byId(model.themeId)) { model.setTheme(it) }
        ActionPill("Done", filled = true) { open = false }
    }
}

/**
 * Every theme as a small tile painted in its own ground, text and accents, two to a row,
 * so a light theme reads right inside a dark one and the list stays short.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ThemeGrid(current: LauncherTheme, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 10.dp
        val w = (maxWidth - gap) / 2
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            Themes.all.forEach { t -> ThemeTile(t, t.id == current.id, Modifier.width(w)) { onPick(t.id) } }
        }
    }
    Text(current.blurb, style = txt(12.sp, 400, Muted), modifier = Modifier.padding(start = 6.dp))
}

@Composable
private fun ThemeTile(t: LauncherTheme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = t.cornerMax?.let { RoundedCornerShape(minOf(18.dp, it)) } ?: RoundedCornerShape(18.dp)
    val dot = t.cornerMax?.let { RoundedCornerShape(it) } ?: CircleShape
    Column(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(t.slate, t.slateDeep)))
            .background(t.heroBrush())
            .border(if (selected) 2.dp else 1.dp, if (selected) t.accent else t.hairline, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = t.name + if (selected) ", in use" else "" }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(t.accent, t.second, t.accentLight).forEach { c -> Box(Modifier.size(14.dp).clip(dot).background(c)) }
            Spacer(Modifier.weight(1f))
            if (selected) Box(Modifier.size(20.dp).clip(dot).background(t.accentBrush), contentAlignment = Alignment.Center) {
                Icon(LineIcons.Check, null, Modifier.size(12.dp), tint = t.onAccent)
            }
        }
        Text(
            t.name, maxLines = 1,
            style = androidx.compose.ui.text.TextStyle(fontFamily = t.font, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(600), color = t.text),
        )
        Box(Modifier.fillMaxWidth().height(4.dp).clip(dot).background(Brush.horizontalGradient(listOf(t.accent, if (t.gradientAccent) t.accentLight else t.accent))))
    }
}

/** A switch row in the Settings style. */
@Composable
fun SwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val theme = LocalLauncherTheme.current
    Row(
        Modifier.fillMaxWidth().clip(rounded(14.dp)).selectable(on, role = Role.Switch) { onChange(!on) }.heightIn(min = 52.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = txt(14.sp, 500))
            Text(sub, style = txt(12.sp, 400, Muted))
        }
        Spacer(Modifier.width(12.dp))
        // A small track and knob drawn in the theme, so it matches every palette.
        Box(
            Modifier.size(width = 48.dp, height = 28.dp).clip(circle())
                .then(if (on) Modifier.background(theme.accentBrush) else Modifier.background(Palette.Wash.copy(alpha = 0.08f)).border(1.2.dp, Faint, circle()))
                .padding(4.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(20.dp).clip(circle()).background(if (on) Palette.OnAccent else Muted)) }
    }
}

/** Quests on or off: for people who only want the habits, agenda and apps. */
@Composable
private fun QuestsSettings(model: HomeModel) {
    Label("Quests", Modifier.padding(start = 6.dp, top = 10.dp))
    Glass(Modifier.fillMaxWidth()) {
        SwitchRow(
            "Quests and points",
            if (model.questsOn) "Habits earn points that unlock your goals." else "Off: no Quests tab and no points. Your goals are kept.",
            model.questsOn,
        ) { model.switchQuests(it) }
    }
}

/** Habits: tap one to open its window, add new ones, restore removed ones. */
@Composable
private fun HabitsSettings(model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val state by model.repo.state.collectAsStateWithLifecycle()
    val active = Game.visible(state)
    val removed = state.habits.filter { it.status == "removed" }
    Label("Habits", Modifier.padding(start = 6.dp, top = 10.dp))
    Glass(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            active.forEach { h ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClickLabel = "Edit ${h.title}") { model.habitSheet = h.id }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(LineIcons.habit(h.icon), null, Modifier.size(20.dp), tint = theme.accentLight)
                    Spacer(Modifier.width(12.dp))
                    Text(h.title, style = txt(14.sp, 500), modifier = Modifier.weight(1f))
                    Text(summary(h), style = txt(12.sp, 400, Muted))
                    // Remove right here (asked for on 30 Nov 2026). No confirm: it lands in
                    // Removed habits below, with Restore, and its history and points stay.
                    Box(
                        Modifier.padding(start = 4.dp).size(44.dp).clip(circle())
                            .clickable(role = Role.Button, onClickLabel = "Remove ${h.title}") { model.removeHabit(h.id) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LineIcons.Close, "Remove ${h.title}", Modifier.size(18.dp), tint = Muted) }
                }
            }
            Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                ActionPill("Add a habit", filled = true) { model.addingHabit = true }
            }
        }
    }
    if (removed.isNotEmpty()) {
        Label("Removed habits", Modifier.padding(start = 6.dp, top = 4.dp))
        removed.forEach { h ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(LineIcons.habit(h.icon), null, Modifier.size(18.dp), tint = Faint)
                Spacer(Modifier.width(12.dp))
                Text(h.title, style = txt(14.sp, 400, Muted), modifier = Modifier.weight(1f))
                ActionPill("Restore", filled = false) { model.restoreHabit(h.id) }
            }
        }
    }
    Text("In the habits card: tap a habit for its quick action, hold it for its options. The X removes a habit; restore it under Removed habits.", style = txt(12.sp, 400, Faint), modifier = Modifier.padding(start = 6.dp))
}

private fun summary(h: app.phonehome.data.Habit): String {
    val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val times = if (h.kind == "amount") "${h.target ?: 0} ml a day" else if (h.perDay > 1) "${h.perDay} times a day" else "once a day"
    return when {
        h.days.isNotEmpty() -> h.days.joinToString(" ") { names[it - 1] }
        h.perWeek != null -> "${h.perWeek} times a week"
        else -> times
    }
}

/** His waking hours: habits are paced across them, glowing yellow then red when behind. */
/** Which app a tap on the weather opens (decided 20 Nov 2026: C, his pick here). */
@Composable
private fun WeatherAppSettings(model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val all by model.apps.apps.collectAsStateWithLifecycle()
    val list = model.weatherApps(all)
    val current = model.currentWeatherApp(all)
    Label("Weather", Modifier.padding(start = 6.dp, top = 10.dp))
    Glass(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(6.dp)) {
            if (list.isEmpty()) Text("No weather app is installed. Tapping the weather refreshes it.", style = txt(13.sp, 400, Muted), modifier = Modifier.padding(8.dp))
            list.forEach { a ->
                val on = a.packageName == current?.packageName
                Row(
                    Modifier.fillMaxWidth().clip(rounded(14.dp)).selectable(on, role = Role.RadioButton) { model.pickWeatherApp(a.packageName) }
                        .heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.Image(a.icon, null, Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(a.label, style = txt(14.sp, 500), modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(24.dp).clip(circle()).then(if (on) Modifier.background(theme.accentBrush) else Modifier.border(1.4.dp, Faint, circle())),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(LineIcons.Check, null, Modifier.size(14.dp), tint = Palette.OnAccent) }
                }
            }
            if (list.isNotEmpty()) Text("Tapping the weather on the home screen opens this app.", style = txt(12.sp, 400, Faint), modifier = Modifier.padding(8.dp))
            Text("Temperature", style = txt(14.sp, 500), modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp))
            Box(Modifier.padding(horizontal = 8.dp)) {
                val auto = if (app.phonehome.data.OpenMeteo.fahrenheit()) "Automatic, °F" else "Automatic, °C"
                Chips(listOf("auto", "c", "f"), model.tempUnit, { when (it) { "c" -> "°C"; "f" -> "°F"; else -> auto } }) { model.pickTempUnit(it) }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DaySettings(model: HomeModel) {
    val state by model.repo.state.collectAsStateWithLifecycle()
    val c = state.config
    fun shift(hm: String, by: Int): String {
        val (h, m) = hm.split(":").map { it.toInt() }
        val t = ((h * 60 + m + by) % 1440 + 1440) % 1440
        return "%02d:%02d".format(t / 60, t % 60)
    }
    Label("Your day", Modifier.padding(start = 6.dp, top = 10.dp))
    Glass(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Wake up" to true, "Sleep" to false).forEach { (name, isWake) ->
                val v = if (isWake) c.wake else c.sleep
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                    Stepper("-", "$name 30 minutes earlier", true) {
                        if (isWake) model.setDay(shift(c.wake, -30), c.sleep) else model.setDay(c.wake, shift(c.sleep, -30))
                    }
                    Text(Clock.show(v), style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
                    Stepper("+", "$name 30 minutes later", true) {
                        if (isWake) model.setDay(shift(c.wake, 30), c.sleep) else model.setDay(c.wake, shift(c.sleep, 30))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("New day starts", style = txt(14.sp, 400))
                    Text("Habits reset at this time", style = txt(12.sp, 400, Faint))
                }
                val m = c.dayStart.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
                Stepper("-", "New day 30 minutes earlier", m > 0) { model.setDayStart(shift(c.dayStart, -30)) }
                Text(Clock.show(c.dayStart), style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
                Stepper("+", "New day 30 minutes later", m < 6 * 60) { model.setDayStart(shift(c.dayStart, 30)) }
            }
            Text(
                "Until then, a habit ticked after midnight still counts for the day before. The first time you use the phone on a new day, it asks about any habit left unfinished.",
                style = txt(12.sp, 400, Faint),
            )
            Text(
                "Daily habits are paced across these hours. A habit glows yellow when it falls behind, and red when it is well behind or the day is nearly over.",
                style = txt(12.sp, 400, Faint),
            )
        }
    }
}

/** Laptop sync: sign in with his Google account; the same quests and habits then live on both. */
@Composable
private fun SyncSettings(model: HomeModel) {
    val status by model.sync.status.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? android.app.Activity
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val theme = LocalLauncherTheme.current
    Label("Laptop sync", Modifier.padding(start = 6.dp, top = 10.dp))
    Glass(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val (line, sub) = when (val st = status) {
                app.phonehome.data.Sync.Status.SignedOut -> "Not syncing" to "Sign in with your Google account to keep quests and habits the same on the laptop."
                is app.phonehome.data.Sync.Status.Working -> "Connecting" to st.email
                is app.phonehome.data.Sync.Status.On -> "Syncing" to st.email
                is app.phonehome.data.Sync.Status.Failed -> "Sync stopped" to st.message
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(line, style = txt(15.sp, 600, if (status is app.phonehome.data.Sync.Status.On) theme.accentLight else Palette.Text))
                    Text(sub, style = txt(12.sp, 400, Muted))
                }
            }
            when (status) {
                is app.phonehome.data.Sync.Status.On, is app.phonehome.data.Sync.Status.Working ->
                    ActionPill("Stop syncing", filled = false) { model.sync.signOut() }
                else -> ActionPill("Sign in with Google", filled = true) {
                    if (activity != null) scope.launch { model.sync.signIn(activity) }
                }
            }
        }
    }
}
