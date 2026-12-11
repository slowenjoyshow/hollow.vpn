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
            else -> connect()
        }
        return START_NOT_STICKY
    }

    private fun reconnect() {
        val prev = job
        scope.launch {
            VpnStatus.log(LogLevel.Info, "Переключение сервера: перезапуск туннеля")
            prev?.cancelAndJoin()
            teardown(stopService = false)
            connect()
        }
    }

    private var showStatusNotif = true

    private fun connect() {
        if (job?.isActive == true) return
        ensureChannels()
        startForeground(NOTIF_ID, notification(VpnState.Connecting, showStatusNotif))
        VpnStatus.state.value = VpnState.Connecting
        VpnStatus.error.value = null
        job = scope.launch {
            try {
                val store = ProfileStore(applicationContext)
                val id = store.selectedId.first()
                val profile: Profile = store.profiles.first().firstOrNull { it.id == id }
                    ?: error("Профиль не выбран")
                val settings = SettingsStore(applicationContext).settings.first()
                showStatusNotif = settings.statusNotification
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
                if (showStatusNotif) {
                    notificationManager.notify(NOTIF_ID, notification(VpnState.Connected, true))
                } else {
                    notificationManager.notify(NOTIF_ID, notification(VpnState.Connected, false))
                }

                val isXray = profile is VlessProfile || profile is VmessProfile || profile is XrayProfile
                var ticks = 0
                var consecutiveFails = 0
                while (isActive) {
                    e.traffic()?.let {
                        VpnStatus.traffic.value = it
                        if (showStatusNotif) {
                            notificationManager.notify(NOTIF_ID, notification(VpnState.Connected, true))
                        }
                    }
                    // Периодическая проверка живого туннеля и Auto-Failover (для Xray)
                    if (isXray && (ticks == 2 || (ticks > 2 && ticks % 20 == 0))) {
                        val res = Pinger.throughProxy()
                        if (res is PingResult.Ok) {
                            consecutiveFails = 0
                            VpnStatus.tunnelPingMs.value = res.ms
                            HollowWidgetProvider.refreshAll(applicationContext)
                        } else {
                            consecutiveFails++
                            if (settings.autoFailover && consecutiveFails >= 2) {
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
                    ticks++
                    delay(1000)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                val msg = t.message ?: t.toString()
                VpnStatus.error.value = msg
                VpnStatus.state.value = VpnState.Error
                VpnStatus.log(LogLevel.Error, "Ошибка: $msg")
                teardown(stopService = true)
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
            teardown(stopService = true)
            VpnStatus.state.value = VpnState.Disconnected
        }
    }

    private suspend fun teardown(stopService: Boolean) {
        val started = VpnStatus.connectedAt.value
        val name = VpnStatus.activeProfileName.value
        val proto = VpnStatus.activeProtocol.value
        val (rx, tx) = VpnStatus.traffic.value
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
        HollowWidgetProvider.refreshAll(applicationContext)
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
        val (down, up) = VpnStatus.traffic.value
        val title = VpnStatus.activeProfileName.value?.let { "hollow.vpn · $it" } ?: "hollow.vpn"
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(hollow.rukiawaabw.R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(
                when (state) {
                    VpnState.Connected -> "↓ ${fmt(down)}    ↑ ${fmt(up)}"
                    VpnState.Connecting -> "Подключение…"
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
                    Icon.createWithResource(this, hollow.rukiawaabw.R.drawable.ic_power),
                    "Отключить",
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

    private fun fmt(b: Long): String = when {
        b < 1024 -> "$b B"
        b < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", b / 1024.0)
        b < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
        else -> String.format(Locale.US, "%.2f GB", b / 1073741824.0)
    }

    companion object {
        const val ACTION_STOP = "hollow.rukiawaabw.STOP"
        const val ACTION_RECONNECT = "hollow.rukiawaabw.RECONNECT"
        private const val CHANNEL_ID = "vpn"
        private const val CHANNEL_SILENT_ID = "vpn_silent"
        private const val NOTIF_ID = 1
        fun start(c: Context) = c.startForegroundService(Intent(c, AppVpnService::class.java))
        fun stop(c: Context) = c.startService(Intent(c, AppVpnService::class.java).setAction(ACTION_STOP))
        fun reconnect(c: Context) = c.startForegroundService(Intent(c, AppVpnService::class.java).setAction(ACTION_RECONNECT))
    }
}
