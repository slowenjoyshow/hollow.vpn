package app.glassvpn.ui.screens

import android.os.Build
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.glassvpn.model.Accent
import app.glassvpn.model.BackgroundStyle
import app.glassvpn.model.SplitMode
import app.glassvpn.model.SubUserAgent
import app.glassvpn.model.ThemeMode
import app.glassvpn.ui.DiagnosticsSheet
import app.glassvpn.ui.MainViewModel
import app.glassvpn.ui.icons.HollowIcons
import app.glassvpn.ui.theme.LocalHollowTokens
import app.glassvpn.ui.theme.TelemetryMono
import app.glassvpn.ui.theme.hueSeed
import app.glassvpn.ui.theme.panel
import app.glassvpn.ui.theme.swatch
import java.util.Locale

private val DnsPresets = listOf(
    "1.1.1.1" to "Cloudflare",
    "8.8.8.8" to "Google",
    "9.9.9.9" to "Quad9",
    "94.140.14.14" to "AdGuard",
)

private val MtuPresets = listOf(1280, 1400, 1500)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsState()
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val clipboard = LocalClipboardManager.current
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicOn = settings.accent == Accent.Dynamic && dynamicAvailable
    var showDiag by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text("Настройки", style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
            Text(
                "Параметры оформления, сети и маршрутизации",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }

        // ---------- Живое превью текущей темы прибора ----------
        ThemePreviewCard(accentName(settings.accent))

        // ---------- Тема и палитра ----------
        Section("Тема и палитра") {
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
                                ThemeMode.System -> "Авто"
                                ThemeMode.Dark -> "Тёмная"
                                ThemeMode.Light -> "Светлая"
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SwitchRow("Чистый AMOLED", "Абсолютно чёрный фон в тёмном режиме", settings.amoled) { on ->
                vm.updateSettings { it.copy(amoled = on) }
            }
            if (dynamicAvailable) {
                Spacer(Modifier.height(12.dp))
                SwitchRow(
                    title = "Цвета из обоев",
                    subtitle = "Material You: системная палитра Android 12+",
                    checked = dynamicOn,
                ) { on -> vm.updateSettings { it.copy(accent = if (on) Accent.Dynamic else Accent.Hollow) } }
            }
            AnimatedVisibility(visible = !dynamicOn) {
                Column {
                    Spacer(Modifier.height(14.dp))
                    Text("Авторские палитры", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    val choices = Accent.entries.filter { it != Accent.Dynamic }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        choices.take(4).forEach { a ->
                            AccentSwatch(a, settings.accent == a, settings.customHue) { vm.updateSettings { s -> s.copy(accent = a) } }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        choices.drop(4).forEach { a ->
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

        // ---------- Поверхность и тактильность ----------
        Section("Интерфейс") {
            Text("Текстура фона", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val styles = BackgroundStyle.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                styles.forEachIndexed { index, st ->
                    SegmentedButton(
                        selected = settings.bgStyle == st,
                        onClick = { vm.updateSettings { it.copy(bgStyle = st) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = styles.size),
                    ) {
                        Text(
                            when (st) {
                                BackgroundStyle.Clean -> "Чистый"
                                BackgroundStyle.DotMatrix -> "Точки"
                                BackgroundStyle.TopGlow -> "Засвет"
                            },
                            maxLines = 1,
                        )
                    }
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
            SwitchRow("Тактильный отклик", "Вибрация при нажатии портала и переключении вкладок", settings.haptics) { on ->
                vm.updateSettings { it.copy(haptics = on) }
            }
            Spacer(Modifier.height(10.dp))
            SwitchRow("Уменьшение анимаций", "Отключает непрерывное вращение диска подключения", settings.reduceMotion) { on ->
                vm.updateSettings { it.copy(reduceMotion = on) }
            }
        }

        // ---------- Сеть и туннель (реальные настройки AppVpnService) ----------
        Section("Сеть и туннель") {
            Text("DNS-сервер", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
            OutlinedTextField(
                value = settings.remoteDns,
                onValueChange = { v -> vm.updateSettings { it.copy(remoteDns = v.trim()) } },
                label = { Text("Адрес DNS") },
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
            Icon(
                HollowIcons.Check,
                accentName(accent),
                Modifier.size(20.dp),
                tint = if (accent == Accent.Custom) hueSeed(customHue) else Color.White,
            )
        }
    }
}

private fun accentName(accent: Accent): String = when (accent) {
    Accent.Hollow -> "Hollow (фирменный малиновый)"
    Accent.Signal -> "Signal (оранжевый прибор)"
    Accent.Phosphor -> "Phosphor (осциллограф)"
    Accent.Cobalt -> "Cobalt (телеметрия)"
    Accent.Brass -> "Brass (тёплая латунь)"
    Accent.Mono -> "Mono (чистый графит)"
    Accent.Dynamic -> "Material You (из обоев)"
    Accent.Custom -> "Свой оттенок"
}
