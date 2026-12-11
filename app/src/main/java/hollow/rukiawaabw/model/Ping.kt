package hollow.rukiawaabw.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URL

/** Результат проверки сервера. null в карте результатов означает, что замер ещё не выполнялся. */
sealed interface PingResult {
    data object Testing : PingResult
    data class Ok(val ms: Int) : PingResult
    data object Failed : PingResult
    /** Проверить нельзя (например, AmneziaWG работает по UDP). */
    data class Unsupported(val label: String) : PingResult
}

/** Состояние реальной проверки выходного IP через туннель. */
sealed interface ExitIpState {
    data object Idle : ExitIpState
    data object Loading : ExitIpState
    data class Ok(
        val ip: String,
        val country: String,
        val city: String,
        val isp: String,
    ) : ExitIpState
    data class Failed(val reason: String) : ExitIpState
}

/** Состояние реального замера пропускной способности через туннель. */
sealed interface SpeedTestState {
    data object Idle : SpeedTestState
    data class Running(val mbps: Double, val bytes: Long) : SpeedTestState
    data class Done(val mbps: Double, val bytes: Long, val durationMs: Long) : SpeedTestState
    data class Failed(val reason: String) : SpeedTestState
}

object Pinger {
    data class Target(val host: String, val port: Int)

    fun targetOf(p: Profile): Target? = when (p) {
        is VlessProfile -> Target(p.host, p.port)
        is VmessProfile -> Target(p.host, p.port)
        is Socks5Profile -> Target(p.host, p.port)
        is XrayProfile -> {
            val ep = p.endpoint
            val port = ep.substringAfterLast(':', "").toIntOrNull()
            if (port != null) Target(ep.substringBeforeLast(':').trim('[', ']'), port) else null
        }
        is AwgProfile -> null
    }

    /**
     * TCP-пинг: время установки соединения с host:port сервера (DNS не входит в замер).
     * Приложение исключено из VPN, поэтому замер показывает прямой путь до сервера,
     * в том числе когда туннель включён.
     */
    suspend fun ping(p: Profile, timeoutMs: Int = 3000): PingResult {
        val t = targetOf(p) ?: return PingResult.Unsupported(if (p is AwgProfile) "UDP" else "н/д")
        return withContext(Dispatchers.IO) {
            runCatching {
                val addr = InetAddress.getByName(t.host)
                var best = Long.MAX_VALUE
                for (attempt in 0 until 2) {
                    val ms = runCatching {
                        Socket().use { s ->
                            val t0 = System.nanoTime()
                            s.connect(InetSocketAddress(addr, t.port), timeoutMs)
                            (System.nanoTime() - t0) / 1_000_000
                        }
                    }
                    if (ms.isSuccess) best = minOf(best, ms.getOrThrow())
                    else if (attempt == 0) error("connect failed")
                }
                PingResult.Ok(best.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) as PingResult
            }.getOrElse { PingResult.Failed }
        }
    }

    /**
     * Реальная задержка через включённый туннель: HTTPS-запрос через локальный SOCKS Xray.
     * Первый запрос прогревает TLS и соединение, второй измеряется.
     */
    suspend fun throughProxy(): PingResult = withContext(Dispatchers.IO) {
        runCatching {
            val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", XrayConfigBuilder.LOCAL_SOCKS_PORT))
            fun request(): Pair<Int, Int> {
                val c = (URL("https://www.gstatic.com/generate_204").openConnection(proxy) as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    instanceFollowRedirects = false
                    useCaches = false
                }
                val t0 = System.nanoTime()
                val code = c.responseCode
                val ms = ((System.nanoTime() - t0) / 1_000_000).toInt()
                runCatching { c.inputStream.close() }
                return code to ms
            }
            request()
            val (code, ms) = request()
            (if (code in 200..399) PingResult.Ok(ms) else PingResult.Failed) as PingResult
        }.getOrElse { PingResult.Failed }
    }

    /**
     * Реальный запрос выходного IP и геолокации через локальный прокси Xray (127.0.0.1:10808).
     * Возвращает реальные данные от ipwho.is или честную ошибку.
     */
    suspend fun checkExitIp(viaLocalProxy: Boolean): ExitIpState = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://ipwho.is/")
            val conn = (if (viaLocalProxy) {
                val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", XrayConfigBuilder.LOCAL_SOCKS_PORT))
                url.openConnection(proxy)
            } else {
                url.openConnection()
            }) as HttpURLConnection
            conn.connectTimeout = 7000
            conn.readTimeout = 7000
            conn.useCaches = false
            conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            if (!json.optBoolean("success", true)) {
                error(json.optString("message", "Сервис вернул ошибку"))
            }
            val ip = json.optString("ip", "").ifBlank { error("IP не получен") }
            val country = json.optString("country", "")
            val city = json.optString("city", "")
            val isp = json.optJSONObject("connection")?.optString("isp", "") ?: ""
            ExitIpState.Ok(ip = ip, country = country, city = city, isp = isp) as ExitIpState
        }.getOrElse {
            ExitIpState.Failed(it.message ?: "Не удалось определить выходной IP")
        }
    }

    /**
     * Реальный 3.5-секундный тест скорости загрузки через туннель (Cloudflare speed endpoint, до 10 МБ).
     */
    suspend fun runSpeedTest(
        viaLocalProxy: Boolean,
        onProgress: (mbps: Double, bytes: Long) -> Unit = { _, _ -> },
    ): SpeedTestState = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://speed.cloudflare.com/__down?bytes=10000000")
            val conn = (if (viaLocalProxy) {
                val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", XrayConfigBuilder.LOCAL_SOCKS_PORT))
                url.openConnection(proxy)
            } else {
                url.openConnection()
            }) as HttpURLConnection
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            conn.useCaches = false
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val buf = ByteArray(16 * 1024)
            var total = 0L
            val started = System.nanoTime()
            var lastEmit = started
            val maxDurationNs = 3_500_000_000L
            conn.inputStream.use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    val now = System.nanoTime()
                    val elapsedNs = now - started
                    if (now - lastEmit >= 250_000_000L && elapsedNs > 0L) {
                        val mbps = (total * 8.0) / (elapsedNs / 1_000_000_000.0) / 1_000_000.0
                        onProgress(mbps, total)
                        lastEmit = now
                    }
                    if (elapsedNs >= maxDurationNs) break
                }
            }
            conn.disconnect()
            val totalNs = (System.nanoTime() - started).coerceAtLeast(1_000_000L)
            if (total <= 0L) error("Нет входящего трафика")
            val mbps = (total * 8.0) / (totalNs / 1_000_000_000.0) / 1_000_000.0
            SpeedTestState.Done(mbps = mbps, bytes = total, durationMs = totalNs / 1_000_000L) as SpeedTestState
        }.getOrElse {
            SpeedTestState.Failed(it.message ?: "Не удалось измерить скорость")
        }
    }
}
