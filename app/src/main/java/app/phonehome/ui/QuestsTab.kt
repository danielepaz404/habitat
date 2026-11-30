package app.phonehome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phonehome.HomeModel
import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Quest
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun QuestsTab(s: AppState, model: HomeModel) {
    val balance = Game.balance(s)
    val active = Game.active(s)
    val queue = Game.queue(s)
    val ideas = Game.ideas(s)
    val nextLocked = queue.filter { !Game.isUnlocked(s, it) && Game.unlockCost(it) != null }.minByOrNull { Game.unlockCost(it)!! }
    val unpriced = queue.count { !Game.isUnlocked(s, it) && Game.unlockCost(it) == null }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { PointsHeader(s, balance, nextLocked, unpriced, empty = queue.isEmpty()) }
        if (active != null) item { ActiveQuest(active, model) }
        item { Label("Goals", Modifier.padding(start = 6.dp, top = 4.dp)) }
        items(queue, key = { it.id }) { q -> GoalRow(s, q, balance, model) }
        if (queue.isEmpty()) item {
            Text(
                "No goals yet. Add one: something you want to do, buy or learn. Habits earn the points that unlock it.",
                style = txt(13.sp, 400, Muted), modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        item { Box(Modifier.padding(start = 2.dp)) { ActionPill("Add a goal", filled = true) { model.questSheet = "" } } }
        if (ideas.isNotEmpty()) {
            item { Label("Ideas, not in the queue", Modifier.padding(start = 6.dp, top = 6.dp)) }
            items(ideas, key = { it.id }) { q -> IdeaRow(q, model) }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun PointsHeader(s: AppState, balance: Int, next: Quest?, unpriced: Int, empty: Boolean) {
    Glass(Modifier.fillMaxWidth(), radius = 24.dp, brush = LocalLauncherTheme.current.heroBrush()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("Points to spend")
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$balance", style = txt(40.sp, 300, spacing = (-1).sp))
                    Text(" pts", style = txt(14.sp, 400, Muted), modifier = Modifier.padding(bottom = 7.dp))
                }
                val cost = next?.let { Game.unlockCost(it) }
                Text(
                    when {
                        next != null && cost != null && cost - balance <= 0 -> "Enough to unlock ${next.title}"
                        next != null && cost != null -> "${cost - balance} to unlock ${next.title}"
                        unpriced > 0 -> "Set a cost on your goals to unlock them"
                        empty -> "Add a goal to spend them on"
                        else -> "Every goal is unlocked"
                    },
                    style = txt(12.sp, 400, Muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text("Earned ${Game.earnedXp(s)}, spent ${Game.spent(s)}", style = txt(11.sp, 400, Faint))
            }
            val cost = next?.let { Game.unlockCost(it) }
            val p = if (cost == null) (if (unpriced > 0 || empty) 0f else 1f) else balance / cost.coerceAtLeast(1).toFloat()
            Ring(p, Modifier.size(58.dp), stroke = 5.dp) { Text("${(p.coerceIn(0f, 1f) * 100).toInt()}%", style = txt(12.sp, 500)) }
        }
    }
}

@Composable
private fun ActiveQuest(q: Quest, model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val left = q.deadline?.let { ChronoUnit.DAYS.between(LocalNow.current.toLocalDate(), LocalDate.parse(it)) } ?: 0
    Glass(Modifier.fillMaxWidth(), radius = 22.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("Main quest", color = theme.accentLight)
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        left > 1 -> "$left days left"
                        left == 1L -> "1 day left"
                        left == 0L -> "Deadline is today"
                        else -> "${-left} days late"
                    },
                    style = txt(11.sp, 500, Muted),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                q.title, style = txt(16.sp, 600),
                modifier = Modifier.clip(rounded(8.dp)).clickable(onClickLabel = "Edit ${q.title}") { model.questSheet = q.id },
            )
            Spacer(Modifier.height(6.dp))
            q.steps.forEachIndexed { i, st ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(rounded(10.dp)).clickable(role = Role.Checkbox) { model.toggleStep(q.id, i) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(20.dp).clip(circle()).then(
                            if (st.done) Modifier.background(theme.accentBrush) else Modifier.border(1.4.dp, Faint, circle())
                        ),
                        contentAlignment = Alignment.Center,
                    ) { if (st.done) Icon(LineIcons.Check, null, Modifier.size(12.dp), tint = Palette.OnAccent) }
                    Spacer(Modifier.width(10.dp))
                    Text(st.t, style = txt(13.sp, 400, if (st.done) Faint else Palette.Text))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ok = Game.canComplete(q)
                ActionPill("Complete, +${Game.completionXp(q, Game.ymd(LocalNow.current.toLocalDate()))}", filled = ok, enabled = ok) { model.complete(q.id) }
                ActionPill("Add a week", filled = false) { model.extend(q.id) }
            }
        }
    }
}

@Composable
private fun GoalRow(s: AppState, q: Quest, balance: Int, model: HomeModel) {
    val theme = LocalLauncherTheme.current
    val unlocked = Game.isUnlocked(s, q)
    val cost = Game.unlockCost(q)
    Glass(Modifier.fillMaxWidth(), radius = 18.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                // Tapping the row edits the goal; its cost is changed from there or the pill.
                .clickable(onClickLabel = "Edit ${q.title}") { model.questSheet = q.id }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .alpha(if (unlocked || Game.canUnlock(s, q) || cost == null) 1f else 0.62f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(34.dp).clip(rounded(11.dp)).then(
                    if (unlocked) Modifier.background(theme.accentBrush) else Modifier.background(Palette.Wash.copy(alpha = 0.06f))
                ),
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.area(q.area), q.area, Modifier.size(18.dp), tint = if (unlocked) Palette.OnAccent else Muted) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(q.title, style = txt(14.sp, 500), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                when {
                    unlocked -> Text("Unlocked, ${q.weeks} ${if (q.weeks == 1) "week" else "weeks"}, ${q.steps.size} steps", style = txt(11.sp, 400, theme.accentLight))
                    cost == null -> Text("No cost yet", style = txt(11.sp, 400, Faint))
                    else -> {
                        val gap = (cost - balance).coerceAtLeast(0)
                        Text(if (gap == 0) "$cost pts, ready to unlock" else "$cost pts, $gap to go", style = txt(11.sp, 400, Muted))
                        Spacer(Modifier.height(5.dp))
                        Bar(balance / cost.coerceAtLeast(1).toFloat(), Modifier.fillMaxWidth().height(3.dp))
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            when {
                unlocked && Game.canStart(s, q) -> ActionPill("Start", filled = true) { model.start(q.id) }
                unlocked -> Label("Waiting")
                cost == null -> ActionPill("Set cost", filled = false) { model.costFor = q.id }
                Game.canUnlock(s, q) -> ActionPill("Unlock", filled = true) { model.unlock(q.id) }
                else -> Icon(LineIcons.Lock, "Locked", Modifier.size(18.dp), tint = Faint)
            }
        }
    }
}

@Composable
private fun IdeaRow(q: Quest, model: HomeModel) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(rounded(12.dp)).clickable(onClickLabel = "Edit ${q.title}") { model.questSheet = q.id }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LineIcons.area(q.area), q.area, Modifier.size(16.dp), tint = Faint)
        Spacer(Modifier.width(10.dp))
        Text(q.title, style = txt(13.sp, 400, Muted), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        ActionPill("Add to queue", filled = false) { model.promote(q.id) }
    }
}

@Composable
fun ActionPill(text: String, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val theme = LocalLauncherTheme.current
    val shape = rounded(22.dp)
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .then(if (filled) Modifier.background(theme.accentBrush) else Modifier.border(1.dp, Palette.Text.copy(alpha = 0.25f), shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = txt(12.sp, 600, if (filled) Palette.OnAccent else Palette.Text)) }
}
