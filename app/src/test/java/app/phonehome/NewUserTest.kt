package app.phonehome

import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Habit
import app.phonehome.data.Seed
import app.phonehome.data.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A fresh install for someone else, and goals and habits registered on the phone. */
class NewUserTest {
    private val today = "2026-11-29"

    private fun seed(): AppState = Seed.parse(javaClass.classLoader!!.getResource("seed.json")!!.readText())

    // ---------- for other people (29 Nov 2026) ----------

    @Test fun freshInstallHasNoneOfHisData() {
        val s = Seed.migrate(Seed.fresh())
        assertTrue(s.quests.isEmpty())
        assertTrue(s.habits.isEmpty())
        assertEquals(Seed.LATEST, s.config.schema)
    }

    @Test fun aFriendsSkincareHabitKeepsItsName() {
        val s = Seed.fresh().copy(habits = listOf(Habit(id = "skincare", title = "Skincare", parts = listOf("AM", "PM"))))
        val m = Seed.migrate(s)
        assertEquals("Skincare", m.habits.single().title)
        assertEquals(listOf("AM", "PM"), m.habits.single().parts)
        assertTrue(m.habits.none { it.id == Seed.SUNSCREEN || it.id == Seed.MEDS })
    }

    @Test fun migrateIsStableOnHisData() {
        val once = seed()
        assertEquals(once, Seed.migrate(once))
    }

    @Test fun addQuestGoesToTheEndOfTheQueueWithNoDates() {
        val s = Game.addQuest(seed(), "Learn to surf", "Body", 3, 200, "Summer", listOf("Find a school", " ", "Book a class"), 300, idea = false)
        val q = s.quests.last()
        assertEquals("learn-to-surf", q.id)
        assertEquals("queue", q.status)
        assertEquals(Game.queue(s).last().id, q.id)
        assertNull(q.startedAt)
        assertNull(q.deadline)
        assertEquals(listOf("Find a school", "Book a class"), q.steps.map { it.t })
        assertEquals(300, q.unlockCost)
        assertEquals(Game.balance(seed()), Game.balance(s))
    }

    @Test fun addQuestAsIdeaAndUniqueIds() {
        var s = Seed.fresh()
        s = Game.addQuest(s, "Trip", "Travel", 1, 100, "", emptyList(), null, idea = true)
        s = Game.addQuest(s, "Trip", "Travel", 1, 100, "", emptyList(), null, idea = true)
        assertEquals(listOf("trip", "trip-2"), s.quests.map { it.id })
        assertEquals(2, Game.ideas(s).size)
        assertEquals(s, Game.addQuest(s, "  ", "Life", 1, 100, "", emptyList(), null, idea = false))
    }

    @Test fun renamingATickedStepKeepsItsTick() {
        var s = Game.addQuest(Seed.fresh(), "Garden", "Home", 1, 100, "", listOf("Soil", "Seeds"), 0, idea = false)
        s = Game.toggleStep(s, "garden", 0)
        val before = Game.earnedXp(s)
        val steps = s.quests.single().steps.toMutableList()
        steps[0] = steps[0].copy(t = "Good soil")
        s = Game.editQuest(s, "garden", "Garden bed", "Home", 2, 150, "", steps + Step("Water"))
        val q = s.quests.single()
        assertEquals("Garden bed", q.title)
        assertEquals(listOf("Good soil", "Seeds", "Water"), q.steps.map { it.t })
        assertEquals(listOf(true, false, false), q.steps.map { it.done })
        assertEquals(before, Game.earnedXp(s))
    }

    @Test fun anEditThatDropsATickedStepIsRefused() {
        var s = Game.addQuest(Seed.fresh(), "Garden", "Home", 1, 100, "", listOf("Soil", "Seeds"), 0, idea = false)
        s = Game.toggleStep(s, "garden", 0)
        assertEquals(s, Game.editQuest(s, "garden", "Garden", "Home", 1, 100, "", listOf(Step("Seeds"))))
    }

    @Test fun onlyAGoalThatHoldsNoPointsCanBeDeleted() {
        var s = Game.addQuest(Seed.fresh(), "A", "Life", 1, 100, "", listOf("x"), 0, idea = false)
        s = Game.addQuest(s, "B", "Life", 1, 100, "", listOf("y"), 0, idea = false)
        s = Game.toggleStep(s, "b", 0)
        assertTrue(Game.canDelete(s, s.quests[0]))
        assertFalse(Game.canDelete(s, s.quests[1]))
        s = Game.unlock(s, "a", today)
        assertFalse(Game.canDelete(s, s.quests[0]))
        assertEquals(s, Game.deleteQuest(s, "a"))
        val c = Game.addQuest(Seed.fresh(), "C", "Life", 1, 100, "", emptyList(), null, idea = true)
        assertTrue(Game.deleteQuest(c, "c").quests.isEmpty())
    }

    @Test fun addAmountHabit() {
        var s = Game.addHabit(Seed.fresh(), "Water", "glass", 1, emptyList(), null, amount = true, target = 2500, quick = 300)
        val h = s.habits.single()
        assertEquals("amount", h.kind)
        assertEquals(2500, h.target)
        s = Game.quickAction(s, "water", today)
        assertEquals(300, Game.amountOf(h, s.days[today]))
    }

    // ---------- the habit day and the morning question (30 Nov 2026) ----------

    @Test fun theHabitDayTurnsOverAtDayStart() {
        val c = Seed.fresh().config
        assertEquals("03:00", c.dayStart)
        assertEquals("2026-11-29", Game.habitDay(java.time.LocalDateTime.of(2026, 11, 30, 2, 59), c))
        assertEquals("2026-11-30", Game.habitDay(java.time.LocalDateTime.of(2026, 11, 30, 3, 0), c))
        val midnight = c.copy(dayStart = "00:00")
        assertEquals("2026-11-30", Game.habitDay(java.time.LocalDateTime.of(2026, 11, 30, 0, 1), midnight))
    }

    @Test fun yesterdayListsOnlyWhatWasExpectedAndLeftUndone() {
        var s = Seed.fresh()
        s = Game.addHabit(s, "Read", "book", 1, emptyList(), null)
        s = Game.addHabit(s, "Water", "water", 1, emptyList(), null, amount = true, target = 2000)
        s = Game.addHabit(s, "Run", "run", 1, listOf(1), null) // Mondays only
        s = Game.addHabit(s, "Stretch", "yoga", 1, emptyList(), null, since = today) // added on the 29th
        val day = "2026-11-28" // a Saturday
        s = Game.quickAction(s, "read", day)
        s = Game.addWater(s, "water", 500, day)
        assertEquals(listOf("water"), Game.unfinished(s, day).map { it.id })
        s = Game.remove(s, "water")
        assertTrue(Game.unfinished(s, day).isEmpty())
    }

    @Test fun finishingYesterdayCompletesItWithItsPoints() {
        var s = Seed.fresh()
        s = Game.addHabit(s, "Water", "water", 1, emptyList(), null, amount = true, target = 2000, points = 8)
        s = Game.addHabit(s, "Floss", "tooth", 2, emptyList(), null)
        val day = "2026-11-28"
        s = Game.addWater(s, "water", 1200, day)
        s = Game.finish(s, "water", day)
        s = Game.finish(s, "floss", day)
        val w = s.habits.first { it.id == "water" }
        assertEquals(2000, Game.amountOf(w, s.days[day]))
        assertTrue(Game.hit(w, s.days[day]))
        assertEquals(8, s.days[day]!!.pts["water"])
        assertEquals(2, Game.countOf(s.habits.first { it.id == "floss" }, s.days[day]))
        assertTrue(Game.unfinished(s, day).isEmpty())
    }
}
