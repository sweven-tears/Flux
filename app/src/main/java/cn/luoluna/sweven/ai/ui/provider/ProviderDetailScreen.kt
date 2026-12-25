package cn.luoluna.sweven.ai.ui.provider

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import cn.luoluna.sweven.ai.ui.theme.GlassCard as Card
import cn.luoluna.sweven.ai.ui.theme.GlassSurface
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import cn.luoluna.sweven.ai.ui.theme.GlassScaffold as Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import cn.luoluna.sweven.ai.ui.theme.GlassTopAppBar as TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.ApiKeyEntity
import cn.luoluna.sweven.ai.data.db.ModelEntity
import cn.luoluna.sweven.ai.data.db.ref
import cn.luoluna.sweven.ai.net.FaviconSupport
import cn.luoluna.sweven.ai.net.RemoteModel
import cn.luoluna.sweven.ai.net.TestResult
import cn.luoluna.sweven.ai.ui.chat.ProviderAvatarLoadState
import cn.luoluna.sweven.ai.ui.chat.providerAvatarLoadKey
import cn.luoluna.sweven.ai.ui.common.ConfirmDialog
import cn.luoluna.sweven.ai.ui.common.ModelBadgesRow
import cn.luoluna.sweven.ai.ui.common.ModalityTag
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.ReorderState
import cn.luoluna.sweven.ai.ui.common.SectionCard
import cn.luoluna.sweven.ai.ui.common.SwipeAction
import cn.luoluna.sweven.ai.ui.common.SwipeRevealActions
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog
import cn.luoluna.sweven.ai.ui.common.maskKey
import cn.luoluna.sweven.ai.ui.common.normalizeModelId
import cn.luoluna.sweven.ai.ui.common.paramsSummary
import cn.luoluna.sweven.ai.ui.common.rememberReorderState
import cn.luoluna.sweven.ai.ui.common.reorderDragged
import cn.luoluna.sweven.ai.ui.common.reorderHandle
import cn.luoluna.sweven.ai.ui.common.typeLabel
import kotlinx.coroutines.launch

/** 详情页两个分页：配置（基本信息 / API Keys / 余额入口）与模型（拉取、排序、启停） */
private const val PAGE_CONFIG = 0
private const val PAGE_MODELS = 1

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ProviderDetailScreen(id: Long, onBack: () -> Unit, onOpenBalance: () -> Unit = {}) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val scope = rememberCoroutineScope()

    val provider by remember(id) { app.database.providerDao().observeById(id) }
        .collectAsStateWithLifecycle(initialValue = null)
    val keys by remember(id) { app.database.apiKeyDao().observeForProvider(id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val models by remember(id) { app.database.modelDao().observeForProvider(id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    // 管理页范围：null = 该厂商全部密钥的模型并集；非 null = 只看某把密钥绑定的模型
    var scopeKeyId by remember { mutableStateOf<Long?>(null) }
    // 密钥被删除后自动回到「全部」
    LaunchedEffect(keys) {
        if (scopeKeyId != null && keys.none { it.id == scopeKeyId }) scopeKeyId = null
    }

    var showBaseEdit by remember { mutableStateOf(false) }
    var showAliasEdit by remember { mutableStateOf(false) }
    var showRemarkEdit by remember { mutableStateOf(false) }
    var showAddKey by remember { mutableStateOf(false) }
    var deleteKeyTarget by remember { mutableStateOf<ApiKeyEntity?>(null) }
    var editModel by remember { mutableStateOf<ModelEntity?>(null) }
    var showNewModel by remember { mutableStateOf(false) }
    var showDeleteProvider by remember { mutableStateOf(false) }
    var showModelTest by remember { mutableStateOf(false) }

    // 获取模型列表
    var fetching by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var fetchedModels by remember { mutableStateOf<List<RemoteModel>?>(null) }
    var testResult by remember { mutableStateOf<TestResult?>(null) }
    var testing by remember { mutableStateOf(false) }

    // 余额快捷查询：厂商级一个值（多密钥独立查询时由余额页分别展示）
    var balanceValue by remember(id) { mutableStateOf<String?>(null) }
    var balanceError by remember(id) { mutableStateOf<String?>(null) }
    var balanceLoading by remember(id) { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val pagerState = rememberPagerState { 2 }

    val p = provider ?: run {
        Scaffold(topBar = { TopAppBar(title = { Text("厂商详情") }, navigationIcon = { BackButton(onBack) }) }) { _ ->
            Column(Modifier.padding(32.dp)) { Text("加载中…") }
        }
        return
    }

    // 新增模型绑定到的密钥：优先当前聚焦的密钥，否则沿用旧版 activeKeyId／第一把密钥
    val effectiveKeyId = scopeKeyId
        ?: (p.activeKeyId?.takeIf { kid -> keys.any { it.id == kid } } ?: keys.firstOrNull()?.id)
    val effectiveKeyAlias = keys.firstOrNull { it.id == effectiveKeyId }?.alias ?: "默认密钥"
    // 单值余额（只有一把密钥，或未开启多密钥独立查询）才在入口行做快捷刷新
    val quickBalance = p.balanceEnabled && (keys.size <= 1 || !p.balancePerKey)

    fun refreshBalance() {
        if (balanceLoading) return
        val key = keys.firstOrNull { it.id == effectiveKeyId }
        balanceLoading = true
        balanceError = null
        scope.launch {
            app.providerClient.fetchBalance(
                baseUrl = p.baseUrl,
                apiKey = key?.key,
                urlTemplate = p.balanceUrl,
                headersTemplate = p.balanceHeaders,
                jsonKey = p.balanceJsonKey,
            ).onSuccess { balanceValue = it }
                .onFailure { balanceError = it.message ?: "查询失败" }
            balanceLoading = false
        }
    }

    var showProviderActions by remember { mutableStateOf(false) }
    var showLogoEdit by remember { mutableStateOf(false) }
    var logoModeDraft by remember(p.id, p.logoMode) { mutableStateOf(p.logoMode) }
    var logoValueDraft by remember(p.id, p.logoValue) { mutableStateOf(p.logoValue.orEmpty()) }
    var logoLoadKey by remember { mutableStateOf(providerAvatarLoadKey(p.logoMode, p.logoValue, p.baseUrl)) }
    var logoLoadState by remember { mutableStateOf(ProviderAvatarLoadState.IDLE) }
    var logoLoadError by remember { mutableStateOf<String?>(null) }
    var logoReloadToken by remember { mutableStateOf(0) }
    var logoPickerLoading by remember { mutableStateOf(false) }
    var logoPickerError by remember { mutableStateOf<String?>(null) }
    var logoPickerPreviousMode by remember { mutableStateOf(p.logoMode) }
    var logoPickerPreviousValue by remember { mutableStateOf(p.logoValue.orEmpty()) }
    var logoPickerPreviousLoadState by remember { mutableStateOf(ProviderAvatarLoadState.IDLE) }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) {
            logoPickerLoading = false
            logoModeDraft = logoPickerPreviousMode
            logoValueDraft = logoPickerPreviousValue
            logoLoadKey = providerAvatarLoadKey(logoPickerPreviousMode, logoPickerPreviousValue, p.baseUrl)
            logoLoadState = logoPickerPreviousLoadState
            logoPickerError = null
        } else scope.launch {
            logoPickerLoading = true
            logoPickerError = null
            val dataUrl = cn.luoluna.sweven.ai.ui.chat.ChatImages.uriToDataUrl(context, uri, maxDim = 256, quality = 85)
            if (dataUrl.isNullOrBlank()) {
                logoPickerError = "本地图片读取失败，请重新选择"
            } else {
                logoValueDraft = dataUrl
                logoLoadKey = providerAvatarLoadKey(logoModeDraft, dataUrl, p.baseUrl)
                logoLoadState = ProviderAvatarLoadState.LOADING
            }
            logoPickerLoading = false
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(p.alias, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            app.database.providerDao().update(p.copy(enabled = !p.enabled))
                        }
                    }) {
                        Icon(
                            Icons.Filled.PowerSettingsNew,
                            contentDescription = if (p.enabled) "停用厂商" else "启用厂商",
                            tint = if (p.enabled) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.error,
                        )
                    }
                    Box {
                        IconButton(onClick = { showProviderActions = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "更多厂商操作")
                        }
                        DropdownMenu(expanded = showProviderActions, onDismissRequest = { showProviderActions = false }) {
                            DropdownMenuItem(
                                text = { Text("模型测试") },
                                leadingIcon = { Icon(Icons.Filled.Science, contentDescription = null) },
                                onClick = { showProviderActions = false; showModelTest = true },
                            )
                            DropdownMenuItem(
                                text = { Text("修改厂商名称") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = { showProviderActions = false; showAliasEdit = true },
                            )
                            DropdownMenuItem(
                                text = { Text("修改厂商 Logo") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = {
                                    showProviderActions = false
                                    logoModeDraft = p.logoMode
                                    logoValueDraft = p.logoValue.orEmpty()
                                    logoLoadKey = providerAvatarLoadKey(p.logoMode, p.logoValue, p.baseUrl)
                                    logoLoadState = ProviderAvatarLoadState.IDLE
                                    logoLoadError = null
                                    logoPickerError = null
                                    logoPickerLoading = false
                                    showLogoEdit = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("删除厂商", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { showProviderActions = false; showDeleteProvider = true },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            // 底部 tab + 横向 pager：点击 tab 或左右滑动都能切换
            GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), RoundedCornerShape(24.dp)) {
                TabRow(selectedTabIndex = pagerState.currentPage, containerColor = Color.Transparent) {
                    listOf("配置", "模型").forEachIndexed { index, label ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { Text(label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { page ->
            when (page) {
                PAGE_CONFIG -> LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item(key = "info") {
                        SectionCard(title = "基本信息") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Base URL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(p.baseUrl, style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
                                }
                                IconButton(onClick = { showBaseEdit = true }) { Icon(Icons.Filled.Edit, contentDescription = "修改 Base URL") }
                            }
                            ProviderProtocolSelector(
                                protocol = p.protocol,
                                baseUrl = p.baseUrl,
                                onProtocolChange = { value ->
                                    if (p.protocol != value) {
                                        scope.launch {
                                            app.database.providerDao().update(p.copy(protocol = value))
                                            Toast.makeText(
                                                context,
                                                "接口协议已更新，请确认 Base URL 与之匹配",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                },
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("备注", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        p.remark?.takeIf { it.isNotBlank() } ?: "未填写",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (p.remark?.isNotBlank() == true) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { showRemarkEdit = true }) { Icon(Icons.Filled.Edit, contentDescription = "修改备注") }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                testResult?.let { r ->
                                    Text(
                                        (if (r.ok) "✓ " else "✗ ") + r.message,
                                        color = if (r.ok) Color(0xFF16A34A) else MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                } ?: Text(
                                    p.lastTestMessage ?: "尚未测试连接",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        testing = true
                                        scope.launch {
                                            val key = keys.firstOrNull { it.id == effectiveKeyId }
                                            val r = app.providerClient.testConnection(p.baseUrl, key?.key, protocol = p.protocol)
                                            testResult = r
                                            testing = false
                                            app.database.providerDao().updateTestResult(
                                                p.id, r.ok, r.latencyMs, r.message, System.currentTimeMillis()
                                            )
                                        }
                                    },
                                    enabled = !testing,
                                ) { Text(if (testing) "测试中…" else "测试连接") }
                            }
                        }
                    }

                    // API Keys
                    item(key = "keys") {
                        SectionCard(
                            title = "API Keys（${keys.size}）",
                            actions = {
                                TextButton(onClick = { showAddKey = true }) { Text("添加 Key") }
                            },
                        ) {
                            if (keys.isEmpty()) {
                                Text(
                                    "尚未配置 API Key",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            keys.forEachIndexed { index, k ->
                                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        // 别名可能很长：单行跑马灯，避免挤压右侧按钮
                                        Text(
                                            k.alias,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(),
                                        )
                                        // 密钥与模型计数同一行
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                maskKey(k.key),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = MonoFont,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Text(
                                                "  ${models.count { it.apiKeyId == k.id }} 个模型",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { copyApiKey(context, k.key) }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "复制 Key", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { deleteKeyTarget = k }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "删除 Key", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // 余额查询入口（密钥列表下方，点击进入账户余额页）
                    item(key = "balance") {
                        SectionCard(
                            title = "获取账户余额",
                            actions = { TextButton(onClick = onOpenBalance) { Text("管理") } },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenBalance() }
                                    .padding(vertical = 2.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (p.balanceEnabled) "已开启余额查询" else "未开启余额查询",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (p.balanceEnabled) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        when {
                                            !p.balanceEnabled -> "点击进入「获取账户余额」进行配置"
                                            quickBalance -> "点击进入余额查询管理"
                                            else -> "多密钥独立查询，请进入余额页分别查看"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (quickBalance) {
                                    Text(
                                        when {
                                            balanceLoading -> "查询中…"
                                            balanceValue != null -> balanceValue.orEmpty()
                                            else -> "—"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 140.dp),
                                    )
                                    IconButton(onClick = { refreshBalance() }, enabled = !balanceLoading) {
                                        if (balanceLoading) {
                                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Filled.Refresh, contentDescription = "刷新余额")
                                        }
                                    }
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            balanceError?.let {
                                Text(
                                    it,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    item(key = "balance_spacer") { Spacer(Modifier.height(8.dp)) }
                }

                else -> {
                    // 拖拽换位后的本地顺序，落库完成前临时覆盖 Flow 数据
                    var localModelOrder by remember { mutableStateOf<List<ModelEntity>?>(null) }
                    val baseModels = localModelOrder ?: models
                    val displayModels = if (scopeKeyId == null) baseModels else baseModels.filter { it.apiKeyId == scopeKeyId }
                    val reorderState = rememberReorderState(listState) { fromKey, toKey ->
                        val from = displayModels.indexOfFirst { it.id == fromKey }
                        val to = displayModels.indexOfFirst { it.id == toKey }
                        if (from < 0 || to < 0 || from == to) return@rememberReorderState
                        val reordered = displayModels.toMutableList().apply { add(to, removeAt(from)) }
                            .mapIndexed { index, m -> m.copy(sortOrder = index) }
                        localModelOrder = reordered
                        scope.launch {
                            app.database.modelDao().updateAll(reordered)
                            localModelOrder = null
                        }
                    }
                    // 侧滑删除：同一时间至多一行滑开，滚动列表时收回
                    var openSwipeModelId by remember { mutableStateOf<Long?>(null) }
                    LaunchedEffect(listState.isScrollInProgress) {
                        if (listState.isScrollInProgress) openSwipeModelId = null
                    }

                    // 单击走 30 分钟缓存（命中时 Toast 提示），双击强制刷新
                    fun fetchModelList(forceRefresh: Boolean) {
                        if (fetching) return
                        fetching = true
                        fetchError = null
                        scope.launch {
                            val key = keys.firstOrNull { it.id == effectiveKeyId }
                            val cachedAge = app.providerClient.listModelsCacheAge(p.baseUrl, key?.key, p.protocol)
                            app.providerClient.listModels(
                                p.baseUrl, key?.key, protocol = p.protocol, forceRefresh = forceRefresh,
                            )
                                .onSuccess { list ->
                                    if (!forceRefresh && cachedAge != null) {
                                        Toast.makeText(
                                            context,
                                            "使用 ${cachedAge / 60_000} 分钟前的缓存，双击「获取列表」可强制刷新",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    fetchedModels = list
                                }
                                .onFailure { fetchError = it.message ?: "获取失败" }
                            fetching = false
                        }
                    }

                    LazyColumn(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item(key = "models_header") {
                            Column {
                                // 范围切换：每把密钥各自管理自己的模型；同名模型跨密钥靠区分名区分
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                ) {
                                    FilterChip(
                                        selected = scopeKeyId == null,
                                        onClick = { scopeKeyId = null },
                                        label = { Text("全部密钥") },
                                    )
                                    keys.forEach { k ->
                                        FilterChip(
                                            selected = scopeKeyId == k.id,
                                            onClick = { scopeKeyId = k.id },
                                            label = { Text(k.alias) },
                                        )
                                    }
                                }
                                Text(
                                    "当前新增/拉取的模型将绑定到「$effectiveKeyAlias」；不同密钥下的同名模型需在编辑页填写不同的区分名。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "模型（${displayModels.size}）",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .combinedClickable(
                                                onClick = { fetchModelList(false) },
                                                onDoubleClick = { fetchModelList(true) },
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            if (fetching) "获取中…" else "获取列表",
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                    TextButton(onClick = { showNewModel = true }) { Text("手动添加") }
                                }
                                fetchError?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (displayModels.isEmpty()) {
                            item(key = "models_empty") {
                                Text(
                                    if (scopeKeyId == null)
                                        "尚未添加模型：可通过「获取列表」拉取 /models，或手动添加"
                                    else "该密钥下还没有模型，点「获取列表」为它拉取并绑定模型",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(displayModels, key = { it.id }) { m ->
                            ModelRowCard(
                                model = m,
                                reorderState = reorderState,
                                modifier = Modifier.animateItem(),
                                isOpen = openSwipeModelId == m.id,
                                onOpenChange = { opened -> openSwipeModelId = if (opened) m.id else null },
                                onToggle = { nv ->
                                    scope.launch { app.database.modelDao().update(m.copy(enabled = nv)) }
                                },
                                onEdit = { editModel = m },
                                onDelete = { scope.launch { app.database.modelDao().delete(m) } },
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- 对话框 ----
    if (showModelTest) {
        ModelTestDialog(
            provider = p,
            models = models,
            onDismiss = { showModelTest = false },
        )
    }
    if (showBaseEdit) {
        TextFieldDialog(
            title = "修改 Base URL",
            initial = p.baseUrl,
            onDismiss = { showBaseEdit = false },
            onConfirm = { v ->
                scope.launch {
                    app.database.providerDao().update(p.copy(baseUrl = v.trim()))
                    showBaseEdit = false
                }
            },
        )
    }
    if (showAliasEdit) {
        TextFieldDialog(
            title = "修改厂商名称",
            initial = p.alias,
            onDismiss = { showAliasEdit = false },
            onValidate = { v ->
                val name = v.trim()
                when {
                    name.isEmpty() -> "名称不能为空"
                    app.database.providerDao().countAliasExcluding(name, p.id) > 0 ->
                        "别名「$name」已存在，请换一个（局域网路由用别名区分厂商）"
                    else -> null
                }
            },
            onConfirm = { v ->
                scope.launch {
                    app.database.providerDao().update(p.copy(alias = v.trim()))
                    showAliasEdit = false
                }
            },
        )
    }
    if (showRemarkEdit) {
        TextFieldDialog(
            title = "修改备注",
            initial = p.remark.orEmpty(),
            singleLine = false,
            onDismiss = { showRemarkEdit = false },
            onConfirm = { v ->
                scope.launch {
                    app.database.providerDao().update(p.copy(remark = v.trim().ifBlank { null }))
                    showRemarkEdit = false
                }
            },
        )
    }
    if (showAddKey) {
        AddKeyDialog(
            onDismiss = { showAddKey = false },
            onConfirm = { alias, key ->
                scope.launch {
                    val keyId = app.database.apiKeyDao().insert(
                        ApiKeyEntity(providerId = p.id, alias = alias, key = key)
                    )
                    if (p.activeKeyId == null) {
                        app.database.providerDao().setActiveKey(p.id, keyId)
                    }
                    showAddKey = false
                }
            },
        )
    }
    deleteKeyTarget?.let { k ->
        ConfirmDialog(
            title = "删除 Key",
            text = "确定删除 API Key「${k.alias}」？该密钥下绑定的 ${models.count { it.apiKeyId == k.id }} 个模型也会一并删除。",
            onDismiss = { deleteKeyTarget = null },
            onConfirm = {
                scope.launch {
                    app.database.modelDao().deleteForApiKey(k.id)
                    app.database.apiKeyDao().delete(k)
                    if (p.activeKeyId == k.id) {
                        app.database.providerDao().setActiveKey(p.id, null)
                    }
                    deleteKeyTarget = null
                }
            },
        )
    }
    if (showDeleteProvider) {
        ConfirmDialog(
            title = "删除厂商",
            text = "确定删除厂商「${p.alias}」？其 API Key 与模型配置将一并删除。",
            onDismiss = { showDeleteProvider = false },
            onConfirm = {
                scope.launch {
                    app.database.providerDao().delete(p)
                    showDeleteProvider = false
                    onBack()
                }
            },
        )
    }
    if (showNewModel) {
        ModelEditorSheet(
            providerId = p.id,
            isGeminiPreset = p.presetId == "gemini",
            existing = null,
            apiKeyId = effectiveKeyId,
            takenRefs = models.map { it.ref }.toSet(),
            onDismiss = { showNewModel = false },
            onSave = { m ->
                scope.launch {
                    if (app.database.modelDao().refNameTaken(p.id, m.ref, -1)) {
                        Toast.makeText(context, "模型名称「${m.ref}」已被占用，请填写区分名", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val next = (app.database.modelDao().forProvider(p.id).maxOfOrNull { it.sortOrder } ?: -1) + 1
                    app.database.modelDao().insert(m.copy(sortOrder = next))
                    showNewModel = false
                }
            },
        )
    }
    editModel?.let { m ->
        ModelEditorSheet(
            providerId = p.id,
            isGeminiPreset = p.presetId == "gemini",
            existing = m,
            apiKeyId = m.apiKeyId ?: effectiveKeyId,
            takenRefs = models.filter { it.id != m.id }.map { it.ref }.toSet(),
            onDismiss = { editModel = null },
            onSave = { nm ->
                scope.launch {
                    if (app.database.modelDao().refNameTaken(p.id, nm.ref, nm.id)) {
                        Toast.makeText(context, "模型名称「${nm.ref}」已被占用，请填写区分名", Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    app.database.modelDao().update(nm)
                    editModel = null
                }
            },
        )
    }
    fetchedModels?.let { fetched ->
        FetchModelsDialog(
            fetched = fetched,
            existingNames = models.filter { it.apiKeyId == effectiveKeyId }.map { it.name }.toSet(),
            takenRefs = models.map { it.ref }.toSet(),
            effectiveKeyAlias = effectiveKeyAlias,
            onDismiss = { fetchedModels = null },
            onConfirm = { selected, refNames ->
                scope.launch {
                    val base = (app.database.modelDao().forProvider(p.id).maxOfOrNull { it.sortOrder } ?: -1) + 1
                    app.database.modelDao().insertAll(
                        selected.mapIndexed { i, rm ->
                            ModelEntity(
                                providerId = p.id,
                                name = rm.id,
                                apiKeyId = effectiveKeyId,
                                refName = refNames[rm.id] ?: rm.id,
                                alias = rm.displayName,
                                type = rm.type,
                                inputText = rm.inputText,
                                inputImage = rm.inputImage,
                                inputVideo = rm.inputVideo,
                                outputText = rm.outputText,
                                outputImage = rm.outputImage,
                                outputVideo = rm.outputVideo,
                                capabilityTools = rm.tools,
                                capabilityReasoning = rm.reasoning,
                                contextWindow = rm.contextLength,
                                sortOrder = base + i,
                            )
                        }
                    )
                    fetchedModels = null
                }
            },
        )
    }

    if (showLogoEdit) {
        val currentLogoLoadKey = providerAvatarLoadKey(logoModeDraft, logoValueDraft, p.baseUrl)
        val logoConfigUnchanged = logoModeDraft == p.logoMode && logoValueDraft.trim() == p.logoValue.orEmpty().trim()
        val logoUrlValid = FaviconSupport.looksLikeSiteOrImageInput(logoValueDraft)
        val needsLogoInput = (logoModeDraft == "url" && !logoUrlValid) ||
            (logoModeDraft == "local" && logoValueDraft.isBlank())
        val logoVerified = logoModeDraft == "initial" ||
            (logoPickerError == null && logoLoadState != ProviderAvatarLoadState.FAILED && !needsLogoInput &&
                (logoConfigUnchanged || (logoLoadKey == currentLogoLoadKey && logoLoadState == ProviderAvatarLoadState.SUCCESS)))
        AlertDialog(
            onDismissRequest = { showLogoEdit = false },
            title = { Text("厂商 Logo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("auto" to "自动获取", "url" to "图片或网站 URL", "initial" to "字母图标", "local" to "本地图片").forEach { (mode, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = logoModeDraft == mode,
                            onClick = {
                                if (mode == logoModeDraft) return@FilterChip
                                val previousMode = logoModeDraft
                                val previousValue = logoValueDraft
                                if (mode == "local") {
                                    logoPickerPreviousMode = previousMode
                                    logoPickerPreviousValue = previousValue
                                    logoPickerPreviousLoadState = logoLoadState
                                }
                                logoValueDraft = ""
                                logoModeDraft = mode
                                logoPickerError = null
                                logoLoadError = null
                                logoLoadKey = providerAvatarLoadKey(mode, null, p.baseUrl)
                                logoLoadState = if (mode == "initial") ProviderAvatarLoadState.IDLE else ProviderAvatarLoadState.LOADING
                                if (mode == "local") {
                                    logoPickerLoading = true
                                    logoPicker.launch("image/*")
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                    if (logoModeDraft == "auto") {
                        Text("直接访问官网获取图标（站点 /favicon.ico 与网页声明图标），不经过第三方服务。", style = MaterialTheme.typography.bodySmall)
                    }
                    if (logoModeDraft == "url") {
                        OutlinedTextField(
                            value = logoValueDraft,
                            onValueChange = {
                                logoValueDraft = it
                                logoPickerError = null
                                logoLoadError = null
                                logoLoadKey = providerAvatarLoadKey("url", it, p.baseUrl)
                                logoLoadState = ProviderAvatarLoadState.LOADING
                            },
                            label = { Text("图片或网站 URL") },
                            placeholder = { Text("https://example.com/logo.png 或 https://example.com") },
                            singleLine = true,
                        )
                    }
                    if (logoModeDraft == "local") {
                        TextButton(onClick = {
                            logoPickerPreviousMode = logoModeDraft
                            logoPickerPreviousValue = logoValueDraft
                            logoPickerPreviousLoadState = logoLoadState
                            logoPickerError = null
                            logoPickerLoading = true
                            logoPicker.launch("image/*")
                        }) {
                            Text(if (logoValueDraft.isBlank()) "选择本地图片" else "已选图片 · 更换")
                        }
                    }
                    cn.luoluna.sweven.ai.ui.chat.ProviderAvatar(
                        name = p.alias, mode = logoModeDraft, value = logoValueDraft.ifBlank { null },
                        baseUrl = p.baseUrl, size = 48.dp,
                        onLoadStateChange = { key, state, error ->
                            if (key == providerAvatarLoadKey(logoModeDraft, logoValueDraft, p.baseUrl)) {
                                logoLoadKey = key
                                logoLoadState = state
                                logoLoadError = error
                            }
                        },
                        reloadToken = logoReloadToken,
                    )
                    if (logoPickerLoading) {
                        androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("正在读取本地图片…", style = MaterialTheme.typography.bodySmall)
                    } else if (logoPickerError != null) {
                        Text(logoPickerError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    } else when {
                        logoModeDraft == "initial" -> Text("字母图标无需联网获取，可直接保存。", style = MaterialTheme.typography.bodySmall)
                        needsLogoInput -> Text(
                            if (logoModeDraft == "local") "请选择本地图片。" else "请输入有效的图片或网站 URL。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        logoLoadKey != currentLogoLoadKey || logoLoadState == ProviderAvatarLoadState.LOADING ||
                            logoLoadState == ProviderAvatarLoadState.IDLE -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("正在获取 Logo…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        logoLoadState == ProviderAvatarLoadState.SUCCESS ->
                            Text("Logo 已加载，可以保存。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        logoLoadState == ProviderAvatarLoadState.FAILED -> {
                            val detail = logoLoadError?.takeIf { it.isNotBlank() }?.let { "（$it）" }.orEmpty()
                            Text("Logo 加载失败$detail", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            if (logoModeDraft == "local" || logoUrlValid || logoModeDraft == "auto") TextButton(onClick = {
                                if (logoModeDraft == "local") {
                                    logoPickerLoading = true
                                    logoPickerPreviousMode = logoModeDraft
                                    logoPickerPreviousValue = logoValueDraft
                                    logoPickerPreviousLoadState = logoLoadState
                                    logoPicker.launch("image/*")
                                } else {
                                    logoLoadState = ProviderAvatarLoadState.LOADING
                                    logoReloadToken++
                                }
                            }) { Text(if (logoModeDraft == "local") "重新选择" else "重新获取") }
                        }
                        else -> {
                            Text("请先加载 Logo 预览，成功后才能保存。", style = MaterialTheme.typography.bodySmall)
                            if (logoModeDraft == "local" || logoUrlValid || logoModeDraft == "auto") TextButton(onClick = {
                                if (logoModeDraft == "local") {
                                    logoPickerPreviousMode = logoModeDraft
                                    logoPickerPreviousValue = logoValueDraft
                                    logoPickerPreviousLoadState = logoLoadState
                                    logoPicker.launch("image/*")
                                } else {
                                    logoLoadState = ProviderAvatarLoadState.LOADING
                                    logoReloadToken++
                                }
                            }) { Text(if (logoModeDraft == "local") "选择本地图片" else "获取 Logo") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        app.database.providerDao().update(p.copy(logoMode = logoModeDraft, logoValue = logoValueDraft.trim().ifBlank { null }))
                        showLogoEdit = false
                    }
                }, enabled = logoVerified && !logoPickerLoading) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showLogoEdit = false }) { Text("取消") } },
        )
    }
}

private fun copyApiKey(context: Context, key: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Flux", key))
    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
    }
}

/**
 * 模型行卡片：向左滑动露出红色删除按钮，点按钮直接删除（无确认弹窗）。
 * 侧滑容器统一走 [SwipeRevealActions]（单行互斥与滚动收回由外部状态保证）。
 */
@Composable
private fun ModelRowCard(
    model: ModelEntity,
    reorderState: ReorderState,
    modifier: Modifier = Modifier,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    SwipeRevealActions(
        actions = listOf(
            SwipeAction(
                label = "删除",
                icon = Icons.Filled.Delete,
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
                onClick = onDelete,
            ),
        ),
        isOpen = isOpen,
        onOpenChange = onOpenChange,
        modifier = modifier.reorderDragged(reorderState, model.id),
    ) {
        Card {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        model.alias?.takeIf { it.isNotBlank() } ?: model.ref,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    // 第二行显示上游模型 id；有区分名时一并展示，避免两条同名模型看起来一样
                    if (model.alias?.isNotBlank() == true || model.ref != model.name) {
                        Text(
                            if (model.ref != model.name) "${model.name}  ·  ${model.ref}" else model.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                    }
                    ModelBadgesRow(model, Modifier.padding(top = 2.dp))
                    paramsSummary(model)?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(checked = model.enabled, onCheckedChange = onToggle)
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "编辑模型", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // 长按拖动排序手柄
                Icon(
                    Icons.Filled.DragIndicator,
                    contentDescription = "长按拖动排序",
                    tint = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.reorderHandle(reorderState, model.id),
                )
            }
        }
    }
}

@Composable
private fun AddKeyDialog(
    onDismiss: () -> Unit,
    onConfirm: (alias: String, key: String) -> Unit,
) {
    var alias by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                if (alias.isBlank() || key.isBlank()) error = "别名和 Key 都不能为空"
                else onConfirm(alias.trim(), key.trim())
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { Text("添加 API Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text("Key 别名（如 主号 / 备用）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
    )
}

@Composable
private fun FetchModelsDialog(
    fetched: List<RemoteModel>,
    /** 当前密钥下已存在的「上游模型 id」：用于同 key 内去重，不阻止跨 key 同名 */
    existingNames: Set<String>,
    /** 同厂商内已占用的全部区分名：跨 key 同名时用来判定必须改名 */
    takenRefs: Set<String>,
    effectiveKeyAlias: String,
    onDismiss: () -> Unit,
    /** 回调：勾选的新模型 + 每个模型最终采用的区分名 */
    onConfirm: (List<RemoteModel>, Map<String, String>) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    var checked by remember {
        mutableStateOf(fetched.associate { it.id to (it.id !in existingNames) })
    }
    // 跨密钥同名：预填「模型id@密钥别名」，并确保不与已有引用名冲突
    var refInputs by remember {
        mutableStateOf(
            fetched.filter { it.id !in existingNames && it.id in takenRefs }
                .associate { rm ->
                    val base = "${rm.id}@${effectiveKeyAlias}"
                    var candidate = base
                    var n = 2
                    while (candidate in takenRefs) candidate = "${base}(${n++})"
                    rm.id to candidate
                }
        )
    }
    val shown = if (filter.isBlank()) fetched
    else fetched.filter { normalizeModelId(it.id).contains(normalizeModelId(filter)) }
    val selectable = shown.filter { it.id !in existingNames }
    val allNewSelected = selectable.isNotEmpty() && selectable.all { checked[it.id] == true }
    val refOf: (RemoteModel) -> String = { rm ->
        refInputs[rm.id]?.trim()?.takeIf { it.isNotEmpty() } ?: rm.id
    }
    val selectedNew = shown.filter { checked[it.id] == true && it.id !in existingNames }
    val finalRefs = selectedNew.associate { it.id to refOf(it) }
    // 任一条区分名与已有引用重名，或勾选的两条互相重名，都不允许落库
    val refConflict = finalRefs.values.any { it in takenRefs } ||
        finalRefs.values.groupingBy { it }.eachCount().any { it.value > 1 }
    val canConfirm = selectedNew.isNotEmpty() && !refConflict
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedNew, finalRefs) }, enabled = canConfirm) {
                Text("添加所选")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    checked = checked + selectable.associate { it.id to !allNewSelected }
                }) { Text(if (allNewSelected) "全不选新模型" else "全选新模型") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
        title = { Text("选择模型（${fetched.size}）· 绑定到「$effectiveKeyAlias」") },
        text = {
            Column {
                Text(
                    "同密钥下已添加的模型不可重复勾选；与其它密钥下同名模型冲突时会要求填写区分名（上游模型 id 不变）。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (refConflict) {
                    Text(
                        "存在重名或已占用的区分名，请修改后再添加",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("搜索模型") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.height(360.dp)) {
                    items(shown, key = { it.id }) { rm ->
                        val isExisting = rm.id in existingNames
                        val needsRef = rm.id in takenRefs && !isExisting
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isExisting || (checked[rm.id] ?: false),
                                onCheckedChange = { if (!isExisting) checked = checked + (rm.id to it) },
                                enabled = !isExisting,
                            )
                            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                Text(
                                    rm.id + if (isExisting) "（当前密钥已添加）" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 2.dp),
                                ) {
                                    ModalityTag(typeLabel(rm.type), color = MaterialTheme.colorScheme.primaryContainer)
                                    if (rm.tools) ModalityTag("工具", color = MaterialTheme.colorScheme.tertiaryContainer)
                                    if (rm.reasoning) ModalityTag("推理", color = MaterialTheme.colorScheme.tertiaryContainer)
                                    val ins = buildList {
                                        if (rm.inputText) add("文")
                                        if (rm.inputImage) add("图")
                                        if (rm.inputVideo) add("视")
                                    }
                                    val outs = buildList {
                                        if (rm.outputText) add("文")
                                        if (rm.outputImage) add("图")
                                        if (rm.outputVideo) add("视")
                                    }
                                    ModalityTag("入${ins.joinToString("")}")
                                    ModalityTag("出${outs.joinToString("")}")
                                }
                                if (needsRef && (checked[rm.id] ?: false)) {
                                    OutlinedTextField(
                                        value = refInputs[rm.id].orEmpty(),
                                        onValueChange = { refInputs = refInputs + (rm.id to it) },
                                        label = { Text("区分名（与其它密钥同名）") },
                                        supportingText = { Text("会话/网关引用名，不能与已有名称重复；上游请求仍用 ${rm.id}") },
                                        singleLine = true,
                                        isError = refOf(rm) in takenRefs,
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}
