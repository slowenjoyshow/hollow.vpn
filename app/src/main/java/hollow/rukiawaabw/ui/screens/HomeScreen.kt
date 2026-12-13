package hollow.rukiawaabw.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hollow.rukiawaabw.model.ExitIpState
import hollow.rukiawaabw.model.HomeLayout
import hollow.rukiawaabw.model.PingResult
import hollow.rukiawaabw.model.Pinger
import hollow.rukiawaabw.model.SpeedTestState
import hollow.rukiawaabw.model.SplitMode
import hollow.rukiawaabw.model.ThemeMode
import hollow.rukiawaabw.model.UiDensity
import hollow.rukiawaabw.model.XrayConfigBuilder
import hollow.rukiawaabw.model.VlessProfile
import hollow.rukiawaabw.model.VmessProfile
import hollow.rukiawaabw.model.XrayProfile
import hollow.rukiawaabw.ui.DiagnosticsSheet
import hollow.rukiawaabw.ui.LocalIsEnglish
import hollow.rukiawaabw.ui.MainViewModel
import hollow.rukiawaabw.ui.PingChip
import hollow.rukiawaabw.ui.fmtBytes
import hollow.rukiawaabw.ui.icons.HollowIcons
import hollow.rukiawaabw.ui.profileEndpoint
import hollow.rukiawaabw.ui.protocolIcon
import hollow.rukiawaabw.ui.splitProfileBadge
import hollow.rukiawaabw.ui.tr
import hollow.rukiawaabw.ui.theme.LocalHollowTokens
import hollow.rukiawaabw.ui.theme.TelemetryMono
import hollow.rukiawaabw.ui.theme.panel
import hollow.rukiawaabw.vpn.VpnState
import hollow.rukiawaabw.vpn.VpnStatus
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeScreen(vm: MainViewModel, onToggle: () -> Unit, onOpenProfiles: () -> Unit = {}) {
    val state by VpnStatus.state.collectAsState()
    val error by VpnStatus.error.collectAsState()
    val since by VpnStatus.connectedAt.collectAsState()
    val traffic by VpnStatus.traffic.collectAsState()
    val uiVisible by VpnStatus.uiVisible.collectAsState()
    val profile by vm.selected.collectAsState()
    val pings by vm.pings.collectAsState()
    val settings by vm.settings.collectAsState()
    val subs by vm.subscriptions.collectAsState()
    val exitIp by vm.exitIp.collectAsState()
    val speedTest by vm.speedTest.collectAsState()
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current

    var showDiag by remember { mutableStateOf(false) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(since, uiVisible) {
        while (since != null && uiVisible) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    val downHistory = remember { mutableStateListOf<Float>() }
    val upHistory = remember { mutableStateListOf<Float>() }
    var downSpeed by remember { mutableFloatStateOf(0f) }
    var upSpeed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state) {
        downHistory.clear()
        upHistory.clear()
        downSpeed = 0f
        upSpeed = 0f
        if (state != VpnState.Connected) {
            vm.resetExitIp()
            vm.resetSpeedTest()
        }
    }
    LaunchedEffect(state, uiVisible) {
        if (state == VpnState.Connected && uiVisible) {
            var last = VpnStatus.traffic.value
            while (true) {
                delay(1000)
                val cur = VpnStatus.traffic.value
                downSpeed = (cur.first - last.first).coerceAtLeast(0L).toFloat()
                upSpeed = (cur.second - last.second).coerceAtLeast(0L).toFloat()
                last = cur
                downHistory.add(downSpeed)
                upHistory.add(upSpeed)
                if (downHistory.size > 60) {
                    downHistory.removeAt(0)
                    upHistory.removeAt(0)
                }
            }
        }
    }

    var tunnelPing by remember { mutableStateOf<PingResult?>(null) }
    LaunchedEffect(state, profile?.id, uiVisible) {
        if (state != VpnState.Connected) {
            tunnelPing = null
            return@LaunchedEffect
        }
        val p = profile
        if (uiVisible && (p is VlessProfile || p is VmessProfile || p is XrayProfile)) {
            delay(1200)
            while (true) {
                tunnelPing = PingResult.Testing
                val res = Pinger.throughProxy()
                tunnelPing = res
                if (res is PingResult.Ok) VpnStatus.tunnelPingMs.value = res.ms
                delay(30_000)
            }
        }
    }

    val compact = settings.uiDensity == UiDensity.Compact
    val blockGap = if (compact) 8.dp else 12.dp
    val sidePad = if (compact) 14.dp else 18.dp

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sidePad)
            .padding(top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(blockGap),
    ) {
        // ---------- Верхняя приборная шапка ----------
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(cs.surfaceContainerHigh)
                    .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(HollowIcons.Portal, null, tint = cs.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "hollow.vpn",
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurface,
                )
                Text(
                    if (settings.splitMode == SplitMode.Off) tr("Весь трафик", "All traffic") else tr("Раздельное туннелирование", "Split tunneling"),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(cs.surfaceContainerHigh)
                    .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small)
                    .clickable(role = Role.Button) {
                        val next = if (tokens.isDark) ThemeMode.Light else ThemeMode.Dark
                        vm.updateSettings { it.copy(themeMode = next) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (tokens.isDark) HollowIcons.Sun else HollowIcons.Moon,
                    if (tokens.isDark) "Включить светлую тему" else "Включить тёмную тему",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusIndicator(state)
        }

        // ---------- Главный фокус: модуль подключения «Полый портал» ----------
        val heroBorder by animateColorAsState(
            when (state) {
                VpnState.Connected -> cs.primary.copy(alpha = 0.65f)
                VpnState.Connecting -> cs.primary.copy(alpha = 0.35f)
                VpnState.Error -> tokens.signalBad.copy(alpha = 0.65f)
                VpnState.Disconnected -> tokens.hairline
            },
            tween(320),
            label = "heroBorder",
        )
        Column(
            Modifier
                .fillMaxWidth()
                .panel(
                    shape = MaterialTheme.shapes.extraLarge,
                    container = cs.surfaceContainer,
                    borderColor = heroBorder,
                )
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (settings.homeLayout) {
                HomeLayout.Breaker -> BreakerConnectSwitch(
                    state = state,
                    enabled = profile != null,
                    onClick = {
                        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle()
                    },
                )
                HomeLayout.Radar -> RadarConnectModule(
                    state = state,
                    enabled = profile != null,
                    reduceMotion = settings.reduceMotion,
                    onClick = {
                        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle()
                    },
                )
                HomeLayout.Dial -> PortalConnectDial(
                    state = state,
                    enabled = profile != null,
                    reduceMotion = settings.reduceMotion,
                    onClick = {
                        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle()
                    },
                )
            }
            Spacer(Modifier.height(14.dp))
            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                label = "heroStatus",
            ) { s ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (s) {
                            VpnState.Disconnected -> tr("Отключено", "Disconnected")
                            VpnState.Connecting -> tr("Подключение…", "Connecting…")
                            VpnState.Connected -> tr("Туннель активен", "Tunnel active")
                            VpnState.Error -> tr("Сбой подключения", "Connection error")
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (s == VpnState.Error) tokens.signalBad else cs.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when (s) {
                            VpnState.Disconnected -> if (profile == null) tr("Добавь сервер во вкладке «Серверы»", "Add a node in Servers tab") else tr("Нажми для запуска защищённого канала", "Tap to start encrypted tunnel")
                            VpnState.Connecting -> tr("Установка зашифрованного канала", "Establishing encrypted channel")
                            VpnState.Connected -> buildString {
                                append("DNS ${settings.remoteDns} · MTU ${settings.tunMtu}")
                                if (settings.allowLanProxy) append(" · LAN :${XrayConfigBuilder.LOCAL_SOCKS_PORT}/:${XrayConfigBuilder.LOCAL_HTTP_PORT}")
                            }
                            VpnState.Error -> tr("Проверь профиль или журнал событий", "Check profile or event log")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            AnimatedVisibility(visible = state == VpnState.Connected && since != null) {
                val sec = (((now - (since ?: now)) / 1000).coerceAtLeast(0))
                Text(
                    String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60),
                    modifier = Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.headlineSmall.merge(TelemetryMono),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp,
                    color = cs.primary,
                )
            }

            AnimatedVisibility(visible = error != null && state == VpnState.Error) {
                Text(
                    error.orEmpty(),
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(tokens.signalBadContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.onSignalBadContainer,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // ---------- Быстрые действия прибора (2x2 сетка без обрезки подписей) ----------
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickToolButton(
                    icon = HollowIcons.Target,
                    label = tr("Лучший узел", "Best node"),
                    onClick = { vm.pickBest() },
                    modifier = Modifier.weight(1f),
                )
                QuickToolButton(
                    icon = HollowIcons.Globe,
                    label = tr("Внешний IP", "Exit IP"),
                    active = exitIp is ExitIpState.Ok,
                    onClick = { vm.checkExitIp() },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickToolButton(
                    icon = HollowIcons.Gauge,
                    label = tr("Тест скорости", "Speed test"),
                    active = speedTest is SpeedTestState.Done || speedTest is SpeedTestState.Running,
                    onClick = { vm.runSpeedTest() },
                    modifier = Modifier.weight(1f),
                )
                QuickToolButton(
                    icon = HollowIcons.Log,
                    label = tr("Журнал", "Log"),
                    onClick = { showDiag = true },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // ---------- Результат реальной проверки внешнего IP ----------
        AnimatedVisibility(visible = exitIp !is ExitIpState.Idle) {
            ExitIpPanel(exitIp, onRetry = { vm.checkExitIp() })
        }

        // ---------- Результат реального теста скорости ----------
        AnimatedVisibility(visible = speedTest !is SpeedTestState.Idle) {
            SpeedTestPanel(speedTest, onRetry = { vm.runSpeedTest() })
        }

        // ---------- Активный сервер ----------
        val isEn = LocalIsEnglish.current
        val current = profile
        val activeSub = remember(current, subs) {
            current?.let { p -> subs.firstOrNull { p.id in it.profileIds && it.hasQuotaInfo } }
        }
        val (activeBadge, activeCleanName) = remember(current?.name, isEn) {
            if (current != null) splitProfileBadge(current.name) else null to if (isEn) "No node selected" else "Узел не выбран"
        }
        Row(
            Modifier
                .fillMaxWidth()
                .panel(shape = MaterialTheme.shapes.large, container = cs.surfaceContainer)
                .clickable(onClick = onOpenProfiles)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(cs.surfaceContainerHigh)
                    .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                if (activeBadge != null) {
                    Text(activeBadge, fontSize = 20.sp)
                } else {
                    Icon(
                        if (current != null) protocolIcon(current) else HollowIcons.Nodes,
                        null,
                        tint = if (current != null) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Активный узел", "Active node"), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Text(
                    activeCleanName,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (current != null) {
                    Text(
                        "${current.protocolLabel} · ${profileEndpoint(current)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (activeSub != null) {
                        val quota = activeSub.formatQuotaSummary(isEn)
                        if (quota.isNotBlank()) {
                            Text(
                                quota,
                                style = MaterialTheme.typography.labelSmall.merge(TelemetryMono),
                                color = cs.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (current != null) {
                PingChip(pings[current.id], onClick = { vm.pingProfile(current) })
                Spacer(Modifier.width(6.dp))
            }
            Icon(HollowIcons.ChevronRight, "Выбрать сервер", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }

        // ---------- Реальная задержка через туннель (Xray) ----------
        AnimatedVisibility(visible = tunnelPing != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .panel(shape = MaterialTheme.shapes.medium, container = cs.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(HollowIcons.Pulse, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Задержка через туннель", "Tunnel latency"), style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                    Text(tr("Реальный HTTPS-запрос через сервер", "Real HTTPS request via active node"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                PingChip(tunnelPing)
            }
        }

        // ---------- Телеметрия скорости (асимметричный блок) ----------
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TelemetryCounter(
                label = tr("Входящий", "Download"),
                speed = downSpeed,
                total = traffic.first,
                icon = HollowIcons.ArrowDown,
                accent = cs.primary,
                modifier = Modifier.weight(1f),
            )
            TelemetryCounter(
                label = tr("Исходящий", "Upload"),
                speed = upSpeed,
                total = traffic.second,
                icon = HollowIcons.ArrowUp,
                accent = cs.secondary,
                modifier = Modifier.weight(1f),
            )
        }

        // ---------- Осциллограмма трафика за 60 секунд ----------
        AnimatedVisibility(visible = state == VpnState.Connected) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .panel(shape = MaterialTheme.shapes.large, container = cs.surfaceContainer)
                    .padding(14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("График за 60 сек", "60s throughput"), style = MaterialTheme.typography.titleSmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                    val peak = maxOf(downHistory.maxOrNull() ?: 0f, upHistory.maxOrNull() ?: 0f)
                    val unitPerSec = if (isEn) "/s" else "/с"
                    Text(
                        "${tr("пик", "peak")} ${fmtBytes(peak.toLong(), isEn)}$unitPerSec",
                        style = MaterialTheme.typography.labelMedium.merge(TelemetryMono),
                        color = cs.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                SpeedGraph(downHistory, upHistory, Modifier.fillMaxWidth().height(104.dp))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(cs.primary, tr("входящий", "download"))
                    LegendDot(cs.secondary, tr("исходящий", "upload"))
                }
            }
        }
    }

    if (showDiag) {
        DiagnosticsSheet(vm = vm, onDismiss = { showDiag = false })
    }
}

@Composable
private fun StatusIndicator(state: VpnState) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val dot by animateColorAsState(
        when (state) {
            VpnState.Connected -> tokens.signalOk
            VpnState.Connecting -> cs.primary
            VpnState.Error -> tokens.signalBad
            VpnState.Disconnected -> cs.outline
        },
        label = "statusDot",
    )
    Row(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .background(cs.surfaceContainerHigh)
            .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(7.dp))
        Text(
            when (state) {
                VpnState.Connected -> tr("онлайн", "online")
                VpnState.Connecting -> tr("соединение", "connecting")
                VpnState.Error -> tr("ошибка", "error")
                VpnState.Disconnected -> tr("офлайн", "offline")
            },
            style = MaterialTheme.typography.labelMedium.merge(TelemetryMono),
            color = cs.onSurface,
        )
    }
}

/**
 * Тактильный приборный диск подключения в мотиве «Полый портал».
 * 24 калибровочных деления по окружности, вращающаяся дуга при подключении и центральное ядро.
 */
@Composable
private fun PortalConnectDial(
    state: VpnState,
    enabled: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val connected = state == VpnState.Connected
    val connecting = state == VpnState.Connecting
    val isError = state == VpnState.Error

    val sweepAngle = if (connecting && !reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "dial")
        val a by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
            label = "sweep",
        )
        a
    } else {
        0f
    }

    val coreScale by animateFloatAsState(
        if (connected) 1.03f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "coreScale",
    )
    val ringColor by animateColorAsState(
        when (state) {
            VpnState.Connected -> cs.primary
            VpnState.Connecting -> cs.primary
            VpnState.Error -> tokens.signalBad
            VpnState.Disconnected -> cs.onSurface.copy(alpha = 0.72f)
        },
        tween(320),
        label = "ringColor",
    )
    val coreBg by animateColorAsState(
        when (state) {
            VpnState.Connected -> cs.primary
            VpnState.Connecting -> cs.primaryContainer
            VpnState.Error -> tokens.signalBadContainer
            VpnState.Disconnected -> cs.surfaceContainerHigh
        },
        tween(320),
        label = "coreBg",
    )
    val coreDot by animateColorAsState(
        when (state) {
            VpnState.Connected -> cs.onPrimary
            VpnState.Connecting -> cs.primary
            VpnState.Error -> tokens.signalBad
            VpnState.Disconnected -> cs.primary
        },
        tween(320),
        label = "coreDot",
    )

    val desc = if (connected) "Отключить VPN" else "Подключить VPN"

    Box(
        Modifier
            .size(216.dp)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.46f
            val tickInner = r - 7.dp.toPx()
            val tickOuter = r
            val tickCount = 24
            for (i in 0 until tickCount) {
                val deg = i * (360f / tickCount) - 90f
                val rad = deg * (PI / 180.0)
                val major = i % 6 == 0
                val inner = if (major) tickInner - 3.dp.toPx() else tickInner
                val color = when {
                    connected -> cs.primary.copy(alpha = if (major) 0.85f else 0.35f)
                    isError -> tokens.signalBad.copy(alpha = if (major) 0.7f else 0.25f)
                    else -> tokens.hairlineStrong.copy(alpha = if (major) 0.9f else 0.45f)
                }
                drawLine(
                    color = color,
                    start = Offset(center.x + (inner * cos(rad)).toFloat(), center.y + (inner * sin(rad)).toFloat()),
                    end = Offset(center.x + (tickOuter * cos(rad)).toFloat(), center.y + (tickOuter * sin(rad)).toFloat()),
                    strokeWidth = if (major) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Вращающаяся дуга состояния при подключении
            val arcR = r - 15.dp.toPx()
            val topLeft = Offset(center.x - arcR, center.y - arcR)
            val arcSize = Size(arcR * 2f, arcR * 2f)
            if (connecting) {
                drawArc(
                    color = cs.primary,
                    startAngle = sweepAngle - 90f,
                    sweepAngle = 96f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            } else if (connected) {
                drawArc(
                    color = cs.primary.copy(alpha = 0.28f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        // Тактильная кнопка портала в центре
        Box(
            Modifier
                .size(134.dp)
                .graphicsLayer {
                    scaleX = coreScale
                    scaleY = coreScale
                }
                .clip(CircleShape)
                .background(coreBg)
                .border(BorderStroke(1.5.dp, if (connected) cs.primary else tokens.hairlineStrong), CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(64.dp)) {
                val arcColor = if (connected) cs.onPrimary else ringColor
                val s = size.minDimension / 108f
                // Верхняя-левая грань Hollow Prism
                val arm1 = Path().apply {
                    moveTo(54f * s, 20f * s)
                    lineTo(79f * s, 45f * s)
                    lineTo(68f * s, 45f * s)
                    lineTo(54f * s, 31f * s)
                    lineTo(31f * s, 54f * s)
                    lineTo(45f * s, 68f * s)
                    lineTo(45f * s, 79f * s)
                    lineTo(20f * s, 54f * s)
                    close()
                }
                // Нижняя-правая грань Hollow Prism
                val arm2 = Path().apply {
                    moveTo(54f * s, 88f * s)
                    lineTo(29f * s, 63f * s)
                    lineTo(40f * s, 63f * s)
                    lineTo(54f * s, 77f * s)
                    lineTo(77f * s, 54f * s)
                    lineTo(63f * s, 40f * s)
                    lineTo(63f * s, 29f * s)
                    lineTo(88f * s, 54f * s)
                    close()
                }
                // Внутренний ромб-ядро призмы
                val core = Path().apply {
                    moveTo(54f * s, 41f * s)
                    lineTo(67f * s, 54f * s)
                    lineTo(54f * s, 67f * s)
                    lineTo(41f * s, 54f * s)
                    close()
                }
                drawPath(arm1, arcColor)
                drawPath(arm2, arcColor)
                drawPath(core, coreDot)
            }
        }
    }
}

/** Альтернативный тактильный горизонтальный тумблер подключения (режим Breaker). */
@Composable
private fun BreakerConnectSwitch(
    state: VpnState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val active = state == VpnState.Connected || state == VpnState.Connecting
    val trackBg by animateColorAsState(
        when (state) {
            VpnState.Connected -> cs.primaryContainer.copy(alpha = if (tokens.isDark) 0.55f else 0.75f)
            VpnState.Connecting -> cs.surfaceContainerHigh
            VpnState.Error -> tokens.signalBadContainer
            VpnState.Disconnected -> cs.surfaceContainerLow
        },
        tween(260),
        label = "breakerBg",
    )
    val knobBg by animateColorAsState(
        when (state) {
            VpnState.Connected -> cs.primary
            VpnState.Connecting -> cs.primary.copy(alpha = 0.85f)
            VpnState.Error -> tokens.signalBad
            VpnState.Disconnected -> cs.surfaceContainerHighest
        },
        tween(260),
        label = "breakerKnob",
    )
    val knobFg = if (active || state == VpnState.Error) cs.onPrimary else cs.onSurface
    val knobBorder = if (active) cs.primary else tokens.hairlineStrong
    val desc = if (state == VpnState.Connected) "Отключить VPN" else "Подключить VPN"

    Row(
        Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(MaterialTheme.shapes.large)
            .background(trackBg)
            .border(BorderStroke(1.5.dp, if (active) cs.primary else tokens.hairlineStrong), MaterialTheme.shapes.large)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(6.dp)
            .semantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Когда отключено: физический ползунок стоит СЛЕВА (ВЫКЛ), справа подсказка «ВКЛЮЧИТЬ».
        // Когда подключено: ползунок перещёлкивается ВПРАВО (ВКЛ), слева подсказка «ОТКЛЮЧИТЬ».
        if (active) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    tr("ОТКЛЮЧИТЬ", "DISCONNECT"),
                    style = MaterialTheme.typography.labelLarge.merge(TelemetryMono),
                    color = cs.onSurfaceVariant,
                )
            }
        }
        Box(
            Modifier
                .weight(1f)
                .height(60.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(knobBg)
                .border(BorderStroke(1.dp, knobBorder), MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            if (state == VpnState.Connecting) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = knobFg)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state == VpnState.Connected) tokens.signalOk else if (state == VpnState.Error) cs.onPrimary else cs.outline)
                    )
                    Text(
                        when (state) {
                            VpnState.Connected -> tr("ВКЛ", "ON")
                            VpnState.Error -> tr("ОШИБКА", "ERR")
                            else -> tr("ВЫКЛ", "OFF")
                        },
                        style = MaterialTheme.typography.titleMedium.merge(TelemetryMono),
                        color = knobFg,
                    )
                }
            }
        }
        if (!active) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    tr("ВКЛЮЧИТЬ", "CONNECT"),
                    style = MaterialTheme.typography.labelLarge.merge(TelemetryMono),
                    color = cs.primary,
                )
            }
        }
    }
}

/** 3-й стиль модуля подключения: приборная полоса «Осциллограф / Радар» с клавишей запуска. */
@Composable
private fun RadarConnectModule(
    state: VpnState,
    enabled: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val connected = state == VpnState.Connected
    val connecting = state == VpnState.Connecting
    val phase = if ((connecting || connected) && !reduceMotion) {
        val inf = rememberInfiniteTransition(label = "radar")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(if (connecting) 1100 else 2800, easing = LinearEasing)),
            label = "radarPhase",
        )
        p
    } else 0f

    Row(
        Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(MaterialTheme.shapes.large)
            .background(cs.surfaceContainerLow)
            .border(BorderStroke(1.2.dp, if (connected) cs.primary else tokens.hairlineStrong), MaterialTheme.shapes.large)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Живая осциллограмма состояния слева
        Canvas(Modifier.weight(1f).height(54.dp)) {
            val midY = size.height / 2f
            drawLine(tokens.hairline, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.dp.toPx())
            val waveColor = when (state) {
                VpnState.Connected -> tokens.signalOk
                VpnState.Connecting -> cs.primary
                VpnState.Error -> tokens.signalBad
                VpnState.Disconnected -> cs.outline
            }
            val path = Path()
            val steps = 40
            val amp = when {
                connecting -> size.height * 0.36f
                connected -> size.height * 0.22f
                else -> 2.dp.toPx()
            }
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = t * size.width
                val env = sin(t * PI).toFloat()
                val y = midY + sin((t * 4.0 + phase * 2.0) * PI).toFloat() * amp * env
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, waveColor, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        // Тактильная клавиша запуска справа
        Box(
            Modifier
                .height(64.dp)
                .width(126.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(if (connected || connecting) cs.primary else cs.surfaceContainerHighest)
                .border(BorderStroke(1.dp, if (connected) cs.primary else tokens.hairlineStrong), MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            if (connecting) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = cs.onPrimary)
            } else {
                Text(
                    if (connected) tr("СТОП", "STOP") else tr("ПУСК", "START"),
                    style = MaterialTheme.typography.titleMedium.merge(TelemetryMono),
                    color = if (connected) cs.onPrimary else cs.onSurface,
                )
            }
        }
    }
}

@Composable
private fun QuickToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val bg = if (active) cs.primaryContainer else cs.surfaceContainer
    val fg = if (active) cs.onPrimaryContainer else cs.onSurface
    val border = if (active) cs.primary.copy(alpha = 0.5f) else tokens.hairline

    Row(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(bg)
            .border(BorderStroke(1.dp, border), MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (active) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExitIpPanel(state: ExitIpState, onRetry: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .panel(shape = MaterialTheme.shapes.medium, container = cs.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (state) {
            ExitIpState.Loading -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.primary)
                Spacer(Modifier.width(10.dp))
                Text("Определяем выходной IP…", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            is ExitIpState.Ok -> {
                Box(Modifier.size(8.dp).clip(CircleShape).background(tokens.signalOk))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        state.ip,
                        style = MaterialTheme.typography.titleSmall.merge(TelemetryMono),
                        color = cs.onSurface,
                    )
                    val geo = listOf(state.country, state.city, state.isp).filter { it.isNotBlank() }.joinToString(" · ")
                    if (geo.isNotBlank()) {
                        Text(geo, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            is ExitIpState.Failed -> {
                Icon(HollowIcons.Alert, null, tint = tokens.signalBad, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(state.reason, style = MaterialTheme.typography.bodySmall, color = tokens.signalBad, modifier = Modifier.weight(1f))
                Text(
                    "Повтор",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    modifier = Modifier.clickable(onClick = onRetry).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            ExitIpState.Idle -> Unit
        }
    }
}

@Composable
private fun SpeedTestPanel(state: SpeedTestState, onRetry: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .panel(shape = MaterialTheme.shapes.medium, container = cs.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (state) {
            is SpeedTestState.Running -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Измеряем скорость загрузки…", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                    if (state.bytes > 0L) {
                        Text(
                            String.format(Locale.US, "%.1f Мбит/с · %s", state.mbps, fmtBytes(state.bytes)),
                            style = MaterialTheme.typography.bodySmall.merge(TelemetryMono),
                            color = cs.primary,
                        )
                    }
                }
            }
            is SpeedTestState.Done -> {
                Icon(HollowIcons.Gauge, null, tint = tokens.signalOk, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        String.format(Locale.US, "%.1f Мбит/с", state.mbps),
                        style = MaterialTheme.typography.titleSmall.merge(TelemetryMono),
                        color = cs.onSurface,
                    )
                    Text(
                        "Загружено ${fmtBytes(state.bytes)} за ${String.format(Locale.US, "%.1f", state.durationMs / 1000.0)} с",
                        style = MaterialTheme.typography.bodySmall.merge(TelemetryMono),
                        color = cs.onSurfaceVariant,
                    )
                }
                Text(
                    "Ещё раз",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    modifier = Modifier.clickable(onClick = onRetry).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            is SpeedTestState.Failed -> {
                Icon(HollowIcons.Alert, null, tint = tokens.signalBad, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(state.reason, style = MaterialTheme.typography.bodySmall, color = tokens.signalBad, modifier = Modifier.weight(1f))
                Text(
                    "Повтор",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    modifier = Modifier.clickable(onClick = onRetry).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            SpeedTestState.Idle -> Unit
        }
    }
}

@Composable
private fun TelemetryCounter(
    label: String,
    speed: Float,
    total: Long,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isEn = LocalIsEnglish.current
    Column(
        modifier
            .panel(shape = MaterialTheme.shapes.large, container = cs.surfaceContainer)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${fmtBytes(speed.toLong(), isEn)}${if (isEn) "/s" else "/с"}",
            style = MaterialTheme.typography.titleLarge.merge(TelemetryMono),
            color = cs.onSurface,
            maxLines = 1,
        )
        Text(
            "${tr("всего", "total")} ${fmtBytes(total, isEn)}",
            style = MaterialTheme.typography.labelSmall.merge(TelemetryMono),
            color = cs.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SpeedGraph(down: List<Float>, up: List<Float>, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val c1 = cs.primary
    val c2 = cs.secondary
    val grid = tokens.hairline
    Canvas(modifier) {
        val maxV = maxOf(1f, down.maxOrNull() ?: 0f, up.maxOrNull() ?: 0f) * 1.15f
        for (i in 1..3) {
            val y = size.height * i / 4f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        drawSeries(down, maxV, c1)
        drawSeries(up, maxV, c2)
    }
}

private fun DrawScope.drawSeries(values: List<Float>, maxV: Float, color: Color) {
    if (values.size < 2) return
    val step = size.width / 59f
    val startX = size.width - step * (values.size - 1)
    val line = Path()
    val fill = Path()
    values.forEachIndexed { i, v ->
        val x = startX + step * i
        val y = size.height - (v / maxV) * size.height
        if (i == 0) {
            line.moveTo(x, y)
            fill.moveTo(x, size.height)
            fill.lineTo(x, y)
        } else {
            line.lineTo(x, y)
            fill.lineTo(x, y)
        }
    }
    fill.lineTo(size.width, size.height)
    fill.close()
    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent)))
    drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
