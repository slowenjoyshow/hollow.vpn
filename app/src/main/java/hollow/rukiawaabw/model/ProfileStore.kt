package hollow.rukiawaabw.model

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class SessionRecord(
    val id: String,
    val profileName: String,
    val protocol: String,
    val startedAt: Long,
    val durationSec: Long,
    val rxBytes: Long,
    val txBytes: Long,
)

private val Context.store by preferencesDataStore("glassvpn")

class ProfileStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; classDiscriminator = "type" }
    private val listSer = ListSerializer(Profile.serializer())
    private val subSer = ListSerializer(Subscription.serializer())
    private val sessionSer = ListSerializer(SessionRecord.serializer())

    private val PROFILES = stringPreferencesKey("profiles")
    private val SELECTED = stringPreferencesKey("selected")
    private val SUBS = stringPreferencesKey("subscriptions")
    private val SESSIONS = stringPreferencesKey("sessions")

    val profiles: Flow<List<Profile>> = context.store.data.map { it[PROFILES] }.distinctUntilChanged()
        .map { raw -> raw?.let { runCatching { json.decodeFromString(listSer, it) }.getOrNull() } ?: emptyList() }
        .flowOn(Dispatchers.Default)

    val selectedId: Flow<String?> = context.store.data.map { it[SELECTED] }.distinctUntilChanged()

    val subscriptions: Flow<List<Subscription>> = context.store.data.map { it[SUBS] }.distinctUntilChanged()
        .map { raw -> raw?.let { runCatching { json.decodeFromString(subSer, it) }.getOrNull() } ?: emptyList() }
        .flowOn(Dispatchers.Default)

    val sessions: Flow<List<SessionRecord>> = context.store.data.map { it[SESSIONS] }.distinctUntilChanged()
        .map { raw -> raw?.let { runCatching { json.decodeFromString(sessionSer, it) }.getOrNull() } ?: emptyList() }
        .flowOn(Dispatchers.Default)

    suspend fun saveSubscription(sub: Subscription, fresh: List<Profile>) = context.store.edit { p ->
        val subs = p[SUBS]?.let { json.decodeFromString(subSer, it) } ?: emptyList()
        val old = subs.firstOrNull { it.url == sub.url }
        val oldIds = old?.profileIds?.toSet() ?: emptySet()
        val cur = p[PROFILES]?.let { json.decodeFromString(listSer, it) } ?: emptyList()
        val selectedOld = cur.firstOrNull { it.id == p[SELECTED] }

        val kept = cur.filterNot { it.id in oldIds }
        p[PROFILES] = json.encodeToString(listSer, kept + fresh)
        val saved = sub.copy(id = old?.id ?: sub.id, profileIds = fresh.map { it.id })
        p[SUBS] = json.encodeToString(subSer, subs.filterNot { it.url == sub.url } + saved)

        if (p[SELECTED] == null || p[SELECTED] in oldIds) {
            val pick = fresh.firstOrNull { it.name == selectedOld?.name } ?: fresh.firstOrNull()
            if (pick != null) p[SELECTED] = pick.id else p.remove(SELECTED)
        }
    }

    suspend fun removeSubscription(id: String) = context.store.edit { p ->
        val subs = p[SUBS]?.let { json.decodeFromString(subSer, it) } ?: emptyList()
        val sub = subs.firstOrNull { it.id == id } ?: return@edit
        val cur = p[PROFILES]?.let { json.decodeFromString(listSer, it) } ?: emptyList()
        p[PROFILES] = json.encodeToString(listSer, cur.filterNot { it.id in sub.profileIds })
        p[SUBS] = json.encodeToString(subSer, subs.filterNot { it.id == id })
        if (p[SELECTED] in sub.profileIds) p.remove(SELECTED)
    }

    suspend fun add(profile: Profile) = context.store.edit { p ->
        val cur = p[PROFILES]?.let { json.decodeFromString(listSer, it) } ?: emptyList()
        p[PROFILES] = json.encodeToString(listSer, cur + profile)
        if (p[SELECTED] == null) p[SELECTED] = profile.id
    }

    suspend fun update(profile: Profile) = context.store.edit { p ->
        val cur = p[PROFILES]?.let { json.decodeFromString(listSer, it) } ?: emptyList()
        p[PROFILES] = json.encodeToString(listSer, cur.map { if (it.id == profile.id) profile else it })
    }

    suspend fun rename(id: String, newName: String) = context.store.edit { p ->
        val clean = newName.trim()
        if (clean.isEmpty()) return@edit
        val cur = p[PROFILES]?.let { json.decodeFromString(listSer, it) } ?: emptyList()
        val updated = cur.map { item ->
            if (item.id != id) item else when (item) {
                is VlessProfile -> item.copy(name = clean)
                is VmessProfile -> item.copy(name = clean)
                is XrayProfile -> item.copy(name = clean)
                is AwgProfile -> item.copy(name = clean)
                is Socks5Profile -> item.copy(name = clean)
            }
        }
        p[PROFILES] = json.encodeToString(listSer, updated)
    }

    suspend fun duplicate(id: String) = context.store.edit { p ->
        val cur = p[PROFILES]?.let { json.decodeFromString(listSer, it) } ?: emptyList()
        val orig = cur.firstOrNull { it.id == id } ?: return@edit
        val copyId = UUID.randomUUID().toString()
        val copyName = "${orig.name} (копия)"
        val clone: Profile = when (orig) {
            is VlessProfile -> orig.copy(id = copyId, name = copyName)
            is VmessProfile -> orig.copy(id = copyId, name = copyName)
            is XrayProfile -> orig.copy(id = copyId, name = copyName)
            is AwgProfile -> orig.copy(id = copyId, name = copyName)
            is Socks5Profile -> orig.copy(id = copyId, name = copyName)
        }
        p[PROFILES] = json.encodeToString(listSer, cur + clone)
    }

    suspend fun remove(id: String) = context.store.edit { p ->
        val cur = p[PROFILES]?.let { json.decodeFromString(listSer, it) } ?: emptyList()
        p[PROFILES] = json.encodeToString(listSer, cur.filterNot { it.id == id })
        if (p[SELECTED] == id) p.remove(SELECTED)
    }

    suspend fun select(id: String) = context.store.edit { it[SELECTED] = id }

    suspend fun recordSession(record: SessionRecord) = context.store.edit { p ->
        val cur = p[SESSIONS]?.let { runCatching { json.decodeFromString(sessionSer, it) }.getOrNull() } ?: emptyList()
        val next = (listOf(record) + cur).take(25)
        p[SESSIONS] = json.encodeToString(sessionSer, next)
    }

    suspend fun clearSessions() = context.store.edit { p -> p.remove(SESSIONS) }

    suspend fun restoreAll(
        profiles: List<Profile>,
        subscriptions: List<Subscription>,
        selectedId: String?,
    ) = context.store.edit { p ->
        p[PROFILES] = json.encodeToString(listSer, profiles)
        p[SUBS] = json.encodeToString(subSer, subscriptions)
        val validSelected = selectedId?.takeIf { id -> profiles.any { it.id == id } } ?: profiles.firstOrNull()?.id
        if (validSelected != null) p[SELECTED] = validSelected else p.remove(SELECTED)
    }
}
