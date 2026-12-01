package app.phonehome.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.phonehome.HomeModel
import app.phonehome.apps.AppEntry
import app.phonehome.apps.Folders

/** '#' first: apps whose name starts with a digit or symbol (see AppEntry.letter). */
private val LETTERS = listOf('#') + ('A'..'Z')

private fun fold(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").lowercase()

/** Shared by the drag gesture and the tiles: where apps and drop targets are on screen. */
class AppDrag {
    /** App tiles currently on screen, in root coordinates. */
    val tiles = mutableMapOf<String, Pair<AppEntry, Rect>>()
    /** Drop targets: folder names and TRASH, in root coordinates. */
    val targets = mutableMapOf<String, Rect>()
    /** Folder tiles in the folder grid, for holding and dragging them into a new order. */
    val folders = mutableMapOf<String, Rect>()
    var pos by mutableStateOf(Offset.Zero)
    var hover by mutableStateOf<String?>(null)
    fun targetAt(p: Offset) = targets.entries.firstOrNull { it.value.contains(p) }?.key
}

const val TRASH = "trash"

@Composable
fun AppsTab(model: HomeModel) {
    val apps by model.apps.apps.collectAsStateWithLifecycle()
    val drag = model.appDrag
    val haptics = LocalHapticFeedback.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val currentOrigin by rememberUpdatedState(origin)
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            // Hold an app, then drag it onto a folder or the trash. The gesture lives here,
            // not on the tile, because the tiles are replaced by the folders mid-drag.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val start = down.position + currentOrigin
                    val hit = drag.tiles.values.firstOrNull { it.second.contains(start) }
                    val folderHit = if (hit == null) drag.folders.entries.firstOrNull { it.value.contains(start) }?.key else null
                    if (hit == null && folderHit == null) return@awaitEachGesture
                    val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                            if (!c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                return@withTimeoutOrNull true
                            }
                        }
                        @Suppress("UNREACHABLE_CODE") true
                    }
                    if (endedEarly != null) return@awaitEachGesture
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (folderHit != null) {
                        // Released in place: the icon picker, as before. Moved: reorder or trash.
                        var moving = false
                        var lastSlot: String? = null
                        drag.pos = start
                        drag.hover = null
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            c.consume()
                            if (!c.pressed) break
                            drag.pos = c.position + currentOrigin
                            if (!moving && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                moving = true
                                model.draggingFolder = folderHit
                            }
                            if (!moving) continue
                            val trash = drag.targets[TRASH]?.contains(drag.pos) == true
                            val over = if (trash) TRASH else null
                            if (over != drag.hover) {
                                drag.hover = over
                                if (over != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (!trash) {
                                // Bounds lag one layout behind a move, so act only when the
                                // finger reaches a different folder.
                                val slot = drag.folders.entries.firstOrNull { it.key != folderHit && it.value.contains(drag.pos) }?.key
                                val fresh = slot != lastSlot
                                lastSlot = slot
                                if (slot != null && fresh) {
                                    model.moveFolder(folderHit, model.folders.indexOf(slot))
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                        when {
                            !moving -> model.folderIconFor = folderHit
                            drag.hover == TRASH -> model.deletingFolder = folderHit
                        }
                        model.commitFolderOrder()
                        drag.hover = null
                        model.draggingFolder = null
                        return@awaitEachGesture
                    }
                    hit!!
                    drag.pos = start
                    drag.hover = null
                    model.dragging = hit.first
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        c.consume()
                        if (!c.pressed) break
                        drag.pos = c.position + currentOrigin
                        val over = drag.targetAt(drag.pos)
                        if (over != drag.hover) {
                            drag.hover = over
                            if (over != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    val app = hit.first
                    when (val target = drag.hover) {
                        null -> Unit
                        TRASH -> model.deleting = app
                        else -> model.moveApp(app, target)
                    }
                    drag.hover = null
                    model.dragging = null
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            val dragged = model.dragging
            val hint = when {
                dragged != null -> "Drop ${dragged.label} on a folder, or on the trash above"
                model.draggingFolder != null -> "Drag to a new place, or onto the trash above"
                else -> null
            }
            if (hint != null) {
                Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
                    Text(hint, style = txt(12.sp, 500, Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                LetterStrip(model.letter, apps.map { it.letter }.toSet()) { c ->
                    model.letter = c
                    if (c != null) { model.openFolder = null; model.appQuery = "" }
                }
            }
            Spacer(Modifier.height(6.dp))
            val letter = model.letter
            val folder = model.openFolder
            val query = fold(model.appQuery.trim())
            Column(Modifier.weight(1f).fillMaxWidth()) { when {
                dragged != null -> FolderGrid(apps, model, drag, dropMode = true)
                query.isNotEmpty() -> {
                    val matches = apps.mapNotNull { a ->
                        val name = fold(a.label)
                        when {
                            name.startsWith(query) -> 0 to a
                            name.split(' ', '-', '.', '_').any { it.startsWith(query) } -> 1 to a
                            query in name -> 2 to a
                            else -> null
                        }
                    }.sortedBy { it.first }.map { it.second }
                    if (matches.isEmpty()) Text("No apps match \"${model.appQuery.trim()}\".", style = txt(13.sp, 400, Muted), modifier = Modifier.padding(12.dp))
                    AppGrid(matches, model, drag)
                    // Cleared before launching, or returning home would launch it again.
                    val only = matches.singleOrNull()
                    val focus = androidx.compose.ui.platform.LocalFocusManager.current
                    androidx.compose.runtime.LaunchedEffect(only?.key) {
                        if (only == null) return@LaunchedEffect
                        kotlinx.coroutines.delay(350)
                        focus.clearFocus()
                        model.appQuery = ""
                        model.apps.launch(only)
                    }
                }
                letter != null -> {
                    val matches = apps.filter { it.letter == letter }
                    if (matches.isEmpty()) Text("No apps start with $letter.", style = txt(13.sp, 400, Muted), modifier = Modifier.padding(12.dp))
                    AppGrid(matches, model, drag)
                }
                folder != null -> FolderView(folder, apps.filter { model.folderOf(it) == folder }, model, drag)
                else -> FolderGrid(apps, model, drag, dropMode = false)
            } }
            if (hint == null) {
                Spacer(Modifier.height(8.dp))
                SearchField(model.appQuery) { q ->
                    model.appQuery = q
                    if (q.isNotBlank()) { model.letter = null; model.openFolder = null }
                }
            }
        }
        // The app follows the finger while it is dragged.
        model.dragging?.let { app ->
            val density = LocalDensity.current
            val half = with(density) { 30.dp.toPx() }
            Image(
                app.icon, null,
                Modifier
                    .offset { IntOffset((drag.pos.x - origin.x - half).roundToInt(), (drag.pos.y - origin.y - half * 1.6f).roundToInt()) }
                    .size(60.dp)
                    .shadow(16.dp, CircleShape),
            )
        }
        model.draggingFolder?.let { id ->
            val density = LocalDensity.current
            val half = with(density) { 36.dp.toPx() }
            val theme = LocalLauncherTheme.current
            val shape = rounded(22.dp)
            Box(
                Modifier
                    .offset { IntOffset((drag.pos.x - origin.x - half).roundToInt(), (drag.pos.y - origin.y - half * 1.6f).roundToInt()) }
                    .size(72.dp)
                    .shadow(16.dp, shape)
                    .clip(shape)
                    .background(Palette.Slate)
                    .background(Brush.linearGradient(listOf(theme.card.copy(alpha = 0.45f), Palette.Slate)))
                    .border(2.dp, theme.accent, shape),
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.folder(model.folderIcons[id] ?: defaultFolderIcon(id)), null, Modifier.size(30.dp), tint = Palette.Text) }
        }
    }
    model.deleting?.let { DeleteAppSheet(it, model) }
    model.deletingFolder?.let { DeleteFolderSheet(it, apps.count { a -> model.folderOf(a) == it }, model) }
}

/** A folder opened inside the tab, so its apps can be dragged out to other folders. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderView(name: String, apps: List<AppEntry>, model: HomeModel, drag: AppDrag) {
    val haptics = LocalHapticFeedback.current
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(circle()).clickable(role = Role.Button, onClickLabel = "Back to folders") { model.openFolder = null },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Back, "Back", Modifier.size(22.dp), tint = Palette.Text) }
            Box(
                Modifier.size(44.dp).clip(rounded(14.dp))
                    .combinedClickable(onClick = {}, onLongClickLabel = "Change icon", onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress); model.folderIconFor = name
                    })
                    .semantics { contentDescription = "${folderLabel(name)} folder" },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.folder(model.folderIcons[name] ?: defaultFolderIcon(name)), null, Modifier.size(26.dp), tint = Palette.Text) }
            Spacer(Modifier.weight(1f))
            Text(if (apps.size == 1) "1 app" else "${apps.size} apps", style = txt(12.sp, 400, Muted), modifier = Modifier.padding(end = 8.dp))
        }
        Spacer(Modifier.height(6.dp))
        if (apps.isEmpty()) {
            Text("Empty. Pick a letter, hold an app and drag it onto this folder.", style = txt(13.sp, 400, Muted), modifier = Modifier.padding(12.dp))
        }
        AppGrid(apps, model, drag)
    }
}

/** Dropped on the trash: he chooses between leaving the home screen and uninstalling. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DeleteAppSheet(app: AppEntry, model: HomeModel) {
    val inFolder = model.folderOf(app)
    androidx.compose.material3.ModalBottomSheet(
        shape = sheetShape(),
        onDismissRequest = { model.deleting = null },
        containerColor = Palette.Slate,
        scrimColor = Color.Black.copy(alpha = 0.55f),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(app.icon, null, Modifier.size(48.dp))
                Spacer(Modifier.width(14.dp))
                Text(app.label, style = txt(20.sp, 500))
            }
            Choice(
                "Remove from home screen",
                if (inFolder != null) "Takes it out of its folder. It stays installed and in the letter row." else "It is not in a folder already. It stays in the letter row.",
                enabled = inFolder != null,
            ) { model.moveApp(app, null); model.deleting = null }
            Choice(
                "Uninstall",
                if (app.system) "Preinstalled app: Android does not let it be uninstalled. It can be disabled in system settings." else "Android will ask you to confirm.",
                enabled = !app.system,
            ) { model.apps.uninstall(app); model.deleting = null }
            ActionPill("Cancel", filled = false) { model.deleting = null }
        }
    }
}

/** Dropped a folder on the trash: confirm, since its apps leave the home screen. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DeleteFolderSheet(id: String, count: Int, model: HomeModel) {
    androidx.compose.material3.ModalBottomSheet(
        shape = sheetShape(),
        onDismissRequest = { model.deletingFolder = null },
        containerColor = Palette.Slate,
        scrimColor = Color.Black.copy(alpha = 0.55f),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(LineIcons.folder(model.folderIcons[id] ?: defaultFolderIcon(id)), null, Modifier.size(40.dp), tint = Palette.Text)
                Spacer(Modifier.width(14.dp))
                Text("Delete this folder?", style = txt(20.sp, 500))
            }
            Choice(
                "Delete folder",
                when (count) {
                    0 -> "It is empty."
                    1 -> "Its app stays installed and in the letter row."
                    else -> "Its $count apps stay installed and in the letter row."
                },
                enabled = true,
            ) { model.deleteFolder(id) }
            ActionPill("Cancel", filled = false) { model.deletingFolder = null }
        }
    }
}

@Composable
private fun Choice(title: String, sub: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = rounded(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(Palette.Wash.copy(alpha = 0.05f))
            .border(1.dp, Hairline, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(14.dp),
    ) {
        Text(title, style = txt(15.sp, 600))
        Text(sub, style = txt(12.sp, 400, Muted))
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    val theme = LocalLauncherTheme.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val shape = rounded(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(shape)
            .background(Palette.Wash.copy(alpha = 0.05f))
            .border(1.dp, Hairline, shape)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LineIcons.Search, null, Modifier.size(18.dp), tint = Muted)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text("Search apps", style = txt(14.sp, 400, Muted))
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = { onChange(it.take(40)) },
                singleLine = true,
                textStyle = txt(14.sp, 500),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(theme.accent),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search apps by name" },
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(32.dp).clip(circle()).clickable(role = Role.Button, onClickLabel = "Clear search") {
                    onChange(""); focus.clearFocus()
                },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Close, "Clear", Modifier.size(16.dp), tint = Muted) }
        }
    }
}

/**
 * '#' and all 26 letters on one thin row, no boxes. The whole strip is one touch area: touch and
 * drag to scrub, with a balloon above the finger showing the letter, like the key preview
 * on a phone keyboard. The apps follow the letter under the finger. A plain tap on the
 * selected letter goes back to the folders.
 */
@Composable
private fun LetterStrip(selected: Char?, available: Set<Char>, onPick: (Char?) -> Unit) {
    val theme = LocalLauncherTheme.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var scrub by remember { mutableStateOf<Char?>(null) }
    var fingerX by remember { mutableStateOf(0f) }
    var widthPx by remember { mutableStateOf(1) }
    val current by rememberUpdatedState(selected)
    fun letterAt(x: Float) = LETTERS[(x / widthPx * LETTERS.size).toInt().coerceIn(0, LETTERS.lastIndex)]

    Box(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .semantics { contentDescription = "Apps by letter. Touch and slide to pick a letter." }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val before = current
                    var c = letterAt(down.position.x)
                    var moved = false
                    fingerX = down.position.x
                    scrub = c
                    if (c != before) onPick(c)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        fingerX = change.position.x
                        val next = letterAt(change.position.x)
                        if (next != c) {
                            moved = true
                            c = next
                            scrub = c
                            onPick(c)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    // A plain tap on the letter already selected returns to the folders.
                    if (!moved && before == c) onPick(null)
                    scrub = null
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth()) {
            LETTERS.forEach { c ->
                val color = when (c) {
                    scrub ?: selected -> theme.accentLight
                    in available -> Palette.Text.copy(alpha = 0.78f)
                    else -> Palette.Text.copy(alpha = 0.25f)
                }
                Text(
                    c.toString(),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = txt(11.5.sp, if (c == (scrub ?: selected)) 700 else 500, color),
                )
            }
        }
        scrub?.let { c ->
            // The balloon floats above the strip, centred on the finger.
            val bw = with(density) { 56.dp.roundToPx() }
            val bh = with(density) { 64.dp.roundToPx() }
            val gap = with(density) { 10.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset((fingerX - bw / 2f).roundToInt().coerceIn(0, widthPx - bw), -bh - gap),
                properties = PopupProperties(focusable = false, clippingEnabled = false),
            ) {
                Box(
                    Modifier
                        .size(56.dp, 64.dp)
                        .shadow(12.dp, rounded(18.dp))
                        .clip(rounded(18.dp))
                        .background(Palette.Slate)
                        .background(theme.heroBrush())
                        .border(1.dp, theme.accent.copy(alpha = 0.5f), rounded(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(c.toString(), style = txt(30.sp, 500, if (c in available) Palette.Text else Muted))
                }
            }
        }
    }
}

/** One cell of the folder grid. */
private sealed interface Cell {
    data class Folder(val id: String) : Cell
    data object Add : Cell
    data object Settings : Cell
    data object Empty : Cell
}

@Composable
private fun FolderGrid(apps: List<AppEntry>, model: HomeModel, drag: AppDrag, dropMode: Boolean) {
    val byFolder = apps.groupBy { model.folderOf(it) }
    val cells: List<Cell> = model.folders.map { Cell.Folder(it) } + Cell.Add + Cell.Settings
    val rows = cells.chunked(4).map { it + List(4 - it.size) { Cell.Empty } }
    // Rows share the height so the grid fills the tab; past what fits, it scrolls.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rowHeight = maxOf(maxHeight / rows.size, 84.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth().height(rowHeight), verticalAlignment = Alignment.CenterVertically) {
                    row.forEach { cell ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            when (cell) {
                                is Cell.Folder -> key(cell.id) {
                                    FolderTile(
                                        cell.id, byFolder[cell.id] ?: emptyList(), model.folderIcons[cell.id] ?: defaultFolderIcon(cell.id),
                                        onClick = { model.openFolder = cell.id },
                                        drag = drag,
                                        dropMode = dropMode,
                                        lifted = model.draggingFolder == cell.id,
                                    )
                                }
                                Cell.Add -> if (dropMode || model.draggingFolder != null) Spacer(Modifier.size(72.dp)) else AddFolderTile { model.createFolder() }
                                Cell.Settings -> if (dropMode || model.draggingFolder != null) Spacer(Modifier.size(72.dp)) else SettingsTile { model.showSettings = true }
                                Cell.Empty -> Spacer(Modifier.size(72.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A folder is only its icon (decided 16 Nov 2026). Hold to choose the icon, hold and drag
 * to move it or onto the trash; the Apps tab gesture handles both. While an app is dragged
 * it is a drop target.
 */
@Composable
private fun FolderTile(id: String, apps: List<AppEntry>, icon: String, onClick: () -> Unit, drag: AppDrag, dropMode: Boolean, lifted: Boolean) {
    val theme = LocalLauncherTheme.current
    val shape = rounded(22.dp)
    val over = dropMode && drag.hover == id
    DisposableEffect(id) { onDispose { drag.targets.remove(id); drag.folders.remove(id) } }
    Box(
        Modifier
            .size(72.dp)
            .scale(if (over) 1.12f else 1f)
            .alpha(if (lifted) 0.25f else 1f)
            .onGloballyPositioned {
                val r = it.boundsInRoot()
                drag.folders[id] = r
                if (dropMode) drag.targets[id] = r else drag.targets.remove(id)
            }
            .clip(shape)
            .background(Brush.linearGradient(listOf(theme.card.copy(alpha = 0.26f), Palette.Slate.copy(alpha = 0.62f))))
            .then(if (over) Modifier.background(theme.accent.copy(alpha = 0.25f)) else Modifier)
            .border(if (over) 2.dp else 1.dp, if (over) theme.accent else Palette.Wash.copy(alpha = 0.14f), shape)
            .clickable(onClickLabel = "Open", onClick = onClick)
            .semantics { contentDescription = "${folderLabel(id)} folder, ${apps.size} apps. Hold to change the icon, hold and drag to move or delete it." },
        contentAlignment = Alignment.Center,
    ) {
        Icon(LineIcons.folder(icon), null, Modifier.size(30.dp), tint = if (apps.isEmpty()) Muted else Palette.Text.copy(alpha = 0.92f))
    }
}

/** The first folders have names; new ones only exist as icons. */
fun folderLabel(id: String) = if (id in Folders.names) id else "New"

@Composable
private fun AddFolderTile(onClick: () -> Unit) {
    val shape = rounded(22.dp)
    Box(
        Modifier.size(72.dp).clip(shape).border(1.dp, Palette.Wash.copy(alpha = 0.14f), shape)
            .clickable(role = Role.Button, onClickLabel = "New folder", onClick = onClick)
            .semantics { contentDescription = "New folder" },
        contentAlignment = Alignment.Center,
    ) { Icon(LineIcons.Plus, null, Modifier.size(26.dp), tint = Muted) }
}

@Composable
private fun SettingsTile(onClick: () -> Unit) {
    val shape = rounded(22.dp)
    Box(
        Modifier.size(72.dp).clip(shape).background(Palette.Wash.copy(alpha = 0.04f)).border(1.dp, Palette.Wash.copy(alpha = 0.10f), shape)
            .clickable(role = Role.Button, onClickLabel = "Open settings", onClick = onClick)
            .semantics { contentDescription = "Settings" },
        contentAlignment = Alignment.Center,
    ) { Icon(LineIcons.Gear, null, Modifier.size(26.dp), tint = Muted) }
}

@Composable
fun AppGrid(apps: List<AppEntry>, model: HomeModel, drag: AppDrag, modifier: Modifier = Modifier) {
    LazyVerticalGrid(GridCells.Fixed(4), modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(apps, key = { it.key }) { app ->
            DisposableEffect(app.key) { onDispose { drag.tiles.remove(app.key) } }
            Column(
                Modifier
                    .onGloballyPositioned { drag.tiles[app.key] = app to it.boundsInRoot() }
                    .clip(rounded(14.dp))
                    .clickable(role = Role.Button, onClickLabel = "Open ${app.label}") {
                        // Come back to a clean home: no folder left open.
                        model.openFolder = null
                        model.apps.launch(app)
                    }
                    .semantics { contentDescription = "${app.label}. Hold and drag to move it to a folder or the trash." }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(app.icon, null, Modifier.size(52.dp))
                Spacer(Modifier.height(5.dp))
                Text(app.label, style = txt(11.5.sp, 400), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}
