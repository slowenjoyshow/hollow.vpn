package hollow.rukiawaabw.model

import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SubUserAgent(val label: String, val value: String) {
    Hollow("hollow.vpn", ""),
    Happ("Happ", "Happ/2.7.0"),
    V2rayNG("v2rayNG", "v2rayNG/1.10.16"),
    V2rayTun("v2RayTun", "v2raytun/ios"),
    Custom("Свой", ""),
}

fun hollowUserAgent(appVersion: String) = "hollow.vpn/$appVersion (Android ${Build.VERSION.RELEASE ?: ""})".trim()

/** Информация о трафике и сроке из заголовка subscription-userinfo. */
data class SubUserInfo(
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val expireAtSec: Long = 0L,
)

/** Сохранённая подписка: по ссылке её можно обновлять. */
@Serializable
data class Subscription(
    val id: String,
    val url: String,
    val name: String,
    val profileIds: List<String> = emptyList(),
    val updatedAt: Long = 0L,
    val intervalHours: Int = 12,
    val announce: String = "",
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val expireAtSec: Long = 0L,
) {
    val usedBytes: Long get() = (uploadBytes + downloadBytes).coerceAtLeast(0L)
    val remainingBytes: Long get() = (totalBytes - usedBytes).coerceAtLeast(0L)
    val hasQuotaInfo: Boolean get() = totalBytes > 0L || usedBytes > 0L || expireAtSec > 0L
    val usageFraction: Float?
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else null

    fun formatQuotaSummary(isEn: Boolean = false): String {
        val parts = mutableListOf<String>()
        if (totalBytes > 0L) {
            parts += "${fmtQuotaBytes(usedBytes, isEn)} / ${fmtQuotaBytes(totalBytes, isEn)}"
        } else if (usedBytes > 0L) {
            parts += if (isEn) "used ${fmtQuotaBytes(usedBytes, true)}" else "использовано ${fmtQuotaBytes(usedBytes, false)}"
        }
        if (expireAtSec > 0L) {
            val nowSec = System.currentTimeMillis() / 1000L
            if (expireAtSec <= nowSec) {
                parts += if (isEn) "expired" else "истекла"
            } else {
                val df = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                parts += if (isEn) "until ${df.format(Date(expireAtSec * 1000L))}" else "до ${df.format(Date(expireAtSec * 1000L))}"
            }
        }
        return parts.joinToString(" · ")
    }

    private fun fmtQuotaBytes(b: Long, isEn: Boolean): String = if (isEn) {
        when {
            b < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", b / 1024.0)
            b < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
            b < 1024L * 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", b / 1073741824.0)
            else -> String.format(Locale.US, "%.2f TB", b / 1099511627776.0)
        }
    } else {
        when {
            b < 1024L * 1024L -> String.format(Locale.US, "%.0f КБ", b / 1024.0)
            b < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f МБ", b / 1048576.0)
            b < 1024L * 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f ГБ", b / 1073741824.0)
            else -> String.format(Locale.US, "%.2f ТБ", b / 1099511627776.0)
        }
    }
}

data class FetchResult(
    val body: String,
    val title: String?,
    val intervalHours: Int?,
    val announce: String?,
    val userInfo: SubUserInfo? = null,
)

/** Загрузка подписок по https:// без лишних зависимостей. */
object SubscriptionFetcher {

    suspend fun fetch(
        url: String,
        hwid: String,
        appVersion: String,
        preferred: SubUserAgent = SubUserAgent.Hollow,
        customUa: String = "",
        validate: (String) -> Result<*> = { Result.success(Unit) },
    ): Result<FetchResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("https://", ignoreCase = true)) {
                "Подписка должна быть по https:// (http-ссылки отключены из соображений безопасности)"
            }
            fun uaOf(a: SubUserAgent): String? = when (a) {
                SubUserAgent.Hollow -> hollowUserAgent(appVersion)
                SubUserAgent.Custom -> customUa.trim().ifEmpty { null }
                else -> a.value
            }
            val agents = (listOf(preferred) + SubUserAgent.entries).mapNotNull(::uaOf).distinct()

            var lastError: Throwable? = null
            for (ua in agents) {
                val attempt = runCatching { request(url, ua, hwid) }
                val res = attempt.getOrNull()
                if (res != null) {
                    val check = validate(res.body)
                    if (check.isSuccess) return@runCatching res
                    lastError = check.exceptionOrNull()
                } else {
                    lastError = attempt.exceptionOrNull()
                }
            }
            error(lastError?.message ?: "Сервер отклонил запрос")
        }
    }

    private fun request(url: String, ua: String, hwid: String): FetchResult {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 25_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", ua)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("x-hwid", hwid)
            setRequestProperty("x-device-os", "Android")
            setRequestProperty("x-ver-os", Build.VERSION.RELEASE ?: "")
            setRequestProperty("x-device-model", Build.MODEL ?: "")
        }
        try {
            val code = c.responseCode
            if (code !in 200..399) error("HTTP $code")
            val body = c.inputStream.bufferedReader().use { it.readText() }
            return FetchResult(
                body = body,
                title = c.getHeaderField("profile-title")?.let(::decodeHeader),
                intervalHours = c.getHeaderField("profile-update-interval")?.trim()?.toIntOrNull(),
                announce = c.getHeaderField("announce")?.let(::decodeHeader),
                userInfo = c.getHeaderField("subscription-userinfo")?.let(::parseUserInfo),
            )
        } finally {
            c.disconnect()
        }
    }

    /** Парсит стандартный заголовок `upload=..; download=..; total=..; expire=..`. */
    internal fun parseUserInfo(raw: String): SubUserInfo? {
        var up = 0L
        var down = 0L
        var total = 0L
        var expire = 0L
        var found = false
        raw.split(';').forEach { token ->
            val parts = token.split('=', limit = 2)
            if (parts.size == 2) {
                val k = parts[0].trim().lowercase(Locale.US)
                val v = parts[1].trim().toDoubleOrNull()?.toLong() ?: return@forEach
                when (k) {
                    "upload" -> { up = v.coerceAtLeast(0L); found = true }
                    "download" -> { down = v.coerceAtLeast(0L); found = true }
                    "total" -> { total = v.coerceAtLeast(0L); found = true }
                    "expire" -> { expire = v.coerceAtLeast(0L); found = true }
                }
            }
        }
        return if (found) SubUserInfo(up, down, total, expire) else null
    }

    private fun decodeHeader(v: String): String {
        val t = v.trim()
        return if (t.startsWith("base64:", ignoreCase = true)) {
            runCatching { String(Base64.decode(t.substring(7), Base64.DEFAULT), Charsets.UTF_8) }.getOrDefault(t)
        } else t
    }
}

fun Profile.isPlaceholder(): Boolean = when (this) {
    is VlessProfile -> host == "0.0.0.0" || host == "127.0.0.1" || port <= 1
    is VmessProfile -> host == "0.0.0.0" || host == "127.0.0.1" || port <= 1
    is Socks5Profile -> host == "0.0.0.0" || port <= 1
    else -> false
}

fun parseSubscriptionReport(text: String): Result<LinkParser.ParseReport> = runCatching {
    val report = LinkParser.parseManyReport(text).getOrThrow()
    val real = report.profiles.filterNot { it.isPlaceholder() }
    if (real.isEmpty()) {
        error("Панель ответила сообщением вместо серверов: " + report.profiles.joinToString(" / ") { it.name }.take(240))
    }
    report.copy(profiles = real)
}

fun parseSubscription(text: String): Result<List<Profile>> = parseSubscriptionReport(text).map { it.profiles }
