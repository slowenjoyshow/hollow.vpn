package hollow.rukiawaabw.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hollow.rukiawaabw.model.AwgProfile
import hollow.rukiawaabw.model.PingResult
import hollow.rukiawaabw.model.Profile
import hollow.rukiawaabw.model.SessionRecord
import hollow.rukiawaabw.model.Socks5Profile
import hollow.rukiawaabw.model.VlessProfile
import hollow.rukiawaabw.model.VmessProfile
import hollow.rukiawaabw.model.XrayProfile
import hollow.rukiawaabw.ui.icons.HollowIcons
import hollow.rukiawaabw.ui.theme.LocalHollowTokens
import hollow.rukiawaabw.ui.theme.TelemetryMono
import hollow.rukiawaabw.vpn.LogEntry
import hollow.rukiawaabw.vpn.LogLevel
import hollow.rukiawaabw.vpn.VpnStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun pingColors(result: PingResult?): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    return when (result) {
        is PingResult.Ok -> when {
            result.ms < 150 -> tokens.signalOkContainer to tokens.onSignalOkContainer
            result.ms < 350 -> tokens.signalWarnContainer to tokens.onSignalWarnContainer
            else -> tokens.signalBadContainer to tokens.onSignalBadContainer
        }
        PingResult.Failed -> tokens.signalBadContainer to tokens.onSignalBadContainer
        else -> cs.surfaceContainerHighest to cs.onSurfaceVariant
    }
}

fun pingText(result: PingResult?, isEn: Boolean = false): String = when (result) {
    null -> if (isEn) "ping" else "пинг"
    PingResult.Testing -> ""
    is PingResult.Ok -> if (isEn) "${result.ms} ms" else "${result.ms} мс"
    PingResult.Failed -> if (isEn) "failed" else "ошибка"
    is PingResult.Unsupported -> result.label
}

/** Индикатор задержки в табличном моноширинном шрифте. */
@Composable
fun PingChip(result: PingResult?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val isEn = LocalIsEnglish.current
    val (container, content) = pingColors(result)
    val shape = MaterialTheme.shapes.small
    val base = modifier
        .clip(shape)
        .background(container)
        .border(BorderStroke(1.dp, content.copy(alpha = 0.16f)), shape)

    Row(
        (if (onClick != null && result !is PingResult.Testing) base.clickable(onClick = onClick) else base)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (result == PingResult.Testing) {
            CircularProgressIndicator(Modifier.size(12.dp), color = content, strokeWidth = 1.8.dp)
        } else {
            Text(
                pingText(result, isEn),
                style = MaterialTheme.typography.labelMedium.merge(TelemetryMono),
                color = content,
                maxLines = 1,
            )
        }
    }
}

fun protocolIcon(p: Profile): ImageVector = when (p) {
    is VlessProfile -> HollowIcons.ProtoVless
    is VmessProfile -> HollowIcons.ProtoVmess
    is Socks5Profile -> HollowIcons.ProtoSocks
    is XrayProfile -> HollowIcons.ProtoXray
    is AwgProfile -> HollowIcons.ProtoAwg
}

/**
 * Выделяет ведущий флаг/эмодзи из названия сервера (например "🇵🇱 Польша" -> "🇵🇱" to "Польша"),
 * чтобы показывать флаг в левом слоте карточки вместо технического значка и экономить ширину текста.
 */
fun splitProfileBadge(name: String): Pair<String?, String> {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null to name
    val firstCp = trimmed.codePointAt(0)
    // Региональный флаг (пара кодовых точек 0x1F1E6..0x1F1FF)
    if (firstCp in 0x1F1E6..0x1F1FF) {
        val len1 = Character.charCount(firstCp)
        if (trimmed.length > len1) {
            val secondCp = trimmed.codePointAt(len1)
            if (secondCp in 0x1F1E6..0x1F1FF) {
                val total = len1 + Character.charCount(secondCp)
                val badge = trimmed.substring(0, total)
                val rest = trimmed.substring(total).trimStart(' ', '⚡', '·', '-')
                return badge to rest.ifBlank { trimmed }
            }
        }
    }
    // Одиночный эмодзи-символ в начале (например 🌐, 🎩, ⚡)
    if (firstCp >= 0x2600 && firstCp != 0x2014) {
        val total = Character.charCount(firstCp)
        val badge = trimmed.substring(0, total)
        val rest = trimmed.substring(total).trimStart(' ', '·', '-')
        if (rest.isNotBlank()) return badge to rest
    }
    return null to trimmed
}

fun profileEndpoint(p: Profile): String = when (p) {
    is VlessProfile -> "${p.host}:${p.port} · ${p.network.uppercase(Locale.US)}"
    is VmessProfile -> "${p.host}:${p.port} · ${p.network.uppercase(Locale.US)}"
    is Socks5Profile -> "${p.host}:${p.port}"
    is XrayProfile -> p.endpoint.ifBlank { "JSON-конфиг Xray" }
    is AwgProfile -> "AmneziaWG UDP"
}

fun fmtBytes(b: Long, isEn: Boolean = false): String = if (isEn) {
    when {
        b < 1024 -> "$b B"
        b < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", b / 1024.0)
        b < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
        else -> String.format(Locale.US, "%.2f GB", b / 1073741824.0)
    }
} else {
    when {
        b < 1024 -> "$b Б"
        b < 1024 * 1024 -> String.format(Locale.US, "%.1f КБ", b / 1024.0)
        b < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f МБ", b / 1048576.0)
        else -> String.format(Locale.US, "%.2f ГБ", b / 1073741824.0)
    }
}

fun fmtDuration(sec: Long): String {
    val s = sec.coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, r)
    else String.format(Locale.US, "%02d:%02d", m, r)
}

/** Модальное окно диагностики: реальный журнал событий VPN и история завершённых сессий. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val logs by VpnStatus.logs.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val clipboard = LocalClipboardManager.current
    var tab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surfaceContainer,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Диагностика", "Diagnostics"), style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                    Text(
                        if (tab == 0) tr("События ядра и туннеля", "Core and tunnel events")
                        else tr("Завершённые сессии на устройстве", "Completed sessions on this device"),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDismiss) { Text(tr("Закрыть", "Close")) }
            }
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("${tr("Журнал", "Log")} (${logs.size})") }
                SegmentedButton(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("${tr("Сессии", "Sessions")} (${sessions.size})") }
            }
            Spacer(Modifier.height(14.dp))

            if (tab == 0) {
                if (logs.isEmpty()) {
                    EmptyDiagBlock(
                        icon = HollowIcons.Log,
                        title = tr("Журнал пуст", "Log is empty"),
                        subtitle = tr("События появятся после подключения к серверу, проверки IP или обновления подписок.", "Events will appear after connecting, checking IP, or refreshing subscriptions."),
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(logs, key = { it.id }) { entry ->
                            LogRow(entry)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val text = logs.joinToString("\n") { "[${it.time}] ${it.level.name.uppercase(Locale.US)}: ${it.message}" }
                                clipboard.setText(AnnotatedString(text))
                                vm.showNotice("Журнал скопирован")
                            },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(HollowIcons.Copy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Копировать")
                        }
                        OutlinedButton(
                            onClick = { VpnStatus.clearLogs() },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(HollowIcons.Trash, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Очистить")
                        }
                    }
                }
            } else {
                if (sessions.isEmpty()) {
                    EmptyDiagBlock(
                        icon = HollowIcons.History,
                        title = "Сессий пока нет",
                        subtitle = "После отключения VPN здесь сохранится длительность и объём трафика.",
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(sessions, key = { it.id }) { s ->
                            SessionRow(s)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { vm.clearSessions() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(HollowIcons.Trash, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Очистить историю")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDiagBlock(icon: ImageVector, title: String, subtitle: String) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(cs.surfaceContainerLow)
            .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.large)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = cs.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val dotColor = when (entry.level) {
        LogLevel.Ok -> tokens.signalOk
        LogLevel.Warn -> tokens.signalWarn
        LogLevel.Error -> tokens.signalBad
        LogLevel.Info -> cs.primary
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(cs.surfaceContainerLow)
            .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 5.dp).size(7.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.width(8.dp))
        Text(
            entry.time,
            style = MaterialTheme.typography.labelSmall.merge(TelemetryMono),
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            entry.message,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SessionRow(record: SessionRecord) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val dateLabel = remember(record.startedAt) {
        SimpleDateFormat("dd.MM · HH:mm", Locale.getDefault()).format(Date(record.startedAt))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(cs.surfaceContainerLow)
            .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.medium)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                record.profileName,
                style = MaterialTheme.typography.titleSmall,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${record.protocol} · $dateLabel",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                fmtDuration(record.durationSec),
                style = MaterialTheme.typography.labelLarge.merge(TelemetryMono),
                color = cs.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "↓ ${fmtBytes(record.rxBytes)} · ↑ ${fmtBytes(record.txBytes)}",
                style = MaterialTheme.typography.labelSmall.merge(TelemetryMono),
                fontSize = 11.sp,
                color = cs.onSurfaceVariant,
            )
        }
    }
}
