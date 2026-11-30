package app.phonehome.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/**
 * The pure half of laptop sync (decided 19 Nov 2026): how the state maps to Firestore
 * documents and what to write when it changes. No Android or Firebase types, so it is
 * tested on the JVM.
 *
 * Layout under users/{uid}/: quests/{id}, habits/{id}, days/{YYYY-MM-DD},
 * unlocks/{questId}, tasks/{id}, meta/config. The id lives in the document id, not as a field.
 * Folders, app assignments and the theme stay on the phone.
 */
object SyncDocs {
    val collections = listOf("quests", "habits", "days", "unlocks", "tasks", "meta")
    private val json = Seed.json

    /** Fields to write. A path inside a document; a null value deletes that field. */
    sealed interface Op { val path: String }
    data class Put(override val path: String, val fields: JsonObject) : Op
    data class Merge(override val path: String, val changes: List<Pair<List<String>, JsonElement?>>) : Op
    data class Delete(override val path: String) : Op

    private fun strip(o: JsonElement, key: String) = JsonObject(o.jsonObject - key)

    /** Every document the state is made of, keyed by "collection/id". */
    fun toDocs(s: AppState): Map<String, JsonObject> = buildMap {
        s.quests.forEach { put("quests/${it.id}", strip(json.encodeToJsonElement(Quest.serializer(), it), "id")) }
        s.habits.forEach { put("habits/${it.id}", strip(json.encodeToJsonElement(Habit.serializer(), it), "id")) }
        s.days.forEach { (d, day) -> put("days/$d", json.encodeToJsonElement(Day.serializer(), day).jsonObject) }
        s.unlocks.forEach { put("unlocks/${it.questId}", strip(json.encodeToJsonElement(Unlock.serializer(), it), "questId")) }
        s.tasks.forEach { put("tasks/${it.id}", strip(json.encodeToJsonElement(Task.serializer(), it), "id")) }
        put("meta/config", json.encodeToJsonElement(Config.serializer(), s.config).jsonObject)
    }

    /** Nested maps inside a day are merged key by key, so two devices logging different habits never clash. */
    private val nested = setOf("vals", "targets", "pts", "events")

    fun diff(old: AppState, new: AppState): List<Op> {
        val a = toDocs(old)
        val b = toDocs(new)
        val ops = mutableListOf<Op>()
        b.forEach { (path, nf) ->
            val of = a[path]
            if (of == null) { ops += Put(path, nf); return@forEach }
            if (of == nf) return@forEach
            val changes = mutableListOf<Pair<List<String>, JsonElement?>>()
            (of.keys + nf.keys).forEach { k ->
                val ov = of[k]
                val nv = nf[k]
                if (ov == nv) return@forEach
                if (path.startsWith("days/") && k in nested && (ov == null || ov is JsonObject) && (nv == null || nv is JsonObject)) {
                    val om = (ov as? JsonObject) ?: JsonObject(emptyMap())
                    val nm = (nv as? JsonObject) ?: JsonObject(emptyMap())
                    (om.keys + nm.keys).forEach { sub -> if (om[sub] != nm[sub]) changes += listOf(k, sub) to nm[sub] }
                } else {
                    changes += listOf(k) to nv
                }
            }
            if (changes.isNotEmpty()) ops += Merge(path, changes)
        }
        a.keys.filter { it !in b }.forEach { ops += Delete(it) }
        return ops
    }

    /**
     * Replaces one collection of the state with what the server holds. The config keeps
     * the higher migration schema, so a migration never runs twice.
     */
    fun applyCollection(s: AppState, collection: String, docs: Map<String, JsonObject>): AppState = when (collection) {
        "quests" -> s.copy(quests = docs.mapNotNull { (id, f) -> decode(Quest.serializer(), f, "id" to id) }.sortedBy { it.order })
        "habits" -> s.copy(habits = docs.mapNotNull { (id, f) -> decode(Habit.serializer(), f, "id" to id) }.sortedBy { it.order })
        "days" -> s.copy(days = docs.mapNotNull { (id, f) -> decode(Day.serializer(), f)?.let { id to it } }.toMap())
        "unlocks" -> s.copy(unlocks = docs.mapNotNull { (id, f) -> decode(Unlock.serializer(), f, "questId" to id) })
        "tasks" -> s.copy(tasks = docs.mapNotNull { (id, f) -> decode(Task.serializer(), f, "id" to id) }.sortedBy { it.createdAt })
        "meta" -> docs["config"]?.let { f -> decode(Config.serializer(), f) }
            ?.let { c -> s.copy(config = c.copy(schema = maxOf(c.schema, s.config.schema))) } ?: s
        else -> s
    }

    private fun <T> decode(ser: kotlinx.serialization.KSerializer<T>, f: JsonObject, id: Pair<String, String>? = null): T? =
        runCatching { json.decodeFromJsonElement(ser, if (id == null) f else JsonObject(f + (id.first to JsonPrimitive(id.second)))) }.getOrNull()

    // ---------- Firestore values <-> JSON ----------

    /** Firestore hands back Long, Double, Boolean, String, Map and List. Whole doubles become longs. */
    fun toJson(v: Any?): JsonElement = when (v) {
        null -> JsonNull
        is Boolean -> JsonPrimitive(v)
        is Long -> JsonPrimitive(v)
        is Int -> JsonPrimitive(v)
        is Double -> if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e15) JsonPrimitive(v.toLong()) else JsonPrimitive(v)
        is Number -> JsonPrimitive(v.toDouble())
        is String -> JsonPrimitive(v)
        is Map<*, *> -> JsonObject(v.entries.associate { (k, x) -> k.toString() to toJson(x) })
        is List<*> -> JsonArray(v.map { toJson(it) })
        else -> JsonPrimitive(v.toString())
    }

    fun toJsonObject(m: Map<String, Any?>): JsonObject = JsonObject(m.mapValues { toJson(it.value) })

    /** JSON to what Firestore stores. */
    fun fromJson(e: JsonElement?): Any? = when (e) {
        null, JsonNull -> null
        is JsonObject -> e.mapValues { fromJson(it.value) }
        is JsonArray -> e.map { fromJson(it) }
        is JsonPrimitive -> when {
            e.isString -> e.content
            e.booleanOrNull != null -> e.booleanOrNull
            e.longOrNull != null -> e.longOrNull
            else -> e.doubleOrNull
        }
    }
}
