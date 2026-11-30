package app.phonehome.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Where quests, habits and days live. Firestore will be a second implementation. */
interface QuestRepository {
    val state: StateFlow<AppState>
    fun update(f: (AppState) -> AppState)
}

/**
 * Local file store, mirrored to Firestore once signed in. A new install starts empty
 * (Seed.fresh); data/seed.json is no longer shipped in the app. Writes go to a temp file then rename, so a
 * crash mid write never leaves a half file.
 */
class LocalRepository(private val context: Context) : QuestRepository {
    private val file = File(context.filesDir, "state.json")
    // One writer at a time, and it always writes the latest state, so saves never land out of order.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val _state = MutableStateFlow(load())
    override val state: StateFlow<AppState> = _state.asStateFlow()

    private fun load(): AppState {
        if (file.exists()) {
            runCatching { return Seed.migrate(Seed.json.decodeFromString(AppState.serializer(), file.readText())) }
        }
        return Seed.fresh()
    }

    /** Called with the state before and after each change he makes (sync uploads the difference). */
    @Volatile var onLocalChange: ((AppState, AppState) -> Unit)? = null

    @Synchronized
    override fun update(f: (AppState) -> AppState) {
        val before = _state.value
        val next = f(before)
        if (next == before) return
        _state.value = next
        save()
        onLocalChange?.invoke(before, next)
    }

    /** A change that came from the server: shown and saved, never uploaded again. */
    @Synchronized
    fun applyRemote(f: (AppState) -> AppState) {
        val next = f(_state.value)
        if (next == _state.value) return
        _state.value = next
        save()
    }

    /** Keeps a copy of the data as it was before the first sync, once. */
    fun backupOnce() {
        val backup = File(context.filesDir, "state.before-sync.json")
        if (!backup.exists() && file.exists()) runCatching { file.copyTo(backup) }
    }

    private fun save() {
        io.launch {
            val text = Seed.json.encodeToString(AppState.serializer(), _state.value)
            val tmp = File(file.parentFile, "state.json.tmp")
            tmp.writeText(text)
            tmp.renameTo(file)
        }
    }
}
