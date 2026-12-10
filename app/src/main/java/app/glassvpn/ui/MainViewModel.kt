package app.glassvpn.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.glassvpn.model.AppEntry
import app.glassvpn.model.AppSettings
import app.glassvpn.model.DeviceId
import app.glassvpn.model.ExitIpState
import app.glassvpn.model.InstalledApps
import app.glassvpn.model.LinkParser
import app.glassvpn.model.PingResult
import app.glassvpn.model.Pinger
import app.glassvpn.model.Profile
import app.glassvpn.model.ProfileExport
import app.glassvpn.model.ProfileStore
import app.glassvpn.model.SettingsStore
import app.glassvpn.model.Socks5Profile
import app.glassvpn.model.Subscription
import app.glassvpn.model.SubscriptionFetcher
import app.glassvpn.model.VlessProfile
import app.glassvpn.model.VmessProfile
import app.glassvpn.model.XrayProfile
import app.glassvpn.model.parseSubscription
import app.glassvpn.model.parseSubscriptionReport
import app.glassvpn.vpn.AppVpnService
import app.glassvpn.vpn.LogLevel
import app.glassvpn.vpn.VpnState
import app.glassvpn.vpn.VpnStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.UUID

sealed interface ImportState {
    data object Idle : ImportState
    data object Loading : ImportState
    data class Done(val added: Int, val source: String, val note: String = "") : ImportState
    data class Failed(val message: String) : ImportState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ProfileStore(app)
    private val settingsStore = SettingsStore(app)
    private val appContext = app.applicationContext

    val profiles = store.profiles.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val selectedId = store.selectedId.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val selected: StateFlow<Profile?> = combine(profiles, selectedId) { l, id -> l.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val sessions = store.sessions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val settings = settingsStore.settings.stateIn(
        viewModelScope, SharingStarted.Eagerly, runBlocking { settingsStore.settings.first() },
    )
    val importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val exitIp = MutableStateFlow<ExitIpState>(ExitIpState.Idle)

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsStore.update(transform) }
    }

    val installedApps = MutableStateFlow<List<AppEntry>?>(null)

    fun loadInstalledApps() {
        if (installedApps.value != null) return
        viewModelScope.launch { installedApps.value = InstalledApps.load(appContext) }
    }

    fun importText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            importState.value = ImportState.Failed("Вставь ссылку или конфиг")
            return
        }
        viewModelScope.launch { addParsed(trimmed, "текст") }
    }

    fun importUri(uri: Uri) {
        viewModelScope.launch {
            importState.value = ImportState.Loading
            val text = runCatching {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Не удалось открыть файл")
            }.getOrElse {
                importState.value = ImportState.Failed(it.message ?: "Не удалось прочитать файл")
                return@launch
            }
            addParsed(text, "файл")
        }
    }

    private suspend fun addParsed(text: String, source: String) {
        val trimmed = text.trim()
        val isUrl = (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) &&
            trimmed.none(Char::isWhitespace)

        if (isUrl) {
            importState.value = ImportState.Loading
            fetchSubscription(trimmed)
                .onSuccess { importState.value = ImportState.Done(it.first, "подписка", it.second) }
                .onFailure { importState.value = ImportState.Failed(it.message ?: "Не удалось загрузить подписку") }
            return
        }

        addProfiles(trimmed, source)
    }

    // Пинг серверов
    val pings = MutableStateFlow<Map<String, PingResult>>(emptyMap())
    val notice = MutableStateFlow<String?>(null)
    fun clearNotice() { notice.value = null }
    fun showNotice(msg: String) { notice.value = msg }

    private fun setPing(id: String, r: PingResult) { pings.update { it + (id to r) } }

    fun pingProfile(p: Profile) {
        viewModelScope.launch {
            setPing(p.id, PingResult.Testing)
            setPing(p.id, Pinger.ping(p))
        }
    }

    private suspend fun pingBatch(list: List<Profile>) = coroutineScope {
        list.forEach { setPing(it.id, PingResult.Testing) }
        val gate = Semaphore(8)
        list.map { p -> async { gate.withPermit { setPing(p.id, Pinger.ping(p)) } } }.awaitAll()
    }

    fun pingMany(list: List<Profile>) {
        if (list.isNotEmpty()) viewModelScope.launch { pingBatch(list) }
    }

    fun pingAll() = pingMany(profiles.value)

    fun pickBest() {
        viewModelScope.launch {
            val all = profiles.value
            if (all.isEmpty()) {
                notice.value = "Нет серверов для проверки"
                return@launch
            }
            notice.value = "Измеряем задержку до серверов…"
            pingBatch(all)
            val best = all.mapNotNull { p -> (pings.value[p.id] as? PingResult.Ok)?.let { p to it.ms } }
                .minByOrNull { it.second }
            if (best != null) {
                select(best.first.id)
                notice.value = "Лучший: «${best.first.name}» · ${best.second} мс"
            } else {
                notice.value = "Ни один сервер не ответил"
            }
        }
    }

    fun checkExitIp() {
        viewModelScope.launch {
            exitIp.value = ExitIpState.Loading
            val p = selected.value
            val viaProxy = VpnStatus.state.value == VpnState.Connected &&
                (p is VlessProfile || p is VmessProfile || p is XrayProfile)
            val res = Pinger.checkExitIp(viaProxy)
            exitIp.value = res
            when (res) {
                is ExitIpState.Ok -> VpnStatus.log(LogLevel.Ok, "Внешний IP: ${res.ip} (${res.country})")
                is ExitIpState.Failed -> VpnStatus.log(LogLevel.Warn, "Проверка IP: ${res.reason}")
                else -> Unit
            }
        }
    }

    fun resetExitIp() {
        exitIp.value = ExitIpState.Idle
    }

    val subscriptions = store.subscriptions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val refreshing = MutableStateFlow(false)
    val hwid: String by lazy { DeviceId.get(app) }
    val appVersion: String by lazy {
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "0.7.0"
    }

    private suspend fun fetchSubscription(url: String): Result<Pair<Int, String>> {
        val s = settings.value
        return SubscriptionFetcher.fetch(url, hwid, appVersion, s.subUserAgent, s.customUserAgent, ::parseSubscription)
            .mapCatching { res ->
                val report = parseSubscriptionReport(res.body).getOrThrow()
                val fresh = report.profiles
                val sub = Subscription(
                    id = UUID.randomUUID().toString(),
                    url = url,
                    name = res.title ?: runCatching { java.net.URI(url).host }.getOrNull() ?: "Подписка",
                    updatedAt = System.currentTimeMillis(),
                    intervalHours = res.intervalHours ?: 12,
                    announce = res.announce ?: "",
                )
                store.saveSubscription(sub, fresh)
                VpnStatus.log(LogLevel.Info, "Подписка «${sub.name}»: ${fresh.size} серв.")
                fresh.size to report.note
            }
    }

    fun refreshSubscriptions(onlyStale: Boolean = false) {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            val now = System.currentTimeMillis()
            val due = subscriptions.value.filter {
                !onlyStale || now - it.updatedAt > it.intervalHours * 3_600_000L
            }
            var failed: String? = null
            for (sub in due) {
                fetchSubscription(sub.url).onFailure { failed = it.message }
            }
            importState.value = when {
                due.isEmpty() -> ImportState.Idle
                failed != null -> ImportState.Failed(failed!!)
                else -> ImportState.Done(due.size, "обновление подписок")
            }
            refreshing.value = false
        }
    }

    fun removeSubscription(id: String) = viewModelScope.launch { store.removeSubscription(id) }

    init {
        viewModelScope.launch {
            delay(1500)
            refreshSubscriptions(onlyStale = true)
        }
    }

    private suspend fun addProfiles(text: String, source: String) {
        LinkParser.parseManyReport(text)
            .onSuccess { report ->
                report.profiles.forEach { store.add(it) }
                importState.value = ImportState.Done(report.profiles.size, source, report.note)
                VpnStatus.log(LogLevel.Info, "Импорт ($source): ${report.profiles.size} проф.")
            }
            .onFailure { importState.value = ImportState.Failed(it.message ?: "Не удалось распознать профиль") }
    }

    fun resetImport() {
        importState.value = ImportState.Idle
    }

    fun addSocks(name: String, host: String, port: Int, user: String, pass: String) = viewModelScope.launch {
        store.add(Socks5Profile(UUID.randomUUID().toString(), name.ifBlank { host }, host, port, user, pass))
        importState.value = ImportState.Done(1, "SOCKS5")
    }

    fun select(id: String) = viewModelScope.launch {
        val prev = selectedId.value
        store.select(id)
        if (prev != id && settings.value.autoReconnect && VpnStatus.state.value == VpnState.Connected) {
            AppVpnService.reconnect(appContext)
        }
    }

    fun toggleFavorite(id: String) = updateSettings { s ->
        val next = if (id in s.favoriteIds) s.favoriteIds - id else s.favoriteIds + id
        s.copy(favoriteIds = next)
    }

    fun renameProfile(id: String, newName: String) = viewModelScope.launch {
        store.rename(id, newName)
        notice.value = "Профиль переименован"
    }

    fun duplicateProfile(id: String) = viewModelScope.launch {
        store.duplicate(id)
        notice.value = "Создана копия профиля"
    }

    fun exportProfile(p: Profile): String = ProfileExport.export(p)

    fun remove(id: String) = viewModelScope.launch {
        store.remove(id)
        updateSettings { it.copy(favoriteIds = it.favoriteIds - id) }
    }

    fun clearSessions() = viewModelScope.launch {
        store.clearSessions()
        notice.value = "История сессий очищена"
    }
}
