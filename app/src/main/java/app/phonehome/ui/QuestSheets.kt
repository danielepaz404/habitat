package app.phonehome.ui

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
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
import app.phonehome.data.Quest
import app.phonehome.data.Step

/*
 * Registering and editing goals on the phone (asked for on 29 Nov 2026), so the launcher
 * works without the laptop page. A new goal never gets a start date: it waits in the queue
 * until it is unlocked and started by hand.
 */

private val COSTS = listOf(50, 100, 250, 500, 1000, 2000)

/** A text box in the sheets' style. */
@Composable
fun Field(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    max: Int = 60, single: Boolean = true, number: Boolean = false,
) {
    val theme = LocalLauncherTheme.current
    val shape = rounded(16.dp)
    Box(
        modifier.heightIn(min = 52.dp).clip(shape).background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(hint, style = txt(14.sp, 400, Faint))
        BasicTextField(
            value = value,
            onValueChange = { v -> onChange((if (number) v.filter { it.isDigit() } else v).take(max)) },
            singleLine = single,
            textStyle = txt(15.sp, 500),
            cursorBrush = SolidColor(theme.accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                keyboardType = if (number) KeyboardType.Number else KeyboardType.Text,
                imeAction = if (single) ImeAction.Done else ImeAction.Default,
            ),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
        )
    }
}

@Composable
private fun StepperRow(name: String, value: String, minus: Boolean, plus: Boolean, onMinus: () -> Unit, onPlus: () -> Unit, sub: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = txt(14.sp, 400))
            if (sub != null) Text(sub, style = txt(12.sp, 400, Faint))
        }
        Stepper("-", "Less $name", minus, onMinus)
        Text(value, style = txt(16.sp, 500), modifier = Modifier.width(88.dp), textAlign = TextAlign.Center)
        Stepper("+", "More $name", plus, onPlus)
    }
}

/** [q] null registers a new goal; otherwise edits it. */
@Composable
fun QuestSheet(q: Quest?, s: AppState, model: HomeModel) {
    var title by remember(q?.id) { mutableStateOf(q?.title ?: "") }
    var why by remember(q?.id) { mutableStateOf(q?.why ?: "") }
    var area by remember(q?.id) { mutableStateOf(q?.area ?: "Life") }
    var weeks by remember(q?.id) { mutableStateOf(q?.weeks ?: 2) }
    var xp by remember(q?.id) { mutableStateOf(q?.xp ?: 100) }
    var idea by remember(q?.id) { mutableStateOf(false) }
    var cost by remember(q?.id) { mutableStateOf<Int?>(null) }
    var customCost by remember(q?.id) { mutableStateOf("") }
    var confirmDelete by remember(q?.id) { mutableStateOf(false) }
    // Each step keeps its tick while it is edited, so a renamed ticked step stays ticked.
    val steps = remember(q?.id) { mutableStateListOf<Step>().apply { addAll(q?.steps ?: listOf(Step(""))) } }
    val close = { model.questSheet = null }
    val save = {
        if (q == null) model.addQuest(title, area, weeks, xp, why, steps.map { it.t }, customCost.toIntOrNull() ?: cost, idea)
        else model.editQuest(q.id, title, area, weeks, xp, why, steps.toList())
        close()
    }

    Sheet(close) {
        Text(if (q == null) "New goal" else "Edit goal", style = txt(20.sp, 500))
        Field(title, { title = it.replace("\n", " ") }, "Name, for example Learn to surf", Modifier.fillMaxWidth(), max = 80, single = false)
        Field(why, { why = it }, "Why it matters (optional)", Modifier.fillMaxWidth(), max = 200, single = false)

        Label("Area")
        Chips(Game.AREAS, area, { it }) { area = it }

        Label("Steps")
        steps.forEachIndexed { i, st ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(st.t, { steps[i] = st.copy(t = it.replace("\n", " ")) }, "Step ${i + 1}", Modifier.weight(1f), max = 120, single = false)
                // A ticked step holds points, so it shows its tick instead of a remove button.
                Box(
                    Modifier.size(44.dp).clip(circle())
                        .clickable(enabled = !st.done, role = Role.Button, onClickLabel = "Remove step ${i + 1}") { steps.removeAt(i) },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (st.done) LineIcons.Check else LineIcons.Close, if (st.done) "Done" else null, Modifier.size(18.dp), tint = if (st.done) LocalLauncherTheme.current.accentLight else Muted) }
            }
        }
        ActionPill("Add a step", filled = false, enabled = steps.size < 20) { steps.add(Step("")) }
        Text("Each step ticked earns ${Game.XP_STEP} points. A goal can be completed once every step is done.", style = txt(12.sp, 400, Faint))

        Label("Size")
        StepperRow("Weeks", "$weeks ${if (weeks == 1) "week" else "weeks"}", weeks > 1, weeks < 52, { weeks-- }, { weeks++ }, sub = "Time to finish once started")
        val by = if (xp >= 500) 100 else 50
        StepperRow("Points", "$xp pts", xp > 50, xp < 5000, { xp = (xp - by).coerceAtLeast(50) }, { xp += by }, sub = "Earned when completed, a quarter more if on time")

        if (q == null) {
            Label("Cost to unlock")
            Text("Price it by the money and effort it takes. You can also set it later.", style = txt(12.sp, 400, Faint))
            Chips(listOf<Int?>(null) + COSTS, if (customCost.isNotEmpty()) -1 else cost, { it?.let { v -> "$v pts" } ?: "Later" }) { cost = it; customCost = "" }
            Field(customCost, { customCost = it }, "Other amount in points", Modifier.fillMaxWidth(), max = 5, number = true)
            Label("Where it goes")
            Chips(listOf(false, true), idea, { if (it) "Ideas, not in the queue" else "The queue" }) { idea = it }
        } else if (!Game.isUnlocked(s, q) && q.status == "queue") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cost to unlock: ${q.unlockCost?.let { "$it pts" } ?: "not set"}", style = txt(14.sp, 400), modifier = Modifier.weight(1f))
                ActionPill("Change", filled = false) { model.questSheet = null; model.costFor = q.id }
            }
        }

        Spacer(Modifier.heightIn(min = 4.dp))
        ActionPill(if (q == null) "Add goal" else "Save", filled = true, enabled = title.isNotBlank()) { save() }

        if (q != null && Game.canDelete(s, q)) {
            if (!confirmDelete) ActionPill("Delete goal", filled = false) { confirmDelete = true }
            else Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Delete ${q.title}? This cannot be undone.", style = txt(13.sp, 400))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionPill("Keep it", filled = false) { confirmDelete = false }
                        ActionPill("Delete", filled = true) { model.deleteQuest(q.id); close() }
                    }
                }
            }
        } else if (q != null && q.status != "active") {
            Text("A goal that is unlocked or has ticked steps cannot be deleted, so its points stay.", style = txt(12.sp, 400, Faint))
        }
    }
}
