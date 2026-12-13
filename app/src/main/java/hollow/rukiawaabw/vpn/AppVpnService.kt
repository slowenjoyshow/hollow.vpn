package hollow.rukiawaabw.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import hollow.rukiawaabw.MainActivity
import hollow.rukiawaabw.model.AppSettings
import hollow.rukiawaabw.model.PingResult
import hollow.rukiawaabw.model.Pinger
import hollow.rukiawaabw.model.Profile
import hollow.rukiawaabw.model.ProfileStore
import hollow.rukiawaabw.model.SessionRecord
import hollow.rukiawaabw.model.SettingsStore
import hollow.rukiawaabw.model.VlessProfile
import hollow.rukiawaabw.model.VmessProfile
import hollow.rukiawaabw.model.XrayProfile
import hollow.rukiawaabw.ui.resolveIsEnglish
import hollow.rukiawaabw.ui.trSync
import hollow.rukiawaabw.widget.HollowWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class VpnState { Disconnected, Connecting, Connected, Error }

enum class LogLevel { Info, Ok, Warn, Error }

data class LogEntry(
    val id: Long,
    val time: String,
    val level: LogLevel,
    val message: String,
)

/** Общее состояние для UI (сервис и Activity живут в одном процессе). */
object VpnStatus {
    val state = MutableStateFlow(VpnState.Disconnected)
    val error = MutableStateFlow<String?>(null)
    val connectedAt = MutableStateFlow<Long?>(null)
    val traffic = MutableStateFlow(0L to 0L)
    val activeProfileName = MutableStateFlow<String?>(null)
    val activeProtocol = MutableStateFlow<String?>(null)
    val tunnelPingMs = MutableStateFlow<Int?>(null)
    /** true, пока открыт экран приложения (управляет опросом трафика в UI без фоновых вейклоков). */
    val uiVisible = MutableStateFlow(false)
    val logs = MutableStateFlow<List<LogEntry>>(emptyList())

    private var seq = 0L

    fun log(level: LogLevel, message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = LogEntry(++seq, ts, level, message)
        logs.update { (listOf(entry) + it).take(120) }
    }

    fun clearLogs() {
        logs.value = emptyList()
    }
}

class AppVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var engine: VpnEngine? = null
    private var job: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> disconnect()
            ACTION_RECONNECT -> reconnect()
            ACTION_NEXT_NODE -> switchNextNode()
            else -> connect()
        }
        return START_NOT_STICKY
    }

    private fun switchNextNode() {
        val prev = job
        scope.launch {
            val store = ProfileStore(applicationContext)
            val settings = SettingsStore(applicationContext).settings.first()
            val all = store.profiles.first()
            if (all.size < 2) return@launch
            val favs = all.filter { it.id in settings.favoriteIds }
            val pool = if (favs.size >= 2) favs else all
            val curId = store.selectedId.first()
            val curIdx = pool.indexOfFirst { it.id == curId }
            val next = pool[(curIdx + 1) % pool.size]
            store.select(next.id)
            VpnStatus.log(LogLevel.Info, "Смена узла: ${next.name}")
            if (VpnStatus.state.value == VpnState.Connected || VpnStatus.state.value == VpnState.Connecting) {
                prev?.cancelAndJoin()
                teardown(stopService = false, finalState = VpnState.Connecting)
                connect()
            } else {
                HollowWidgetProvider.refreshAllSync(applicationContext)
            }
        }
    }

    private fun reconnect() {
        val prev = job
        scope.launch {
            VpnStatus.log(LogLevel.Info, "Переключение сервера: перезапуск туннеля")
            prev?.cancelAndJoin()
            teardown(stopService = false, finalState = VpnState.Connecting)
            connect()
        }
    }

    private var showStatusNotif = true
    private var isEnNotif = false

    private fun connect() {
        if (job?.isActive == true) return
        ensureChannels()
        VpnStatus.state.value = VpnState.Connecting
        VpnStatus.error.value = null
        startForeground(NOTIF_ID, notification(VpnState.Connecting, showStatusNotif))
        HollowWidgetProvider.refreshAll(applicationContext)
        job = scope.launch {
            try {
                val store = ProfileStore(applicationContext)
                val id = store.selectedId.first()
                val profile: Profile = store.profiles.first().firstOrNull { it.id == id }
                    ?: error("Профиль не выбран")
                val settings = SettingsStore(applicationContext).settings.first()
                showStatusNotif = settings.statusNotification
                isEnNotif = resolveIsEnglish(settings.appLanguage)
                startForeground(NOTIF_ID, notification(VpnState.Connecting, showStatusNotif))
                VpnStatus.activeProfileName.value = profile.name
                VpnStatus.activeProtocol.value = profile.protocolLabel
                VpnStatus.log(LogLevel.Info, "Запуск: ${profile.name} (${profile.protocolLabel})")
                SplitTunnel.validate(settings)
                val e = engineFor(profile).also { engine = it }
                e.start(
                    profile,
                    EngineContext(this@AppVpnService, this@AppVpnService, ::protect, { establish(settings) }, settings),
                )
                VpnStatus.connectedAt.value = System.currentTimeMillis()
                VpnStatus.state.value = VpnState.Connected
                VpnStatus.tunnelPingMs.value = null
                HollowWidgetProvider.refreshAll(applicationContext)
                VpnStatus.log(
                    LogLevel.Ok,
                    "Туннель активен (DNS ${settings.remoteDns}, MTU ${settings.tunMtu}, IPv6 ${if (settings.ipv6) "вкл" else "выкл"})",
                )
                // Уведомление обновляется ОДИН раз при переходе в Connected (таймер тикает нативно через chronometer).
                notificationManager.notify(NOTIF_ID, notification(VpnState.Connected, showStatusNotif))

                val isXray = profile is VlessProfile || profile is VmessProfile || profile is XrayProfile
                val powerManager = getSystemService(PowerManager::class.java)
                var consecutiveFails = 0
                var lastFailoverCheckMs = 0L

                // Один начальный замер пинга для виджета/UI сразу после подключения (если экран включён).
                if (isXray && (VpnStatus.uiVisible.value || powerManager?.isInteractive == true)) {
                    delay(1500)
                    val initPing = Pinger.throughProxy()
                    if (initPing is PingResult.Ok) {
                        VpnStatus.tunnelPingMs.value = initPing.ms
                        HollowWidgetProvider.refreshAll(applicationContext)
                    }
                    lastFailoverCheckMs = System.currentTimeMillis()
                }

                // Энергосберегающий цикл:
                // 1) Уведомление НЕ дёргается никогда в цикле (0 NotificationManagerService wakelocks).
                // 2) Опрос e.traffic() работает ТОЛЬКО пока открыт UI приложения (uiVisible == true).
                // 3) В фоне при выключенном autoFailover корутина полностью спит на StateFlow (0% CPU).
                // 4) Auto-Failover проверяет туннель раз в 60 с и ставится на паузу при выключенном экране.
                while (isActive) {
                    if (VpnStatus.uiVisible.value) {
                        e.traffic()?.let { VpnStatus.traffic.value = it }
                        delay(1000)
                    } else if (isXray && settings.autoFailover) {
                        withTimeoutOrNull(60_000L) { VpnStatus.uiVisible.first { it } }
                        if (!isActive || VpnStatus.uiVisible.value) continue
                    } else {
                        // Полный сон до открытия UI или остановки сервиса: ноль пробуждений CPU.
                        VpnStatus.uiVisible.first { it }
                        continue
                    }

                    if (isXray && settings.autoFailover && powerManager?.isInteractive == true) {
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastFailoverCheckMs >= 60_000L) {
                            lastFailoverCheckMs = nowMs
                            val res = Pinger.throughProxy()
                            if (res is PingResult.Ok) {
                                consecutiveFails = 0
                                VpnStatus.tunnelPingMs.value = res.ms
                            } else {
                                consecutiveFails++
                                if (consecutiveFails >= 2) {
                                    VpnStatus.log(LogLevel.Warn, "Auto-Failover: узел не отвечает, ищем замену")
                                    val switched = tryFailover(store, settings, profile.id)
                                    if (switched) {
                                        reconnect()
                                        return@launch
                                    }
                                    consecutiveFails = 0
                                }
                            }
                        }
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                val msg = t.message ?: t.toString()
                VpnStatus.error.value = msg
                VpnStatus.log(LogLevel.Error, "Ошибка: $msg")
                teardown(stopService = true, finalState = VpnState.Error)
            }
        }
    }

    private fun establish(s: AppSettings): ParcelFileDescriptor? = Builder().apply {
        setSession("hollow.vpn")
        setMtu(s.tunMtu)
        addAddress("172.19.0.1", 30)
        addRoute("0.0.0.0", 0)
        if (s.ipv6) {
            addAddress("fdfe:dcba:9876::1", 126)
            addRoute("::", 0)
        }
        val dns = s.remoteDns.trim().takeIf { isValidDnsIp(it) } ?: "1.1.1.1"
        addDnsServer(dns)
        if (dns != "8.8.8.8") addDnsServer("8.8.8.8")
        setBlocking(false)
        SplitTunnel.configure(this, s, packageName)
    }.establish()

    private fun isValidDnsIp(ip: String): Boolean {
        if (ip.isBlank()) return false
        val ipv4 = Regex("^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)$")
        return ipv4.matches(ip) || (ip.contains(':') && ip.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' })
    }

    private fun disconnect() {
        val prev = job
        scope.launch {
            VpnStatus.log(LogLevel.Info, "Отключение туннеля")
            prev?.cancelAndJoin()
            // ФИКС БАГА ВИДЖЕТА: выставляем Disconnected ДО обновления виджетов и ждём синхронный рефреш!
            teardown(stopService = true, finalState = VpnState.Disconnected)
        }
    }

    private suspend fun teardown(stopService: Boolean, finalState: VpnState) {
        val started = VpnStatus.connectedAt.value
        val name = VpnStatus.activeProfileName.value
        val proto = VpnStatus.activeProtocol.value
        val finalTraffic = runCatching { engine?.traffic() }.getOrNull() ?: VpnStatus.traffic.value
        val (rx, tx) = finalTraffic
        if (started != null && name != null) {
            val dur = ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(1L)
            runCatching {
                ProfileStore(applicationContext).recordSession(
                    SessionRecord(
                        id = UUID.randomUUID().toString(),
                        profileName = name,
                        protocol = proto ?: "VPN",
                        startedAt = started,
                        durationSec = dur,
                        rxBytes = rx,
                        txBytes = tx,
                    )
                )
            }
        }
        runCatching { engine?.stop() }
        engine = null
        VpnStatus.connectedAt.value = null
        VpnStatus.tunnelPingMs.value = null
        VpnStatus.traffic.value = 0L to 0L
        VpnStatus.state.value = finalState
        HollowWidgetProvider.refreshAllSync(applicationContext)
        if (stopService) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private suspend fun tryFailover(store: ProfileStore, s: AppSettings, currentId: String): Boolean {
        val all = store.profiles.first().filter { it.id != currentId }
        if (all.isEmpty()) return false
        val ordered = all.sortedByDescending { it.id in s.favoriteIds }
        for (candidate in ordered.take(8)) {
            val p = Pinger.ping(candidate, timeoutMs = 2000)
            if (p is PingResult.Ok) {
                store.select(candidate.id)
                VpnStatus.log(LogLevel.Ok, "Auto-Failover: выбран «${candidate.name}» (${p.ms} мс)")
                return true
            }
        }
        VpnStatus.log(LogLevel.Warn, "Auto-Failover: резервный сервер не найден")
        return false
    }

    override fun onRevoke() {
        VpnStatus.log(LogLevel.Warn, "Разрешение VPN отозвано системой")
        disconnect()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private val notificationManager get() = getSystemService(NotificationManager::class.java)

    private fun ensureChannels() {
        notificationManager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Статус VPN", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Трафик, время работы и управление подключением"
                setShowBadge(false)
            }
        )
        notificationManager.createNotificationChannel(
            NotificationChannel(CHANNEL_SILENT_ID, "Фоновая работа VPN", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Минимальное системное уведомление без статуса и трафика"
                setShowBadge(false)
            }
        )
    }

    private fun notification(state: VpnState, verbose: Boolean): Notification {
        if (!verbose) {
            return Notification.Builder(this, CHANNEL_SILENT_ID)
                .setSmallIcon(hollow.rukiawaabw.R.drawable.ic_notification)
                .setContentTitle("hollow.vpn")
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .build()
        }
        val title = VpnStatus.activeProfileName.value?.let { "hollow.vpn · $it" } ?: "hollow.vpn"
        val proto = VpnStatus.activeProtocol.value
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(hollow.rukiawaabw.R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(
                when (state) {
                    VpnState.Connected -> {
                        val activeLbl = trSync(isEnNotif, "Туннель активен", "Tunnel active")
                        if (!proto.isNullOrBlank()) "$activeLbl · $proto" else activeLbl
                    }
                    VpnState.Connecting -> trSync(isEnNotif, "Подключение…", "Connecting…")
                    else -> ""
                }
            )
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, hollow.rukiawaabw.R.drawable.ic_tile),
                    trSync(isEnNotif, "След. узел", "Next node"),
                    PendingIntent.getService(
                        this, 2,
                        Intent(this, AppVpnService::class.java).setAction(ACTION_NEXT_NODE),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, hollow.rukiawaabw.R.drawable.ic_power),
                    trSync(isEnNotif, "Отключить", "Disconnect"),
                    PendingIntent.getService(
                        this, 1,
                        Intent(this, AppVpnService::class.java).setAction(ACTION_STOP),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).build()
            )
            .setOnlyAlertOnce(true)
            .setOngoing(true)
        if (state == VpnState.Connected) {
            VpnStatus.connectedAt.value?.let {
                builder.setWhen(it)
                builder.setUsesChronometer(true)
            }
        }
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    companion object {
        const val ACTION_STOP = "hollow.rukiawaabw.STOP"
        const val ACTION_RECONNECT = "hollow.rukiawaabw.RECONNECT"
        const val ACTION_NEXT_NODE = "hollow.rukiawaabw.NEXT_NODE"
        private const val CHANNEL_ID = "vpn"
        private const val CHANNEL_SILENT_ID = "vpn_silent"
        private const val NOTIF_ID = 1
        fun start(c: Context) = c.startForegroundService(Intent(c, AppVpnService::class.java))
        fun stop(c: Context) = c.startService(Intent(c, AppVpnService::class.java).setAction(ACTION_STOP))
        fun reconnect(c: Context) = c.startForegroundService(Intent(c, AppVpnService::class.java).setAction(ACTION_RECONNECT))
        fun nextNode(c: Context) = c.startService(Intent(c, AppVpnService::class.java).setAction(ACTION_NEXT_NODE))
    }
}
