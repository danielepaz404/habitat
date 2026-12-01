package app.phonehome

import app.phonehome.data.AppState
import app.phonehome.data.Task
import app.phonehome.data.Tasks
import app.phonehome.data.Tasks.Urgency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TasksTest {
    /** A Friday. */
    private val today = "2026-11-20"

    private fun add(t: Task, on: String = today) = Tasks.add(AppState(), t, on)
    private fun AppState.task() = tasks.single()

    @Test fun oneTimeTaskShowsOnItsDateAndEndsWhenDone() {
        var s = add(Task("cut", "Haircut", date = "2026-11-24", time = "15:00"))
        assertEquals("2026-11-24", s.task().next)
        assertTrue(Tasks.dueOn(s, today).isEmpty())
        assertEquals(1, Tasks.dueOn(s, "2026-11-24").size)
        s = Tasks.done(s, "cut", "2026-11-24")
        assertNull(s.task().next)
        assertTrue(Tasks.dueOn(s, "2026-11-25").isEmpty())
    }

    @Test fun laterDaysShowEachDateOfTheSchedule() {
        // Trash on Mondays and Thursdays, a haircut on Tuesday the 24th.
        var s = add(Task("t", "Trash", repeat = Tasks.WEEKDAYS, date = today, weekdays = listOf(1, 4)))
        s = Tasks.add(s, Task("cut", "Haircut", date = "2026-11-24", time = "15:00"), today)
        assertEquals(listOf("Trash"), Tasks.onDay(s, "2026-11-23", today).map { it.title })
        assertEquals(listOf("Haircut"), Tasks.onDay(s, "2026-11-24", today).map { it.title })
        assertEquals(listOf("Trash"), Tasks.onDay(s, "2026-11-26", today).map { it.title })
        assertTrue(Tasks.onDay(s, "2026-11-25", today).isEmpty())
        // Today and earlier belong to the normal agenda.
        assertTrue(Tasks.onDay(s, today, today).isEmpty())
        assertEquals(setOf("2026-11-23", "2026-11-24", "2026-11-26", "2026-11-30"), Tasks.days(s, today, "2026-11-30", today))
        // Moved from Monday to Tuesday: gone from Monday, shows on Tuesday, then Thursday as usual.
        s = Tasks.postpone(s, "t", today)
        assertEquals("2026-11-24", s.tasks.first { it.id == "t" }.next)
        assertTrue(Tasks.onDay(s, "2026-11-23", today).isEmpty())
        assertEquals(listOf("Trash", "Haircut"), Tasks.onDay(s, "2026-11-24", today).map { it.title })
        assertTrue(Tasks.onDay(s, "2026-11-26", today).any { it.id == "t" })
    }

    @Test fun anUndoneTaskStaysOnTheAgendaAsLate() {
        val s = add(Task("t", "Trash", date = today))
        assertEquals(1, Tasks.dueOn(s, "2026-11-23").size)
    }

    @Test fun weekdays() {
        // Trash on Mondays and Thursdays.
        var s = add(Task("t", "Trash", repeat = Tasks.WEEKDAYS, date = today, weekdays = listOf(1, 4)))
        assertEquals("2026-11-23", s.task().next)
        s = Tasks.done(s, "t", "2026-11-23")
        assertEquals("2026-11-26", s.task().next)
    }

    @Test fun everyNDaysCountsFromItsStartDate() {
        var s = add(Task("b", "Bedsheets", repeat = Tasks.EVERY, date = "2026-11-15", every = 7))
        assertEquals("2026-11-22", s.task().next)
        // Done a day late: the next one keeps the Sunday rhythm.
        s = Tasks.done(s, "b", "2026-11-23")
        assertEquals("2026-11-29", s.task().next)
    }

    @Test fun monthlyUsesTheLastDayOfShortMonths() {
        var s = add(Task("r", "Rent", repeat = Tasks.MONTHLY, date = today, monthDay = 31))
        assertEquals("2026-11-30", s.task().next)
        s = Tasks.done(s, "r", "2026-11-30")
        assertEquals("2026-12-31", s.task().next)
        s = Tasks.done(s, "r", "2026-12-31")
        s = Tasks.done(s, "r", "2027-01-31")
        assertEquals("2027-02-28", s.task().next)
    }

    @Test fun yearlyOn29FebFallsOn28FebInOtherYears() {
        val t = Task("y", "Birthday", repeat = Tasks.YEARLY, date = today, yearDay = "02-29")
        assertEquals("2027-02-28", Tasks.firstOnOrAfter(t, today))
        assertEquals("2028-02-29", Tasks.firstOnOrAfter(t, "2028-01-01"))
        assertFalse(Tasks.occursOn(t, LocalDate.parse("2028-02-28")))
    }

    @Test fun swipeRightMovesOneDayAndKeepsTheSchedule() {
        var s = add(Task("t", "Trash", repeat = Tasks.WEEKDAYS, date = today, weekdays = listOf(1, 4), time = "20:00"))
        s = Tasks.postpone(s, "t", "2026-11-23")
        assertEquals("2026-11-24", s.task().next)
        assertEquals("20:00", s.task().time)
        s = Tasks.done(s, "t", "2026-11-24")
        assertEquals("2026-11-26", s.task().next)
    }

    @Test fun swipeRightAcrossTheEndOfAMonth() {
        var s = add(Task("x", "Pay", date = "2026-11-30"))
        s = Tasks.postpone(s, "x", "2026-11-30")
        assertEquals("2026-12-01", s.task().next)
    }

    @Test fun aLateTaskMovesToTomorrowAndItsNextDateComesAfterToday() {
        var s = add(Task("t", "Trash", repeat = Tasks.WEEKDAYS, date = today, weekdays = listOf(1)))
        // Due Monday 23rd, still open on Wednesday 25th.
        assertEquals("2026-11-26", Tasks.postpone(s, "t", "2026-11-25").task().next)
        s = Tasks.done(s, "t", "2026-11-25")
        assertEquals("2026-11-30", s.task().next)
    }

    @Test fun editingTheNameKeepsAMoveButAScheduleChangeStartsFresh() {
        var s = add(Task("t", "Trash", repeat = Tasks.WEEKDAYS, date = today, weekdays = listOf(1)))
        s = Tasks.postpone(s, "t", "2026-11-23")
        s = Tasks.edit(s, s.task().copy(title = "Take out the trash"), "2026-11-23")
        assertEquals("2026-11-24", s.task().next)
        s = Tasks.edit(s, s.task().copy(weekdays = listOf(3)), "2026-11-23")
        assertEquals("2026-11-25", s.task().next)
    }

    @Test fun calendarEventsAreMarkedPerDay() {
        var s = Tasks.markEvent(AppState(), "12-1700000000000", today)
        assertTrue(Tasks.eventDone(s, "12-1700000000000", today))
        assertFalse(Tasks.eventDone(s, "12-1700000000000", "2026-11-21"))
        s = Tasks.markEvent(s, "12-1700000000000", today, done = false)
        assertFalse(Tasks.eventDone(s, "12-1700000000000", today))
    }

    @Test fun colours() {
        val ten = 10 * 60
        assertEquals(Urgency.None, Tasks.urgency(ten, ten + 60, ten - 31))
        assertEquals(Urgency.Soon, Tasks.urgency(ten, ten + 60, ten - 30))
        assertEquals(Urgency.Soon, Tasks.urgency(ten, ten + 60, ten + 60))
        assertEquals(Urgency.Late, Tasks.urgency(ten, ten + 60, ten + 61))
        // A task has no end: red once its time has passed.
        assertEquals(Urgency.Soon, Tasks.urgency(ten, null, ten))
        assertEquals(Urgency.Late, Tasks.urgency(ten, null, ten + 1))
        // Whole day: red from 22:00.
        assertEquals(Urgency.None, Tasks.urgency(null, null, 19 * 60))
        assertEquals(Urgency.Soon, Tasks.urgency(null, null, 21 * 60))
        assertEquals(Urgency.Late, Tasks.urgency(null, null, 22 * 60))
        assertEquals(Urgency.Late, Tasks.urgency(ten, null, 0, lateFromBefore = true))
    }
}
