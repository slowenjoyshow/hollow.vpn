package hollow.rukiawaabw.model

import android.util.Base64
import org.json.JSONObject
import java.net.URLEncoder

/** Экспорт профиля обратно в ссылку или исходную конфигурацию для копирования/передачи. */
object ProfileExport {
    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    fun export(p: Profile): String = when (p) {
        is VlessProfile -> buildString {
            append("vless://").append(p.uuid).append("@").append(p.host).append(":").append(p.port)
            val params = buildList {
                add("type=${enc(p.network)}")
                add("security=${enc(p.security)}")
                if (p.encryption.isNotBlank() && p.encryption != "none") add("encryption=${enc(p.encryption)}")
                if (p.flow.isNotBlank()) add("flow=${enc(p.flow)}")
                if (p.sni.isNotBlank()) add("sni=${enc(p.sni)}")
                if (p.fingerprint.isNotBlank()) add("fp=${enc(p.fingerprint)}")
                if (p.publicKey.isNotBlank()) add("pbk=${enc(p.publicKey)}")
                if (p.shortId.isNotBlank()) add("sid=${enc(p.shortId)}")
                if (p.spiderX.isNotBlank()) add("spx=${enc(p.spiderX)}")
                if (p.path.isNotBlank()) add("path=${enc(p.path)}")
                if (p.hostHeader.isNotBlank()) add("host=${enc(p.hostHeader)}")
                if (p.serviceName.isNotBlank()) add("serviceName=${enc(p.serviceName)}")
                if (p.alpn.isNotBlank()) add("alpn=${enc(p.alpn)}")
                if (p.allowInsecure) add("allowInsecure=1")
                if (p.xhttpMode.isNotBlank()) add("mode=${enc(p.xhttpMode)}")
                if (p.xhttpExtra.isNotBlank()) add("extra=${enc(p.xhttpExtra)}")
            }
            if (params.isNotEmpty()) append("?").append(params.joinToString("&"))
            if (p.name.isNotBlank()) append("#").append(enc(p.name))
        }

        is VmessProfile -> {
            val obj = JSONObject().apply {
                put("v", "2")
                put("ps", p.name)
                put("add", p.host)
                put("port", p.port.toString())
                put("id", p.uuid)
                put("aid", p.alterId.toString())
                put("scy", p.cipher)
                put("net", p.network)
                put("type", "none")
                put("host", p.hostHeader)
                put("path", if (p.network == "grpc") p.serviceName else p.path)
                put("tls", if (p.tls) "tls" else "")
                put("sni", p.sni)
                put("fp", p.fingerprint)
            }
            "vmess://" + Base64.encodeToString(obj.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }

        is Socks5Profile -> buildString {
            append("socks5://")
            if (p.username.isNotBlank()) {
                append(enc(p.username))
                if (p.password.isNotBlank()) append(":").append(enc(p.password))
                append("@")
            }
            append(p.host).append(":").append(p.port)
            if (p.name.isNotBlank()) append("#").append(enc(p.name))
        }

        is XrayProfile -> p.rawJson
        is AwgProfile -> p.rawConf
    }
}
