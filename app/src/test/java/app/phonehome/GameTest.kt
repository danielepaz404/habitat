package app.phonehome

import app.phonehome.data.AppState
import app.phonehome.data.Day
import app.phonehome.data.Game
import app.phonehome.data.Habit
import app.phonehome.data.Quest
import app.phonehome.data.Seed
import app.phonehome.data.Step
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {
    private val today = "2026-11-16"

    private fun seed(): AppState {
        val text = javaClass.classLoader!!.getResource("seed.json")!!.readText()
        return Seed.parse(text)
    }

    @Test fun seedImportsEverything() {
        val s = seed()
        assertEquals(11, s.quests.count { it.status == "queue" })
        assertEquals(5, s.quests.count { it.status == "idea" })
        assertNull(Game.active(s))
        assertEquals(0, Game.earnedXp(s))
        assertEquals(0, Game.balance(s))
    }

    @Test fun gymIsActiveThreeTimesAWeekFromTheSeed() {
        val gym = seed().habits.first { it.id == "gym" }
        assertEquals("active", gym.status)
        assertEquals(3, gym.perWeek)
    }

    // 2026-11-16 is a Monday.
    private val gym = Habit(id = "gym", title = "Gym", perWeek = 2)

    @Test fun weeklyCountGymIsDueUntilTheCountIsReached() {
        var s = AppState(habits = listOf(gym))
        val wed = "2026-11-18"
        assertTrue(Game.isDue(gym, s.days, wed))
        s = Game.toggleTick(s, "gym", today)
        assertTrue(Game.isDue(gym, s.days, wed))
        s = Game.toggleTick(s, "gym", "2026-11-17")
        assertEquals(2, Game.hitsThisWeek(gym, s.days, wed))
        assertFalse(Game.isDue(gym, s.days, wed))
        // A new week starts the count again.
        assertTrue(Game.isDue(gym, s.days, "2026-11-23"))
        assertEquals(2 * Game.XP_HABIT, Game.earnedXp(s))
    }

    @Test fun weekdayGymIsDueOnlyOnChosenDays() {
        val s = Game.setSchedule(AppState(habits = listOf(gym)), "gym", listOf(5, 1, 3, 3), null)
        val h = s.habits[0]
        assertEquals(listOf(1, 3, 5), h.days)
        assertTrue(Game.isDue(h, s.days, today))
        assertFalse(Game.isDue(h, s.days, "2026-11-17"))
        val done = Game.toggleTick(s, "gym", today)
        assertFalse(Game.isDue(h, done.days, today))
    }

    @Test fun migrationGivesIconsAndOrderOnce() {
        val s = seed()
        assertEquals(listOf("water", "sunscreen", "skincare", "meds", "gym"), Game.visible(s).map { it.id })
        assertEquals("pill", s.habits.first { it.id == "meds" }.icon)
        val moved = s.copy(habits = s.habits.map { if (it.id == "gym") it.copy(order = 0) else it })
        assertEquals("gym", Game.visible(Seed.migrate(moved)).first().id)
    }

    @Test fun quickPressAddsWaterQuickAmount() {
        var s = AppState(habits = listOf(water.copy(quick = 350)))
        s = Game.quickAction(s, "water", today)
        assertEquals(350, Game.amountOf(water, s.days[today]))
    }

    @Test fun twiceADayNeedsTwoPressesAndAThirdUndoes() {
        val meds = Habit(id = "meds", title = "Meds", perDay = 2)
        var s = AppState(habits = listOf(meds))
        s = Game.quickAction(s, "meds", today)
        assertFalse(Game.hit(meds, s.days[today]))
        s = Game.quickAction(s, "meds", today)
        assertTrue(Game.hit(meds, s.days[today]))
        s = Game.quickAction(s, "meds", today)
        assertEquals(1, Game.countOf(meds, s.days[today]))
        // A new times-a-day applies to today too.
        s = Game.setCount(s, "meds", 2, today)
        s = Game.setPerDay(s, "meds", 3, today)
        assertFalse(Game.hit(s.habits[0], s.days[today]))
    }

    @Test fun oldTrueValuesStillCount() {
        val d = Day(vals = mapOf("sun" to JsonPrimitive(true)))
        assertTrue(Game.hit(sun, d))
        assertEquals(1, Game.countOf(sun, d))
    }

    @Test fun removingKeepsHistoryAndPoints() {
        var s = Game.quickAction(AppState(habits = listOf(sun)), "sun", today)
        s = Game.remove(s, "sun")
        assertTrue(Game.visible(s).isEmpty())
        assertEquals(Game.XP_HABIT, Game.earnedXp(s))
        assertEquals(1, Game.visible(Game.restore(s, "sun")).size)
    }

    @Test fun addingAHabitGivesAUniqueIdAndSchedule() {
        var s = Game.addHabit(AppState(habits = listOf(sun)), "Read 20 pages", "book", 1, emptyList(), 4)
        s = Game.addHabit(s, "Read 20 pages", "book", 1, listOf(6, 7), null)
        val ids = s.habits.map { it.id }
        assertEquals(listOf("sun", "read-20-pages", "read-20-pages-2"), ids)
        assertEquals(4, s.habits[1].perWeek)
        assertEquals(listOf(6, 7), s.habits[2].days)
        assertNull(s.habits[2].perWeek)
    }

    @Test fun seedMigrationShapesTheDailyLog() {
        val s = seed()
        val ids = s.habits.map { it.id }
        assertTrue(ids.containsAll(listOf("water", "skincare", "sunscreen", "meds", "gym")))
        val cream = s.habits.first { it.id == "skincare" }
        assertEquals("Skin cream", cream.title)
        assertTrue(cream.parts.isEmpty())
        // Running the migration twice adds nothing.
        assertEquals(s.habits.size, Seed.migrate(s).habits.size)
    }

    private val water = Habit(id = "water", title = "Water", kind = "amount", target = 1000, goal = 2000, step = 250)
    private val sun = Habit(id = "sun", title = "Sunscreen")

    @Test fun waterHitUsesTheTargetOfThatDay() {
        var s = AppState(habits = listOf(water))
        s = Game.addWater(s, "water", 750, today)
        assertFalse(Game.hit(water, s.days[today]))
        s = Game.addWater(s, "water", 250, today)
        assertTrue(Game.hit(water, s.days[today]))
        // Raising the target applies to today.
        s = Game.changeTarget(s, "water", 250, today)
        assertEquals(1250, s.habits[0].target)
        assertEquals(1250, Game.targetOn(s.habits[0], s.days[today]))
        assertFalse(Game.hit(s.habits[0], s.days[today]))
    }

    @Test fun aNewTargetLeavesEarlierDaysAlone() {
        val yesterday = "2026-11-15"
        var s = Game.addWater(AppState(habits = listOf(water)), "water", 1000, yesterday)
        s = Game.addWater(s, "water", 500, today)
        s = Game.setTarget(s, "water", 1500, today)
        assertEquals(1500, Game.targetOn(s.habits[0], s.days[today]))
        assertEquals(1000, Game.targetOn(s.habits[0], s.days[yesterday]))
        assertTrue(Game.hit(s.habits[0], s.days[yesterday]))
    }

    @Test fun waterNeverGoesBelowZero() {
        val s = Game.addWater(AppState(habits = listOf(water)), "water", -250, today)
        assertEquals(0, Game.amountOf(water, s.days[today]))
    }

    @Test fun raiseIsOfferedAfterFiveHitsInSeven() {
        val days = (0 until 5).associate { i ->
            Game.addDays(today, -i.toLong()) to Day(vals = mapOf("water" to JsonPrimitive(1000)), targets = mapOf("water" to 1000))
        }
        assertTrue(Game.canRaise(water, days, today))
        assertFalse(Game.canRaise(water, days.minus(today), today))
    }

    @Test fun tickTogglesAndEarnsHabitXp() {
        var s = AppState(habits = listOf(sun))
        s = Game.toggleTick(s, "sun", today)
        assertTrue(Game.hit(sun, s.days[today]))
        assertEquals(Game.XP_HABIT, Game.earnedXp(s))
        s = Game.toggleTick(s, "sun", today)
        assertEquals(0, Game.earnedXp(s))
    }

    private fun quest(id: String, xp: Int = 100, order: Int = 1, steps: Int = 2) =
        Quest(id = id, title = id, xp = xp, weeks = 2, order = order, steps = List(steps) { Step("s$it") })

    @Test fun aGoalWithoutACostCannotBeUnlocked() {
        val s = Game.toggleTick(AppState(habits = listOf(sun), quests = listOf(quest("a"))), "sun", today)
        assertFalse(Game.canUnlock(s, s.quests[0]))
        val priced = Game.setCost(s, "a", 5)
        assertTrue(Game.canUnlock(priced, priced.quests[0]))
    }

    @Test fun costIsFrozenOnceUnlocked() {
        var s = AppState(quests = listOf(quest("a").copy(unlockCost = 0)))
        s = Game.unlock(s, "a", today)
        assertEquals(0, Game.setCost(s, "a", 900).quests[0].unlockCost)
    }

    @Test fun spendingPointsUnlocksAGoalAndLowersTheBalance() {
        var s = AppState(habits = listOf(sun), quests = listOf(quest("a").copy(unlockCost = 10)))
        assertFalse(Game.canUnlock(s, s.quests[0]))
        s = Game.toggleTick(s, "sun", today)
        s = Game.toggleTick(s, "sun", "2026-11-15")
        assertEquals(10, Game.balance(s))
        s = Game.unlock(s, "a", today)
        assertTrue(Game.isUnlocked(s, s.quests[0]))
        assertEquals(0, Game.balance(s))
        assertEquals(10, Game.earnedXp(s))
        // Unlocking twice does not spend twice.
        assertEquals(1, Game.unlock(s, "a", today).unlocks.size)
    }

    @Test fun onlyUnlockedGoalsStartAndOnlyOneAtATime() {
        var s = AppState(quests = listOf(quest("a").copy(unlockCost = 0), quest("b", order = 2).copy(unlockCost = 0)))
        s = Game.start(s, "a", today)
        assertNull(Game.active(s))
        s = Game.unlock(Game.unlock(s, "a", today), "b", today)
        s = Game.start(s, "a", today)
        assertEquals("a", Game.active(s)?.id)
        assertEquals("2026-11-29", Game.active(s)?.deadline)
        s = Game.start(s, "b", today)
        assertEquals(1, s.quests.count { it.status == "active" })
    }

    @Test fun completingNeedsAllStepsAndPaysTheOnTimeBonus() {
        var s = AppState(quests = listOf(quest("a", xp = 100)))
        s = Game.start(Game.unlock(s.copy(quests = listOf(s.quests[0].copy(unlockCost = 0))), "a", today), "a", today)
        s = Game.complete(s, "a", today)
        assertEquals("active", s.quests[0].status)
        s = Game.toggleStep(Game.toggleStep(s, "a", 0), "a", 1)
        s = Game.complete(s, "a", today)
        assertEquals("done", s.quests[0].status)
        assertEquals(125, s.quests[0].earnedXp)
        assertEquals(20 + 125, Game.earnedXp(s))
    }

    @Test fun lateCompletionHasNoBonusAndExtendAddsAWeek() {
        val q = quest("a").copy(status = "active", startedAt = "2026-11-01", deadline = "2026-11-14")
        assertEquals(100, Game.completionXp(q, today))
        val s = Game.extend(AppState(quests = listOf(q)), "a", today)
        assertEquals("2026-11-23", s.quests[0].deadline)
    }

    @Test fun stateRoundTripsThroughJson() {
        val s = Game.unlock(Game.toggleTick(seed(), "sunscreen", today), "nonexistent", today)
        val text = Seed.json.encodeToString(AppState.serializer(), s)
        val back = Seed.json.decodeFromString(AppState.serializer(), text)
        assertEquals(s, back)
        assertNotNull(back.days[today])
    }

    @Test fun photoshootGoalIsAddedOnceWithoutCostOrStart() {
        val s = seed()
        val q = s.quests.single { it.id == Seed.PHOTOSHOOT }
        assertEquals("queue", q.status)
        assertNull(q.unlockCost)
        assertNull(q.startedAt)
        assertEquals(1, Seed.migrate(s).quests.count { it.id == Seed.PHOTOSHOOT })
    }

    @Test fun habitPointsAreSetPerHabitAndFrozenPerDay() {
        var s = seed()
        s = Game.setPoints(s, Seed.MEDS, 20, today)
        s = Game.setCount(s, Seed.MEDS, 2, today)
        assertEquals(20, Game.earnedXp(s))
        // Changing the value later does not rewrite a past day.
        s = Game.setPoints(s, Seed.MEDS, 50, "2026-11-17")
        assertEquals(20, Game.earnedXp(s))
        // Today follows a change made today.
        s = Game.setPoints(s, Seed.MEDS, 30, today)
        assertEquals(30, Game.earnedXp(s))
    }

    @Test fun olderDaysWithoutFrozenPointsEarnFive() {
        val s0 = seed()
        val day = Day(vals = mapOf(Seed.SKIN_CREAM to JsonPrimitive(1)))
        val s = s0.copy(days = mapOf(today to day), habits = s0.habits.map { if (it.id == Seed.SKIN_CREAM) it.copy(points = 40) else it })
        assertEquals(5, Game.earnedXp(s))
    }

    private fun water(target: Int, have: Int): Pair<Habit, Day> {
        val h = Habit(id = "w", title = "Water", kind = "amount", target = target, step = 250)
        return h to Day(vals = mapOf("w" to JsonPrimitive(have)), targets = mapOf("w" to target))
    }
    private val cfg = app.phonehome.data.Config(wake = "07:00", sleep = "23:00")
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    @Test fun waterPacesAcrossWakingHours() {
        // 1500 ml over 16 h is about 94 ml an hour. At 11:00 the pace is 375 ml.
        val (h, _) = water(1500, 0)
        assertEquals(Game.Pace.OnTrack, Game.pace(h, water(1500, 300).second, at(11), cfg))
        assertEquals(Game.Pace.Behind, Game.pace(h, water(1500, 250).second, at(11), cfg))
        assertEquals(Game.Pace.Late, Game.pace(h, water(1500, 0).second, at(11), cfg))
        // Near the end of the day, an hour behind is already late.
        assertEquals(Game.Pace.Late, Game.pace(h, water(1500, 1200).second, at(21, 30), cfg))
        // Done is done; before waking nothing is expected.
        assertEquals(Game.Pace.OnTrack, Game.pace(h, water(1500, 1500).second, at(22), cfg))
        assertEquals(Game.Pace.OnTrack, Game.pace(h, water(1500, 0).second, at(6), cfg))
    }

    @Test fun timesADayAreDueThroughTheDay() {
        val meds = Habit(id = "m", title = "Meds", perDay = 2)
        fun d(n: Int) = Day(vals = mapOf("m" to JsonPrimitive(n)), targets = mapOf("m" to 2))
        // Two a day over 07:00 to 23:00: due at 11:00 and 19:00.
        assertEquals(Game.Pace.OnTrack, Game.pace(meds, d(0), at(10, 59), cfg))
        assertEquals(Game.Pace.Behind, Game.pace(meds, d(0), at(11), cfg))
        assertEquals(Game.Pace.Late, Game.pace(meds, d(0), at(14), cfg))
        assertEquals(Game.Pace.OnTrack, Game.pace(meds, d(1), at(18), cfg))
        assertEquals(Game.Pace.Behind, Game.pace(meds, d(1), at(19, 30), cfg))
        assertEquals(Game.Pace.Late, Game.pace(meds, d(1), at(21, 30), cfg))
        // Weekly habits are not paced.
        assertEquals(Game.Pace.OnTrack, Game.pace(Habit(id = "g", title = "Gym", perWeek = 3), null, at(22), cfg))
    }

    @Test fun expectedTimesComeFromHisSettings() {
        val s = seed()
        assertEquals(listOf("07:30"), s.habits.first { it.id == Seed.SUNSCREEN }.times)
        val meds = s.habits.first { it.id == Seed.MEDS }
        assertEquals(1, meds.perDay)
        assertEquals(listOf("22:00"), Game.dueTimes(meds, meds.perDay, s.config))
        val sun = Habit(id = "s", title = "Sunscreen", times = listOf("07:30"))
        assertEquals(Game.Pace.OnTrack, Game.pace(sun, null, at(7, 29), cfg))
        assertEquals(Game.Pace.Behind, Game.pace(sun, null, at(7, 45), cfg))
        assertEquals(Game.Pace.Late, Game.pace(sun, null, at(10, 30), cfg))
        val night = Habit(id = "m", title = "Meds", times = listOf("22:00"))
        assertEquals(Game.Pace.OnTrack, Game.pace(night, null, at(21, 59), cfg))
        assertEquals(Game.Pace.Late, Game.pace(night, null, at(22, 5), cfg))
        // Editing one time keeps the others.
        val two = Game.setTime(s, Seed.MEDS, 0, "09:00").habits.first { it.id == Seed.MEDS }
        assertEquals("09:00", Game.dueTimes(two, two.perDay, s.config).first())
    }
}

class WeatherTest {
    private val sample = """{"current":{"time":"2026-11-16T11:00","temperature_2m":27.2,"weather_code":2,"is_day":1},
        "daily":{"time":["2026-11-16"],"temperature_2m_max":[29.0],"temperature_2m_min":[18.6]}}"""

    @org.junit.Test fun parsesAnOpenMeteoResponse() {
        val w = app.phonehome.data.OpenMeteo.parse(sample, app.phonehome.data.Place("Porto Alegre", -30.0346, -51.2177), 42)
        org.junit.Assert.assertEquals(27, w.tempC)
        org.junit.Assert.assertEquals(19, w.minC)
        org.junit.Assert.assertEquals(29, w.maxC)
        org.junit.Assert.assertEquals("Partly cloudy", w.condition)
        org.junit.Assert.assertEquals(app.phonehome.data.Sky.PartlyCloudy, w.kind)
        org.junit.Assert.assertTrue(w.isDay)
        org.junit.Assert.assertEquals("Porto Alegre", w.city)
    }

    @org.junit.Test fun mapsWeatherCodes() {
        val d = app.phonehome.data.OpenMeteo::describe
        org.junit.Assert.assertEquals(app.phonehome.data.Sky.Clear, d(0).first)
        org.junit.Assert.assertEquals(app.phonehome.data.Sky.Rain, d(63).first)
        org.junit.Assert.assertEquals(app.phonehome.data.Sky.Storm, d(95).first)
        org.junit.Assert.assertEquals(app.phonehome.data.Sky.Cloudy, d(1234).first)
    }
}
