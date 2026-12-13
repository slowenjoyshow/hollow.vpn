package hollow.rukiawaabw

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import hollow.rukiawaabw.model.ThemeMode
import hollow.rukiawaabw.ui.LocalIsEnglish
import hollow.rukiawaabw.ui.MainViewModel
import hollow.rukiawaabw.ui.icons.HollowIcons
import hollow.rukiawaabw.ui.resolveIsEnglish
import hollow.rukiawaabw.ui.tr
import hollow.rukiawaabw.ui.screens.HomeScreen
import hollow.rukiawaabw.ui.screens.ProfilesScreen
import hollow.rukiawaabw.ui.screens.SettingsScreen
import hollow.rukiawaabw.ui.theme.AppBackground
import hollow.rukiawaabw.ui.theme.HollowTheme
import hollow.rukiawaabw.ui.theme.LocalAppSettings
import hollow.rukiawaabw.ui.theme.LocalHollowTokens
import hollow.rukiawaabw.vpn.AppVpnService
import hollow.rukiawaabw.vpn.VpnState
import hollow.rukiawaabw.vpn.VpnStatus

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val pendingIntent = mutableStateOf<IncomingImport?>(null)

    private data class IncomingImport(
        val preview: String,
        val text: String? = null,
        val uri: Uri? = null,
    )

    companion object {
        const val EXTRA_CONNECT = "hollow.rukiawaabw.CONNECT"
    }

    override fun onStart() {
        super.onStart()
        VpnStatus.uiVisible.value = true
    }

    override fun onStop() {
        VpnStatus.uiVisible.value = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncoming(intent)?.let { pendingIntent.value = it }
    }

    private fun extractIncoming(intent: Intent?): IncomingImport? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> {
                val data = intent.data ?: return null
                val scheme = data.scheme?.lowercase() ?: return null
                if (scheme in setOf("vless", "vmess", "trojan", "ss", "socks5", "vpn")) {
                    val raw = data.toString()
                    IncomingImport(preview = raw.take(120), text = raw)
                } else if (scheme == "content" || scheme == "file") {
                    val label = data.lastPathSegment ?: data.toString()
                    IncomingImport(preview = "Файл: $label", uri = data)
                } else null
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                if (!text.isNullOrEmpty()) {
                    IncomingImport(preview = text.take(120), text = text)
                } else {
                    @Suppress("DEPRECATION")
                    val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: return null
                    IncomingImport(preview = "Файл: ${stream.lastPathSegment ?: stream}", uri = stream)
                }
            }
            else -> null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractIncoming(intent)?.let { pendingIntent.value = it }
        enableEdgeToEdge()
        setContent {
            val settings by vm.settings.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.System -> systemDark
                ThemeMode.Dark -> true
                ThemeMode.Light -> false
            }
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            HollowTheme(settings) {
                var tab by remember { mutableIntStateOf(0) }
                val state by VpnStatus.state.collectAsState()
                val haptic = LocalHapticFeedback.current
                val snackbar = remember { SnackbarHostState() }
                val notice by vm.notice.collectAsState()

                LaunchedEffect(notice) {
                    notice?.let {
                        snackbar.showSnackbar(it)
                        vm.clearNotice()
                    }
                }
                BackHandler(enabled = tab != 0) { tab = 0 }

                val vpnPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                    if (it.resultCode == Activity.RESULT_OK) AppVpnService.start(this)
                }
                val startVpn: () -> Unit = {
                    val i: Intent? = VpnService.prepare(this)
                    if (i != null) vpnPermission.launch(i) else AppVpnService.start(this)
                }
                var pendingConnectAfterNotif by remember { mutableStateOf(false) }
                var askStatusNotif by remember { mutableStateOf(false) }
                val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    if (pendingConnectAfterNotif) {
                        pendingConnectAfterNotif = false
                        startVpn()
                    }
                }
                LaunchedEffect(Unit) {
                    if (intent?.getBooleanExtra(EXTRA_CONNECT, false) == true &&
                        state == VpnState.Disconnected
                    ) {
                        startVpn()
                    }
                }

                val onToggle: () -> Unit = {
                    if (state == VpnState.Connected || state == VpnState.Connecting) {
                        AppVpnService.stop(this)
                    } else if (!settings.notifPrompted) {
                        askStatusNotif = true
                    } else {
                        startVpn()
                    }
                }

                val isEn = resolveIsEnglish(settings.appLanguage)
                val navItems = remember(isEn) {
                    listOf(
                        (if (isEn) "Tunnel" else "Туннель") to HollowIcons.Portal,
                        (if (isEn) "Servers" else "Серверы") to HollowIcons.Nodes,
                        (if (isEn) "Settings" else "Настройки") to HollowIcons.Sliders,
                    )
                }

                CompositionLocalProvider(
                    LocalAppSettings provides settings,
                    LocalIsEnglish provides isEn,
                ) {
                    AppBackground {
                        Scaffold(
                            containerColor = Color.Transparent,
                            snackbarHost = { SnackbarHost(snackbar) },
                            bottomBar = {
                                InstrumentBottomBar(
                                    items = navItems,
                                    selected = tab,
                                    onSelect = { index ->
                                        if (tab != index && settings.haptics) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        tab = index
                                    },
                                )
                            },
                        ) { pad ->
                            AnimatedContent(
                                targetState = tab,
                                modifier = Modifier.fillMaxSize().padding(pad),
                                transitionSpec = {
                                    if (settings.reduceMotion) {
                                        fadeIn(tween(120)) togetherWith fadeOut(tween(100))
                                    } else {
                                        val forward = targetState > initialState
                                        val slide = if (forward) 1 else -1
                                        (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { slide * it / 12 }) togetherWith
                                            (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -slide * it / 12 })
                                    }
                                },
                                label = "screen",
                            ) { screen ->
                                when (screen) {
                                    0 -> HomeScreen(vm, onToggle, onOpenProfiles = { tab = 1 })
                                    1 -> ProfilesScreen(vm)
                                    else -> SettingsScreen(vm)
                                }
                            }
                        }

                        if (askStatusNotif) {
                            AlertDialog(
                                onDismissRequest = { askStatusNotif = false },
                                title = { Text(tr("Уведомление о статусе VPN", "VPN status notification")) },
                                text = {
                                    Text(
                                        tr(
                                            "Показывать постоянное уведомление в шторке с активным сервером, таймером и кнопкой отключения? Без фоновых перерисовок. Настройку можно изменить позже.",
                                            "Show a persistent status notification with active server, timer, and disconnect button? Zero background redraws. You can change this later in Settings.",
                                        )
                                    )
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            askStatusNotif = false
                                            vm.updateSettings { it.copy(notifPrompted = true, statusNotification = true) }
                                            if (Build.VERSION.SDK_INT >= 33) {
                                                pendingConnectAfterNotif = true
                                                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                startVpn()
                                            }
                                        },
                                    ) { Text(tr("Да, показывать", "Yes, show")) }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = {
                                            askStatusNotif = false
                                            vm.updateSettings { it.copy(notifPrompted = true, statusNotification = false) }
                                            startVpn()
                                        },
                                    ) { Text(tr("Не показывать", "Do not show")) }
                                },
                            )
                        }

                        pendingIntent.value?.let { incoming ->
                            AlertDialog(
                                onDismissRequest = { pendingIntent.value = null },
                                title = { Text(tr("Импортировать профиль?", "Import profile?")) },
                                text = { Text(incoming.preview, maxLines = 4) },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            pendingIntent.value = null
                                            tab = 1
                                            if (incoming.text != null) vm.importText(incoming.text)
                                            else if (incoming.uri != null) vm.importUri(incoming.uri)
                                        },
                                    ) { Text(tr("Импортировать", "Import")) }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pendingIntent.value = null }) { Text(tr("Отмена", "Cancel")) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstrumentBottomBar(
    items: List<Pair<String, ImageVector>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(cs.surfaceContainerLow)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, (label, icon) ->
                val isSelected = idx == selected
                val fg by animateColorAsState(
                    if (isSelected) cs.onSurface else cs.onSurfaceVariant,
                    tween(180),
                    label = "navFg",
                )
                val iconTint by animateColorAsState(
                    if (isSelected) cs.primary else cs.onSurfaceVariant,
                    tween(180),
                    label = "navIcon",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.Tab, onClick = { onSelect(idx) })
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .width(if (isSelected) 24.dp else 0.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(cs.primary),
                    )
                    Spacer(Modifier.height(5.dp))
                    Icon(icon, label, tint = iconTint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
                }
            }
        }
    }
}
