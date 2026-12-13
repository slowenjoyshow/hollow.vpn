package hollow.rukiawaabw.model

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class ThemeMode { System, Dark, Light }

/** Раздельное туннелирование: Off (всё через VPN), Exclude (выбранные мимо VPN), Only (через VPN только выбранные). */
enum class SplitMode { Off, Exclude, Only }

/** Текстура фона: Clean (матовый), DotMatrix (микросетка), Scanlines (линии прибора), TopGlow (засвет). */
enum class BackgroundStyle { Clean, DotMatrix, Scanlines, TopGlow }

/** Стиль главного модуля подключения: Dial (диск), Breaker (тумблер), Radar (приборная полоса). */
enum class HomeLayout { Dial, Breaker, Radar }

/** Плотность интерфейса: Compact (плотная телеметрия), Standard (сбалансированная). */
enum class UiDensity { Compact, Standard }

/** Оформление виджетов на рабочем столе. */
enum class WidgetTheme { Obsidian, Light, Transparent, Crimson }

/** Язык интерфейса приложения. */
enum class AppLanguage { System, Ru, En }

/** Авторские цветовые темы hollow.vpn. */
enum class Accent { Hollow, Signal, Phosphor, Cobalt, Brass, Acid, Glacier, Mono, Dynamic, Custom }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.Dark,
    val accent: Accent = Accent.Hollow,
    val amoled: Boolean = false,
    val bgStyle: BackgroundStyle = BackgroundStyle.DotMatrix,
    val homeLayout: HomeLayout = HomeLayout.Dial,
    val uiDensity: UiDensity = UiDensity.Standard,
    val widgetTheme: WidgetTheme = WidgetTheme.Obsidian,
    val appLanguage: AppLanguage = AppLanguage.System,
    val haptics: Boolean = true,
    val reduceMotion: Boolean = false,
    val statusNotification: Boolean = true,
    val notifPrompted: Boolean = false,
    val textScale: Float = 1f,
    val autoPing: Boolean = true,
    val sortByPing: Boolean = false,
    val autoReconnect: Boolean = true,
    val autoFailover: Boolean = false,
    val customHue: Float = 350f,
    val cornerScale: Float = 1f,
    // Подписки
    val subUserAgent: SubUserAgent = SubUserAgent.Hollow,
    val customUserAgent: String = "",
    // Сеть и туннель
    val bypassLan: Boolean = true,
    val ipv6: Boolean = true,
    val remoteDns: String = "1.1.1.1",
    val tunMtu: Int = 1500,
    val allowLanProxy: Boolean = false,
    // Правила маршрутизации Xray (GeoIP / GeoSite + свои домены)
    val routeBypassRu: Boolean = false,
    val routeBlockAds: Boolean = false,
    val directDomains: String = "",
    val blockDomains: String = "",
    // Раздельное туннелирование
    val splitMode: SplitMode = SplitMode.Off,
    val splitApps: Set<String> = emptySet(),
    // Организация списка серверов
    val collapsedGroups: Set<String> = emptySet(),
    val favoriteIds: Set<String> = emptySet(),
)

private val Context.settingsDataStore by preferencesDataStore("glassvpn_settings")

private val K_THEME = stringPreferencesKey("theme_mode")
private val K_ACCENT = stringPreferencesKey("accent")
private val K_AMOLED = booleanPreferencesKey("amoled")
private val K_BG = stringPreferencesKey("bg_style")
private val K_HOME_LAYOUT = stringPreferencesKey("home_layout")
private val K_UI_DENSITY = stringPreferencesKey("ui_density")
private val K_WIDGET_THEME = stringPreferencesKey("widget_theme")
private val K_APP_LANG = stringPreferencesKey("app_language")
private val K_HAPTICS = booleanPreferencesKey("haptics")
private val K_REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
private val K_STATUS_NOTIF = booleanPreferencesKey("status_notification")
private val K_NOTIF_PROMPTED = booleanPreferencesKey("notif_prompted")
private val K_TEXT = floatPreferencesKey("text_scale")
private val K_AUTOPING = booleanPreferencesKey("auto_ping")
private val K_SORTPING = booleanPreferencesKey("sort_ping")
private val K_AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
private val K_AUTO_FAILOVER = booleanPreferencesKey("auto_failover")
private val K_HUE = floatPreferencesKey("custom_hue")
private val K_CORNER = floatPreferencesKey("corner_scale")
private val K_SUB_UA = stringPreferencesKey("sub_ua")
private val K_CUSTOM_UA = stringPreferencesKey("custom_ua")
private val K_BYPASS_LAN = booleanPreferencesKey("bypass_lan")
private val K_IPV6 = booleanPreferencesKey("ipv6")
private val K_DNS = stringPreferencesKey("remote_dns")
private val K_MTU = intPreferencesKey("tun_mtu")
private val K_LAN_PROXY = booleanPreferencesKey("allow_lan_proxy")
private val K_ROUTE_RU = booleanPreferencesKey("route_bypass_ru")
private val K_ROUTE_ADS = booleanPreferencesKey("route_block_ads")
private val K_DIRECT_DOMAINS = stringPreferencesKey("direct_domains")
private val K_BLOCK_DOMAINS = stringPreferencesKey("block_domains")
private val K_SPLIT_MODE = stringPreferencesKey("split_mode")
private val K_SPLIT_APPS = stringSetPreferencesKey("split_apps")
private val K_COLLAPSED = stringSetPreferencesKey("collapsed_groups")
private val K_FAVORITES = stringSetPreferencesKey("favorite_ids")

private fun parseAccent(raw: String?): Accent = when (raw) {
    null -> Accent.Hollow
    "Ocean" -> Accent.Cobalt
    "Violet" -> Accent.Hollow
    "Emerald" -> Accent.Phosphor
    "Sunset" -> Accent.Signal
    "Rose" -> Accent.Hollow
    else -> runCatching { Accent.valueOf(raw) }.getOrDefault(Accent.Hollow)
}

private fun parseBgStyle(raw: String?): BackgroundStyle = when (raw) {
    null -> BackgroundStyle.DotMatrix
    "Solid" -> BackgroundStyle.Clean
    "Gradient" -> BackgroundStyle.TopGlow
    else -> runCatching { BackgroundStyle.valueOf(raw) }.getOrDefault(BackgroundStyle.DotMatrix)
}

private fun Preferences.toSettings() = AppSettings(
    themeMode = this[K_THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.Dark,
    accent = parseAccent(this[K_ACCENT]),
    amoled = this[K_AMOLED] ?: false,
    bgStyle = parseBgStyle(this[K_BG]),
    homeLayout = this[K_HOME_LAYOUT]?.let { runCatching { HomeLayout.valueOf(it) }.getOrNull() } ?: HomeLayout.Dial,
    uiDensity = this[K_UI_DENSITY]?.let { runCatching { UiDensity.valueOf(it) }.getOrNull() } ?: UiDensity.Standard,
    widgetTheme = this[K_WIDGET_THEME]?.let { runCatching { WidgetTheme.valueOf(it) }.getOrNull() } ?: WidgetTheme.Obsidian,
    appLanguage = this[K_APP_LANG]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.System,
    haptics = this[K_HAPTICS] ?: true,
    reduceMotion = this[K_REDUCE_MOTION] ?: false,
    statusNotification = this[K_STATUS_NOTIF] ?: true,
    notifPrompted = this[K_NOTIF_PROMPTED] ?: false,
    textScale = this[K_TEXT] ?: 1f,
    autoPing = this[K_AUTOPING] ?: true,
    sortByPing = this[K_SORTPING] ?: false,
    autoReconnect = this[K_AUTO_RECONNECT] ?: true,
    autoFailover = this[K_AUTO_FAILOVER] ?: false,
    customHue = this[K_HUE] ?: 350f,
    cornerScale = this[K_CORNER] ?: 1f,
    subUserAgent = this[K_SUB_UA]?.let { runCatching { SubUserAgent.valueOf(it) }.getOrNull() } ?: SubUserAgent.Hollow,
    customUserAgent = this[K_CUSTOM_UA] ?: "",
    bypassLan = this[K_BYPASS_LAN] ?: true,
    ipv6 = this[K_IPV6] ?: true,
    remoteDns = this[K_DNS] ?: "1.1.1.1",
    tunMtu = this[K_MTU] ?: 1500,
    allowLanProxy = this[K_LAN_PROXY] ?: false,
    routeBypassRu = this[K_ROUTE_RU] ?: false,
    routeBlockAds = this[K_ROUTE_ADS] ?: false,
    directDomains = this[K_DIRECT_DOMAINS] ?: "",
    blockDomains = this[K_BLOCK_DOMAINS] ?: "",
    splitMode = this[K_SPLIT_MODE]?.let { runCatching { SplitMode.valueOf(it) }.getOrNull() } ?: SplitMode.Off,
    splitApps = this[K_SPLIT_APPS] ?: emptySet(),
    collapsedGroups = this[K_COLLAPSED] ?: emptySet(),
    favoriteIds = this[K_FAVORITES] ?: emptySet(),
)

private fun MutablePreferences.writeSettings(s: AppSettings) {
    this[K_THEME] = s.themeMode.name
    this[K_ACCENT] = s.accent.name
    this[K_AMOLED] = s.amoled
    this[K_BG] = s.bgStyle.name
    this[K_HOME_LAYOUT] = s.homeLayout.name
    this[K_UI_DENSITY] = s.uiDensity.name
    this[K_WIDGET_THEME] = s.widgetTheme.name
    this[K_APP_LANG] = s.appLanguage.name
    this[K_HAPTICS] = s.haptics
    this[K_REDUCE_MOTION] = s.reduceMotion
    this[K_STATUS_NOTIF] = s.statusNotification
    this[K_NOTIF_PROMPTED] = s.notifPrompted
    this[K_TEXT] = s.textScale
    this[K_AUTOPING] = s.autoPing
    this[K_SORTPING] = s.sortByPing
    this[K_AUTO_RECONNECT] = s.autoReconnect
    this[K_AUTO_FAILOVER] = s.autoFailover
    this[K_HUE] = s.customHue
    this[K_CORNER] = s.cornerScale
    this[K_SUB_UA] = s.subUserAgent.name
    this[K_CUSTOM_UA] = s.customUserAgent
    this[K_BYPASS_LAN] = s.bypassLan
    this[K_IPV6] = s.ipv6
    this[K_DNS] = s.remoteDns
    this[K_MTU] = s.tunMtu
    this[K_LAN_PROXY] = s.allowLanProxy
    this[K_ROUTE_RU] = s.routeBypassRu
    this[K_ROUTE_ADS] = s.routeBlockAds
    this[K_DIRECT_DOMAINS] = s.directDomains
    this[K_BLOCK_DOMAINS] = s.blockDomains
    this[K_SPLIT_MODE] = s.splitMode.name
    this[K_SPLIT_APPS] = s.splitApps
    this[K_COLLAPSED] = s.collapsedGroups
    this[K_FAVORITES] = s.favoriteIds
}

class SettingsStore(private val context: Context) {
    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { it.toSettings() }.distinctUntilChanged()

    suspend fun update(transform: (AppSettings) -> AppSettings) = context.settingsDataStore.edit { prefs ->
        prefs.writeSettings(transform(prefs.toSettings()))
    }
}
