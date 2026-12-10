package cn.luoluna.sweven.ai.ui.provider

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.ApiKeyEntity
import cn.luoluna.sweven.ai.data.db.ModelEntity
import cn.luoluna.sweven.ai.data.db.ref
import cn.luoluna.sweven.ai.net.RemoteModel
import cn.luoluna.sweven.ai.net.TestResult
import cn.luoluna.sweven.ai.ui.common.BackButton
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.HigTopBar
import cn.luoluna.sweven.ai.ui.common.ModelBadgesRow
import cn.luoluna.sweven.ai.ui.common.ModalityTag
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.ReorderState
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.SwipeAction
import cn.luoluna.sweven.ai.ui.common.SwipeRevealActions
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog
import cn.luoluna.sweven.ai.ui.common.UiMetrics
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
        FullPageScaffold(title = "厂商详情", onBack = onBack) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("加载中…")
            }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HigTopBar(
                title = { PageTitle(p.alias) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { showModelTest = true }) {
                        Icon(Icons.Filled.Science, contentDescription = "模型测试")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    modifier = Modifier.navigationBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.background,
                ) {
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
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
        ) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                when (page) {
                    PAGE_CONFIG -> LazyColumn(
                        modifier = Modifier.widthIn(max = UiMetrics.contentWidth).fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
                        contentPadding = PaddingValues(horizontal = UiMetrics.pagePadding, vertical = 16.dp),
                    ) {
                        item(key = "info") {
                            GroupedSection(title = "基本信息") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = UiMetrics.touchTarget)
                                        .toggleable(value = p.enabled, role = Role.Switch) {
                                            scope.launch {
                                                app.database.providerDao().update(p.copy(enabled = !p.enabled))
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text("启用厂商", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    Switch(checked = p.enabled, onCheckedChange = null)
                                }
                                GroupDivider()
                                ProviderValueRow("厂商名称", p.alias, "修改厂商名称") { showAliasEdit = true }
                                GroupDivider()
                                ProviderValueRow("Base URL", p.baseUrl, "修改 Base URL", mono = true) { showBaseEdit = true }
                                GroupDivider()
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
                                GroupDivider()
                                ProviderValueRow(
                                    "备注", p.remark?.takeIf { it.isNotBlank() } ?: "未填写", "修改备注",
                                ) { showRemarkEdit = true }
                            }
                        }
                        item(key = "tests") {
                            GroupedSection(title = "连接测试") {
                                val result = testResult
                                Text(
                                    text = when {
                                        testing -> "测试中…"
                                        result != null -> (if (result.ok) "✓ " else "✗ ") + result.message
                                        else -> p.lastTestMessage ?: "尚未测试连接"
                                    },
                                    color = if (result?.ok == false && !testing) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                )
                                GroupDivider()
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
                                    modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                                ) { Text("测试连接") }
                            }
                        }
                        item(key = "keys") {
                            GroupedSection(title = "API Keys（${keys.size}）") {
                                if (keys.isEmpty()) {
                                    Text(
                                        "尚未配置 API Key",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                                keys.forEachIndexed { index, k ->
                                    if (index > 0) GroupDivider()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(k.alias, style = MaterialTheme.typography.bodyLarge)
                                            Text(maskKey(k.key), style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
                                            Text(
                                                "${models.count { it.apiKeyId == k.id }} 个模型",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { copyApiKey(context, k.key) }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "复制 ${k.alias} 的 Key")
                                        }
                                        IconButton(onClick = { deleteKeyTarget = k }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "删除 ${k.alias} 的 Key")
                                        }
                                    }
                                }
                                GroupDivider()
                                TextButton(
                                    onClick = { showAddKey = true },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                                ) { Text("添加 Key") }
                            }
                        }
                        item(key = "balance") {
                            GroupedSection(title = "账户余额") {
                                ProviderValueRow(
                                    title = "余额管理",
                                    value = when {
                                        !p.balanceEnabled -> "未开启余额查询"
                                        quickBalance -> "已开启余额查询"
                                        else -> "按密钥分别查询"
                                    },
                                    action = "打开余额管理",
                                    edit = false,
                                    onClick = onOpenBalance,
                                )
                                if (quickBalance) {
                                    GroupDivider()
                                    Column(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                                            .semantics { liveRegion = LiveRegionMode.Polite },
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            if (balanceLoading) "查询中…" else balanceValue ?: "尚未查询",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        balanceError?.let {
                                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    TextButton(
                                        onClick = ::refreshBalance,
                                        enabled = !balanceLoading,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                                    ) { Text("刷新余额") }
                                }
                            }
                        }
                        item(key = "delete_provider") {
                            GroupedSection {
                                TextButton(
                                    onClick = { showDeleteProvider = true },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                                ) { Text("删除厂商", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }

                    PAGE_MODELS -> {
                        // 拖拽换位后的本地顺序，落库完成前临时覆盖 Flow 数据
                        var localModelOrder by remember { mutableStateOf<List<ModelEntity>?>(null) }
                        val baseModels = localModelOrder ?: models
                        val displayModels = if (scopeKeyId == null) baseModels else baseModels.filter { it.apiKeyId == scopeKeyId }
                        fun moveModel(fromKey: Any, toKey: Any) {
                            val from = displayModels.indexOfFirst { it.id == fromKey }
                            val to = displayModels.indexOfFirst { it.id == toKey }
                            if (from < 0 || to < 0 || from == to) return
                            val reordered = displayModels.toMutableList().apply { add(to, removeAt(from)) }
                                .mapIndexed { index, m -> m.copy(sortOrder = index) }
                            localModelOrder = reordered
                            scope.launch {
                                app.database.modelDao().updateAll(reordered)
                                localModelOrder = null
                            }
                        }
                        val reorderState = rememberReorderState(listState, onMove = ::moveModel)
                        // 侧滑删除：同一时间至多一行滑开，滚动列表时收回
                        var openSwipeModelId by remember { mutableStateOf<Long?>(null) }
                        LaunchedEffect(listState.isScrollInProgress) {
                            if (listState.isScrollInProgress) openSwipeModelId = null
                        }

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
                                                "使用 ${cachedAge / 60_000} 分钟前的缓存，可点「强制刷新」重新拉取",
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
                            modifier = Modifier.widthIn(max = UiMetrics.contentWidth).fillMaxSize(),
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = UiMetrics.pagePadding, vertical = 16.dp),
                        ) {
                            item(key = "models_scope") {
                                GroupedSection(title = "密钥范围", footer = "新增模型将绑定到「$effectiveKeyAlias」。") {
                                    FlowRow(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                }
                            }
                            item(key = "models_actions") {
                                GroupedSection(title = "添加模型", modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .heightIn(min = UiMetrics.touchTarget)
                                                .combinedClickable(
                                                    enabled = !fetching,
                                                    role = Role.Button,
                                                    onClick = { fetchModelList(false) },
                                                    onDoubleClick = { fetchModelList(true) },
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                if (fetching) "获取中…" else "获取列表",
                                                color = if (fetching) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                        TextButton(
                                            onClick = { fetchModelList(true) },
                                            enabled = !fetching,
                                            modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
                                        ) { Text("强制刷新") }
                                        TextButton(
                                            onClick = { showNewModel = true },
                                            modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
                                        ) { Text("手动添加") }
                                    }
                                    fetchError?.let {
                                        Text(
                                            it,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                                .semantics { liveRegion = LiveRegionMode.Polite },
                                        )
                                    }
                                }
                            }
                            item(key = "models_heading") {
                                SectionHeading("模型（${displayModels.size}）", Modifier.padding(horizontal = 16.dp))
                            }
                            if (displayModels.isEmpty()) {
                                item(key = "models_empty") {
                                    GroupedSection {
                                        Text(
                                            if (scopeKeyId == null) "尚未添加模型" else "该密钥下尚未添加模型",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                            }
                            itemsIndexed(displayModels, key = { _, model -> model.id }) { index, m ->
                                val previousId = displayModels.getOrNull(index - 1)?.id
                                val nextId = displayModels.getOrNull(index + 1)?.id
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
                                    onMoveUp = previousId?.let { target -> { moveModel(m.id, target) } },
                                    onMoveDown = nextId?.let { target -> { moveModel(m.id, target) } },
                                )
                            }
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
        ProviderDeleteDialog(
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
        ProviderDeleteDialog(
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
}

private fun copyApiKey(context: Context, key: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Flux", key))
    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
}

@Composable
private fun ProviderValueRow(
    title: String,
    value: String,
    action: String,
    mono: Boolean = false,
    edit: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = if (mono) MonoFont else null,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            if (edit) Icons.Filled.Edit else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 保留侧滑删除与长按拖动，更多操作菜单也提供删除和排序入口。 */
@OptIn(ExperimentalLayoutApi::class)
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
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) {
    val title = model.alias?.takeIf { it.isNotBlank() } ?: model.ref
    var menuExpanded by remember { mutableStateOf(false) }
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
        modifier = modifier.fillMaxWidth().reorderDragged(reorderState, model.id),
    ) {
        GroupedSection {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (model.alias?.isNotBlank() == true || model.ref != model.name) {
                    Text(
                        if (model.ref != model.name) "${model.name} · ${model.ref}" else model.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = MonoFont,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ModelBadgesRow(model, Modifier.padding(top = 2.dp))
                paramsSummary(model)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            GroupDivider()
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Switch(
                    checked = model.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.semantics { contentDescription = "启用模型 $title" },
                )
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "编辑模型 $title")
                }
                Box(
                    modifier = Modifier.size(UiMetrics.touchTarget).reorderHandle(reorderState, model.id),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.DragIndicator, contentDescription = "长按拖动模型 $title 排序")
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "模型 $title 的更多操作")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("上移") },
                            enabled = onMoveUp != null,
                            onClick = {
                                menuExpanded = false
                                onMoveUp?.invoke()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("下移") },
                            enabled = onMoveDown != null,
                            onClick = {
                                menuExpanded = false
                                onMoveDown?.invoke()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("删除模型", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                if (isOpen) onOpenChange(false)
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderDeleteDialog(title: String, text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    HigAlertDialog(
        onDismissRequest = onDismiss,
        title = { PageTitle(title) },
        text = { Text(text, modifier = Modifier.verticalScroll(rememberScrollState())) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        confirmButton = { TextButton(onClick = onConfirm) { Text("删除", color = MaterialTheme.colorScheme.error) } },
    )
}
@Composable
private fun AddKeyDialog(
    onDismiss: () -> Unit,
    onConfirm: (alias: String, key: String) -> Unit,
) {
    var alias by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    HigAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                if (alias.isBlank() || key.isBlank()) error = "别名和 Key 都不能为空"
                else onConfirm(alias.trim(), key.trim())
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { PageTitle("添加 API Key") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

@OptIn(ExperimentalLayoutApi::class)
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
    HigAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedNew, finalRefs) }, enabled = canConfirm) {
                Text("添加所选")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { PageTitle("选择模型（${fetched.size}）") },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("绑定到「$effectiveKeyAlias」", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "同密钥下已添加的模型不可重复勾选；与其它密钥下同名模型冲突时会要求填写区分名（上游模型 id 不变）。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (refConflict) {
                            Text(
                                "存在重名或已占用的区分名，请修改后再添加",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                        OutlinedTextField(
                            value = filter,
                            onValueChange = { filter = it },
                            label = { Text("搜索模型") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = { checked = checked + selectable.associate { it.id to !allNewSelected } },
                            modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
                        ) {
                            Text(if (allNewSelected) "全不选新模型" else "全选新模型")
                        }
                    }
                }
                items(shown, key = { it.id }) { rm ->
                    val isExisting = rm.id in existingNames
                    val needsRef = rm.id in takenRefs && !isExisting
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isExisting || (checked[rm.id] ?: false),
                            onCheckedChange = { if (!isExisting) checked = checked + (rm.id to it) },
                            enabled = !isExisting,
                            modifier = Modifier.semantics { contentDescription = rm.id },
                        )
                        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                            Text(
                                rm.id + if (isExisting) "（当前密钥已添加）" else "",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 4.dp),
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
        },
    )
}
