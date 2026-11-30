package app.phonehome.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/*
 * Same document shape as the web version and as Firestore (docs/SPEC.md section 6),
 * so a later Firestore repository can store these classes as they are.
 */

@Serializable
data class Step(val t: String, val done: Boolean = false)

@Serializable
data class Quest(
    val id: String,
    val title: String,
    val area: String = "Life",
    val weeks: Int = 1,
    val xp: Int = 100,
    /** queue, active, done or idea */
    val status: String = "queue",
    val order: Int = 0,
    val source: String = "you",
    val why: String = "",
    val steps: List<Step> = emptyList(),
    val startedAt: String? = null,
    val deadline: String? = null,
    val doneAt: String? = null,
    val earnedXp: Int? = null,
    /**
     * Points spent to unlock this goal. He sets it himself by the money and effort the goal
     * needs (decided 16 Nov 2026). Null means not set yet, and the goal cannot be unlocked.
     */
    val unlockCost: Int? = null,
)

@Serializable
data class Habit(
    val id: String,
    val title: String,
    /** amount or tick */
    val kind: String = "tick",
    /** active, waiting or kept */
    val status: String = "active",
    val order: Int = 0,
    val keepHits: Int = 21,
    val target: Int? = null,
    val goal: Int? = null,
    val step: Int? = null,
    val targetSince: String = "",
    val parts: List<String> = emptyList(),
    val note: String = "",
    /** Schedule: the ISO weekdays it is expected (1 Monday to 7 Sunday)... */
    val days: List<Int> = emptyList(),
    /** ...or how many times a week. Neither set means every day. */
    val perWeek: Int? = null,
    /** Tick habits: how many times a day (meds twice a day, for example). */
    val perDay: Int = 1,
    /** Amount habits: what one quick press adds, in ml. */
    val quick: Int = 250,
    /** Icon key from LineIcons.habitIcons. */
    val icon: String = "",
    /**
     * Tick habits: when each of the day's times is expected, HH:mm (decided 19 Nov 2026:
     * sunscreen 07:30, meds 22:00). Times without one are spread over his waking hours.
     */
    val times: List<String> = emptyList(),
    /** Points for each day it is done. He sets it per habit (decided 19 Nov 2026). */
    val points: Int = 5,
    /** The habit day it was added, so the morning question never asks about days before it. Empty for older habits. */
    val since: String = "",
)

@Serializable
data class Day(
    /** Keyed by habit id: a number of ml, true, or an object of parts. */
    val vals: Map<String, JsonElement> = emptyMap(),
    /** The target in force that day, keyed by habit id. */
    val targets: Map<String, Int> = emptyMap(),
    /** The points each habit was worth that day, so a later change does not rewrite history. */
    val pts: Map<String, Int> = emptyMap(),
    /**
     * Calendar events he swiped away as done that day, keyed by AgendaEvent.key. The phone's
     * calendar itself is never changed (decided 20 Nov 2026).
     */
    val events: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class Config(
    val restDays: Int = 7,
    val habitSlots: Int = 2,
    /** Which launcher migrations have run (Seed.migrate). */
    val schema: Int = 0,
    /**
     * His waking hours, HH:mm. Habits are paced across them (decided 19 Nov 2026). The
     * 16 hours from 07:00 to 23:00 are ASSUMED from his example until he sets them.
     */
    val wake: String = "07:00",
    val sleep: String = "23:00",
    /**
     * When a new habit day begins, HH:mm (asked for on 30 Nov 2026). Until then a habit
     * ticked after midnight still counts for the day before. 03:00 is ASSUMED as the default
     * because he picked it for himself; 00:00 is the plain calendar day.
     */
    val dayStart: String = "03:00",
)

/** One record per unlocked goal. The balance is derived from these, never stored. */
@Serializable
data class Unlock(val questId: String, val cost: Int, val at: String)

@Serializable
data class AppState(
    val config: Config = Config(),
    val quests: List<Quest> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val days: Map<String, Day> = emptyMap(),
    val unlocks: List<Unlock> = emptyList(),
    val tasks: List<Task> = emptyList(),
)

/**
 * A task on the agenda that is not on the calendar: taking out the trash, a haircut,
 * washing the bedsheets (asked for on 20 Nov 2026). Rules live in Tasks.
 */
@Serializable
data class Task(
    val id: String,
    val title: String,
    /** once, weekdays, every (every N days), monthly or yearly. */
    val repeat: String = "once",
    /**
     * once: its date. every: the date the count of days starts from. The others: the first
     * day it can happen. YYYY-MM-DD.
     */
    val date: String,
    /** weekdays: ISO days, 1 Monday to 7 Sunday. */
    val weekdays: List<Int> = emptyList(),
    /** every: the number of days between two times. */
    val every: Int = 7,
    /** monthly: the day of the month. Short months use their last day. */
    val monthDay: Int = 1,
    /** yearly: MM-DD. 29 Feb falls on 28 Feb in other years. */
    val yearDay: String = "",
    /** HH:mm, or null for the whole day. */
    val time: String? = null,
    /**
     * The date it is next shown on, YYYY-MM-DD. It stays on the agenda, in red, until he
     * marks it done or moves it. Null once a one-time task is done.
     */
    val next: String? = null,
    val doneAt: String? = null,
    val createdAt: String = "",
)
