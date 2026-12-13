package hollow.rukiawaabw.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hollow.rukiawaabw.model.Accent
import hollow.rukiawaabw.model.AppLanguage
import hollow.rukiawaabw.model.BackgroundStyle
import hollow.rukiawaabw.model.HomeLayout
import hollow.rukiawaabw.model.NetworkUtils
import hollow.rukiawaabw.model.SplitMode
import hollow.rukiawaabw.model.SubUserAgent
import hollow.rukiawaabw.model.ThemeMode
import hollow.rukiawaabw.model.UiDensity
import hollow.rukiawaabw.model.WidgetTheme
import hollow.rukiawaabw.model.XrayConfigBuilder
import hollow.rukiawaabw.ui.DiagnosticsSheet
import hollow.rukiawaabw.ui.MainViewModel
import hollow.rukiawaabw.ui.icons.HollowIcons
import hollow.rukiawaabw.ui.tr
import hollow.rukiawaabw.ui.trSync
import hollow.rukiawaabw.ui.theme.LocalHollowTokens
import hollow.rukiawaabw.ui.theme.TelemetryMono
import hollow.rukiawaabw.ui.theme.hueSeed
import hollow.rukiawaabw.ui.theme.panel
import hollow.rukiawaabw.ui.theme.swatch
import hollow.rukiawaabw.vpn.VpnState
import hollow.rukiawaabw.vpn.VpnStatus
import java.util.Locale

private val DnsPresets = listOf(
    "1.1.1.1" to "Cloudflare",
    "8.8.8.8" to "Google",
    "9.9.9.9" to "Quad9",
    "94.140.14.14" to "AdGuard",
)

private val MtuPresets = listOf(1280, 1400, 1500)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsState()
    val vpnState by VpnStatus.state.collectAsState()
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicOn = settings.accent == Accent.Dynamic && dynamicAvailable
    var showDiag by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val backupCreateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { vm.exportBackupToUri(it) }
    }
    val backupRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importBackupFromUri(it) }
    }
    val exportTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let { vm.exportLocalProfilesToUri(it) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(tr("Настройки", "Settings"), style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
            Text(
                tr("Параметры оформления, виджетов, сети и маршрутизации", "Appearance, widgets, network, and routing"),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }

        // ---------- Живое превью текущей темы прибора ----------
        ThemePreviewCard(accentName(settings.accent))

        // ---------- Язык приложения ----------
        Section(tr("Язык", "Language")) {
            val langs = AppLanguage.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                langs.forEachIndexed { idx, lang ->
                    SegmentedButton(
                        selected = settings.appLanguage == lang,
                        onClick = { vm.updateSettings { it.copy(appLanguage = lang) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, langs.size),
                    ) {
                        Text(
                            when (lang) {
                                AppLanguage.System -> tr("Авто", "Auto")
                                AppLanguage.Ru -> "Русский"
                                AppLanguage.En -> "English"
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // ---------- Тема и палитра ----------
        Section(tr("Тема и палитра", "Theme & Palette")) {
            val modes = ThemeMode.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = settings.themeMode == mode,
                        onClick = { vm.updateSettings { it.copy(themeMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    ) {
                        Text(
                            when (mode) {
                                ThemeMode.System -> tr("Авто", "Auto")
                                ThemeMode.Dark -> tr("Тёмная", "Dark")
                                ThemeMode.Light -> tr("Светлая", "Light")
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SwitchRow(tr("Чистый AMOLED", "Pure AMOLED"), tr("Абсолютно чёрный фон в тёмном режиме", "Pure black background in dark mode"), settings.amoled) { on ->
                vm.updateSettings { it.copy(amoled = on) }
            }
            if (dynamicAvailable) {
                Spacer(Modifier.height(12.dp))
                SwitchRow(
                    title = tr("Цвета из обоев", "Wallpaper colors"),
                    subtitle = tr("Material You: системная палитра Android 12+", "Material You dynamic palette on Android 12+"),
                    checked = dynamicOn,
                ) { on -> vm.updateSettings { it.copy(accent = if (on) Accent.Dynamic else Accent.Hollow) } }
            }
            AnimatedVisibility(visible = !dynamicOn) {
                Column {
                    Spacer(Modifier.height(14.dp))
                    Text(tr("Авторские палитры", "Curated palettes"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    val choices = Accent.entries.filter { it != Accent.Dynamic }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        choices.forEach { a ->
                            AccentSwatch(a, settings.accent == a, settings.customHue) { vm.updateSettings { s -> s.copy(accent = a) } }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(accentName(settings.accent), style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                }
            }
            AnimatedVisibility(visible = !dynamicOn && settings.accent == Accent.Custom) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    SettingSlider(
                        label = "Оттенок акцента",
                        valueLabel = "${settings.customHue.toInt()}°",
                        value = settings.customHue,
                        range = 0f..360f,
                    ) { v -> vm.updateSettings { it.copy(customHue = v) } }
                }
            }
        }

        // ---------- Поверхность, виджеты и тактильность ----------
        Section(tr("Интерфейс и виджеты", "Interface & Widgets")) {
            Text(tr("Текстура фона", "Background texture"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val styles = BackgroundStyle.entries
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                styles.forEach { st ->
                    FilterChip(
                        selected = settings.bgStyle == st,
                        onClick = { vm.updateSettings { it.copy(bgStyle = st) } },
                        label = {
                            Text(
                                when (st) {
                                    BackgroundStyle.Clean -> tr("Чистый", "Clean")
                                    BackgroundStyle.DotMatrix -> tr("Точки", "Dots")
                                    BackgroundStyle.Scanlines -> tr("Линии", "Scanlines")
                                    BackgroundStyle.TopGlow -> tr("Засвет", "Glow")
                                },
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(tr("Модуль подключения", "Connect control"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val layouts = HomeLayout.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                layouts.forEachIndexed { idx, lay ->
                    SegmentedButton(
                        selected = settings.homeLayout == lay,
                        onClick = { vm.updateSettings { it.copy(homeLayout = lay) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, layouts.size),
                    ) {
                        Text(
                            when (lay) {
                                HomeLayout.Dial -> tr("Диск", "Dial")
                                HomeLayout.Breaker -> tr("Тумблер", "Breaker")
                                HomeLayout.Radar -> tr("Радар", "Radar")
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(tr("Стиль виджетов", "Widget theme"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val wThemes = WidgetTheme.entries
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                wThemes.forEach { wt ->
                    FilterChip(
                        selected = settings.widgetTheme == wt,
                        onClick = { vm.updateSettings { it.copy(widgetTheme = wt) } },
                        label = {
                            Text(
                                when (wt) {
                                    WidgetTheme.Obsidian -> tr("Тёмный", "Obsidian")
                                    WidgetTheme.Light -> tr("Светлый", "Light")
                                    WidgetTheme.Transparent -> tr("Прозрачный", "Translucent")
                                    WidgetTheme.Crimson -> "Crimson"
                                },
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(tr("Плотность интерфейса", "UI density"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val densities = UiDensity.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                densities.forEachIndexed { idx, d ->
                    SegmentedButton(
                        selected = settings.uiDensity == d,
                        onClick = { vm.updateSettings { it.copy(uiDensity = d) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, densities.size),
                    ) { Text(if (d == UiDensity.Compact) tr("Компактный", "Compact") else tr("Стандарт", "Standard")) }
                }
            }
            Spacer(Modifier.height(12.dp))
            SettingSlider(
                label = "Скругление углов",
                valueLabel = String.format(Locale.US, "%.1f×", settings.cornerScale),
                value = settings.cornerScale,
                range = 0.4f..1.4f,
            ) { v -> vm.updateSettings { it.copy(cornerScale = v) } }
            SettingSlider(
                label = "Размер текста",
                valueLabel = String.format(Locale.US, "%d%%", (settings.textScale * 100).toInt()),
                value = settings.textScale,
                range = 0.85f..1.25f,
            ) { v -> vm.updateSettings { it.copy(textScale = v) } }
            Spacer(Modifier.height(4.dp))
            SwitchRow("Тактильный отклик", "Вибрация при подключении и переключении вкладок", settings.haptics) { on ->
                vm.updateSettings { it.copy(haptics = on) }
            }
            Spacer(Modifier.height(10.dp))
            SwitchRow("Уменьшение анимаций", "Отключает непрерывное вращение диска подключения", settings.reduceMotion) { on ->
                vm.updateSettings { it.copy(reduceMotion = on) }
            }
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                "Уведомление о статусе VPN",
                "Показывать сервер, таймер и кнопку отключения в шторке без фоновых обновлений",
                settings.statusNotification,
            ) { on ->
                vm.updateSettings { it.copy(notifPrompted = true, statusNotification = on) }
                if (on && Build.VERSION.SDK_INT >= 33) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        // ---------- Сеть и туннель (реальные настройки AppVpnService) ----------
        Section("Сеть и туннель") {
            Text("DNS-сервер", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DnsPresets.forEach { (ip, label) ->
                    FilterChip(
                        selected = settings.remoteDns == ip,
                        onClick = { vm.updateSettings { it.copy(remoteDns = ip) } },
                        label = { Text("$label ($ip)") },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val dnsValid = remember(settings.remoteDns) {
                val ip = settings.remoteDns.trim()
                val ipv4 = Regex("^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)$")
                ipv4.matches(ip) || (ip.contains(':') && ip.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' })
            }
            OutlinedTextField(
                value = settings.remoteDns,
                onValueChange = { v -> vm.updateSettings { it.copy(remoteDns = v.trim()) } },
                label = { Text("Адрес DNS") },
                isError = !dnsValid,
                supportingText = if (!dnsValid) {
                    { Text("Укажи корректный IPv4/IPv6 (иначе сработает 1.1.1.1)") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(14.dp))
            Text("MTU туннеля", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                MtuPresets.forEachIndexed { idx, mtu ->
                    SegmentedButton(
                        selected = settings.tunMtu == mtu,
                        onClick = { vm.updateSettings { it.copy(tunMtu = mtu) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, MtuPresets.size),
                    ) { Text(mtu.toString(), style = MaterialTheme.typography.labelLarge.merge(TelemetryMono)) }
                }
            }
            Spacer(Modifier.height(14.dp))
            SwitchRow("Маршрутизация IPv6", "Передавать IPv6-трафик внутри туннеля", settings.ipv6) { on ->
                vm.updateSettings { it.copy(ipv6 = on) }
            }
            Spacer(Modifier.height(10.dp))
            SwitchRow("Обход локальной сети (LAN)", "Устройства в домашней сети доступны напрямую", settings.bypassLan) { on ->
                vm.updateSettings { it.copy(bypassLan = on) }
            }
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                "Переподключать при смене сервера",
                "Автоматически перезапускает активный туннель при выборе другого узла",
                settings.autoReconnect,
            ) { on -> vm.updateSettings { it.copy(autoReconnect = on) } }
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                "Auto-Failover (автопереключение)",
                "При обрыве туннеля Xray сам находит и включает живой резервный узел",
                settings.autoFailover,
            ) { on -> vm.updateSettings { it.copy(autoFailover = on) } }
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                "Прокси для локальной сети (LAN Share)",
                "Открывает SOCKS5 :${XrayConfigBuilder.LOCAL_SOCKS_PORT} и HTTP :${XrayConfigBuilder.LOCAL_HTTP_PORT} на 0.0.0.0 для ноутбука, ТВ и консолей",
                settings.allowLanProxy,
            ) { on -> vm.updateSettings { it.copy(allowLanProxy = on) } }
            if (settings.allowLanProxy) {
                val lanIp = remember { NetworkUtils.getLocalIpv4() }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(cs.surfaceContainerLow)
                        .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small)
                        .clickable(enabled = lanIp != null) {
                            lanIp?.let {
                                clipboard.setText(AnnotatedString("SOCKS5 $it:${XrayConfigBuilder.LOCAL_SOCKS_PORT} | HTTP $it:${XrayConfigBuilder.LOCAL_HTTP_PORT}"))
                                vm.showNotice("Адреса прокси скопированы")
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Локальный прокси по Wi-Fi", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        if (lanIp != null) {
                            Text(
                                "SOCKS5 $lanIp:${XrayConfigBuilder.LOCAL_SOCKS_PORT}\nHTTP   $lanIp:${XrayConfigBuilder.LOCAL_HTTP_PORT}",
                                style = MaterialTheme.typography.bodySmall.merge(TelemetryMono),
                                color = cs.primary,
                            )
                        } else {
                            Text(
                                "Подключи телефон к Wi-Fi, чтобы получить локальный IP",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                    if (lanIp != null) {
                        Icon(HollowIcons.Copy, "Копировать адрес прокси", Modifier.size(17.dp), tint = cs.primary)
                    }
                }
            }
            if (vpnState == VpnState.Connected) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { vm.reconnectIfConnected() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) { Text(tr("Применить сетевые настройки и переподключить", "Apply network settings & reconnect")) }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    runCatching { context.startActivity(Intent(AndroidSettings.ACTION_VPN_SETTINGS)) }
                        .onFailure { vm.showNotice(trSync(false, "Не удалось открыть системные настройки VPN", "Could not open VPN settings")) }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            ) { Text(tr("Системные настройки VPN (Kill Switch)", "Android VPN settings (Kill Switch)")) }
        }

        // ---------- Маршрутизация Xray (GeoIP / GeoSite + свои домены) ----------
        Section("Маршрутизация (Xray)") {
            SwitchRow(
                "Обход сайтов и IP РФ",
                "geoip:ru и geosite:category-ru идут напрямую мимо VPN",
                settings.routeBypassRu,
            ) { on -> vm.updateSettings { it.copy(routeBypassRu = on) } }
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                "Блокировка рекламы",
                "Отбрасывает рекламные домены по базе geosite:category-ads-all",
                settings.routeBlockAds,
            ) { on -> vm.updateSettings { it.copy(routeBlockAds = on) } }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = settings.directDomains,
                onValueChange = { v -> vm.updateSettings { it.copy(directDomains = v) } },
                label = { Text("Прямые домены (мимо VPN)") },
                placeholder = { Text("sberbank.ru, gosuslugi.ru") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = settings.blockDomains,
                onValueChange = { v -> vm.updateSettings { it.copy(blockDomains = v) } },
                label = { Text("Заблокированные домены") },
                placeholder = { Text("ads.example.com, tracker.net") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Правила применяются к VLESS, VMess, Trojan, Shadowsocks и Xray JSON при следующем подключении.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }

        // ---------- Раздельное туннелирование ----------
        Section("Раздельное туннелирование") {
            var pickApps by remember { mutableStateOf(false) }
            val modes = SplitMode.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = settings.splitMode == mode,
                        onClick = { vm.updateSettings { it.copy(splitMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    ) {
                        Text(
                            when (mode) {
                                SplitMode.Off -> "Выкл"
                                SplitMode.Exclude -> "Обход"
                                SplitMode.Only -> "Только"
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when (settings.splitMode) {
                    SplitMode.Off -> "Весь трафик устройства направляется через VPN."
                    SplitMode.Exclude -> "Выбранные приложения идут напрямую, остальные через VPN."
                    SplitMode.Only -> "Через VPN работают только выбранные приложения."
                },
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            if (settings.splitMode != SplitMode.Off) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { pickApps = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(HollowIcons.AppsSplit, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (settings.splitApps.isEmpty()) "Выбрать приложения" else "Выбрано приложений: ${settings.splitApps.size}")
                }
                if (settings.splitMode == SplitMode.Only && settings.splitApps.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Выбери хотя бы одно приложение для режима «Только».",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.signalBad,
                    )
                }
            }
            if (pickApps) SplitTunnelSheet(vm) { pickApps = false }
        }

        // ---------- Серверы и подписки ----------
        Section("Серверы и подписки") {
            SwitchRow(
                "Автопроверка пинга",
                "Измеряет TCP-задержку до серверов при открытии вкладки",
                settings.autoPing,
            ) { on -> vm.updateSettings { it.copy(autoPing = on) } }
            Spacer(Modifier.height(14.dp))
            Text("User-Agent для подписок", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                "Если панель не принимает hollow.vpn/${vm.appVersion}, выбери совместимый клиент.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubUserAgent.entries.forEach { ua ->
                    FilterChip(
                        selected = settings.subUserAgent == ua,
                        onClick = { vm.updateSettings { it.copy(subUserAgent = ua) } },
                        label = { Text(ua.label) },
                    )
                }
            }
            if (settings.subUserAgent == SubUserAgent.Custom) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.customUserAgent,
                    onValueChange = { v -> vm.updateSettings { it.copy(customUserAgent = v) } },
                    label = { Text("Пользовательский User-Agent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(cs.surfaceContainerLow)
                    .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small)
                    .clickable {
                        clipboard.setText(AnnotatedString(vm.hwid))
                        vm.showNotice("HWID скопирован")
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("HWID устройства", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text(vm.hwid, style = MaterialTheme.typography.bodySmall.merge(TelemetryMono), color = cs.onSurface)
                }
                Icon(HollowIcons.Copy, "Копировать HWID", Modifier.size(17.dp), tint = cs.primary)
            }
        }

        // ---------- Резервная копия и массовый экспорт ----------
        Section("Резервная копия и экспорт") {
            Text(
                "Облачный бэкап Android отключён ради приватности. Сохраняй профили, подписки, правила маршрутизации и настройки темы локально в файл.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { backupCreateLauncher.launch("hollow-vpn-backup.json") },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                ) { Text("Экспорт .json", maxLines = 1) }
                OutlinedButton(
                    onClick = { backupRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                ) { Text("Импорт .json", maxLines = 1) }
            }
            Spacer(Modifier.height(10.dp))
            Text("Массовый экспорт локальных профилей", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val txt = vm.exportLocalProfilesText()
                        if (txt.isBlank()) {
                            vm.showNotice("Нет локальных профилей для копирования")
                        } else {
                            clipboard.setText(AnnotatedString(txt))
                            vm.showNotice("Все локальные профили скопированы")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(HollowIcons.Copy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("В буфер", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { exportTxtLauncher.launch("hollow-vpn-profiles.txt") },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(HollowIcons.FileImport, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("В .txt", maxLines = 1)
                }
            }
        }

        // ---------- Диагностика ----------
        OutlinedButton(
            onClick = { showDiag = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(HollowIcons.Log, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Открыть журнал и историю сессий")
        }

        Text(
            "hollow.vpn ${vm.appVersion}",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall.merge(TelemetryMono),
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    if (showDiag) {
        DiagnosticsSheet(vm = vm, onDismiss = { showDiag = false })
    }
}

@Composable
private fun ThemePreviewCard(themeLabel: String) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .panel(shape = MaterialTheme.shapes.large, container = cs.surfaceContainer)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(MaterialTheme.shapes.small)
                .background(cs.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(HollowIcons.Portal, null, Modifier.size(22.dp), tint = cs.onPrimary)
        }
        Column(Modifier.weight(1f)) {
            Text(themeLabel, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
            Text(
                if (tokens.isDark) "Тёмный приборный профиль" else "Светлый приборный профиль",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(cs.primary, cs.secondary, tokens.signalOk, cs.surfaceContainerHighest).forEach { c ->
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(c)
                        .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.extraSmall)
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column {
        Text(
            title,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = cs.primary,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .panel(shape = MaterialTheme.shapes.large, container = cs.surfaceContainer)
                .padding(16.dp),
            content = content,
        )
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = cs.onPrimary,
                checkedTrackColor = cs.primary,
                checkedIconColor = cs.primary,
            ),
            thumbContent = if (checked) {
                { Icon(HollowIcons.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
            } else null,
        )
    }
}

@Composable
private fun SettingSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
            Text(
                valueLabel,
                style = MaterialTheme.typography.bodyMedium.merge(TelemetryMono),
                fontWeight = FontWeight.SemiBold,
                color = cs.primary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
        )
    }
}

@Composable
private fun AccentSwatch(accent: Accent, selected: Boolean, customHue: Float, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val brush = if (accent == Accent.Custom) {
        Brush.sweepGradient(
            listOf(
                Color(0xFFE6324B), Color(0xFFEAB338), Color(0xFF1DB97E),
                Color(0xFF3E7BFA), Color(0xFFB35BFF), Color(0xFFE6324B),
            )
        )
    } else {
        Brush.linearGradient(listOf(accent.swatch, accent.swatch))
    }

    Box(
        Modifier
            .size(46.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(brush)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) cs.onSurface else Color.Transparent,
                shape = MaterialTheme.shapes.medium,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn() + scaleIn(initialScale = 0.6f),
            exit = fadeOut() + scaleOut(targetScale = 0.6f),
        ) {
            if (accent == Accent.Custom) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(HollowIcons.Check, accentName(accent), Modifier.size(16.dp), tint = Color.White)
                }
            } else {
                Icon(
                    HollowIcons.Check,
                    accentName(accent),
                    Modifier.size(20.dp),
                    tint = if (accent.swatch.luminance() > 0.55f) Color.Black else Color.White,
                )
            }
        }
    }
}

private fun accentName(accent: Accent): String = when (accent) {
    Accent.Hollow -> "Hollow (фирменный малиновый)"
    Accent.Signal -> "Signal (оранжевый прибор)"
    Accent.Phosphor -> "Phosphor (осциллограф)"
    Accent.Cobalt -> "Cobalt (телеметрия)"
    Accent.Brass -> "Brass (тёплая латунь)"
    Accent.Acid -> "Acid (кислотный лайм)"
    Accent.Glacier -> "Glacier (ледяной голубой)"
    Accent.Mono -> "Mono (чистый графит)"
    Accent.Dynamic -> "Material You (из обоев)"
    Accent.Custom -> "Свой оттенок"
}
