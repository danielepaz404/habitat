package app.phonehome.data

import java.time.LocalDate
import java.time.LocalTime

/* The agenda reads the phone's calendars (PhoneCalendarAgenda). Weather lives in Weather.kt. */

/** key: the calendar event id and the start of this instance, so a done mark is for that one day. */
data class AgendaEvent(val title: String, val start: LocalTime, val end: LocalTime, val allDay: Boolean = false, val location: String = "", val key: String = "")

interface AgendaSource {
    fun eventsOn(date: LocalDate): List<AgendaEvent>

    /** The days from `from` to `to` (both included) with at least one event, for the day picker's dots. */
    fun daysWithEvents(from: LocalDate, to: LocalDate): Set<LocalDate> =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.filter { eventsOn(it).isNotEmpty() }.toSet()
}

/** SAMPLE events, the same ones as the approved mockup. Kept for previews and tests. */
object SampleAgenda : AgendaSource {
    override fun eventsOn(date: LocalDate) = listOf(
        AgendaEvent("Breakfast", LocalTime.of(8, 0), LocalTime.of(8, 30)),
        AgendaEvent("Deep work", LocalTime.of(10, 0), LocalTime.of(12, 0)),
        AgendaEvent("Lunch", LocalTime.of(13, 0), LocalTime.of(14, 0)),
        AgendaEvent("Walk the dog", LocalTime.of(14, 30), LocalTime.of(15, 0)),
        AgendaEvent("Weekly review", LocalTime.of(15, 0), LocalTime.of(16, 0)),
        AgendaEvent("Call with the bank", LocalTime.of(16, 30), LocalTime.of(17, 0)),
        AgendaEvent("Gym", LocalTime.of(18, 0), LocalTime.of(19, 0)),
        AgendaEvent("Dinner", LocalTime.of(19, 30), LocalTime.of(20, 30)),
        AgendaEvent("Read", LocalTime.of(21, 0), LocalTime.of(22, 0)),
    )
}
