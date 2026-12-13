package hollow.rukiawaabw.model

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SettingsBackup(
    val themeMode: String = ThemeMode.Dark.name,
    val accent: String = Accent.Hollow.name,
    val amoled: Boolean = false,
    val bgStyle: String = BackgroundStyle.DotMatrix.name,
    val homeLayout: String = HomeLayout.Dial.name,
    val uiDensity: String = UiDensity.Standard.name,
    val widgetTheme: String = WidgetTheme.Obsidian.name,
    val haptics: Boolean = true,
    val reduceMotion: Boolean = false,
    val statusNotification: Boolean = true,
    val textScale: Float = 1f,
    val autoPing: Boolean = true,
    val sortByPing: Boolean = false,
    val autoReconnect: Boolean = true,
    val autoFailover: Boolean = false,
    val customHue: Float = 350f,
    val cornerScale: Float = 1f,
    val subUserAgent: String = SubUserAgent.Hollow.name,
    val customUserAgent: String = "",
    val bypassLan: Boolean = true,
    val ipv6: Boolean = true,
    val remoteDns: String = "1.1.1.1",
    val tunMtu: Int = 1500,
    val allowLanProxy: Boolean = false,
    val routeBypassRu: Boolean = false,
    val routeBlockAds: Boolean = false,
    val directDomains: String = "",
    val blockDomains: String = "",
    val splitMode: String = SplitMode.Off.name,
    val splitApps: List<String> = emptyList(),
    val favoriteIds: List<String> = emptyList(),
)

@Serializable
data class HollowBackup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val profiles: List<Profile> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val selectedId: String? = null,
    val settings: SettingsBackup = SettingsBackup(),
)

/** Экспорт и восстановление полной резервной копии hollow.vpn в JSON. */
object BackupManager {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    suspend fun exportJson(context: Context): String = withContext(Dispatchers.IO) {
        val store = ProfileStore(context)
        val settingsStore = SettingsStore(context)
        val profiles = store.profiles.first()
        val subs = store.subscriptions.first()
        val selected = store.selectedId.first()
        val s = settingsStore.settings.first()
        val payload = HollowBackup(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            profiles = profiles,
            subscriptions = subs,
            selectedId = selected,
            settings = SettingsBackup(
                themeMode = s.themeMode.name,
                accent = s.accent.name,
                amoled = s.amoled,
                bgStyle = s.bgStyle.name,
                homeLayout = s.homeLayout.name,
                uiDensity = s.uiDensity.name,
                widgetTheme = s.widgetTheme.name,
                haptics = s.haptics,
                reduceMotion = s.reduceMotion,
                statusNotification = s.statusNotification,
                textScale = s.textScale,
                autoPing = s.autoPing,
                sortByPing = s.sortByPing,
                autoReconnect = s.autoReconnect,
                autoFailover = s.autoFailover,
                customHue = s.customHue,
                cornerScale = s.cornerScale,
                subUserAgent = s.subUserAgent.name,
                customUserAgent = s.customUserAgent,
                bypassLan = s.bypassLan,
                ipv6 = s.ipv6,
                remoteDns = s.remoteDns,
                tunMtu = s.tunMtu,
                allowLanProxy = s.allowLanProxy,
                routeBypassRu = s.routeBypassRu,
                routeBlockAds = s.routeBlockAds,
                directDomains = s.directDomains,
                blockDomains = s.blockDomains,
                splitMode = s.splitMode.name,
                splitApps = s.splitApps.toList(),
                favoriteIds = s.favoriteIds.toList(),
            ),
        )
        json.encodeToString(payload)
    }

    suspend fun importJson(context: Context, raw: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val data = json.decodeFromString(HollowBackup.serializer(), raw)
            val store = ProfileStore(context)
            val settingsStore = SettingsStore(context)
            store.restoreAll(data.profiles, data.subscriptions, data.selectedId)
            val sb = data.settings
            settingsStore.update { cur ->
                cur.copy(
                    themeMode = runCatching { ThemeMode.valueOf(sb.themeMode) }.getOrDefault(cur.themeMode),
                    accent = runCatching { Accent.valueOf(sb.accent) }.getOrDefault(cur.accent),
                    amoled = sb.amoled,
                    bgStyle = runCatching { BackgroundStyle.valueOf(sb.bgStyle) }.getOrDefault(cur.bgStyle),
                    homeLayout = runCatching { HomeLayout.valueOf(sb.homeLayout) }.getOrDefault(cur.homeLayout),
                    uiDensity = runCatching { UiDensity.valueOf(sb.uiDensity) }.getOrDefault(cur.uiDensity),
                    widgetTheme = runCatching { WidgetTheme.valueOf(sb.widgetTheme) }.getOrDefault(cur.widgetTheme),
                    haptics = sb.haptics,
                    reduceMotion = sb.reduceMotion,
                    statusNotification = sb.statusNotification,
                    textScale = sb.textScale.coerceIn(0.85f, 1.25f),
                    autoPing = sb.autoPing,
                    sortByPing = sb.sortByPing,
                    autoReconnect = sb.autoReconnect,
                    autoFailover = sb.autoFailover,
                    customHue = sb.customHue.coerceIn(0f, 360f),
                    cornerScale = sb.cornerScale.coerceIn(0.4f, 1.4f),
                    subUserAgent = runCatching { SubUserAgent.valueOf(sb.subUserAgent) }.getOrDefault(cur.subUserAgent),
                    customUserAgent = sb.customUserAgent,
                    bypassLan = sb.bypassLan,
                    ipv6 = sb.ipv6,
                    remoteDns = sb.remoteDns.ifBlank { "1.1.1.1" },
                    tunMtu = sb.tunMtu.coerceIn(1200, 1500),
                    allowLanProxy = sb.allowLanProxy,
                    routeBypassRu = sb.routeBypassRu,
                    routeBlockAds = sb.routeBlockAds,
                    directDomains = sb.directDomains,
                    blockDomains = sb.blockDomains,
                    splitMode = runCatching { SplitMode.valueOf(sb.splitMode) }.getOrDefault(cur.splitMode),
                    splitApps = sb.splitApps.toSet(),
                    favoriteIds = sb.favoriteIds.toSet(),
                )
            }
            "Восстановлено: ${data.profiles.size} узлов, ${data.subscriptions.size} подписок и настройки"
        }
    }
}
