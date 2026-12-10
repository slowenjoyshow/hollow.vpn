package app.glassvpn

import android.Manifest
import android.app.Activity
import android.content.Intent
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.glassvpn.model.ThemeMode
import app.glassvpn.ui.MainViewModel
import app.glassvpn.ui.icons.HollowIcons
import app.glassvpn.ui.screens.HomeScreen
import app.glassvpn.ui.screens.ProfilesScreen
import app.glassvpn.ui.screens.SettingsScreen
import app.glassvpn.ui.theme.AppBackground
import app.glassvpn.ui.theme.HollowTheme
import app.glassvpn.ui.theme.LocalAppSettings
import app.glassvpn.ui.theme.LocalHollowTokens
import app.glassvpn.vpn.AppVpnService
import app.glassvpn.vpn.VpnState
import app.glassvpn.vpn.VpnStatus

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    companion object {
        const val EXTRA_CONNECT = "app.glassvpn.CONNECT"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    if (intent?.getBooleanExtra(EXTRA_CONNECT, false) == true &&
                        state == VpnState.Disconnected
                    ) {
                        val i: Intent? = VpnService.prepare(this@MainActivity)
                        if (i != null) vpnPermission.launch(i) else AppVpnService.start(this@MainActivity)
                    }
                }

                val onToggle: () -> Unit = {
                    if (state == VpnState.Connected || state == VpnState.Connecting) AppVpnService.stop(this)
                    else {
                        val i: Intent? = VpnService.prepare(this)
                        if (i != null) vpnPermission.launch(i) else AppVpnService.start(this)
                    }
                }

                val navItems = remember {
                    listOf(
                        "Туннель" to HollowIcons.Portal,
                        "Серверы" to HollowIcons.Nodes,
                        "Настройки" to HollowIcons.Sliders,
                    )
                }

                CompositionLocalProvider(LocalAppSettings provides settings) {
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
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, (label, icon) ->
                val isSelected = idx == selected
                val fg by animateColorAsState(
                    if (isSelected) cs.primary else cs.onSurfaceVariant,
                    tween(180),
                    label = "navFg",
                )
                val bg by animateColorAsState(
                    if (isSelected) cs.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                    tween(180),
                    label = "navBg",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(bg)
                        .clickable(role = Role.Tab, onClick = { onSelect(idx) })
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .width(if (isSelected) 20.dp else 0.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(cs.primary),
                    )
                    Spacer(Modifier.height(4.dp))
                    Icon(icon, label, tint = fg, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
                }
            }
        }
    }
}
