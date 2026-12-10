package app.glassvpn.model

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

/** Текстура фона: Clean (матовый), DotMatrix (микросетка прибора), TopGlow (мягкий акцент сверху). */
enum class BackgroundStyle { Clean, DotMatrix, TopGlow }

/** Авторские цветовые темы hollow.vpn. */
enum class Accent { Hollow, Signal, Phosphor, Cobalt, Brass, Mono, Dynamic, Custom }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.Dark,
    val accent: Accent = Accent.Hollow,
    val amoled: Boolean = false,
    val bgStyle: BackgroundStyle = BackgroundStyle.DotMatrix,
    val haptics: Boolean = true,
    val reduceMotion: Boolean = false,
    val textScale: Float = 1f,
    val autoPing: Boolean = true,
    val sortByPing: Boolean = false,
    val autoReconnect: Boolean = true,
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
private val K_HAPTICS = booleanPreferencesKey("haptics")
private val K_REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
private val K_TEXT = floatPreferencesKey("text_scale")
private val K_AUTOPING = booleanPreferencesKey("auto_ping")
private val K_SORTPING = booleanPreferencesKey("sort_ping")
private val K_AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
private val K_HUE = floatPreferencesKey("custom_hue")
private val K_CORNER = floatPreferencesKey("corner_scale")
private val K_SUB_UA = stringPreferencesKey("sub_ua")
private val K_CUSTOM_UA = stringPreferencesKey("custom_ua")
private val K_BYPASS_LAN = booleanPreferencesKey("bypass_lan")
private val K_IPV6 = booleanPreferencesKey("ipv6")
private val K_DNS = stringPreferencesKey("remote_dns")
private val K_MTU = intPreferencesKey("tun_mtu")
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
    haptics = this[K_HAPTICS] ?: true,
    reduceMotion = this[K_REDUCE_MOTION] ?: false,
    textScale = this[K_TEXT] ?: 1f,
    autoPing = this[K_AUTOPING] ?: true,
    sortByPing = this[K_SORTPING] ?: false,
    autoReconnect = this[K_AUTO_RECONNECT] ?: true,
    customHue = this[K_HUE] ?: 350f,
    cornerScale = this[K_CORNER] ?: 1f,
    subUserAgent = this[K_SUB_UA]?.let { runCatching { SubUserAgent.valueOf(it) }.getOrNull() } ?: SubUserAgent.Hollow,
    customUserAgent = this[K_CUSTOM_UA] ?: "",
    bypassLan = this[K_BYPASS_LAN] ?: true,
    ipv6 = this[K_IPV6] ?: true,
    remoteDns = this[K_DNS] ?: "1.1.1.1",
    tunMtu = this[K_MTU] ?: 1500,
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
    this[K_HAPTICS] = s.haptics
    this[K_REDUCE_MOTION] = s.reduceMotion
    this[K_TEXT] = s.textScale
    this[K_AUTOPING] = s.autoPing
    this[K_SORTPING] = s.sortByPing
    this[K_AUTO_RECONNECT] = s.autoReconnect
    this[K_HUE] = s.customHue
    this[K_CORNER] = s.cornerScale
    this[K_SUB_UA] = s.subUserAgent.name
    this[K_CUSTOM_UA] = s.customUserAgent
    this[K_BYPASS_LAN] = s.bypassLan
    this[K_IPV6] = s.ipv6
    this[K_DNS] = s.remoteDns
    this[K_MTU] = s.tunMtu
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
