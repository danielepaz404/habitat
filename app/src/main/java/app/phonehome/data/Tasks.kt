package app.phonehome.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Agenda tasks and the agenda colours (asked for on 20 Nov 2026). Pure functions: every rule
 * that depends on the date or the time takes it as an argument so tests can pin it.
 *
 * A task keeps one pending date, `next`. Swiping left marks it done: a one-time task ends,
 * a recurring one moves to its next date by its schedule. Swiping right moves it to the
 * next day, same time; the schedule after that is unchanged.
 */
object Tasks {
    const val ONCE = "once"
    const val WEEKDAYS = "weekdays"
    const val EVERY = "every"
    const val MONTHLY = "monthly"
    const val YEARLY = "yearly"

    private fun day(s: String): LocalDate = LocalDate.parse(s)
    private fun later(a: String, b: String) = if (a > b) a else b

    /** Whether the schedule puts the task on that date (moves aside). */
    fun occursOn(t: Task, d: LocalDate): Boolean {
        val start = day(t.date)
        if (d.isBefore(start)) return false
        return when (t.repeat) {
            WEEKDAYS -> d.dayOfWeek.value in t.weekdays
            EVERY -> ChronoUnit.DAYS.between(start, d) % t.every.coerceAtLeast(1) == 0L
            MONTHLY -> d.dayOfMonth == minOf(t.monthDay.coerceIn(1, 31), d.lengthOfMonth())
            YEARLY -> {
                val (m, dd) = monthDay(t) ?: return false
                d.monthValue == m && d.dayOfMonth == minOf(dd, d.lengthOfMonth())
            }
            else -> d == start
        }
    }

    private fun monthDay(t: Task): Pair<Int, Int>? = runCatching {
        val (m, d) = t.yearDay.split("-").map { it.toInt() }
        m to d
    }.getOrNull()?.takeIf { it.first in 1..12 && it.second in 1..31 }

    /** The first date on or after `from` the schedule puts it on, or null if none is left. */
    fun firstOnOrAfter(t: Task, from: String): String? {
        if (t.repeat == ONCE) return t.date.takeIf { it >= from }
        if (t.repeat == WEEKDAYS && t.weekdays.isEmpty()) return null
        var d = day(later(from, t.date))
        // Five years covers 29 Feb; every other schedule repeats well within it.
        repeat(5 * 366 + 1) {
            if (occursOn(t, d)) return d.toString()
            d = d.plusDays(1)
        }
        return null
    }

    /** What is on the agenda that day: due that day, or late from an earlier one. */
    fun dueOn(s: AppState, today: String): List<Task> = s.tasks.filter { val n = it.next; n != null && n <= today }

    /**
     * What a later day will hold, for the day picker (asked for on 1 Dec 2026): a task on its
     * pending date, and a recurring one on every date its schedule gives after that. Today
     * and earlier days hold nothing here: today is [dueOn], and done ones keep no history.
     */
    fun onDay(s: AppState, day: String, today: String): List<Task> {
        if (day <= today) return emptyList()
        val d = day(day)
        return s.tasks.filter { t ->
            val n = t.next ?: return@filter false
            n == day || (t.repeat != ONCE && n < day && occursOn(t, d))
        }.sortedWith(compareBy({ it.time != null }, { it.time ?: "" }))
    }

    /** The days from `from` to `to` that hold a task: due or late today, or [onDay] later. */
    fun days(s: AppState, from: String, to: String, today: String): Set<String> {
        val out = mutableSetOf<String>()
        if (today in from..to && dueOn(s, today).isNotEmpty()) out += today
        var d = day(later(from, Game.addDays(today, 1)))
        val last = day(to)
        while (!d.isAfter(last)) {
            if (onDay(s, d.toString(), today).isNotEmpty()) out += d.toString()
            d = d.plusDays(1)
        }
        return out
    }

    fun add(s: AppState, t: Task, today: String): AppState =
        s.copy(tasks = s.tasks + t.copy(createdAt = today, next = firstOnOrAfter(t, today) ?: t.date.takeIf { t.repeat == ONCE }))

    /**
     * Saves his edit. A change to the schedule puts it on its first date from today; a change
     * to the name or the time alone keeps where it is, moves included.
     */
    fun edit(s: AppState, t: Task, today: String): AppState = patch(s, t.id) { old ->
        val sameSchedule = old.repeat == t.repeat && old.date == t.date && old.weekdays == t.weekdays &&
            old.every == t.every && old.monthDay == t.monthDay && old.yearDay == t.yearDay
        if (sameSchedule) t.copy(next = old.next, doneAt = old.doneAt, createdAt = old.createdAt)
        else t.copy(next = firstOnOrAfter(t, today) ?: t.date.takeIf { t.repeat == ONCE }, doneAt = null, createdAt = old.createdAt)
    }

    fun delete(s: AppState, id: String): AppState = s.copy(tasks = s.tasks.filterNot { it.id == id })

    /** Swipe left. A late one counts as done today, and its next date comes after today. */
    fun done(s: AppState, id: String, today: String): AppState = patch(s, id) { t ->
        val n = t.next ?: return@patch t
        if (t.repeat == ONCE) t.copy(next = null, doneAt = today)
        else t.copy(next = firstOnOrAfter(t, Game.addDays(later(n, today), 1)), doneAt = today)
    }

    /** Swipe right: the next day, same time. A late one moves to tomorrow. */
    fun postpone(s: AppState, id: String, today: String): AppState = patch(s, id) { t ->
        val n = t.next ?: return@patch t
        t.copy(next = Game.addDays(later(n, today), 1))
    }

    /** Puts a task back as it was (undo). */
    fun restore(s: AppState, t: Task): AppState =
        if (s.tasks.any { it.id == t.id }) patch(s, t.id) { t } else s.copy(tasks = s.tasks + t)

    /** Swipe left on a calendar event: hidden from that day's agenda. */
    fun markEvent(s: AppState, key: String, today: String, done: Boolean = true): AppState {
        val d = s.days[today] ?: Day()
        val events = if (done) d.events + (key to true) else d.events - key
        return s.copy(days = s.days + (today to d.copy(events = events)))
    }

    fun eventDone(s: AppState, key: String, today: String): Boolean = s.days[today]?.events?.get(key) == true

    private fun patch(s: AppState, id: String, f: (Task) -> Task) =
        s.copy(tasks = s.tasks.map { if (it.id == id) f(it) else it })

    // ---------- colours ----------

    /** How close or late an event or task is. Shares the habit glow colours. */
    enum class Urgency { None, Soon, Late }

    /** ASSUMED: yellow from 30 minutes before. */
    const val SOON_MIN = 30
    /** Whole-day items go red at 22:00 (his rule); yellow from 20:00 is ASSUMED. */
    const val ALL_DAY_LATE = 22 * 60
    const val ALL_DAY_SOON = 20 * 60

    /**
     * startMin and endMin are minutes from midnight; null start means the whole day. Events
     * are yellow from 30 minutes before until they end and red after (ASSUMED: "after the
     * event time" read as after its end). Tasks have no end, so they pass end = start and
     * go red once their time has passed. Anything late from an earlier day is red.
     */
    fun urgency(startMin: Int?, endMin: Int?, nowMin: Int, lateFromBefore: Boolean = false): Urgency = when {
        lateFromBefore -> Urgency.Late
        startMin == null -> when {
            nowMin >= ALL_DAY_LATE -> Urgency.Late
            nowMin >= ALL_DAY_SOON -> Urgency.Soon
            else -> Urgency.None
        }
        nowMin > (endMin ?: startMin) -> Urgency.Late
        nowMin >= startMin - SOON_MIN -> Urgency.Soon
        else -> Urgency.None
    }

    fun minutes(hm: String?): Int? = hm?.let {
        runCatching { val (h, m) = it.split(":").map { p -> p.trim().toInt() }; h * 60 + m }.getOrNull()
    }
}
