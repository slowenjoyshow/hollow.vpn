package hollow.rukiawaabw.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import hollow.rukiawaabw.model.AppEntry
import hollow.rukiawaabw.model.AppSettings
import hollow.rukiawaabw.model.BackupManager
import hollow.rukiawaabw.model.DeviceId
import hollow.rukiawaabw.model.ExitIpState
import hollow.rukiawaabw.model.InstalledApps
import hollow.rukiawaabw.model.LinkParser
import hollow.rukiawaabw.model.PingResult
import hollow.rukiawaabw.model.Pinger
import hollow.rukiawaabw.model.Profile
import hollow.rukiawaabw.model.ProfileExport
import hollow.rukiawaabw.model.ProfileStore
import hollow.rukiawaabw.model.QrTools
import hollow.rukiawaabw.model.SettingsStore
import hollow.rukiawaabw.model.Socks5Profile
import hollow.rukiawaabw.model.SpeedTestState
import hollow.rukiawaabw.model.Subscription
import hollow.rukiawaabw.model.SubscriptionFetcher
import hollow.rukiawaabw.model.VlessProfile
import hollow.rukiawaabw.model.VmessProfile
import hollow.rukiawaabw.model.XrayProfile
import hollow.rukiawaabw.model.parseSubscription
import hollow.rukiawaabw.model.parseSubscriptionReport
import hollow.rukiawaabw.vpn.AppVpnService
import hollow.rukiawaabw.vpn.LogLevel
import hollow.rukiawaabw.vpn.VpnState
import hollow.rukiawaabw.vpn.VpnStatus
import hollow.rukiawaabw.widget.HollowWidgetProvider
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
    val speedTest = MutableStateFlow<SpeedTestState>(SpeedTestState.Idle)

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            val prev = settings.value
            settingsStore.update(transform)
            val next = settingsStore.settings.first()
            if (prev.widgetTheme != next.widgetTheme || prev.appLanguage != next.appLanguage) {
                HollowWidgetProvider.refreshAll(appContext)
            }
        }
    }

    /** Удаляет дубликаты локальных профилей с одинаковым endpoint (host:port). */
    fun removeDuplicateLocals() = viewModelScope.launch {
        val subIds = subscriptions.value.flatMap { it.profileIds }.toSet()
        val seen = HashSet<String>()
        var removed = 0
        for (p in profiles.value) {
            if (p.id in subIds) continue
            val key = "${p.protocolLabel}|${profileEndpoint(p)}"
            if (!seen.add(key)) {
                store.remove(p.id)
                removed++
            }
        }
        val en = resolveIsEnglish(settings.value.appLanguage)
        notice.value = if (removed > 0) {
            trSync(en, "Удалено дубликатов: $removed", "Removed duplicates: $removed")
        } else {
            trSync(en, "Дубликатов среди локальных профилей нет", "No local duplicates found")
        }
    }

    /** Удаляет локальные профили, которые не ответили на пинг (PingResult.Failed). */
    fun removeFailedLocals() = viewModelScope.launch {
        val subIds = subscriptions.value.flatMap { it.profileIds }.toSet()
        val failedIds = profiles.value
            .filter { it.id !in subIds && pings.value[it.id] == PingResult.Failed }
            .map { it.id }
        failedIds.forEach { store.remove(it) }
        val en = resolveIsEnglish(settings.value.appLanguage)
        notice.value = if (failedIds.isNotEmpty()) {
            trSync(en, "Удалено недоступных узлов: ${failedIds.size}", "Removed unreachable nodes: ${failedIds.size}")
        } else {
            trSync(en, "Недоступных локальных узлов нет (сначала проверь пинг)", "No failed local nodes (run ping first)")
        }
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

    fun importQrImage(uri: Uri) {
        viewModelScope.launch {
            importState.value = ImportState.Loading
            QrTools.decodeFromUri(appContext, uri)
                .onSuccess { decoded -> addParsed(decoded, "QR-код") }
                .onFailure { importState.value = ImportState.Failed(it.message ?: "QR-код не распознан") }
        }
    }

    fun runSpeedTest() {
        if (speedTest.value is SpeedTestState.Running) return
        viewModelScope.launch {
            speedTest.value = SpeedTestState.Running(0.0, 0L)
            val p = selected.value
            val viaProxy = VpnStatus.state.value == VpnState.Connected &&
                (p is VlessProfile || p is VmessProfile || p is XrayProfile)
            val res = Pinger.runSpeedTest(viaProxy) { mbps, bytes ->
                speedTest.value = SpeedTestState.Running(mbps, bytes)
            }
            speedTest.value = res
            when (res) {
                is SpeedTestState.Done -> VpnStatus.log(
                    LogLevel.Ok,
                    String.format(java.util.Locale.US, "Тест скорости: %.1f Мбит/с", res.mbps),
                )
                is SpeedTestState.Failed -> VpnStatus.log(LogLevel.Warn, "Тест скорости: ${res.reason}")
                else -> Unit
            }
        }
    }

    fun resetSpeedTest() {
        speedTest.value = SpeedTestState.Idle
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
                val ui = res.userInfo
                val sub = Subscription(
                    id = UUID.randomUUID().toString(),
                    url = url,
                    name = res.title ?: runCatching { java.net.URI(url).host }.getOrNull() ?: "Подписка",
                    updatedAt = System.currentTimeMillis(),
                    intervalHours = res.intervalHours ?: 12,
                    announce = res.announce ?: "",
                    uploadBytes = ui?.uploadBytes ?: 0L,
                    downloadBytes = ui?.downloadBytes ?: 0L,
                    totalBytes = ui?.totalBytes ?: 0L,
                    expireAtSec = ui?.expireAtSec ?: 0L,
                )
                store.saveSubscription(sub, fresh)
                HollowWidgetProvider.refreshAll(appContext)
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
            if (importState.value is ImportState.Done) {
                delay(3500)
                if (importState.value is ImportState.Done) importState.value = ImportState.Idle
            }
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
        HollowWidgetProvider.refreshAll(appContext)
        if (prev != id && settings.value.autoReconnect && VpnStatus.state.value == VpnState.Connected) {
            AppVpnService.reconnect(appContext)
        }
    }

    fun toggleFavorite(id: String) = updateSettings { s ->
        val next = if (id in s.favoriteIds) s.favoriteIds - id else s.favoriteIds + id
        s.copy(favoriteIds = next)
    }

    fun updateProfile(profile: Profile) = viewModelScope.launch {
        store.update(profile)
        HollowWidgetProvider.refreshAll(appContext)
        notice.value = "Профиль обновлён"
        if (profile.id == selectedId.value && settings.value.autoReconnect && VpnStatus.state.value == VpnState.Connected) {
            AppVpnService.reconnect(appContext)
        }
    }

    fun reconnectIfConnected() {
        if (VpnStatus.state.value == VpnState.Connected) {
            AppVpnService.reconnect(appContext)
            notice.value = "Туннель перезапускается с новыми настройками"
        }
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

    fun exportBackupToUri(uri: Uri) = viewModelScope.launch {
        runCatching {
            val payload = BackupManager.exportJson(appContext)
            appContext.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
            } ?: error("Не удалось открыть файл для записи")
        }.onSuccess {
            notice.value = "Резервная копия сохранена"
        }.onFailure {
            notice.value = it.message ?: "Ошибка сохранения копии"
        }
    }

    fun importBackupFromUri(uri: Uri) = viewModelScope.launch {
        runCatching {
            val raw = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Не удалось прочитать файл")
            BackupManager.importJson(appContext, raw).getOrThrow()
        }.onSuccess { summary ->
            HollowWidgetProvider.refreshAll(appContext)
            notice.value = summary
        }.onFailure {
            notice.value = "Не удалось восстановить: ${it.message ?: "неверный формат"}"
        }
    }

    /** Возвращает локальные (не из подписок) профили в текстовом формате для массового экспорта. */
    fun exportLocalProfilesText(): String {
        val subProfileIds = subscriptions.value.flatMap { it.profileIds }.toSet()
        val local = profiles.value.filter { it.id !in subProfileIds }
        if (local.isEmpty()) return ""
        return local.joinToString("\n\n") { ProfileExport.export(it) }
    }

    fun exportLocalProfilesToUri(uri: Uri) = viewModelScope.launch {
        val text = exportLocalProfilesText()
        if (text.isBlank()) {
            notice.value = "Нет локальных профилей для экспорта"
            return@launch
        }
        runCatching {
            appContext.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Не удалось открыть файл для записи")
        }.onSuccess {
            notice.value = "Локальные профили сохранены в .txt"
        }.onFailure {
            notice.value = it.message ?: "Ошибка экспорта профилей"
        }
    }
}
