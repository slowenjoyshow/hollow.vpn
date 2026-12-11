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
import hollow.rukiawaabw.vpn.AppVpnService
import hollow.rukiawaabw.vpn.VpnState
import hollow.rukiawaabw.vpn.VpnStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Тактильный виджет «Полый портал» (2x1 / 4x1): статус, сервер, пинг, квота подписки и кнопка вкл/выкл. */
class HollowWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val views = buildViews(context)
                appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE) {
            when (VpnStatus.state.value) {
                VpnState.Connected, VpnState.Connecting -> AppVpnService.stop(context)
                else -> {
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
            refreshAll(context)
        }
    }

    companion object {
        private const val ACTION_TOGGLE = "hollow.rukiawaabw.widget.TOGGLE"

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, HollowWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val views = buildViews(context)
                ids.forEach { mgr.updateAppWidget(it, views) }
            }
        }

        private suspend fun buildViews(context: Context): RemoteViews {
            val state = VpnStatus.state.value
            val pingMs = VpnStatus.tunnelPingMs.value
            val store = ProfileStore(context.applicationContext)
            val profiles = runCatching { store.profiles.first() }.getOrDefault(emptyList())
            val selectedId = runCatching { store.selectedId.first() }.getOrNull()
            val subs = runCatching { store.subscriptions.first() }.getOrDefault(emptyList())
            val active = profiles.firstOrNull { it.id == selectedId }
            val activeSub = active?.let { p -> subs.firstOrNull { p.id in it.profileIds && it.hasQuotaInfo } }

            val views = RemoteViews(context.packageName, R.layout.widget_hollow)

            val (statusLabel, statusColor) = when (state) {
                VpnState.Connected -> "ОНЛАЙН" to Color.parseColor("#FF2DD48F")
                VpnState.Connecting -> "СОЕДИНЕНИЕ…" to Color.parseColor("#FFF23D57")
                VpnState.Error -> "ОШИБКА" to Color.parseColor("#FFFF6B7A")
                VpnState.Disconnected -> "ОФЛАЙН" to Color.parseColor("#FFA6A6B3")
            }
            views.setTextViewText(R.id.widget_status, statusLabel)
            views.setTextColor(R.id.widget_status, statusColor)

            if (state == VpnState.Connected && pingMs != null) {
                views.setViewVisibility(R.id.widget_ping, View.VISIBLE)
                views.setTextViewText(R.id.widget_ping, "$pingMs мс")
            } else {
                views.setViewVisibility(R.id.widget_ping, View.GONE)
            }

            views.setTextViewText(R.id.widget_server, active?.name ?: "Узел не выбран")

            val quotaText = activeSub?.formatQuotaSummary().orEmpty()
            if (quotaText.isNotBlank()) {
                views.setViewVisibility(R.id.widget_quota, View.VISIBLE)
                views.setTextViewText(R.id.widget_quota, quotaText)
            } else {
                views.setViewVisibility(R.id.widget_quota, View.GONE)
            }

            views.setInt(
                R.id.widget_toggle,
                "setBackgroundResource",
                if (state == VpnState.Connected || state == VpnState.Connecting) R.drawable.widget_btn_active else R.drawable.widget_btn_idle,
            )

            val toggleIntent = Intent(context, HollowWidgetProvider::class.java).setAction(ACTION_TOGGLE)
            val togglePending = PendingIntent.getBroadcast(
                context, 10, toggleIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_toggle, togglePending)

            val openIntent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val openPending = PendingIntent.getActivity(
                context, 11, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_info, openPending)
            return views
        }
    }
}
