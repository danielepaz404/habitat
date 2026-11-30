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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.phonehome.HomeModel
import app.phonehome.apps.Folders
import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Seed

/** Container sizes are ASSUMED (glass 250, can 350, bottle 500); his real sizes are not asked yet. */
val CONTAINERS = listOf("Glass" to 250, "Can" to 350, "Bottle" to 500)

@Composable
fun SheetButton(title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    val theme = LocalLauncherTheme.current
    val shape = rounded(18.dp)
    Column(
        modifier
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(theme.card.copy(alpha = 0.35f), theme.accent.copy(alpha = 0.18f))))
            .border(1.dp, Hairline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = txt(14.sp, 600))
        Text(sub, style = txt(12.sp, 400, Muted))
    }
}

private val COST_PRESETS = listOf(50, 100, 250, 500, 1000, 2000)

/** He prices each goal by the money and effort it needs (decided 16 Nov 2026). */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CostSheet(q: app.phonehome.data.Quest, model: HomeModel) {
    val theme = LocalLauncherTheme.current
    var custom by remember(q.id) { mutableStateOf(q.unlockCost?.toString() ?: "") }
    val save = { v: Int -> model.setCost(q.id, v); model.costFor = null }
    ModalBottomSheet(
        shape = sheetShape(),
        onDismissRequest = { model.costFor = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Slate,
        scrimColor = Color.Black.copy(alpha = 0.55f),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Label("Cost to unlock")
            Spacer(Modifier.height(4.dp))
            Text(q.title, style = txt(18.sp, 500))
            Spacer(Modifier.height(6.dp))
            Text(
                "Price it by the money and effort it takes: a new plant is cheap, a new TV costs more.",
                style = txt(13.sp, 400, Muted),
            )
            Spacer(Modifier.height(14.dp))
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                COST_PRESETS.forEach { v ->
                    val selected = q.unlockCost == v
                    val shape = rounded(22.dp)
                    Box(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(shape)
                            .then(if (selected) Modifier.background(theme.accentBrush) else Modifier.background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, shape))
                            .clickable(role = Role.Button, onClickLabel = "Cost $v points") { save(v) }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("$v pts", style = txt(13.sp, 600, if (selected) Palette.OnAccent else Palette.Text)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val shape = rounded(16.dp)
                Box(
                    Modifier.weight(1f).heightIn(min = 52.dp).clip(shape).background(Palette.Wash.copy(alpha = 0.05f)).border(1.dp, Hairline, shape).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (custom.isEmpty()) Text("Other amount in points", style = txt(14.sp, 400, Faint))
                    BasicTextField(
                        value = custom,
                        onValueChange = { v -> custom = v.filter { it.isDigit() }.take(5) },
                        singleLine = true,
                        textStyle = txt(15.sp, 500),
                        cursorBrush = SolidColor(theme.accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { custom.toIntOrNull()?.let(save) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ActionPill("Save", filled = true, enabled = custom.toIntOrNull() != null) { custom.toIntOrNull()?.let(save) }
            }
        }
    }
}
