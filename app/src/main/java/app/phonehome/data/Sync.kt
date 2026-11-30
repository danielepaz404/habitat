package app.phonehome.data

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import app.phonehome.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Laptop sync (decided 19 Nov 2026). The local file stays what the screen reads, so the
 * launcher starts instantly and works offline or signed out. Firestore mirrors it under
 * users/{uid}/ and other devices' changes come back through listeners.
 *
 * Safety rules:
 * - Only the phone seeds the server, and only when the SERVER (not the cache) says it is empty.
 * - Nothing from a listener is applied before that collection has had a server answer.
 * - Changes that came from the server go through applyRemote and are never uploaded again.
 * - Days are merged key by key, so the phone and the laptop can log the same day.
 * - Before the first sync the local data is copied to state.before-sync.json on the phone.
 */
class Sync(private val activityContext: android.content.Context, private val repo: LocalRepository) {
    sealed interface Status {
        data object SignedOut : Status
        data class Working(val email: String) : Status
        data class On(val email: String) : Status
        data class Failed(val message: String) : Status
    }

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _status = MutableStateFlow<Status>(Status.SignedOut)
    val status: StateFlow<Status> = _status.asStateFlow()

    private var listeners = emptyList<ListenerRegistration>()
    @Volatile private var ready = false

    init {
        repo.onLocalChange = { before, after -> if (ready) push(before, after) }
        auth.currentUser?.let { start(it.uid, it.email.orEmpty()) }
    }

    /** Google sign-in through Android's account picker, then into Firebase. */
    suspend fun signIn(activity: Activity) {
        try {
            val option = GetGoogleIdOption.Builder()
                .setServerClientId(activity.getString(R.string.web_client_id))
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()
            val result = CredentialManager.create(activity)
                .getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
            val cred = result.credential
            if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                _status.value = Status.Failed("That sign-in is not a Google account.")
                return
            }
            val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
            val user = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user ?: return
            start(user.uid, user.email.orEmpty())
        } catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) {
            // He closed the picker; nothing to report.
        } catch (e: Exception) {
            Log.w(TAG, "sign in", e)
            _status.value = Status.Failed(e.message ?: "Sign-in failed.")
        }
    }

    /** Stops syncing. The data stays on the phone. */
    fun signOut() {
        stop()
        auth.signOut()
        _status.value = Status.SignedOut
    }

    private fun base(uid: String) = db.collection("users").document(uid)

    private fun stop() {
        ready = false
        listeners.forEach { it.remove() }
        listeners = emptyList()
    }

    private fun start(uid: String, email: String) {
        stop()
        _status.value = Status.Working(email)
        scope.launch {
            try {
                repo.backupOnce()
                val root = base(uid)
                // Ask the server, never the cache, whether anything is there yet.
                val remote = SyncDocs.collections.associateWith { root.collection(it).get(Source.SERVER).await() }
                if (remote.values.all { it.isEmpty }) {
                    upload(uid, SyncDocs.toDocs(repo.state.value).map { (p, f) -> SyncDocs.Put(p, f) })
                } else {
                    repo.applyRemote { s ->
                        remote.entries.fold(s) { acc, (c, snap) ->
                            SyncDocs.applyCollection(acc, c, snap.documents.associate { it.id to SyncDocs.toJsonObject(it.data ?: emptyMap()) })
                        }
                    }
                }
                listen(uid)
                ready = true
                _status.value = Status.On(email)
            } catch (e: Exception) {
                Log.w(TAG, "start", e)
                _status.value = Status.Failed(
                    if (e.message?.contains("PERMISSION_DENIED") == true) "This Google account is not allowed to sync." else (e.message ?: "Could not reach the server.")
                )
            }
        }
    }

    private fun listen(uid: String) {
        val root = base(uid)
        listeners = SyncDocs.collections.map { c ->
            var heardServer = false
            root.collection(c).addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                if (snap.metadata.isFromCache && !heardServer) return@addSnapshotListener
                heardServer = true
                val docs = snap.documents.associate { it.id to SyncDocs.toJsonObject(it.data ?: emptyMap()) }
                repo.applyRemote { SyncDocs.applyCollection(it, c, docs) }
            }
        }
    }

    private fun push(before: AppState, after: AppState) {
        val uid = auth.currentUser?.uid ?: return
        val ops = SyncDocs.diff(before, after)
        if (ops.isNotEmpty()) scope.launch { runCatching { upload(uid, ops) }.onFailure { Log.w(TAG, "push", it) } }
    }

    /** Writes in batches (Firestore takes up to 500 per batch). Works offline: it queues. */
    private suspend fun upload(uid: String, ops: List<SyncDocs.Op>) {
        val root = base(uid)
        ops.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { op ->
                val ref = root.collection(op.path.substringBefore('/')).document(op.path.substringAfter('/'))
                when (op) {
                    is SyncDocs.Put -> batch.set(ref, SyncDocs.fromJson(op.fields)!!)
                    is SyncDocs.Delete -> batch.delete(ref)
                    is SyncDocs.Merge -> {
                        val m = mutableMapOf<String, Any?>()
                        op.changes.forEach { (path, v) ->
                            val value: Any? = if (v == null) FieldValue.delete() else SyncDocs.fromJson(v)
                            if (path.size == 1) m[path[0]] = value
                            else {
                                @Suppress("UNCHECKED_CAST")
                                val inner = m.getOrPut(path[0]) { mutableMapOf<String, Any?>() } as MutableMap<String, Any?>
                                inner[path[1]] = value
                            }
                        }
                        batch.set(ref, m, SetOptions.merge())
                    }
                }
            }
            batch.commit().await()
        }
    }

    companion object { private const val TAG = "Sync" }
}
