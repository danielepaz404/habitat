package app.phonehome.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Instances
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Agenda source decided on 16 Nov 2026 (option B): every calendar synced to the phone,
 * read through Android's calendar provider. This covers Google Calendar; Apple Calendar
 * shows up only if it is synced to the phone.
 */
class PhoneCalendarAgenda(private val context: Context) : AgendaSource {

    fun hasPermission() =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    override fun eventsOn(date: LocalDate): List<AgendaEvent> {
        if (!hasPermission()) return emptyList()
        val zone = ZoneId.systemDefault()
        val dayStart = date.atStartOfDay(zone)
        val dayEnd = date.plusDays(1).atStartOfDay(zone)
        // All day instances are stored in UTC, so widen the window by a day on each side
        // and filter afterwards.
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, dayStart.minusDays(1).toInstant().toEpochMilli())
            ContentUris.appendId(it, dayEnd.plusDays(1).toInstant().toEpochMilli())
        }.build()
        val cols = arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.VISIBLE, Instances.EVENT_LOCATION, Instances.EVENT_ID)
        val out = mutableListOf<AgendaEvent>()
        runCatching {
            context.contentResolver.query(uri, cols, "${Instances.VISIBLE} = 1", null, "${Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext()) {
                    val title = c.getString(0)?.takeIf { it.isNotBlank() } ?: "(No title)"
                    val begin = c.getLong(1)
                    val end = c.getLong(2)
                    val allDay = c.getInt(3) == 1
                    val place = c.getString(5)?.trim().orEmpty()
                    val key = "${c.getLong(6)}-$begin"
                    if (allDay) {
                        val first = Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate()
                        val last = Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)
                        if (!date.isBefore(first) && !date.isAfter(last)) {
                            out += AgendaEvent(title, java.time.LocalTime.MIDNIGHT, java.time.LocalTime.MIDNIGHT, allDay = true, location = place, key = key)
                        }
                    } else {
                        val s = LocalDateTime.ofInstant(Instant.ofEpochMilli(begin), zone)
                        val e = LocalDateTime.ofInstant(Instant.ofEpochMilli(end), zone)
                        if (e.isAfter(dayStart.toLocalDateTime()) && s.isBefore(dayEnd.toLocalDateTime())) {
                            // Clamp events that cross midnight to today.
                            val start = if (s.toLocalDate().isBefore(date)) java.time.LocalTime.MIN else s.toLocalTime()
                            val stop = if (e.toLocalDate().isAfter(date)) java.time.LocalTime.MAX else e.toLocalTime()
                            out += AgendaEvent(title, start, stop, location = place, key = key)
                        }
                    }
                }
            }
        }
        return out.sortedWith(compareBy({ !it.allDay }, { it.start }))
    }

    /** One query for the whole range instead of one per day. */
    override fun daysWithEvents(from: LocalDate, to: LocalDate): Set<LocalDate> {
        if (!hasPermission()) return emptySet()
        val zone = ZoneId.systemDefault()
        val start = from.atStartOfDay(zone)
        val end = to.plusDays(1).atStartOfDay(zone)
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, start.minusDays(1).toInstant().toEpochMilli())
            ContentUris.appendId(it, end.plusDays(1).toInstant().toEpochMilli())
        }.build()
        val out = mutableSetOf<LocalDate>()
        runCatching {
            context.contentResolver.query(uri, arrayOf(Instances.BEGIN, Instances.END, Instances.ALL_DAY), "${Instances.VISIBLE} = 1", null, null)?.use { c ->
                while (c.moveToNext()) {
                    val begin = c.getLong(0)
                    val stop = c.getLong(1)
                    // Same rules as eventsOn: all day ones by their UTC dates, the end exclusive.
                    val (first, last) = if (c.getInt(2) == 1) {
                        Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate() to
                            Instant.ofEpochMilli(stop).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)
                    } else {
                        Instant.ofEpochMilli(begin).atZone(zone).toLocalDate() to
                            Instant.ofEpochMilli(maxOf(begin, stop - 1)).atZone(zone).toLocalDate()
                    }
                    var d = maxOf(first, from)
                    val until = minOf(last, to)
                    while (!d.isAfter(until)) { out += d; d = d.plusDays(1) }
                }
            }
        }
        return out
    }
}
