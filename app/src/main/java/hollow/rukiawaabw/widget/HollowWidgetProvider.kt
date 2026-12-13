package hollow.rukiawaabw.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.VpnService
import android.view.View
import android.widget.RemoteViews
import hollow.rukiawaabw.MainActivity
import hollow.rukiawaabw.R
import hollow.rukiawaabw.model.ProfileStore
import hollow.rukiawaabw.model.SettingsStore
import hollow.rukiawaabw.model.WidgetTheme
import hollow.rukiawaabw.ui.resolveIsEnglish
import hollow.rukiawaabw.ui.trSync
import hollow.rukiawaabw.vpn.AppVpnService
import hollow.rukiawaabw.vpn.VpnState
import hollow.rukiawaabw.vpn.VpnStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Базовый провайдер виджетов hollow.vpn (4x1, 1x1 Mini, 4x2 Deck) с 4 темами и мгновенной синхронизацией. */
open class HollowWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refreshAllSync(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE -> {
                val cur = VpnStatus.state.value
                if (cur == VpnState.Connected || cur == VpnState.Connecting) {
                    AppVpnService.stop(context)
                } else {
                    val prepare = VpnService.prepare(context)
                    if (prepare == null) {
                        AppVpnService.start(context)
                    } else {
                        val open = Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            .putExtra(MainActivity.EXTRA_CONNECT, true)
                        context.startActivity(open)
                    }
                }
            }
            ACTION_NEXT -> {
                AppVpnService.nextNode(context)
            }
        }
    }

    companion object {
        private const val ACTION_TOGGLE = "hollow.rukiawaabw.widget.TOGGLE"
        private const val ACTION_NEXT = "hollow.rukiawaabw.widget.NEXT"

        fun refreshAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                refreshAllSync(context.applicationContext)
            }
        }

        suspend fun refreshAllSync(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val stdIds = mgr.getAppWidgetIds(ComponentName(context, HollowWidgetProvider::class.java))
            val miniIds = mgr.getAppWidgetIds(ComponentName(context, HollowMiniWidgetProvider::class.java))
            val deckIds = mgr.getAppWidgetIds(ComponentName(context, HollowDeckWidgetProvider::class.java))
            if (stdIds.isEmpty() && miniIds.isEmpty() && deckIds.isEmpty()) return

            val state = VpnStatus.state.value
            val pingMs = VpnStatus.tunnelPingMs.value
            val store = ProfileStore(context.applicationContext)
            val settings = runCatching { SettingsStore(context.applicationContext).settings.first() }.getOrNull()
            val wTheme = settings?.widgetTheme ?: WidgetTheme.Obsidian
            val isEn = settings?.let { resolveIsEnglish(it.appLanguage) } ?: false

            val profiles = runCatching { store.profiles.first() }.getOrDefault(emptyList())
            val selectedId = runCatching { store.selectedId.first() }.getOrNull()
            val subs = runCatching { store.subscriptions.first() }.getOrDefault(emptyList())
            val active = profiles.firstOrNull { it.id == selectedId }
            val activeSub = active?.let { p -> subs.firstOrNull { p.id in it.profileIds && it.hasQuotaInfo } }

            if (stdIds.isNotEmpty()) {
                val v = buildStandard(context, state, pingMs, active?.name, activeSub?.formatQuotaSummary(isEn).orEmpty(), wTheme, isEn)
                stdIds.forEach { mgr.updateAppWidget(it, v) }
            }
            if (miniIds.isNotEmpty()) {
                val v = buildMini(context, state, wTheme, isEn)
                miniIds.forEach { mgr.updateAppWidget(it, v) }
            }
            if (deckIds.isNotEmpty()) {
                val v = buildDeck(context, state, pingMs, active?.name, activeSub?.formatQuotaSummary(isEn).orEmpty(), activeSub?.usageFraction, wTheme, isEn)
                deckIds.forEach { mgr.updateAppWidget(it, v) }
            }
        }

        private data class WidgetColors(
            val bgRes: Int,
            val idleBtnRes: Int,
            val textPrimary: Int,
            val textMuted: Int,
            val statusOffline: Int,
        )

        private fun colorsFor(t: WidgetTheme): WidgetColors = when (t) {
            WidgetTheme.Light -> WidgetColors(
                bgRes = R.drawable.widget_bg_light,
                idleBtnRes = R.drawable.widget_btn_idle_light,
                textPrimary = Color.parseColor("#FF141417"),
                textMuted = Color.parseColor("#FF585864"),
                statusOffline = Color.parseColor("#FF585864"),
            )
            WidgetTheme.Transparent -> WidgetColors(
                bgRes = R.drawable.widget_bg_transparent,
                idleBtnRes = R.drawable.widget_btn_idle,
                textPrimary = Color.parseColor("#FFF4F4F7"),
                textMuted = Color.parseColor("#FFB5B5C2"),
                statusOffline = Color.parseColor("#FFB5B5C2"),
            )
            WidgetTheme.Crimson -> WidgetColors(
                bgRes = R.drawable.widget_bg_crimson,
                idleBtnRes = R.drawable.widget_btn_idle,
                textPrimary = Color.parseColor("#FFF6ECEE"),
                textMuted = Color.parseColor("#FFC8A5AE"),
                statusOffline = Color.parseColor("#FFC8A5AE"),
            )
            WidgetTheme.Obsidian -> WidgetColors(
                bgRes = R.drawable.widget_bg,
                idleBtnRes = R.drawable.widget_btn_idle,
                textPrimary = Color.parseColor("#FFF2F2F5"),
                textMuted = Color.parseColor("#FF8E8E9E"),
                statusOffline = Color.parseColor("#FFA6A6B3"),
            )
        }

        private fun statusStyle(state: VpnState, isEn: Boolean, offlineColor: Int): Pair<String, Int> = when (state) {
            VpnState.Connected -> trSync(isEn, "ОНЛАЙН", "ONLINE") to Color.parseColor("#FF2DD48F")
            VpnState.Connecting -> trSync(isEn, "СОЕДИНЕНИЕ…", "CONNECTING…") to Color.parseColor("#FFF23D57")
            VpnState.Error -> trSync(isEn, "ОШИБКА", "ERROR") to Color.parseColor("#FFFF6B7A")
            VpnState.Disconnected -> trSync(isEn, "ОФЛАЙН", "OFFLINE") to offlineColor
        }

        private fun pendingToggle(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 10,
            Intent(context, HollowWidgetProvider::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun pendingNext(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 12,
            Intent(context, HollowWidgetProvider::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun pendingOpen(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 11,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun buildStandard(
            context: Context,
            state: VpnState,
            pingMs: Int?,
            serverName: String?,
            quotaText: String,
            theme: WidgetTheme,
            isEn: Boolean,
        ): RemoteViews {
            val c = colorsFor(theme)
            val (label, statusColor) = statusStyle(state, isEn, c.statusOffline)
            val views = RemoteViews(context.packageName, R.layout.widget_hollow)
            views.setInt(R.id.widget_root, "setBackgroundResource", c.bgRes)
            views.setTextViewText(R.id.widget_status, label)
            views.setTextColor(R.id.widget_status, statusColor)

            if (state == VpnState.Connected && pingMs != null) {
                views.setViewVisibility(R.id.widget_ping, View.VISIBLE)
                views.setTextViewText(R.id.widget_ping, if (isEn) "$pingMs ms" else "$pingMs мс")
            } else {
                views.setViewVisibility(R.id.widget_ping, View.GONE)
            }

            views.setTextViewText(R.id.widget_server, serverName ?: trSync(isEn, "Узел не выбран", "No node selected"))
            views.setTextColor(R.id.widget_server, c.textPrimary)

            if (quotaText.isNotBlank()) {
                views.setViewVisibility(R.id.widget_quota, View.VISIBLE)
                views.setTextViewText(R.id.widget_quota, quotaText)
                views.setTextColor(R.id.widget_quota, c.textMuted)
            } else {
                views.setViewVisibility(R.id.widget_quota, View.GONE)
            }

            views.setTextColor(R.id.widget_next, c.textPrimary)
            views.setInt(
                R.id.widget_toggle,
                "setBackgroundResource",
                if (state == VpnState.Connected || state == VpnState.Connecting) R.drawable.widget_btn_active else c.idleBtnRes,
            )
            views.setOnClickPendingIntent(R.id.widget_toggle, pendingToggle(context))
            views.setOnClickPendingIntent(R.id.widget_next, pendingNext(context))
            views.setOnClickPendingIntent(R.id.widget_info, pendingOpen(context))
            return views
        }

        private fun buildMini(context: Context, state: VpnState, theme: WidgetTheme, isEn: Boolean): RemoteViews {
            val c = colorsFor(theme)
            val views = RemoteViews(context.packageName, R.layout.widget_hollow_mini)
            views.setInt(R.id.widget_root, "setBackgroundResource", c.bgRes)
            val (label, col) = when (state) {
                VpnState.Connected -> trSync(isEn, "ВКЛ", "ON") to Color.parseColor("#FF2DD48F")
                VpnState.Connecting -> "…" to Color.parseColor("#FFF23D57")
                VpnState.Error -> trSync(isEn, "СБОЙ", "ERR") to Color.parseColor("#FFFF6B7A")
                VpnState.Disconnected -> trSync(isEn, "ВЫКЛ", "OFF") to c.statusOffline
            }
            views.setTextViewText(R.id.widget_status, label)
            views.setTextColor(R.id.widget_status, col)
            views.setInt(
                R.id.widget_toggle,
                "setBackgroundResource",
                if (state == VpnState.Connected || state == VpnState.Connecting) R.drawable.widget_btn_active else c.idleBtnRes,
            )
            views.setOnClickPendingIntent(R.id.widget_toggle, pendingToggle(context))
            views.setOnClickPendingIntent(R.id.widget_root, pendingToggle(context))
            return views
        }

        private fun buildDeck(
            context: Context,
            state: VpnState,
            pingMs: Int?,
            serverName: String?,
            quotaText: String,
            quotaFraction: Float?,
            theme: WidgetTheme,
            isEn: Boolean,
        ): RemoteViews {
            val c = colorsFor(theme)
            val (label, statusColor) = statusStyle(state, isEn, c.statusOffline)
            val views = RemoteViews(context.packageName, R.layout.widget_hollow_deck)
            views.setInt(R.id.widget_root, "setBackgroundResource", c.bgRes)
            views.setTextViewText(R.id.widget_status, label)
            views.setTextColor(R.id.widget_status, statusColor)

            if (state == VpnState.Connected && pingMs != null) {
                views.setViewVisibility(R.id.widget_ping, View.VISIBLE)
                views.setTextViewText(R.id.widget_ping, if (isEn) "$pingMs ms" else "$pingMs мс")
            } else {
                views.setViewVisibility(R.id.widget_ping, View.GONE)
            }

            views.setTextViewText(R.id.widget_server, serverName ?: trSync(isEn, "Узел не выбран", "No node selected"))
            views.setTextColor(R.id.widget_server, c.textPrimary)

            if (quotaText.isNotBlank()) {
                views.setViewVisibility(R.id.widget_quota, View.VISIBLE)
                views.setTextViewText(R.id.widget_quota, quotaText)
                views.setTextColor(R.id.widget_quota, c.textMuted)
            } else {
                views.setViewVisibility(R.id.widget_quota, View.GONE)
            }

            if (quotaFraction != null) {
                views.setViewVisibility(R.id.widget_quota_bar, View.VISIBLE)
                views.setProgressBar(R.id.widget_quota_bar, 100, (quotaFraction * 100).toInt().coerceIn(2, 100), false)
            } else {
                views.setViewVisibility(R.id.widget_quota_bar, View.GONE)
            }

            val toggleLabel = when (state) {
                VpnState.Connected -> trSync(isEn, "ОТКЛЮЧИТЬ", "DISCONNECT")
                VpnState.Connecting -> trSync(isEn, "ОТМЕНА", "CANCEL")
                else -> trSync(isEn, "ВКЛЮЧИТЬ", "CONNECT")
            }
            views.setTextViewText(R.id.widget_toggle_btn, toggleLabel)
            views.setTextColor(R.id.widget_toggle_btn, if (state == VpnState.Connected) Color.parseColor("#FF2DD48F") else c.textPrimary)
            views.setTextViewText(R.id.widget_next, trSync(isEn, "След. »", "Next »"))
            views.setTextColor(R.id.widget_next, c.textPrimary)

            views.setOnClickPendingIntent(R.id.widget_toggle_btn, pendingToggle(context))
            views.setOnClickPendingIntent(R.id.widget_next, pendingNext(context))
            views.setOnClickPendingIntent(R.id.widget_info, pendingOpen(context))
            return views
        }
    }
}

class HollowMiniWidgetProvider : HollowWidgetProvider()

class HollowDeckWidgetProvider : HollowWidgetProvider()
