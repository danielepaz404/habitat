package app.phonehome.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The game rules, ported from reference/side-quests-web.html. Pure functions: every rule
 * that depends on the date takes `today` so tests can pin it.
 */
object Game {
    const val XP_STEP = 10
    const val XP_HABIT = 5
    const val ON_TIME_BONUS = 0.25

    fun ymd(d: LocalDate): String = d.toString()
    private fun parse(s: String): LocalDate = LocalDate.parse(s)
    fun addDays(s: String, n: Long): String = ymd(parse(s).plusDays(n))
    private fun later(a: String, b: String) = if (a > b) a else b

    // ---------- habits ----------

    fun amountOf(h: Habit, day: Day?): Int =
        (day?.vals?.get(h.id) as? JsonPrimitive)?.intOrNull ?: 0

    /** Tick habits store a count per day; older data stored `true` for one. */
    fun countOf(h: Habit, day: Day?): Int {
        val v = day?.vals?.get(h.id) as? JsonPrimitive ?: return 0
        return v.intOrNull ?: if (v.booleanOrNull == true) 1 else 0
    }

    /** The expectation in force that day: ml for amounts, times for ticks. */
    fun targetOn(h: Habit, day: Day?): Int =
        day?.targets?.get(h.id) ?: if (h.kind == "amount") h.target ?: 0 else h.perDay

    /** What the habit was worth that day: frozen when first logged, older days earn the old 5. */
    fun pointsOn(h: Habit, day: Day?): Int = day?.pts?.get(h.id) ?: if (day?.vals?.containsKey(h.id) == true) XP_HABIT else h.points

    fun partDone(h: Habit, day: Day?, part: String): Boolean =
        ((day?.vals?.get(h.id) as? JsonObject)?.get(part) as? JsonPrimitive)?.booleanOrNull == true

    fun hit(h: Habit, day: Day?): Boolean {
        if (day == null) return false
        if (day.vals[h.id] == null) return false
        return when {
            h.kind == "amount" -> amountOf(h, day) >= targetOn(h, day)
            h.parts.isNotEmpty() -> h.parts.all { partDone(h, day, it) }
            else -> countOf(h, day) >= targetOn(h, day).coerceAtLeast(1)
        }
    }

    fun hitsIn(h: Habit, days: Map<String, Day>, n: Int, after: String, today: String): Int =
        (0 until n).count { i ->
            val d = addDays(today, -i.toLong())
            !(after.isNotEmpty() && d <= after) && hit(h, days[d])
        }

    fun canRaise(h: Habit, days: Map<String, Day>, today: String): Boolean =
        h.kind == "amount" && (h.target ?: 0) < (h.goal ?: 0) &&
            hitsIn(h, days, 7, h.targetSince, today) >= 5

    fun canKeep(h: Habit, days: Map<String, Day>, today: String): Boolean =
        h.status == "active" && (h.kind != "amount" || (h.target ?: 0) >= (h.goal ?: 0)) &&
            hitsIn(h, days, 28, "", today) >= h.keepHits

    // ---------- points ----------

    /** Everything earned, derived from the data (never a stored counter). */
    fun earnedXp(s: AppState): Int {
        var xp = 0
        s.quests.forEach { q ->
            xp += q.steps.count { it.done } * XP_STEP
            if (q.status == "done") xp += q.earnedXp ?: 0
        }
        s.days.values.forEach { day -> s.habits.forEach { h -> if (hit(h, day)) xp += pointsOn(h, day) } }
        return xp
    }

    fun spent(s: AppState): Int = s.unlocks.sumOf { it.cost }

    /** Spendable points: earned minus every unlock record. */
    fun balance(s: AppState): Int = earnedXp(s) - spent(s)

    /** Set by him per goal. Null until he sets it. */
    fun unlockCost(q: Quest): Int? = q.unlockCost

    fun isUnlocked(s: AppState, q: Quest): Boolean =
        q.status == "active" || q.status == "done" || s.unlocks.any { it.questId == q.id }

    fun canUnlock(s: AppState, q: Quest): Boolean {
        val cost = unlockCost(q) ?: return false
        return q.status == "queue" && !isUnlocked(s, q) && balance(s) >= cost
    }

    fun unlock(s: AppState, id: String, today: String): AppState {
        val q = s.quests.firstOrNull { it.id == id } ?: return s
        if (!canUnlock(s, q)) return s
        return s.copy(unlocks = s.unlocks + Unlock(q.id, unlockCost(q)!!, today))
    }

    /** Only a locked goal's cost can change; an unlock keeps the cost it was paid at. */
    fun setCost(s: AppState, id: String, cost: Int): AppState {
        val q = s.quests.firstOrNull { it.id == id } ?: return s
        if (isUnlocked(s, q) || cost < 0) return s
        return patch(s, id) { it.copy(unlockCost = cost) }
    }

    // ---------- quests ----------

    fun active(s: AppState): Quest? = s.quests.firstOrNull { it.status == "active" }
    fun queue(s: AppState): List<Quest> = s.quests.filter { it.status == "queue" }.sortedBy { it.order }
    fun ideas(s: AppState): List<Quest> = s.quests.filter { it.status == "idea" }.sortedBy { it.order }

    fun deadlineFor(start: String, weeks: Int): String = addDays(start, weeks.coerceAtLeast(1) * 7L - 1)

    /** One main quest at a time, and only an unlocked goal can start. */
    fun canStart(s: AppState, q: Quest): Boolean =
        q.status == "queue" && active(s) == null && isUnlocked(s, q)

    fun start(s: AppState, id: String, today: String): AppState {
        val q = s.quests.firstOrNull { it.id == id } ?: return s
        if (!canStart(s, q)) return s
        return patch(s, id) { it.copy(status = "active", startedAt = today, deadline = deadlineFor(today, it.weeks)) }
    }

    fun toggleStep(s: AppState, id: String, index: Int): AppState = patch(s, id) { q ->
        q.copy(steps = q.steps.mapIndexed { i, st -> if (i == index) st.copy(done = !st.done) else st })
    }

    fun completionXp(q: Quest, today: String): Int {
        val onTime = q.deadline != null && today <= q.deadline
        return q.xp + if (onTime) (q.xp * ON_TIME_BONUS).roundToInt() else 0
    }

    fun canComplete(q: Quest): Boolean = q.status == "active" && q.steps.all { it.done }

    fun complete(s: AppState, id: String, today: String): AppState = patch(s, id) { q ->
        if (!canComplete(q)) q else q.copy(status = "done", doneAt = today, earnedXp = completionXp(q, today))
    }

    /** Late is not punished: he can add a week. */
    fun extend(s: AppState, id: String, today: String): AppState = patch(s, id) { q ->
        if (q.status != "active") q else q.copy(deadline = addDays(later(q.deadline ?: today, today), 7))
    }

    /** Ideas are outside the queue until he promotes one. */
    fun promote(s: AppState, id: String): AppState {
        val last = queue(s).maxOfOrNull { it.order } ?: 0
        return patch(s, id) { if (it.status == "idea") it.copy(status = "queue", order = last + 1) else it }
    }

    /** A short id from the title, unique among the ids already used. */
    private fun slug(title: String, taken: (String) -> Boolean, fallback: String): String {
        val base = title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { fallback }
        var id = base
        var i = 2
        while (taken(id)) id = base + "-" + i++
        return id
    }

    val AREAS = listOf("Life", "Body", "Mind", "Home", "Style", "Tech", "Wheels", "Work", "Money", "Travel", "Social", "Learn")

    /**
     * A goal registered on the phone (asked for on 29 Nov 2026). It goes to the end of the
     * queue, or to the ideas. Never a start date: it starts only when it is unlocked and
     * started by hand.
     */
    fun addQuest(
        s: AppState, title: String, area: String, weeks: Int, xp: Int, why: String,
        steps: List<String>, cost: Int?, idea: Boolean,
    ): AppState {
        if (title.isBlank()) return s
        val status = if (idea) "idea" else "queue"
        val q = Quest(
            id = slug(title, { id -> s.quests.any { it.id == id } }, "goal"),
            title = title.trim(), area = area, weeks = weeks.coerceIn(1, 52), xp = xp.coerceIn(10, 5000),
            status = status, order = (s.quests.filter { it.status == status }.maxOfOrNull { it.order } ?: 0) + 1,
            why = why.trim(), steps = steps.map { it.trim() }.filter { it.isNotEmpty() }.map { Step(it) },
            unlockCost = cost?.coerceAtLeast(0),
        )
        return s.copy(quests = s.quests + q)
    }

    /**
     * Edits a goal that is not done. The sheet carries each step with its tick, so renaming
     * a ticked step keeps it. A ticked step cannot be removed or unticked here (its points
     * stay); an edit that would lose one is refused. An active goal keeps its deadline.
     */
    fun editQuest(s: AppState, id: String, title: String, area: String, weeks: Int, xp: Int, why: String, steps: List<Step>): AppState =
        patch(s, id) { q ->
            if (q.status == "done" || title.isBlank()) return@patch q
            val kept = steps.map { it.copy(t = it.t.trim()) }.filter { it.t.isNotEmpty() || it.done }
                .map { if (it.t.isEmpty()) it.copy(t = q.steps.firstOrNull { o -> o.done }?.t ?: "Step") else it }
            if (kept.count { it.done } < q.steps.count { it.done }) return@patch q
            q.copy(title = title.trim(), area = area, weeks = weeks.coerceIn(1, 52), xp = xp.coerceIn(10, 5000), why = why.trim(), steps = kept)
        }

    /**
     * Only a goal that has earned and cost nothing can be deleted: not started, not
     * unlocked, no step ticked. Otherwise the points it holds would vanish with it.
     */
    fun canDelete(s: AppState, q: Quest): Boolean =
        (q.status == "queue" || q.status == "idea") && !isUnlocked(s, q) && q.steps.none { it.done }

    fun deleteQuest(s: AppState, id: String): AppState {
        val q = s.quests.firstOrNull { it.id == id } ?: return s
        return if (canDelete(s, q)) s.copy(quests = s.quests - q) else s
    }

    private fun patch(s: AppState, id: String, f: (Quest) -> Quest) =
        s.copy(quests = s.quests.map { if (it.id == id) f(it) else it })

    // ---------- daily log ----------

    private fun withDay(s: AppState, today: String, f: (Day) -> Day): AppState =
        s.copy(days = s.days + (today to f(s.days[today] ?: Day())))

    fun addWater(s: AppState, habitId: String, ml: Int, today: String): AppState {
        val h = s.habits.firstOrNull { it.id == habitId } ?: return s
        return withDay(s, today) { d ->
            val now = (amountOf(h, d) + ml).coerceAtLeast(0)
            d.copy(
                vals = d.vals + (habitId to JsonPrimitive(now)),
                targets = if (d.targets.containsKey(habitId)) d.targets else d.targets + (habitId to (h.target ?: 0)),
                pts = if (d.pts.containsKey(habitId)) d.pts else d.pts + (habitId to h.points),
            )
        }
    }

    /** Sets today's count for a tick habit and records the expectation in force. */
    fun setCount(s: AppState, habitId: String, count: Int, today: String): AppState {
        val h = s.habits.firstOrNull { it.id == habitId } ?: return s
        return withDay(s, today) { d ->
            d.copy(
                vals = d.vals + (habitId to JsonPrimitive(count.coerceIn(0, 20))),
                targets = if (d.targets.containsKey(habitId)) d.targets else d.targets + (habitId to h.perDay),
                pts = if (d.pts.containsKey(habitId)) d.pts else d.pts + (habitId to h.points),
            )
        }
    }

    /**
     * The quick press. Water adds its quick amount. A tick habit adds one; once it is
     * complete for the day, the press undoes the last one, so a mistaken tap is one tap away
     * from being fixed.
     */
    fun quickAction(s: AppState, habitId: String, today: String): AppState {
        val h = s.habits.firstOrNull { it.id == habitId } ?: return s
        if (h.kind == "amount") return addWater(s, habitId, h.quick, today)
        val day = s.days[today]
        val n = countOf(h, day)
        return setCount(s, habitId, if (n >= targetOn(h, day)) n - 1 else n + 1, today)
    }

    /** Kept for callers and tests that think in on and off. */
    fun toggleTick(s: AppState, habitId: String, today: String): AppState = quickAction(s, habitId, today)

    // ---------- editing habits ----------

    private fun patchHabit(s: AppState, id: String, f: (Habit) -> Habit) =
        s.copy(habits = s.habits.map { if (it.id == id) f(it) else it })

    fun rename(s: AppState, id: String, title: String) =
        if (title.isBlank()) s else patchHabit(s, id) { it.copy(title = title.trim()) }

    fun setIcon(s: AppState, id: String, icon: String) = patchHabit(s, id) { it.copy(icon = icon) }

    /**
     * A new expectation applies from today on: today's recorded target follows it, earlier
     * days keep the target they had, so history stays correct.
     */
    private fun retargetToday(s: AppState, id: String, today: String, value: Int): AppState {
        val d = s.days[today] ?: return s
        if (!d.targets.containsKey(id)) return s
        return s.copy(days = s.days + (today to d.copy(targets = d.targets + (id to value))))
    }

    fun setPerDay(s: AppState, id: String, n: Int, today: String): AppState {
        val v = n.coerceIn(1, 10)
        return retargetToday(patchHabit(s, id) { it.copy(perDay = v) }, id, today, v)
    }

    /** Points for a habit. Today follows the new value if today is already logged; past days keep theirs. */
    fun setPoints(s: AppState, id: String, n: Int, today: String): AppState {
        val v = n.coerceIn(1, 200)
        val next = patchHabit(s, id) { it.copy(points = v) }
        val d = next.days[today] ?: return next
        if (!d.vals.containsKey(id)) return next
        return next.copy(days = next.days + (today to d.copy(pts = d.pts + (id to v))))
    }

    // ---------- pace ----------

    enum class Pace { OnTrack, Behind, Late }

    private fun minutesOf(hm: String): Int = runCatching {
        val (h, m) = hm.split(":").map { it.trim().toInt() }; h * 60 + m
    }.getOrDefault(0)

    /**
     * How a daily habit is doing against an even pace over his waking hours (decided
     * 19 Nov 2026: 1500 ml over 16 hours awake is about 94 ml an hour).
     * Amounts: Behind when an hour or more behind that pace, Late when three hours or more,
     * or behind with two hours or less of the day left.
     * Times a day: the k-th one is due in the middle of the k-th part of the day (once a day
     * is due mid-day). Behind once a due one is missed, Late three hours after, or when two
     * hours or less of the day are left.
     * Weekly habits are left to the due outline. These thresholds are ASSUMED.
     */
    fun pace(h: Habit, day: Day?, nowMin: Int, c: Config): Pace {
        if (h.days.isNotEmpty() || h.perWeek != null || h.parts.isNotEmpty()) return Pace.OnTrack
        if (hit(h, day)) return Pace.OnTrack
        val target = targetOn(h, day)
        if (target <= 0) return Pace.OnTrack
        val wake = minutesOf(c.wake)
        var awake = minutesOf(c.sleep) - wake
        if (awake <= 0) awake += 24 * 60
        var elapsed = nowMin - wake
        if (elapsed < 0) elapsed += 24 * 60
        if (elapsed >= awake) elapsed = awake
        if (elapsed <= 0 || nowMin < wake && minutesOf(c.sleep) > wake) return Pace.OnTrack
        val left = awake - elapsed
        val behind: Int = if (h.kind == "amount") {
            val have = amountOf(h, day)
            ((target.toDouble() * elapsed / awake - have) / target * awake).toInt()
        } else {
            val have = countOf(h, day)
            val dueAt = dueTimes(h, target, c).getOrNull(have) ?: return Pace.OnTrack
            var due = minutesOf(dueAt) - wake
            if (due < 0) due += 24 * 60
            elapsed - due
        }
        return when {
            h.kind == "amount" && behind >= 180 -> Pace.Late
            h.kind == "amount" && behind >= 60 -> if (left <= 120) Pace.Late else Pace.Behind
            h.kind != "amount" && behind >= 0 -> if (behind >= 180 || left <= 120) Pace.Late else Pace.Behind
            else -> Pace.OnTrack
        }
    }

    /**
     * When each of the day's times is due, as HH:mm in order. His own times first; any
     * time he has not set falls in the middle of its part of his waking hours.
     */
    fun dueTimes(h: Habit, n: Int, c: Config): List<String> {
        val wake = minutesOf(c.wake)
        var awake = minutesOf(c.sleep) - wake
        if (awake <= 0) awake += 24 * 60
        return (0 until n).map { k ->
            h.times.getOrNull(k)?.takeIf { it.isNotBlank() } ?: run {
                val m = (wake + (awake * (k + 0.5) / n).toInt()) % (24 * 60)
                "%02d:%02d".format(m / 60, m % 60)
            }
        }.sortedBy { t -> (minutesOf(t) - wake + 24 * 60) % (24 * 60) }
    }

    /** Sets the k-th expected time of a tick habit. */
    fun setTime(s: AppState, id: String, k: Int, hm: String): AppState = patchHabit(s, id) { h ->
        val list = dueTimes(h, h.perDay, s.config).toMutableList()
        if (k !in list.indices) return@patchHabit h
        list[k] = hm
        h.copy(times = list)
    }

    fun setDay(s: AppState, wake: String, sleep: String) = s.copy(config = s.config.copy(wake = wake, sleep = sleep))

    fun setQuick(s: AppState, id: String, ml: Int) = patchHabit(s, id) { it.copy(quick = ml.coerceIn(50, 2000)) }

    /** Set by him in the habit window. The day it changes is remembered for the raise rule. */
    fun setTarget(s: AppState, id: String, ml: Int, today: String): AppState {
        val next = patchHabit(s, id) { h ->
            val nt = ml.coerceIn(h.step ?: 250, maxOf(h.goal ?: ml, ml))
            if (nt == h.target) h else h.copy(target = nt, targetSince = today, goal = maxOf(h.goal ?: nt, nt))
        }
        val t = next.habits.firstOrNull { it.id == id }?.target ?: return next
        return retargetToday(next, id, today, t)
    }

    /** Removing archives the habit: its history and the points it earned stay. */
    fun remove(s: AppState, id: String) = patchHabit(s, id) { it.copy(status = "removed") }

    fun restore(s: AppState, id: String) = patchHabit(s, id) { it.copy(status = "active") }

    /**
     * A new habit. Tick habits are done a number of times a day; amount habits (water, for
     * example) count ml up to a daily target, with a quick press adding [quick] ml.
     */
    fun addHabit(
        s: AppState, title: String, icon: String, perDay: Int, weekdays: List<Int>, perWeek: Int?,
        amount: Boolean = false, target: Int = 2000, quick: Int = 250, points: Int = 5, since: String = "",
    ): AppState {
        if (title.isBlank()) return s
        val id = slug(title, { id -> s.habits.any { it.id == id } }, "habit")
        val order = (s.habits.maxOfOrNull { it.order } ?: 0) + 1
        val h = if (amount) {
            val t = target.coerceIn(100, 10000)
            Habit(
                id = id, title = title.trim(), kind = "amount", status = "active", order = order, icon = icon,
                target = t, goal = t, step = 250, quick = quick.coerceIn(50, 2000), points = points.coerceIn(1, 200), since = since,
            )
        } else Habit(
            id = id, title = title.trim(), kind = "tick", status = "active",
            order = order, icon = icon, perDay = perDay.coerceIn(1, 10), points = points.coerceIn(1, 200), since = since,
        )
        return setSchedule(s.copy(habits = s.habits + h), id, weekdays, perWeek)
    }

    fun visible(s: AppState): List<Habit> = s.habits.filter { it.status == "active" }.sortedBy { it.order }

    // ---------- schedules ----------

    fun isoDay(today: String): Int = LocalDate.parse(today).dayOfWeek.value

    /** Hits from Monday of this week up to today. */
    fun hitsThisWeek(h: Habit, days: Map<String, Day>, today: String): Int =
        hitsIn(h, days, isoDay(today), "", today)

    fun scheduled(h: Habit) = h.days.isNotEmpty() || h.perWeek != null

    /** For scheduled habits: a chosen weekday, or the weekly count not reached yet. */
    fun isDue(h: Habit, days: Map<String, Day>, today: String): Boolean = when {
        hit(h, days[today]) -> false
        h.days.isNotEmpty() -> isoDay(today) in h.days
        h.perWeek != null -> hitsThisWeek(h, days, today) < h.perWeek
        else -> false
    }

    fun setSchedule(s: AppState, habitId: String, weekdays: List<Int>, perWeek: Int?): AppState =
        s.copy(habits = s.habits.map {
            if (it.id != habitId) it
            else it.copy(
                days = weekdays.filter { d -> d in 1..7 }.distinct().sorted(),
                perWeek = if (weekdays.isEmpty()) perWeek?.coerceIn(1, 7) else null,
            )
        })

    /** He raises or lowers the water target himself. It never changes on its own. */
    fun changeTarget(s: AppState, habitId: String, by: Int, today: String): AppState {
        val h = s.habits.firstOrNull { it.id == habitId && it.kind == "amount" } ?: return s
        return setTarget(s, habitId, (h.target ?: 0) + by, today)
    }

    // ---------- the habit day (30 Nov 2026) ----------

    /**
     * The day habits are logged on. It turns over at [Config.dayStart] instead of midnight,
     * so a habit ticked at 01:00 still counts for the evening before. Quests, tasks and the
     * agenda keep the calendar day.
     */
    fun habitDay(now: java.time.LocalDateTime, c: Config): String =
        ymd(now.minusMinutes(minutesOf(c.dayStart).toLong()).toLocalDate())

    fun setDayStart(s: AppState, hm: String) = s.copy(config = s.config.copy(dayStart = hm))

    /**
     * Habits left unfinished on [day] that were expected that day: daily ones, ones on that
     * weekday, and weekly ones still short of their count. Removed habits and habits added
     * after that day are left out.
     */
    fun unfinished(s: AppState, day: String): List<Habit> = visible(s).filter { h ->
        (h.since.isEmpty() || h.since <= day) && !hit(h, s.days[day]) && when {
            h.days.isNotEmpty() -> isoDay(day) in h.days
            h.perWeek != null -> isDue(h, s.days, day)
            else -> true
        }
    }

    /** Marks a habit fully done on [day]: the whole amount, every time, or every part. */
    fun finish(s: AppState, habitId: String, day: String): AppState {
        val h = s.habits.firstOrNull { it.id == habitId } ?: return s
        val d = s.days[day]
        return when {
            h.kind == "amount" -> addWater(s, habitId, (targetOn(h, d) - amountOf(h, d)).coerceAtLeast(0), day)
            h.parts.isNotEmpty() -> withDay(s, day) { x ->
                x.copy(
                    vals = x.vals + (habitId to JsonObject(h.parts.associateWith { JsonPrimitive(true) })),
                    pts = if (x.pts.containsKey(habitId)) x.pts else x.pts + (habitId to h.points),
                )
            }
            else -> setCount(s, habitId, maxOf(countOf(h, d), targetOn(h, d).coerceAtLeast(1)), day)
        }
    }
}
