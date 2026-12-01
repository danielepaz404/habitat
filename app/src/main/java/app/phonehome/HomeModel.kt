package app.phonehome

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import app.phonehome.apps.AppsRepository
import app.phonehome.apps.Folders
import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Task
import app.phonehome.data.Tasks
import app.phonehome.data.LocalRepository
import app.phonehome.data.QuestRepository
import app.phonehome.data.PhoneCalendarAgenda
import app.phonehome.data.Seed
import app.phonehome.data.Sync
import app.phonehome.data.WeatherRepository
import app.phonehome.ui.AppDrag
import app.phonehome.ui.Themes
import app.phonehome.ui.Active
import java.time.LocalDate

enum class Tab { Agenda, Quests, Apps }

private const val NONE = "-"

class HomeModel(app: Application) : AndroidViewModel(app) {
    val repo = LocalRepository(app)
    /** Laptop sync through Firestore; off until he signs in with Google in Settings. */
    val sync = Sync(app, repo)
    val apps = AppsRepository(app)
    val agenda = PhoneCalendarAgenda(app)
    val weather = WeatherRepository(app)

    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var themeId by mutableStateOf(prefs.getString("theme", Themes.Plum.id)!!)
        private set

    init { Active.theme = Themes.byId(themeId) }
    var tab by mutableStateOf(Tab.Agenda)
    var showSettings by mutableStateOf(false)
    /** The habit whose window is open (hold on its button). */
    var habitSheet by mutableStateOf<String?>(null)
    var addingHabit by mutableStateOf(false)
    /** The folder whose icon picker is open (hold on the folder). */
    var folderIconFor by mutableStateOf<String?>(null)
    var openFolder by mutableStateOf<String?>(null)
    var letter by mutableStateOf<Char?>(null)
    var appQuery by mutableStateOf("")
    /** The task sheet: "" for a new task, a task id to edit one, null when closed. */
    var taskSheet by mutableStateOf<String?>(null)
    var showAllTasks by mutableStateOf(false)
    /** What the last swipe did, with how to take it back. Shown for a few seconds. */
    var undo by mutableStateOf<Pair<String, () -> Unit>?>(null)
    /** The goal whose cost sheet is open. */
    var costFor by mutableStateOf<String?>(null)
    /** The goal sheet: "" for a new goal, a goal id to edit one, null when closed. */
    var questSheet by mutableStateOf<String?>(null)

    /**
     * Quests on or off (asked for on 29 Nov 2026). Off hides the Quests tab and the points
     * on habits; nothing is deleted, and turning it back on shows everything as it was.
     */
    var questsOn by mutableStateOf(prefs.getBoolean("quests", true))
        private set

    fun switchQuests(on: Boolean) {
        questsOn = on
        prefs.edit().putBoolean("quests", on).apply()
        if (!on && tab == Tab.Quests) tab = Tab.Agenda
    }

    private val folderPrefs = app.getSharedPreferences("folders", Context.MODE_PRIVATE)
    val folderIcons = androidx.compose.runtime.mutableStateMapOf<String, String>().apply {
        folderPrefs.all.forEach { (k, v) -> if (v is String) put(k, v) }
    }

    /** Where he put each app: folder name, or NONE for "removed from the home screen". */
    private val assignPrefs = app.getSharedPreferences("assign", Context.MODE_PRIVATE)
    val assignments = androidx.compose.runtime.mutableStateMapOf<String, String>().apply {
        assignPrefs.all.forEach { (k, v) -> if (v is String) put(k, v) }
    }

    /**
     * His folders in the order he arranged them. The first eleven keep their old names as
     * ids so earlier assignments and icons still apply; new ones get a generated id. A missing
     * key means the defaults, an empty value means he deleted them all.
     */
    val folders = androidx.compose.runtime.mutableStateListOf<String>().apply {
        val saved = prefs.getString("folderOrder", null)
        addAll(saved?.split("\n")?.filter { it.isNotBlank() } ?: Folders.names)
    }

    private fun saveFolders() = prefs.edit().putString("folderOrder", folders.joinToString("\n")).apply()

    fun folderOf(a: app.phonehome.apps.AppEntry): String? = when (val f = assignments[a.key]) {
        null -> app.phonehome.apps.Folders.folderFor(a.category)
        NONE -> null
        else -> f
    }?.takeIf { it in folders }

    /** The folder being dragged to a new place or to the trash, and the one waiting for confirmation. */
    var draggingFolder by mutableStateOf<String?>(null)
    var deletingFolder by mutableStateOf<String?>(null)

    /** Live reorder while dragging: the dragged folder takes the slot under the finger. */
    fun moveFolder(id: String, to: Int) {
        val from = folders.indexOf(id)
        if (from < 0 || to !in folders.indices || from == to) return
        folders.removeAt(from)
        folders.add(to, id)
    }

    fun commitFolderOrder() = saveFolders()

    /** A new empty folder at the end; he picks its icon right away. */
    fun createFolder() {
        val id = "f" + System.currentTimeMillis().toString(36)
        folders.add(id)
        saveFolders()
        folderIconFor = id
    }

    /** Its apps stay installed and in the letter row; they just leave the home screen. */
    fun deleteFolder(id: String) {
        folders.remove(id)
        saveFolders()
        val e = assignPrefs.edit()
        assignments.filterValues { it == id }.keys.toList().forEach { k -> assignments[k] = NONE; e.putString(k, NONE) }
        e.apply()
        folderIcons.remove(id)
        folderPrefs.edit().remove(id).apply()
        if (openFolder == id) openFolder = null
        if (folderIconFor == id) folderIconFor = null
        deletingFolder = null
    }

    fun moveApp(a: app.phonehome.apps.AppEntry, folder: String?) {
        val v = folder ?: NONE
        assignments[a.key] = v
        assignPrefs.edit().putString(a.key, v).apply()
    }

    /** The app being dragged, and the one waiting for remove-or-uninstall. */
    var dragging by mutableStateOf<app.phonehome.apps.AppEntry?>(null)
    var deleting by mutableStateOf<app.phonehome.apps.AppEntry?>(null)
    /** Where app tiles and drop targets are, shared by the Apps tab and the trash card. */
    val appDrag = AppDrag()

    fun setFolderIcon(folder: String, icon: String) {
        folderIcons[folder] = icon
        folderPrefs.edit().putString(folder, icon).apply()
    }

    /** The weather app a tap on the weather opens, picked in Settings (decided 20 Nov 2026: C). */
    var weatherApp by mutableStateOf(prefs.getString("weatherApp", null))
        private set

    fun pickWeatherApp(pkg: String) {
        weatherApp = pkg
        prefs.edit().putString("weatherApp", pkg).apply()
    }

    /** Installed apps that look like weather apps, by name or package. */
    fun weatherApps(all: List<app.phonehome.apps.AppEntry>) =
        all.filter { it.label.contains("weather", ignoreCase = true) || it.packageName.contains("weather", ignoreCase = true) }
            .distinctBy { it.packageName }

    /** His pick if still installed, else The Weather Channel, else the first weather app. */
    fun currentWeatherApp(all: List<app.phonehome.apps.AppEntry>): app.phonehome.apps.AppEntry? {
        val list = weatherApps(all)
        return list.firstOrNull { it.packageName == weatherApp } ?: list.firstOrNull { it.packageName == "com.weather.Weather" } ?: list.firstOrNull()
    }

    /** Temperature unit: "auto" follows the phone's region, or "c" / "f" (29 Nov 2026). */
    var tempUnit by mutableStateOf(prefs.getString("tempUnit", "auto")!!)
        private set

    fun pickTempUnit(u: String) {
        tempUnit = u
        prefs.edit().putString("tempUnit", u).apply()
    }

    fun fahrenheit(): Boolean = when (tempUnit) {
        "f" -> true
        "c" -> false
        else -> app.phonehome.data.OpenMeteo.fahrenheit()
    }

    fun setTheme(id: String) {
        themeId = id
        Active.theme = Themes.byId(id)
        prefs.edit().putString("theme", id).apply()
    }

    /** Home pressed while already home: back to the default view, like any launcher. */
    fun goHome() {
        tab = Tab.Agenda
        showSettings = false
        habitSheet = null
        addingHabit = false
        folderIconFor = null
        deletingFolder = null
        openFolder = null
        letter = null
        costFor = null
        questSheet = null
        taskSheet = null
        showAllTasks = false
        undo = null
        asking.clear()
    }

    /** Back closes the top layer. On the bare home screen it does nothing. */
    fun back(): Boolean = when {
        asking.isNotEmpty() -> { asking.clear(); true }
        taskSheet != null -> { taskSheet = null; true }
        showAllTasks -> { showAllTasks = false; true }
        habitSheet != null -> { habitSheet = null; true }
        addingHabit -> { addingHabit = false; true }
        folderIconFor != null -> { folderIconFor = null; true }
        deleting != null -> { deleting = null; true }
        deletingFolder != null -> { deletingFolder = null; true }
        costFor != null -> { costFor = null; true }
        questSheet != null -> { questSheet = null; true }
        openFolder != null -> { openFolder = null; true }
        showSettings -> { showSettings = false; true }
        letter != null -> { letter = null; true }
        tab != Tab.Agenda -> { tab = Tab.Agenda; true }
        else -> false
    }

    private fun today() = Game.ymd(LocalDate.now())
    /** Habits use the habit day, which turns over at his "new day starts" time (30 Nov 2026). */
    private fun habitDay() = Game.habitDay(java.time.LocalDateTime.now(), repo.state.value.config)

    /**
     * The morning question (30 Nov 2026): the first time the phone is used on a new habit
     * day, each habit left unfinished the day before is offered one last tick. Asked once
     * per day; [askDay] is the day being asked about, [asking] the habits still to ask.
     */
    val asking = androidx.compose.runtime.mutableStateListOf<String>()
    var askDay by mutableStateOf("")
        private set
    var askTotal by mutableStateOf(0)
        private set

    fun checkYesterday(day: String) {
        if (prefs.getString("askedDay", null) == day) return
        prefs.edit().putString("askedDay", day).apply()
        val yesterday = Game.addDays(day, -1)
        askDay = yesterday
        asking.clear()
        asking.addAll(Game.unfinished(repo.state.value, yesterday).map { it.id })
        askTotal = asking.size
    }

    fun answerYesterday(id: String, done: Boolean) {
        if (done) repo.update { Game.finish(it, id, askDay) }
        asking.remove(id)
    }

    fun skipYesterday() = asking.clear()

    fun setDayStart(hm: String) = repo.update { Game.setDayStart(it, hm) }

    fun quick(id: String) = repo.update { Game.quickAction(it, id, habitDay()) }
    fun addAmount(id: String, ml: Int) = repo.update { Game.addWater(it, id, ml, habitDay()) }
    fun setCount(id: String, n: Int) = repo.update { Game.setCount(it, id, n, habitDay()) }
    fun rename(id: String, title: String) = repo.update { Game.rename(it, id, title) }
    fun setHabitIcon(id: String, icon: String) = repo.update { Game.setIcon(it, id, icon) }
    fun setPerDay(id: String, n: Int) = repo.update { Game.setPerDay(it, id, n, habitDay()) }
    fun setPoints(id: String, n: Int) = repo.update { Game.setPoints(it, id, n, habitDay()) }
    fun setTime(id: String, k: Int, hm: String) = repo.update { Game.setTime(it, id, k, hm) }
    fun setDay(wake: String, sleep: String) = repo.update { Game.setDay(it, wake, sleep) }
    fun setQuick(id: String, ml: Int) = repo.update { Game.setQuick(it, id, ml) }
    fun setTarget(id: String, ml: Int) = repo.update { Game.setTarget(it, id, ml, habitDay()) }
    fun setSchedule(id: String, weekdays: List<Int>, perWeek: Int?) = repo.update { Game.setSchedule(it, id, weekdays, perWeek) }
    fun removeHabit(id: String) = repo.update { Game.remove(it, id) }
    fun restoreHabit(id: String) = repo.update { Game.restore(it, id) }
    fun addHabit(title: String, icon: String, perDay: Int, weekdays: List<Int>, perWeek: Int?, amount: Boolean, target: Int, quick: Int, points: Int) =
        repo.update { Game.addHabit(it, title, icon, perDay, weekdays, perWeek, amount, target, quick, points, habitDay()) }
    fun addQuest(title: String, area: String, weeks: Int, xp: Int, why: String, steps: List<String>, cost: Int?, idea: Boolean) =
        repo.update { Game.addQuest(it, title, area, weeks, xp, why, steps, cost, idea) }
    fun editQuest(id: String, title: String, area: String, weeks: Int, xp: Int, why: String, steps: List<app.phonehome.data.Step>) =
        repo.update { Game.editQuest(it, id, title, area, weeks, xp, why, steps) }
    fun deleteQuest(id: String) = repo.update { Game.deleteQuest(it, id) }
    fun unlock(id: String) = repo.update { Game.unlock(it, id, today()) }
    fun start(id: String) = repo.update { Game.start(it, id, today()) }
    fun toggleStep(id: String, i: Int) = repo.update { Game.toggleStep(it, id, i) }
    fun complete(id: String) = repo.update { Game.complete(it, id, today()) }
    fun extend(id: String) = repo.update { Game.extend(it, id, today()) }
    fun promote(id: String) = repo.update { Game.promote(it, id) }
    fun setCost(id: String, cost: Int) = repo.update { Game.setCost(it, id, cost) }

    // ---------- agenda tasks ----------

    fun addTask(t: Task) = repo.update { Tasks.add(it, t.copy(id = "t" + System.currentTimeMillis().toString(36)), today()) }
    fun editTask(t: Task) = repo.update { Tasks.edit(it, t, today()) }
    fun deleteTask(id: String) = repo.update { Tasks.delete(it, id) }

    private fun taskSwipe(id: String, label: String, f: (AppState) -> AppState) {
        val before = repo.state.value.tasks.firstOrNull { it.id == id } ?: return
        repo.update(f)
        undo = label to { repo.update { Tasks.restore(it, before) } }
    }

    fun taskDone(id: String) = taskSwipe(id, "Done") { Tasks.done(it, id, today()) }
    fun taskTomorrow(id: String) = taskSwipe(id, "Moved to tomorrow") { Tasks.postpone(it, id, today()) }

    fun eventDone(key: String) {
        val day = today()
        repo.update { Tasks.markEvent(it, key, day) }
        undo = "Done" to { repo.update { Tasks.markEvent(it, key, day, done = false) } }
    }
}
