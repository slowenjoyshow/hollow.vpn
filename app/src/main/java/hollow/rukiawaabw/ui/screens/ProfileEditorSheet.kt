package hollow.rukiawaabw.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import hollow.rukiawaabw.model.AwgProfile
import hollow.rukiawaabw.model.Profile
import hollow.rukiawaabw.model.Socks5Profile
import hollow.rukiawaabw.model.VlessProfile
import hollow.rukiawaabw.model.VmessProfile
import hollow.rukiawaabw.model.XrayProfile
import hollow.rukiawaabw.ui.theme.LocalHollowTokens
import hollow.rukiawaabw.ui.theme.TelemetryMono
import org.json.JSONObject

private val FingerprintChoices = listOf("chrome", "firefox", "safari", "ios", "android", "random")
private val VlessNetworks = listOf("tcp", "ws", "grpc", "httpupgrade", "xhttp")
private val VlessSecurities = listOf("reality", "tls", "none")
private val VmessNetworks = listOf("tcp", "ws", "grpc", "h2")
private val VmessCiphers = listOf("auto", "aes-128-gcm", "chacha20-poly1305", "none")

/** Полноценный редактор параметров любого профиля (VLESS, VMess, SOCKS5, AmneziaWG, Xray JSON). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditorSheet(
    profile: Profile,
    onSave: (Profile) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surfaceContainer,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Редактор профиля", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                    Text(profile.protocolLabel, style = MaterialTheme.typography.labelSmall.merge(TelemetryMono), color = cs.primary)
                }
                TextButton(onClick = onDismiss) { Text("Закрыть") }
            }

            when (profile) {
                is VlessProfile -> VlessEditor(profile, onSave, onDismiss)
                is VmessProfile -> VmessEditor(profile, onSave, onDismiss)
                is Socks5Profile -> SocksEditor(profile, onSave, onDismiss)
                is AwgProfile -> AwgEditor(profile, onSave, onDismiss)
                is XrayProfile -> XrayJsonEditor(profile, onSave, onDismiss)
            }
        }
    }
}

@Composable
private fun VlessEditor(p: VlessProfile, onSave: (Profile) -> Unit, onCancel: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var host by remember(p.id) { mutableStateOf(p.host) }
    var port by remember(p.id) { mutableStateOf(p.port.toString()) }
    var uuid by remember(p.id) { mutableStateOf(p.uuid) }
    var network by remember(p.id) { mutableStateOf(p.network) }
    var security by remember(p.id) { mutableStateOf(p.security) }
    var sni by remember(p.id) { mutableStateOf(p.sni) }
    var fp by remember(p.id) { mutableStateOf(p.fingerprint.ifBlank { "chrome" }) }
    var flow by remember(p.id) { mutableStateOf(p.flow) }
    var pbk by remember(p.id) { mutableStateOf(p.publicKey) }
    var sid by remember(p.id) { mutableStateOf(p.shortId) }
    var path by remember(p.id) { mutableStateOf(p.path) }
    var hostHeader by remember(p.id) { mutableStateOf(p.hostHeader) }
    var serviceName by remember(p.id) { mutableStateOf(p.serviceName) }
    var allowInsecure by remember(p.id) { mutableStateOf(p.allowInsecure) }

    val portNum = port.toIntOrNull()
    val valid = name.isNotBlank() && host.isNotBlank() && portNum != null && portNum in 1..65535 && uuid.isNotBlank()

    EditorField("Название", name) { name = it }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = host, onValueChange = { host = it.trim() },
            label = { Text("Хост") }, singleLine = true, modifier = Modifier.weight(2f), shape = MaterialTheme.shapes.medium,
        )
        OutlinedTextField(
            value = port, onValueChange = { port = it.filter(Char::isDigit).take(5) },
            label = { Text("Порт") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
    EditorField("UUID", uuid, mono = true) { uuid = it.trim() }

    ChipPicker("Транспорт", VlessNetworks, network) { network = it }
    ChipPicker("Защита", VlessSecurities, security) { security = it }

    if (security != "none") {
        EditorField("SNI", sni, mono = true) { sni = it.trim() }
        ChipPicker("Fingerprint (uTLS)", FingerprintChoices, fp) { fp = it }
    }
    if (security == "reality") {
        EditorField("Public Key (pbk)", pbk, mono = true) { pbk = it.trim() }
        EditorField("Short ID (sid)", sid, mono = true) { sid = it.trim() }
        EditorField("Flow (например xtls-rprx-vision)", flow, mono = true) { flow = it.trim() }
    }
    if (network in listOf("ws", "httpupgrade", "xhttp")) {
        EditorField("Path", path, mono = true) { path = it.trim() }
        EditorField("Host header", hostHeader, mono = true) { hostHeader = it.trim() }
    }
    if (network == "grpc") {
        EditorField("gRPC serviceName", serviceName, mono = true) { serviceName = it.trim() }
    }
    if (security == "tls") {
        Row(
            Modifier.fillMaxWidth().clickable { allowInsecure = !allowInsecure }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Allow Insecure TLS", style = MaterialTheme.typography.bodyMedium)
                Text("Пропускать проверку сертификата сервера", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = allowInsecure, onCheckedChange = { allowInsecure = it })
        }
    }

    EditorButtons(valid, onCancel) {
        onSave(
            p.copy(
                name = name.trim(),
                host = host.trim(),
                port = portNum ?: p.port,
                uuid = uuid.trim(),
                network = network,
                security = security,
                sni = sni.trim(),
                fingerprint = fp,
                flow = flow.trim(),
                publicKey = pbk.trim(),
                shortId = sid.trim(),
                path = path.trim(),
                hostHeader = hostHeader.trim(),
                serviceName = serviceName.trim(),
                allowInsecure = allowInsecure,
            )
        )
    }
}

@Composable
private fun VmessEditor(p: VmessProfile, onSave: (Profile) -> Unit, onCancel: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var host by remember(p.id) { mutableStateOf(p.host) }
    var port by remember(p.id) { mutableStateOf(p.port.toString()) }
    var uuid by remember(p.id) { mutableStateOf(p.uuid) }
    var cipher by remember(p.id) { mutableStateOf(p.cipher.ifBlank { "auto" }) }
    var network by remember(p.id) { mutableStateOf(p.network) }
    var tls by remember(p.id) { mutableStateOf(p.tls) }
    var sni by remember(p.id) { mutableStateOf(p.sni) }
    var fp by remember(p.id) { mutableStateOf(p.fingerprint.ifBlank { "chrome" }) }
    var path by remember(p.id) { mutableStateOf(p.path) }
    var hostHeader by remember(p.id) { mutableStateOf(p.hostHeader) }
    var serviceName by remember(p.id) { mutableStateOf(p.serviceName) }

    val portNum = port.toIntOrNull()
    val valid = name.isNotBlank() && host.isNotBlank() && portNum != null && portNum in 1..65535 && uuid.isNotBlank()

    EditorField("Название", name) { name = it }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = host, onValueChange = { host = it.trim() },
            label = { Text("Хост") }, singleLine = true, modifier = Modifier.weight(2f), shape = MaterialTheme.shapes.medium,
        )
        OutlinedTextField(
            value = port, onValueChange = { port = it.filter(Char::isDigit).take(5) },
            label = { Text("Порт") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
    EditorField("UUID", uuid, mono = true) { uuid = it.trim() }
    ChipPicker("Шифр", VmessCiphers, cipher) { cipher = it }
    ChipPicker("Транспорт", VmessNetworks, network) { network = it }
    Row(
        Modifier.fillMaxWidth().clickable { tls = !tls }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("TLS", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = tls, onCheckedChange = { tls = it })
    }
    if (tls) {
        EditorField("SNI", sni, mono = true) { sni = it.trim() }
        ChipPicker("Fingerprint", FingerprintChoices, fp) { fp = it }
    }
    if (network in listOf("ws", "h2")) {
        EditorField("Path", path, mono = true) { path = it.trim() }
        EditorField("Host header", hostHeader, mono = true) { hostHeader = it.trim() }
    }
    if (network == "grpc") {
        EditorField("gRPC serviceName", serviceName, mono = true) { serviceName = it.trim() }
    }

    EditorButtons(valid, onCancel) {
        onSave(
            p.copy(
                name = name.trim(),
                host = host.trim(),
                port = portNum ?: p.port,
                uuid = uuid.trim(),
                cipher = cipher,
                network = network,
                tls = tls,
                sni = sni.trim(),
                fingerprint = fp,
                path = path.trim(),
                hostHeader = hostHeader.trim(),
                serviceName = serviceName.trim(),
            )
        )
    }
}

@Composable
private fun SocksEditor(p: Socks5Profile, onSave: (Profile) -> Unit, onCancel: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var host by remember(p.id) { mutableStateOf(p.host) }
    var port by remember(p.id) { mutableStateOf(p.port.toString()) }
    var user by remember(p.id) { mutableStateOf(p.username) }
    var pass by remember(p.id) { mutableStateOf(p.password) }

    val portNum = port.toIntOrNull()
    val valid = name.isNotBlank() && host.isNotBlank() && portNum != null && portNum in 1..65535

    EditorField("Название", name) { name = it }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = host, onValueChange = { host = it.trim() },
            label = { Text("Хост") }, singleLine = true, modifier = Modifier.weight(2f), shape = MaterialTheme.shapes.medium,
        )
        OutlinedTextField(
            value = port, onValueChange = { port = it.filter(Char::isDigit).take(5) },
            label = { Text("Порт") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
    EditorField("Логин", user) { user = it }
    OutlinedTextField(
        value = pass,
        onValueChange = { pass = it },
        label = { Text("Пароль") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
    )
    EditorButtons(valid, onCancel) {
        onSave(p.copy(name = name.trim(), host = host.trim(), port = portNum ?: p.port, username = user, password = pass))
    }
}

@Composable
private fun AwgEditor(p: AwgProfile, onSave: (Profile) -> Unit, onCancel: () -> Unit) {
    val tokens = LocalHollowTokens.current
    var name by remember(p.id) { mutableStateOf(p.name) }
    var raw by remember(p.id) { mutableStateOf(p.rawConf) }
    val hasSections = raw.contains("[Interface]", ignoreCase = true) && raw.contains("[Peer]", ignoreCase = true)
    val valid = name.isNotBlank() && hasSections

    EditorField("Название", name) { name = it }
    OutlinedTextField(
        value = raw,
        onValueChange = { raw = it },
        label = { Text("Конфигурация AmneziaWG (.conf)") },
        isError = !hasSections,
        supportingText = if (!hasSections) {
            { Text("Конфиг должен содержать секции [Interface] и [Peer]", color = tokens.signalBad) }
        } else {
            { Text("Строк: ${raw.lines().size}") }
        },
        textStyle = MaterialTheme.typography.bodySmall.merge(TelemetryMono),
        minLines = 8,
        maxLines = 16,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
    )
    EditorButtons(valid, onCancel) {
        onSave(p.copy(name = name.trim(), rawConf = raw.trim()))
    }
}

@Composable
private fun XrayJsonEditor(p: XrayProfile, onSave: (Profile) -> Unit, onCancel: () -> Unit) {
    val tokens = LocalHollowTokens.current
    var name by remember(p.id) { mutableStateOf(p.name) }
    var endpoint by remember(p.id) { mutableStateOf(p.endpoint) }
    var raw by remember(p.id) {
        mutableStateOf(runCatching { JSONObject(p.rawJson).toString(2) }.getOrDefault(p.rawJson))
    }
    val jsonErr = remember(raw) {
        runCatching { JSONObject(raw) }.exceptionOrNull()?.message
    }
    val valid = name.isNotBlank() && jsonErr == null

    EditorField("Название", name) { name = it }
    EditorField("Адрес (host:port)", endpoint, mono = true) { endpoint = it.trim() }
    OutlinedTextField(
        value = raw,
        onValueChange = { raw = it },
        label = { Text("Xray JSON") },
        isError = jsonErr != null,
        supportingText = if (jsonErr != null) {
            { Text("Ошибка JSON: $jsonErr", color = tokens.signalBad) }
        } else {
            { Text("✓ Синтаксис JSON корректен", color = tokens.signalOk) }
        },
        textStyle = MaterialTheme.typography.bodySmall.merge(TelemetryMono),
        minLines = 8,
        maxLines = 16,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
    )
    EditorButtons(valid, onCancel) {
        onSave(p.copy(name = name.trim(), endpoint = endpoint.trim(), rawJson = raw.trim()))
    }
}

@Composable
private fun EditorField(label: String, value: String, mono: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        textStyle = if (mono) MaterialTheme.typography.bodyMedium.merge(TelemetryMono) else MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
    )
}

@Composable
private fun ChipPicker(label: String, items: List<String>, selected: String, onPick: (String) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { item ->
                FilterChip(
                    selected = selected.equals(item, ignoreCase = true),
                    onClick = { onPick(item) },
                    label = { Text(item) },
                )
            }
        }
    }
}

@Composable
private fun EditorButtons(valid: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    Spacer(Modifier.height(4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
            Text("Отмена")
        }
        Button(onClick = onSave, enabled = valid, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
            Text("Сохранить")
        }
    }
}
