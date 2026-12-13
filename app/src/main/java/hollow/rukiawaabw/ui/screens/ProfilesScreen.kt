package hollow.rukiawaabw.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hollow.rukiawaabw.model.AwgProfile
import hollow.rukiawaabw.model.PingResult
import hollow.rukiawaabw.model.Profile
import hollow.rukiawaabw.model.QrTools
import hollow.rukiawaabw.model.Socks5Profile
import hollow.rukiawaabw.model.VlessProfile
import hollow.rukiawaabw.model.VmessProfile
import hollow.rukiawaabw.model.XrayProfile
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import hollow.rukiawaabw.ui.ImportState
import hollow.rukiawaabw.ui.LocalIsEnglish
import hollow.rukiawaabw.ui.MainViewModel
import hollow.rukiawaabw.ui.PingChip
import hollow.rukiawaabw.ui.icons.HollowIcons
import hollow.rukiawaabw.ui.profileEndpoint
import hollow.rukiawaabw.ui.protocolIcon
import hollow.rukiawaabw.ui.splitProfileBadge
import hollow.rukiawaabw.ui.tr
import hollow.rukiawaabw.ui.theme.LocalHollowTokens
import hollow.rukiawaabw.ui.theme.TelemetryMono
import hollow.rukiawaabw.ui.theme.panel
import java.util.Locale

private enum class ProtoFilter(val label: String) {
    All("Все"),
    Vless("VLESS"),
    Vmess("VMess"),
    Xray("Xray"),
    Awg("AmneziaWG"),
    Socks5("SOCKS5"),
}

private fun Profile.matchesFilter(f: ProtoFilter): Boolean = when (f) {
    ProtoFilter.All -> true
    ProtoFilter.Vless -> this is VlessProfile
    ProtoFilter.Vmess -> this is VmessProfile
    ProtoFilter.Xray -> this is XrayProfile
    ProtoFilter.Awg -> this is AwgProfile
    ProtoFilter.Socks5 -> this is Socks5Profile
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(vm: MainViewModel) {
    val profiles by vm.profiles.collectAsState()
    val selected by vm.selectedId.collectAsState()
    val importState by vm.importState.collectAsState()
    val subs by vm.subscriptions.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val pings by vm.pings.collectAsState()
    val settings by vm.settings.collectAsState()

    var addSheet by remember { mutableStateOf(false) }
    var inspectProfile by remember { mutableStateOf<Profile?>(null) }
    var editProfile by remember { mutableStateOf<Profile?>(null) }
    var query by remember { mutableStateOf("") }
    var onlyFav by remember { mutableStateOf(false) }
    var protoFilter by remember { mutableStateOf(ProtoFilter.All) }

    LaunchedEffect(settings.autoPing, profiles.size) {
        if (settings.autoPing) {
            val missing = profiles.filter { pings[it.id] == null }
            if (missing.isNotEmpty()) vm.pingMany(missing)
        }
    }

    val isEn = LocalIsEnglish.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importUri(it) }
    }
    val qrImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { vm.importQrImage(it) }
    }
    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            vm.importText(contents)
        }
    }
    val launchQrScan: () -> Unit = {
        val opts = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Наведи камеру на QR-код профиля или подписки")
            setBeepEnabled(false)
            setOrientationLocked(true)
        }
        qrScanner.launch(opts)
    }

    val availableFilters = remember(profiles) {
        val present = ProtoFilter.entries.filter { it != ProtoFilter.All && profiles.any { p -> p.matchesFilter(it) } }
        if (present.size > 1) listOf(ProtoFilter.All) + present else emptyList()
    }
    LaunchedEffect(availableFilters) {
        if (protoFilter != ProtoFilter.All && protoFilter !in availableFilters) protoFilter = ProtoFilter.All
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Серверы", "Servers"), style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
                    Text(
                        if (profiles.isEmpty()) tr("Конфигурации не добавлены", "No profiles added")
                        else "${tr("Узлов", "Nodes")}: ${profiles.size}",
                        style = MaterialTheme.typography.labelMedium.merge(TelemetryMono),
                        color = cs.onSurfaceVariant,
                    )
                }
                if (profiles.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(cs.surfaceContainerHigh)
                            .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small)
                            .clickable { vm.pingAll() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(HollowIcons.Pulse, "Проверить пинг всех серверов", tint = cs.primary, modifier = Modifier.size(19.dp))
                    }
                }
                if (subs.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(cs.surfaceContainerHigh)
                            .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.small)
                            .clickable(enabled = !refreshing) { vm.refreshSubscriptions() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (refreshing) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = cs.primary)
                        } else {
                            Icon(HollowIcons.Sync, "Обновить подписки", tint = cs.primary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            if (profiles.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    placeholder = { Text(tr("Поиск по имени или адресу", "Search by name or host")) },
                    leadingIcon = { Icon(HollowIcons.Search, null, Modifier.size(18.dp), tint = cs.onSurfaceVariant) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(HollowIcons.Close, "Очистить поиск", Modifier.size(18.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )

                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = settings.sortByPing,
                        onClick = { vm.updateSettings { it.copy(sortByPing = !it.sortByPing) } },
                        label = { Text(tr("По пингу", "By ping")) },
                        leadingIcon = { Icon(HollowIcons.Pulse, null, Modifier.size(16.dp)) },
                    )
                    if (settings.favoriteIds.isNotEmpty()) {
                        FilterChip(
                            selected = onlyFav,
                            onClick = { onlyFav = !onlyFav },
                            label = { Text(tr("Избранные", "Favorites")) },
                            leadingIcon = { Icon(HollowIcons.StarFilled, null, Modifier.size(15.dp)) },
                        )
                    }
                    AssistChip(
                        onClick = { vm.pickBest() },
                        label = { Text(tr("Лучший", "Best")) },
                        leadingIcon = { Icon(HollowIcons.Target, null, Modifier.size(16.dp)) },
                    )
                    val hasLocalProfiles = remember(profiles, subs) {
                        val subIds = subs.flatMap { it.profileIds }.toSet()
                        profiles.any { it.id !in subIds }
                    }
                    if (hasLocalProfiles) {
                        AssistChip(
                            onClick = { vm.removeDuplicateLocals() },
                            label = { Text(tr("Убрать дубликаты", "Deduplicate")) },
                        )
                        AssistChip(
                            onClick = { vm.removeFailedLocals() },
                            label = { Text(tr("Удалить мёртвые", "Clean failed")) },
                        )
                    }
                    availableFilters.forEach { f ->
                        if (f != ProtoFilter.All) {
                            FilterChip(
                                selected = protoFilter == f,
                                onClick = { protoFilter = if (protoFilter == f) ProtoFilter.All else f },
                                label = { Text(f.label) },
                            )
                        }
                    }
                }
            }

            if (importState is ImportState.Done || importState is ImportState.Failed) {
                ImportStatus(importState, onDismiss = { vm.resetImport() })
                Spacer(Modifier.height(10.dp))
            }

            if (profiles.isEmpty()) {
                EmptyProfiles(
                    title = "Серверов пока нет",
                    subtitle = "Вставь ссылку vless://, vmess://, подписку или выбери файл конфигурации.",
                    onAdd = {
                        vm.resetImport()
                        addSheet = true
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            } else {
                val q = query.trim().lowercase(Locale.getDefault())
                val filtered = profiles.filter { p ->
                    val okFav = !onlyFav || p.id in settings.favoriteIds
                    val okProto = p.matchesFilter(protoFilter)
                    val okQuery = q.isEmpty() ||
                        p.name.lowercase(Locale.getDefault()).contains(q) ||
                        profileEndpoint(p).lowercase(Locale.US).contains(q) ||
                        p.protocolLabel.lowercase(Locale.US).contains(q)
                    okFav && okProto && okQuery
                }

                if (filtered.isEmpty()) {
                    EmptyProfiles(
                        title = "Совпадений нет",
                        subtitle = "Попробуй изменить поисковый запрос или сбросить фильтры.",
                        onAdd = null,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                } else {
                    val subIds = subs.flatMap { it.profileIds }.toSet()
                    val order: (List<Profile>) -> List<Profile> = { list ->
                        list.sortedWith(
                            compareByDescending<Profile> { it.id in settings.favoriteIds }
                                .thenBy {
                                    if (settings.sortByPing) (pings[it.id] as? PingResult.Ok)?.ms ?: Int.MAX_VALUE else 0
                                }
                        )
                    }
                    val groups = buildList {
                        subs.forEach { sub ->
                            val items = order(filtered.filter { it.id in sub.profileIds })
                            if (items.isNotEmpty() || q.isEmpty()) {
                                add(
                                    ProfileGroup(
                                        id = sub.id,
                                        title = sub.name,
                                        note = sub.announce,
                                        quotaText = if (sub.hasQuotaInfo) sub.formatQuotaSummary(isEn) else "",
                                        quotaFraction = sub.usageFraction,
                                        items = items,
                                        isSub = true,
                                    )
                                )
                            }
                        }
                        val own = filtered.filter { it.id !in subIds }
                        if (own.isNotEmpty()) add(ProfileGroup("own", "Локальные профили", "", "", null, order(own), false))
                    }.filter { it.items.isNotEmpty() || (it.isSub && q.isEmpty() && !onlyFav && protoFilter == ProtoFilter.All) }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                    ) {
                        groups.forEach { g ->
                            val showHeader = g.isSub || groups.size > 1
                            val open = g.id !in settings.collapsedGroups
                            if (showHeader) {
                                item(key = "h-${g.id}") {
                                    GroupHeader(
                                        title = g.title,
                                        count = g.items.size,
                                        note = g.note,
                                        quotaText = g.quotaText,
                                        quotaFraction = g.quotaFraction,
                                        expanded = open,
                                        onToggle = {
                                            vm.updateSettings {
                                                it.copy(collapsedGroups = if (open) it.collapsedGroups + g.id else it.collapsedGroups - g.id)
                                            }
                                        },
                                        onPing = { vm.pingMany(g.items) },
                                        onDelete = if (g.isSub) ({ vm.removeSubscription(g.id) }) else null,
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                            if (open || !showHeader) {
                                items(g.items, key = { it.id }) { p ->
                                    ProfileRow(
                                        profile = p,
                                        selected = p.id == selected,
                                        favorite = p.id in settings.favoriteIds,
                                        ping = pings[p.id],
                                        onSelect = { vm.select(p.id) },
                                        onToggleFavorite = { vm.toggleFavorite(p.id) },
                                        onPing = { vm.pingProfile(p) },
                                        onMore = { inspectProfile = p },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                vm.resetImport()
                addSheet = true
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp),
            containerColor = cs.primary,
            contentColor = cs.onPrimary,
            shape = MaterialTheme.shapes.medium,
            icon = { Icon(HollowIcons.Plus, null, Modifier.size(20.dp)) },
            text = { Text(tr("Добавить узел", "Add node")) },
        )
    }

    if (addSheet) {
        ModalBottomSheet(
            onDismissRequest = { addSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = cs.surfaceContainer,
        ) {
            AddProfileSheet(
                vm = vm,
                importState = importState,
                onPickFile = { filePicker.launch(arrayOf("*/*")) },
                onScanQr = launchQrScan,
                onPickQrImage = { qrImagePicker.launch("image/*") },
                close = { addSheet = false },
            )
        }
    }

    inspectProfile?.let { prof ->
        ProfileActionsSheet(
            profile = prof,
            vm = vm,
            onEdit = {
                inspectProfile = null
                editProfile = prof
            },
            onDismiss = { inspectProfile = null },
        )
    }

    editProfile?.let { prof ->
        ProfileEditorSheet(
            profile = prof,
            onSave = { updated ->
                vm.updateProfile(updated)
                editProfile = null
            },
            onDismiss = { editProfile = null },
        )
    }
}

private data class ProfileGroup(
    val id: String,
    val title: String,
    val note: String,
    val quotaText: String,
    val quotaFraction: Float?,
    val items: List<Profile>,
    val isSub: Boolean,
)

@Composable
private fun GroupHeader(
    title: String,
    count: Int,
    note: String,
    quotaText: String,
    quotaFraction: Float?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPing: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (expanded) HollowIcons.ChevronUp else HollowIcons.ChevronDown,
                if (expanded) "Свернуть группу" else "Развернуть группу",
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (note.isBlank()) "Узлов: $count" else "Узлов: $count · $note",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onPing) {
                Icon(HollowIcons.Pulse, "Проверить пинг группы", tint = cs.primary, modifier = Modifier.size(18.dp))
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(HollowIcons.Trash, "Удалить подписку", tint = cs.error, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (quotaText.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                quotaText,
                style = MaterialTheme.typography.labelSmall.merge(TelemetryMono),
                color = cs.primary,
                modifier = Modifier.padding(start = 26.dp),
            )
            if (quotaFraction != null) {
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 26.dp, end = 8.dp)
                        .height(4.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(tokens.hairline),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(quotaFraction.coerceIn(0.02f, 1f))
                            .height(4.dp)
                            .background(if (quotaFraction > 0.9f) tokens.signalBad else cs.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyProfiles(
    title: String,
    subtitle: String,
    onAdd: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Column(
        modifier.padding(bottom = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(MaterialTheme.shapes.large)
                .background(cs.surfaceContainer)
                .border(BorderStroke(1.dp, tokens.hairline), MaterialTheme.shapes.large),
            contentAlignment = Alignment.Center,
        ) {
            Icon(HollowIcons.Nodes, null, Modifier.size(32.dp), tint = cs.primary)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        if (onAdd != null) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onAdd, shape = MaterialTheme.shapes.medium) {
                Icon(HollowIcons.Plus, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Импортировать профиль")
            }
        }
    }
}

@Composable
private fun ProfileRow(
    profile: Profile,
    selected: Boolean,
    favorite: Boolean,
    ping: PingResult?,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPing: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val container by animateColorAsState(
        if (selected) cs.primaryContainer else cs.surfaceContainer,
        label = "rowBg",
    )
    val border by animateColorAsState(
        if (selected) cs.primary.copy(alpha = 0.6f) else tokens.hairline,
        label = "rowBorder",
    )
    val fg = if (selected) cs.onPrimaryContainer else cs.onSurface
    val subFg = if (selected) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant

    val (badgeEmoji, displayName) = remember(profile.name) { splitProfileBadge(profile.name) }

    Row(
        modifier
            .fillMaxWidth()
            .panel(shape = MaterialTheme.shapes.medium, container = container, borderColor = border)
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(MaterialTheme.shapes.small)
                .background(if (selected) cs.primary else cs.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (badgeEmoji != null) {
                Text(badgeEmoji, fontSize = 19.sp)
            } else {
                Icon(
                    protocolIcon(profile),
                    null,
                    Modifier.size(20.dp),
                    tint = if (selected) cs.onPrimary else cs.primary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                displayName,
                style = MaterialTheme.typography.titleSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${profile.protocolLabel} · ${profileEndpoint(profile)}",
                style = MaterialTheme.typography.bodySmall,
                color = subFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        PingChip(ping, onClick = onPing)
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (favorite) HollowIcons.StarFilled else HollowIcons.StarOutline,
                if (favorite) "Убрать из избранного" else "В избранное",
                Modifier.size(18.dp),
                tint = if (favorite) cs.primary else subFg,
            )
        }
        IconButton(onClick = onMore) {
            Icon(HollowIcons.More, "Действия с сервером", Modifier.size(18.dp), tint = subFg)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileActionsSheet(
    profile: Profile,
    vm: MainViewModel,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val clipboard = LocalClipboardManager.current
    var renaming by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var nameDraft by remember(profile.id) { mutableStateOf(profile.name) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surfaceContainer,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(profile.name, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
            Text(
                "${profile.protocolLabel} · ${profileEndpoint(profile)}",
                style = MaterialTheme.typography.bodySmall.merge(TelemetryMono),
                color = cs.onSurfaceVariant,
            )

            if (showQr) {
                val exported = remember(profile.id) { vm.exportProfile(profile) }
                val qrBmp = remember(exported) { QrTools.generateQr(exported, 640) }
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (qrBmp != null) {
                        Box(
                            Modifier
                                .clip(MaterialTheme.shapes.large)
                                .background(Color.White)
                                .padding(14.dp),
                        ) {
                            Image(qrBmp, "QR-код профиля ${profile.name}", Modifier.size(220.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Отсканируй этот код на другом устройстве",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            "Конфигурация слишком велика для QR-кода. Используй копирование текста.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.signalBad,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showQr = false },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium,
                        ) { Text("Назад") }
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(exported))
                                vm.showNotice("Конфигурация скопирована")
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(HollowIcons.Copy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Скопировать")
                        }
                    }
                }
            } else if (renaming) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Новое название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { renaming = false },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                    ) { Text("Отмена") }
                    Button(
                        onClick = {
                            vm.renameProfile(profile.id, nameDraft)
                            onDismiss()
                        },
                        enabled = nameDraft.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                    ) { Text("Сохранить") }
                }
            } else {
                Spacer(Modifier.height(2.dp))
                SheetActionRow(HollowIcons.Sliders, "Редактировать параметры") {
                    onEdit()
                }
                SheetActionRow(HollowIcons.QrCode, "Показать QR-код профиля") {
                    showQr = true
                }
                SheetActionRow(HollowIcons.Copy, "Скопировать ссылку или конфиг") {
                    clipboard.setText(AnnotatedString(vm.exportProfile(profile)))
                    vm.showNotice("Конфигурация скопирована")
                    onDismiss()
                }
                SheetActionRow(HollowIcons.Edit, "Быстро переименовать") {
                    renaming = true
                }
                SheetActionRow(HollowIcons.Plus, "Дублировать профиль") {
                    vm.duplicateProfile(profile.id)
                    onDismiss()
                }
                SheetActionRow(HollowIcons.Trash, "Удалить профиль", destructive = true) {
                    vm.remove(profile.id)
                    vm.showNotice("Профиль удалён")
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val tint = if (destructive) tokens.signalBad else cs.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .panel(shape = MaterialTheme.shapes.medium, container = cs.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = if (destructive) tokens.signalBad else cs.primary)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun AddProfileSheet(
    vm: MainViewModel,
    importState: ImportState,
    onPickFile: () -> Unit,
    onScanQr: () -> Unit,
    onPickQrImage: () -> Unit,
    close: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .heightIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Новый профиль",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = close) { Text("Закрыть") }
        }
        Spacer(Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Ссылка", "QR", "Файл", "SOCKS5").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, 4),
                ) { Text(label, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(16.dp))
        when (tab) {
            0 -> PasteTab(vm, importState)
            1 -> QrTab(importState, onScanQr, onPickQrImage)
            2 -> FileTab(importState, onPickFile)
            else -> SocksTab(vm, close)
        }
    }
}

@Composable
private fun QrTab(importState: ImportState, onScanQr: () -> Unit, onPickQrImage: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .panel(shape = MaterialTheme.shapes.large, container = cs.surfaceContainerLow, borderColor = tokens.hairlineStrong)
                .clickable(onClick = onScanQr),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(HollowIcons.QrCode, null, Modifier.size(34.dp), tint = cs.primary)
                Spacer(Modifier.height(10.dp))
                Text("Сканировать QR-код камерой", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                Text(
                    "vless://, vmess://, AmneziaWG или подписка",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        ImportStatus(importState)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onScanQr, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                Icon(HollowIcons.QrCode, null, Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Камера")
            }
            OutlinedButton(onClick = onPickQrImage, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                Icon(HollowIcons.FileImport, null, Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Из галереи")
            }
        }
    }
}

@Composable
private fun PasteTab(vm: MainViewModel, importState: ImportState) {
    var text by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val cs = MaterialTheme.colorScheme
    val isUrl = text.trim().startsWith("http://", true) || text.trim().startsWith("https://", true)
    val loading = importState is ImportState.Loading

    Text(
        if (isUrl) "URL подписки" else "Ссылка, подписка или конфиг",
        style = MaterialTheme.typography.titleSmall,
        color = cs.onSurface,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        "Поддерживаются vless://, vmess://, trojan://, ss://, socks5://, vpn://, Xray JSON, AmneziaWG и https:// подписки.",
        style = MaterialTheme.typography.bodySmall,
        color = cs.onSurfaceVariant,
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        minLines = 4,
        maxLines = 8,
        placeholder = { Text("Вставь ссылку или текст конфигурации") },
        shape = MaterialTheme.shapes.medium,
    )
    ImportStatus(importState)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = { clipboard.getText()?.text?.let { text = it } },
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(HollowIcons.LinkClip, null, Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Из буфера")
        }
        Button(
            onClick = { vm.importText(text) },
            modifier = Modifier.weight(1f),
            enabled = text.isNotBlank() && !loading,
            shape = MaterialTheme.shapes.medium,
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.onPrimary)
            } else {
                Text(if (isUrl) "Загрузить" else "Импортировать")
            }
        }
    }
}

@Composable
private fun FileTab(importState: ImportState, onPickFile: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(156.dp)
                .panel(shape = MaterialTheme.shapes.large, container = cs.surfaceContainerLow, borderColor = tokens.hairlineStrong)
                .clickable(onClick = onPickFile),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(HollowIcons.FileImport, null, Modifier.size(32.dp), tint = cs.primary)
                Spacer(Modifier.height(10.dp))
                Text("Выбрать файл с устройства", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                Text(
                    ".conf, .json, .txt, .vpn",
                    style = MaterialTheme.typography.bodySmall.merge(TelemetryMono),
                    color = cs.onSurfaceVariant,
                )
            }
        }
        ImportStatus(importState)
        Spacer(Modifier.height(14.dp))
        Button(onClick = onPickFile, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
            Icon(HollowIcons.FileImport, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Открыть проводник")
        }
    }
}

@Composable
private fun ImportStatus(state: ImportState, onDismiss: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalHollowTokens.current
    val visible = state is ImportState.Loading || state is ImportState.Done || state is ImportState.Failed
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        val (bg, fg) = when (state) {
            is ImportState.Done -> tokens.signalOkContainer to tokens.onSignalOkContainer
            is ImportState.Failed -> tokens.signalBadContainer to tokens.onSignalBadContainer
            else -> cs.surfaceContainerHigh to cs.onSurface
        }
        Row(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(bg)
                .padding(start = 12.dp, end = if (onDismiss != null) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state) {
                is ImportState.Loading -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.primary)
                is ImportState.Done -> Icon(HollowIcons.Check, null, Modifier.size(18.dp), tint = fg)
                is ImportState.Failed -> Icon(HollowIcons.Alert, null, Modifier.size(18.dp), tint = fg)
                else -> Unit
            }
            Spacer(Modifier.width(10.dp))
            Text(
                when (state) {
                    is ImportState.Loading -> "Загрузка…"
                    is ImportState.Done -> (if (state.source.startsWith("обновление")) "Подписки обновлены" else "Добавлено профилей: ${state.added} (${state.source})") +
                        (if (state.note.isNotBlank()) "\n${state.note}" else "")
                    is ImportState.Failed -> state.message
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                modifier = Modifier.weight(1f),
            )
            if (onDismiss != null && state !is ImportState.Loading) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(HollowIcons.Close, "Закрыть уведомление", Modifier.size(15.dp), tint = fg)
                }
            }
        }
    }
}

@Composable
private fun SocksTab(vm: MainViewModel, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("1080") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            name, { name = it }, Modifier.fillMaxWidth(),
            label = { Text("Название") }, singleLine = true, shape = MaterialTheme.shapes.medium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                host, { host = it }, Modifier.weight(2f),
                label = { Text("Хост") }, singleLine = true, shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                port, { port = it.filter(Char::isDigit) }, Modifier.weight(1f),
                label = { Text("Порт") }, singleLine = true, shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        OutlinedTextField(
            user, { user = it }, Modifier.fillMaxWidth(),
            label = { Text("Логин (необязательно)") }, singleLine = true, shape = MaterialTheme.shapes.medium,
        )
        OutlinedTextField(
            pass, { pass = it }, Modifier.fillMaxWidth(),
            label = { Text("Пароль") }, singleLine = true, shape = MaterialTheme.shapes.medium,
            visualTransformation = PasswordVisualTransformation(),
        )
        Button(
            onClick = {
                vm.addSocks(name, host.trim(), port.toIntOrNull() ?: 1080, user, pass)
                close()
            },
            Modifier.fillMaxWidth().padding(top = 4.dp),
            enabled = host.isNotBlank(),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Сохранить SOCKS5") }
    }
}
