package app.phonehome

import app.phonehome.data.AppState
import app.phonehome.data.Game
import app.phonehome.data.Seed
import app.phonehome.data.SyncDocs
import app.phonehome.data.Task
import app.phonehome.data.Tasks
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncDocsTest {
    private val today = "2026-11-19"

    private fun seed(): AppState =
        Seed.parse(javaClass.classLoader!!.getResource("seed.json")!!.readText())

    /** What a server round trip does: JSON to Firestore values and back, per collection. */
    private fun throughServer(s: AppState): AppState {
        val docs = SyncDocs.toDocs(s).mapValues { (_, f) ->
            @Suppress("UNCHECKED_CAST")
            SyncDocs.toJsonObject(SyncDocs.fromJson(f) as Map<String, Any?>)
        }
        var out = AppState()
        SyncDocs.collections.forEach { c ->
            val part = docs.filterKeys { it.startsWith("$c/") }.mapKeys { it.key.removePrefix("$c/") }
            out = SyncDocs.applyCollection(out, c, part)
        }
        return out
    }

    @Test fun stateSurvivesTheServerRoundTrip() {
        var s = seed()
        s = Game.quickAction(s, Seed.WATER, today)
        s = Game.setCount(s, Seed.MEDS, 1, today)
        s = Game.setCost(s, s.quests.first().id, 40)
        s = Tasks.add(s, Task("trash", "Trash", repeat = Tasks.WEEKDAYS, date = today, weekdays = listOf(1, 4), time = "20:00"), today)
        s = Tasks.add(s, Task("cut", "Haircut", date = today), today)
        s = Tasks.markEvent(s, "7-1763550000000", today)
        val back = throughServer(s)
        assertEquals(s.tasks.sortedBy { it.id }, back.tasks.sortedBy { it.id })
        // Firestore returns documents by id; every screen sorts by order itself.
        assertEquals(s.quests.sortedBy { it.id }, back.quests.sortedBy { it.id })
        assertEquals(s.habits.sortedBy { it.id }, back.habits.sortedBy { it.id })
        assertEquals(s.days, back.days)
        assertEquals(s.unlocks, back.unlocks)
        assertEquals(s.config, back.config)
    }

    @Test fun applyingRemoteDataWritesNothingBack() {
        val s = Game.quickAction(seed(), Seed.WATER, today)
        assertTrue(SyncDocs.diff(s, throughServer(s)).isEmpty())
    }

    @Test fun aDayChangeOnlyTouchesThatHabit() {
        val a = Game.quickAction(seed(), Seed.WATER, today)
        val b = Game.setCount(a, Seed.MEDS, 1, today)
        val ops = SyncDocs.diff(a, b)
        assertEquals(1, ops.size)
        val m = ops.single() as SyncDocs.Merge
        assertEquals("days/$today", m.path)
        assertEquals(setOf(listOf("vals", Seed.MEDS), listOf("targets", Seed.MEDS), listOf("pts", Seed.MEDS)), m.changes.map { it.first }.toSet())
        assertEquals(JsonPrimitive(1), m.changes.first { it.first == listOf("vals", Seed.MEDS) }.second)
    }

    @Test fun eventMarksMergeKeyByKey() {
        val a = Tasks.markEvent(Game.quickAction(seed(), Seed.WATER, today), "1-100", today)
        val b = Tasks.markEvent(a, "2-200", today)
        val m = SyncDocs.diff(a, b).single() as SyncDocs.Merge
        assertEquals(listOf(listOf("events", "2-200")), m.changes.map { it.first })
    }

    @Test fun aTaskChangeOnlyTouchesItsFields() {
        val a = Tasks.add(seed(), Task("cut", "Haircut", date = today, time = "15:00"), today)
        val m = SyncDocs.diff(a, Tasks.done(a, "cut", today)).single() as SyncDocs.Merge
        assertEquals("tasks/cut", m.path)
        // next is cleared (a field delete), doneAt is set.
        assertEquals(setOf(listOf("next"), listOf("doneAt")), m.changes.map { it.first }.toSet())
        assertEquals(null, m.changes.first { it.first == listOf("next") }.second)
    }

    @Test fun newDocsArePutAndRemovedOnesDeleted() {
        val a = seed()
        val b = Game.quickAction(a, Seed.WATER, today)
        assertTrue(SyncDocs.diff(a, b).single() is SyncDocs.Put)
        val c = b.copy(quests = b.quests.drop(1))
        assertEquals(SyncDocs.Delete("quests/${b.quests.first().id}"), SyncDocs.diff(b, c).single())
    }

    @Test fun theHigherSchemaWins() {
        val s = seed()
        val low = SyncDocs.toDocs(s.copy(config = s.config.copy(schema = 1)))["meta/config"]!!
        val out = SyncDocs.applyCollection(s, "meta", mapOf("config" to low))
        assertEquals(s.config.schema, out.config.schema)
    }

    @Test fun wholeDoublesFromFirestoreBecomeWholeNumbers() {
        assertEquals(JsonPrimitive(250L), SyncDocs.toJson(250.0))
        assertEquals(JsonPrimitive(0.5), SyncDocs.toJson(0.5))
    }
}
