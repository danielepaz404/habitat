package app.phonehome.data

import kotlinx.serialization.json.Json

/**
 * Imports data/seed.json (the web version export of 15 Nov 2026) and applies the launcher
 * decisions on top of it, so nothing is retyped:
 * - Skincare becomes the once a day "Skin cream" habit (decided 15 Nov 2026, no more parts).
 * - Sunscreen and Meds habits are added to the daily log.
 * - Gym becomes active, three times a week unless he changes it in Settings.
 */
object Seed {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    const val WATER = "water"
    const val SKIN_CREAM = "skincare"
    const val SUNSCREEN = "sunscreen"
    const val MEDS = "meds"
    const val GYM = "gym"
    const val PHOTOSHOOT = "photoshoot"

    fun parse(text: String): AppState = migrate(json.decodeFromString(AppState.serializer(), text))

    /** The schema a brand new install starts at: none of his migrations apply to it. */
    const val LATEST = 4

    /**
     * What a new install starts with (decided 29 Nov 2026, for his friend): no quests and no
     * habits, only the defaults. His own data comes from the phone's file or from sync, never
     * from the seed, so nobody else gets his goals.
     */
    fun fresh(): AppState = AppState(config = Config(schema = LATEST))

    fun migrate(s: AppState): AppState {
        // Everything below is his own history: it runs only on data that started from his
        // seed (schema 0), never on a fresh install.
        if (s.config.schema >= LATEST) return s
        var habits = s.habits
        if (s.config.schema < 1) habits = habits.map { h ->
            if (h.id == SKIN_CREAM) h.copy(title = "Skin cream", parts = emptyList()) else h
        }
        // Habit slots versus daily log items is still an open question, so the new
        // daily log habits start active and are listed in the reply to him.
        if (s.config.schema < 1 && habits.none { it.id == SUNSCREEN }) {
            habits = habits + Habit(id = SUNSCREEN, title = "Sunscreen", kind = "tick", status = "active", order = 4)
        }
        // Gym earns XP like the other habits (decided 16 Nov 2026). His seed note says
        // three sessions a week, so that is the starting schedule.
        if (s.config.schema < 1) habits = habits.map { h ->
            if (h.id == GYM && h.status == "waiting") h.copy(status = "active", perWeek = h.perWeek ?: 3) else h
        }
        if (s.config.schema < 1 && habits.none { it.id == MEDS }) {
            habits = habits + Habit(id = MEDS, title = "Meds", kind = "tick", status = "active", order = 5)
        }
        var config = s.config
        // Schema 1 (16 Nov 2026): one habits card. Icons, and the row order he sees:
        // water, sunscreen, skin cream, meds, gym. Runs once so later edits are kept.
        if (config.schema < 1) {
            val icons = mapOf(WATER to "glass", SUNSCREEN to "sun", SKIN_CREAM to "drop", MEDS to "pill", GYM to "dumbbell")
            val order = listOf(WATER, SUNSCREEN, SKIN_CREAM, MEDS, GYM)
            habits = habits.map { h ->
                h.copy(
                    icon = h.icon.ifEmpty { icons[h.id] ?: "star" },
                    order = order.indexOf(h.id).takeIf { it >= 0 }?.plus(1) ?: h.order,
                )
            }
            config = config.copy(schema = 1)
        }
        var quests = s.quests
        // Schema 2 (19 Nov 2026): he added a photoshoot goal. No start date and no cost:
        // he sets both. Steps are a first draft.
        if (config.schema < 2) {
            if (quests.none { it.id == PHOTOSHOOT }) {
                quests = quests + Quest(
                    id = PHOTOSHOOT, title = "Photoshooting", area = "Style", weeks = 2, xp = 100,
                    status = "queue", order = (quests.maxOfOrNull { it.order } ?: 0) + 1,
                    steps = listOf(
                        Step("Pick a photographer"),
                        Step("Choose the looks and the places"),
                        Step("Book the date"),
                        Step("Do the shoot"),
                        Step("Pick and edit the photos"),
                    ),
                )
            }
            config = config.copy(schema = 2)
        }
        // Schema 3 (19 Nov 2026): he gave the expected times. Sunscreen at 07:30, meds at
        // 22:00 (as the last of the day's doses when there is more than one).
        if (config.schema < 3) {
            habits = habits.map { h ->
                when {
                    h.times.isNotEmpty() -> h
                    h.id == SUNSCREEN -> h.copy(times = listOf("07:30"))
                    h.id == MEDS && h.perDay <= 1 -> h.copy(times = listOf("22:00"))
                    h.id == MEDS -> h.copy(times = Game.dueTimes(h, h.perDay, config).dropLast(1) + "22:00")
                    else -> h
                }
            }
            config = config.copy(schema = 3)
        }
        // Schema 4 (19 Nov 2026): meds is once a day, at 22:00 (he corrected it). Any day
        // already logged keeps its record; only the habit changes.
        if (config.schema < 4) {
            habits = habits.map { h -> if (h.id == MEDS) h.copy(perDay = 1, times = listOf("22:00")) else h }
            config = config.copy(schema = 4)
        }
        return s.copy(habits = habits, config = config, quests = quests)
    }
}
