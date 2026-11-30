package app.phonehome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phonehome.HomeModel
import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Habit

/* The window a habit opens on hold, and the sheet that adds a new habit (decided 16 Nov 2026). */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        shape = sheetShape(),
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Slate,
        scrimColor = Color.Black.copy(alpha = 0.55f),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

@Composable
fun HabitSheet(h: Habit, s: AppState, model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val today = Game.habitDay(LocalNow.current, s.config)
    val day = s.days[today]
    var title by remember(h.id) { mutableStateOf(h.title) }
    var pickIcon by remember(h.id) { mutableStateOf(false) }
    var confirmRemove by remember(h.id) { mutableStateOf(false) }
    val close = {
        if (title.isNotBlank() && title.trim() != h.title) model.rename(h.id, title)
        model.habitSheet = null
    }
    Sheet(close) {
        // Header: icon (tap to change) and name (tap to edit).
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(circle()).background(theme.accentBrush)
                    .clickable(role = Role.Button, onClickLabel = "Change icon") { pickIcon = !pickIcon },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.habit(h.icon), null, Modifier.size(24.dp), tint = Palette.OnAccent) }
            Spacer(Modifier.width(14.dp))
            BasicTextField(
                value = title,
                onValueChange = { title = it.take(40) },
                singleLine = true,
                textStyle = txt(20.sp, 500),
                cursorBrush = SolidColor(theme.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (title.isNotBlank()) model.rename(h.id, title) }),
                modifier = Modifier.weight(1f).semantics { contentDescription = "Habit name" },
            )
        }
        if (pickIcon) IconGrid(LineIcons.habitIcons, h.icon) { model.setHabitIcon(h.id, it); pickIcon = false }

        Label("Today")
        if (h.kind == "amount") {
            val amount = Game.amountOf(h, day)
            val target = Game.targetOn(h, day).coerceAtLeast(1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(amount / target.toFloat(), Modifier.size(56.dp), stroke = 5.dp) {
                    Text("${amount * 100 / target}%", style = txt(12.sp, 500))
                }
                Spacer(Modifier.width(14.dp))
                Text("$amount of $target ml", style = txt(16.sp, 500))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CONTAINERS.forEach { (name, ml) -> SheetButton(name, "$ml ml", Modifier.weight(1f)) { model.addAmount(h.id, ml) } }
            }
            NumberEntry("Other amount in ml", "Add") { model.addAmount(h.id, it) }
            ActionPill("Undo ${h.quick} ml", filled = false, enabled = amount > 0) { model.addAmount(h.id, -h.quick) }
        } else {
            val n = Game.countOf(h, day)
            val target = Game.targetOn(h, day).coerceAtLeast(1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (target > 1) "$n of $target done" else if (n >= 1) "Done" else "Not done yet", style = txt(16.sp, 500), modifier = Modifier.weight(1f))
                Stepper("-", "One less", n > 0) { model.setCount(h.id, n - 1) }
                Text("$n", style = txt(20.sp, 500), modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                Stepper("+", "One more", n < 20) { model.setCount(h.id, n + 1) }
            }
        }

        Label("Every day")
        if (h.kind == "amount") {
            val step = h.step ?: 250
            val target = h.target ?: step
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily target", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                Stepper("-", "Lower the target", target > step) { model.setTarget(h.id, target - step) }
                Text("$target ml", style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
                Stepper("+", "Raise the target", true) { model.setTarget(h.id, target + step) }
            }
            if (Game.canRaise(h, s.days, today)) {
                Text("You hit the target 5 of the last 7 days. Ready to raise it?", style = txt(12.sp, 400, theme.accentLight))
            }
            Text("A quick press adds", style = txt(14.sp, 400))
            Chips(listOf(150, 200, 250, 300, 350, 500), h.quick, { "$it ml" }) { model.setQuick(h.id, it) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Times a day", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                Stepper("-", "One less a day", h.perDay > 1) { model.setPerDay(h.id, h.perDay - 1) }
                Text("${h.perDay}", style = txt(20.sp, 500), modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                Stepper("+", "One more a day", h.perDay < 10) { model.setPerDay(h.id, h.perDay + 1) }
            }
            ScheduleEditor(h.days, h.perWeek) { d, w -> model.setSchedule(h.id, d, w) }
            if (h.days.isEmpty() && h.perWeek == null) {
                // When each one is expected. Past it, the button glows yellow, then red.
                val due = Game.dueTimes(h, h.perDay, s.config)
                due.forEachIndexed { k, t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (due.size == 1) "Expected at" else "${ordinal(k + 1)} expected at", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                        Stepper("-", "30 minutes earlier", true) { model.setTime(h.id, k, shiftTime(t, -30)) }
                        Text(Clock.show(t), style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
                        Stepper("+", "30 minutes later", true) { model.setTime(h.id, k, shiftTime(t, 30)) }
                    }
                }
            }
        }
        if (model.questsOn) Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Points when done", style = txt(14.sp, 400))
                Text("For each day it is done", style = txt(12.sp, 400, Faint))
            }
            val p = h.points
            val stepBy = if (p >= 20) 5 else 1
            Stepper("-", "Fewer points", p > 1) { model.setPoints(h.id, p - (if (p > 20) 5 else 1)) }
            Text("$p pts", style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
            Stepper("+", "More points", p < 200) { model.setPoints(h.id, p + stepBy) }
        }

        Spacer(Modifier.height(4.dp))
        if (!confirmRemove) {
            ActionPill("Remove habit", filled = false) { confirmRemove = true }
        } else {
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Remove ${h.title}? Its history and the points it earned stay, and you can restore it in Settings.", style = txt(13.sp, 400))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionPill("Keep it", filled = false) { confirmRemove = false }
                        ActionPill("Remove", filled = true) { model.removeHabit(h.id); model.habitSheet = null }
                    }
                }
            }
        }
    }
}

@Composable
fun AddHabitSheet(model: HomeModel) {
    var title by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("star") }
    var amount by remember { mutableStateOf(false) }
    var perDay by remember { mutableStateOf(1) }
    var target by remember { mutableStateOf(2000) }
    var quick by remember { mutableStateOf(250) }
    var points by remember { mutableStateOf(5) }
    var days by remember { mutableStateOf(emptyList<Int>()) }
    var perWeek by remember { mutableStateOf<Int?>(null) }
    Sheet({ model.addingHabit = false }) {
        Text("New habit", style = txt(20.sp, 500))
        Field(title, { title = it }, "Name, for example Read 20 pages", Modifier.fillMaxWidth(), max = 40)
        Label("Icon")
        IconGrid(LineIcons.habitIcons, icon) { icon = it }
        Label("How it is counted")
        // Times: done once or a few times a day. Amount: ml up to a daily target, like water.
        Chips(listOf(false, true), amount, { if (it) "An amount in ml" else "Times a day" }) { amount = it }
        if (amount) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily target", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                Stepper("-", "Lower the target", target > 250) { target -= 250 }
                Text("$target ml", style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
                Stepper("+", "Raise the target", target < 10000) { target += 250 }
            }
            Text("A quick press adds", style = txt(14.sp, 400))
            Chips(listOf(150, 200, 250, 300, 350, 500), quick, { "$it ml" }) { quick = it }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Times a day", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                Stepper("-", "One less a day", perDay > 1) { perDay-- }
                Text("$perDay", style = txt(20.sp, 500), modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                Stepper("+", "One more a day", perDay < 10) { perDay++ }
            }
        }
        // Amounts are daily (the habit window has no schedule for them either).
        if (!amount) ScheduleEditor(days, perWeek) { d, w -> days = d; perWeek = w }
        if (model.questsOn) Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Points when done", style = txt(14.sp, 400))
                Text("For each day it is done", style = txt(12.sp, 400, Faint))
            }
            Stepper("-", "Fewer points", points > 1) { points -= if (points > 20) 5 else 1 }
            Text("$points pts", style = txt(16.sp, 500), modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
            Stepper("+", "More points", points < 200) { points += if (points >= 20) 5 else 1 }
        }
        ActionPill("Add habit", filled = true, enabled = title.isNotBlank()) {
            model.addHabit(title, icon, perDay, if (amount) emptyList() else days, if (amount) null else perWeek, amount, target, quick, points)
            model.addingHabit = false
        }
    }
}

/** Every day, set weekdays, or a number of times a week. */
@Composable
fun ScheduleEditor(days: List<Int>, perWeek: Int?, onChange: (List<Int>, Int?) -> Unit) {
    val theme = LocalLauncherTheme.current
    val mode = when { days.isNotEmpty() -> 1; perWeek != null -> 2; else -> 0 }
    Row(Modifier.fillMaxWidth().clip(rounded(22.dp)).background(Palette.Wash.copy(alpha = 0.05f)).padding(3.dp)) {
        listOf("Every day", "Weekdays", "Times a week").forEachIndexed { i, label ->
            val selected = mode == i
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(rounded(20.dp))
                    .then(if (selected) Modifier.background(theme.accent.copy(alpha = 0.22f)).border(1.dp, theme.accent.copy(alpha = 0.45f), rounded(20.dp)) else Modifier)
                    .selectable(selected, role = Role.RadioButton) {
                        when (i) {
                            0 -> onChange(emptyList(), null)
                            1 -> onChange(days.ifEmpty { listOf(1, 3, 5) }, null)
                            else -> onChange(emptyList(), perWeek ?: 3)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = txt(12.5.sp, if (selected) 600 else 500, if (selected) Palette.Text else Muted)) }
        }
    }
    when (mode) {
        1 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                val iso = i + 1
                val on = iso in days
                val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(circle())
                        .then(if (on) Modifier.background(theme.accentBrush) else Modifier.border(1.2.dp, Faint, circle()))
                        .selectable(on, role = Role.Checkbox) {
                            val next = if (on) days - iso else days + iso
                            // Clearing every day goes back to every day.
                            onChange(next, null)
                        }
                        .semantics { contentDescription = names[i] },
                    contentAlignment = Alignment.Center,
                ) { Text(d, style = txt(13.sp, 600, if (on) Palette.OnAccent else Palette.Text)) }
            }
        }
        2 -> {
            val n = perWeek ?: 3
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Times a week", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                Stepper("-", "One less a week", n > 1) { onChange(emptyList(), n - 1) }
                Text("$n", style = txt(20.sp, 500), modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                Stepper("+", "One more a week", n < 7) { onChange(emptyList(), n + 1) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconGrid(icons: List<Pair<String, ImageVector>>, selected: String?, onPick: (String) -> Unit) {
    val theme = LocalLauncherTheme.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        icons.forEach { (key, vector) ->
            val on = key == selected
            Box(
                Modifier
                    .size(48.dp)
                    .clip(rounded(14.dp))
                    .then(if (on) Modifier.background(theme.accentBrush) else Modifier.background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, rounded(14.dp)))
                    .selectable(on, role = Role.RadioButton) { onPick(key) }
                    .semantics { contentDescription = key },
                contentAlignment = Alignment.Center,
            ) { Icon(vector, null, Modifier.size(22.dp), tint = if (on) Palette.OnAccent else Palette.Text.copy(alpha = 0.85f)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(values: List<T>, selected: T?, label: (T) -> String, onPick: (T) -> Unit) {
    val theme = LocalLauncherTheme.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { v ->
            val on = v == selected
            val shape = rounded(22.dp)
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .then(if (on) Modifier.background(theme.accentBrush) else Modifier.background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, shape))
                    .selectable(on, role = Role.RadioButton) { onPick(v) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label(v), style = txt(13.sp, 600, if (on) Palette.OnAccent else Palette.Text)) }
        }
    }
}

@Composable
fun NumberEntry(hint: String, action: String, onSubmit: (Int) -> Unit) {
    val theme = LocalLauncherTheme.current
    var value by remember { mutableStateOf("") }
    val submit = { value.toIntOrNull()?.takeIf { it > 0 }?.let { onSubmit(it); value = "" } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val shape = rounded(16.dp)
        Box(
            Modifier.weight(1f).heightIn(min = 52.dp).clip(shape).background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, shape).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) Text(hint, style = txt(14.sp, 400, Faint))
            BasicTextField(
                value = value,
                onValueChange = { v -> value = v.filter { it.isDigit() }.take(5) },
                singleLine = true,
                textStyle = txt(15.sp, 500),
                cursorBrush = SolidColor(theme.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        ActionPill(action, filled = true, enabled = (value.toIntOrNull() ?: 0) > 0) { submit() }
    }
}

@Composable
fun Stepper(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(circle())
            .border(1.2.dp, Palette.Text.copy(alpha = 0.3f), circle())
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(sign, style = txt(20.sp, 400)) }
}

/** Folders are shown by icon only; he picks the icon here (hold on a folder). */
@Composable
fun FolderIconSheet(folder: String, model: HomeModel) {
    Sheet({ model.folderIconFor = null }) {
        Label("Folder icon")
        Text(if (folderLabel(folder) == "New") "New folder" else folderLabel(folder), style = txt(18.sp, 500))
        IconGrid(LineIcons.folderIcons, model.folderIcons[folder] ?: defaultFolderIcon(folder)) {
            model.setFolderIcon(folder, it)
            model.folderIconFor = null
        }
    }
}

fun defaultFolderIcon(folder: String) = when (folder) {
    "Work" -> "briefcase"
    "Talk" -> "chat"
    "Money" -> "dollar"
    "Media" -> "play"
    "Go" -> "navigate"
    "Photos" -> "image"
    "Tools" -> "wrench"
    "Health" -> "heart"
    "Shop" -> "cart"
    "Games" -> "gamepad"
    "Home" -> "house"
    else -> "star"
}

private fun ordinal(n: Int) = when (n) { 1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; else -> "${n}th" }

fun shiftTime(hm: String, by: Int): String {
    val (h, m) = hm.split(":").map { it.toInt() }
    val t = ((h * 60 + m + by) % 1440 + 1440) % 1440
    return "%02d:%02d".format(t / 60, t % 60)
}

/** "Did you finish X yesterday?", one habit at a time (asked for on 30 Nov 2026). */
@Composable
fun YesterdaySheet(h: Habit, s: AppState, model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val day = s.days[model.askDay]
    val target = Game.targetOn(h, day).coerceAtLeast(1)
    val have = if (h.kind == "amount") Game.amountOf(h, day) else Game.countOf(h, day)
    val left = model.asking.size
    Sheet({ model.skipYesterday() }) {
        Label(if (model.askTotal > 1) "Yesterday, ${model.askTotal - left + 1} of ${model.askTotal}" else "Yesterday")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(circle()).background(theme.accentBrush), contentAlignment = Alignment.Center) {
                Icon(LineIcons.habit(h.icon), null, Modifier.size(24.dp), tint = Palette.OnAccent)
            }
            Spacer(Modifier.width(14.dp))
            Text("Did you finish ${h.title} yesterday?", style = txt(18.sp, 500), modifier = Modifier.weight(1f))
        }
        val logged = when {
            h.kind == "amount" -> "Logged: $have of $target ml"
            h.parts.isNotEmpty() -> null
            target > 1 -> "Logged: $have of $target times"
            else -> null
        }
        if (logged != null) Text(logged, style = txt(13.sp, 400, Muted))
        Text(if (model.questsOn) "Yes marks it done for yesterday, with its points." else "Yes marks it done for yesterday.", style = txt(12.sp, 400, Faint))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionPill("No", filled = false) { model.answerYesterday(h.id, false) }
            ActionPill("Yes, I did", filled = true) { model.answerYesterday(h.id, true) }
        }
        if (left > 1) ActionPill("Skip the rest", filled = false) { model.skipYesterday() }
    }
}
