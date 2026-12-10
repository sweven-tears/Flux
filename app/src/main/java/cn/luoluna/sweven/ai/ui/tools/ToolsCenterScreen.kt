package cn.luoluna.sweven.ai.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.CustomToolEntity
import cn.luoluna.sweven.ai.data.db.CustomToolKind
import cn.luoluna.sweven.ai.net.ChatJson
import cn.luoluna.sweven.ai.tools.ScriptToolDev
import cn.luoluna.sweven.ai.tools.ToolRegistry
import cn.luoluna.sweven.ai.tools.net.SearchChain
import cn.luoluna.sweven.ai.tools.net.SearchOptions
import cn.luoluna.sweven.ai.tools.net.SearchProviderKind
import cn.luoluna.sweven.ai.tools.net.SearchProviders
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/**
 * 工具中心：内置工具开关设置新会话默认值，自定义工具开关管理注册状态。
 * 单个会话的工具可在聊天输入栏单独调整。
 */
@Composable
fun ToolsCenterScreen(
    onBack: () -> Unit,
    onEditTool: (Long) -> Unit,
) {
    val app = LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()
    val dao = app.database.customToolDao()
    val defaultIdsJson by app.settings.defaultToolIds.collectAsStateWithLifecycle()
    val enabled: Set<String> = defaultIdsJson
        ?.let { raw -> runCatching { ChatJson.json.decodeFromString<List<String>>(raw).toSet() }.getOrNull() }
        ?: emptySet()
    val builtIns = ToolRegistry.builtIns()
    val customTools by dao.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    var pendingDelete by remember { mutableStateOf<CustomToolEntity?>(null) }
    var help by remember { mutableStateOf<Pair<String, String>?>(null) }
    // 脚本开发工具：写操作确认策略（false = create/update/delete 弹窗确认）
    val scriptAutoApprove by app.settings.scriptToolAutoApprove.collectAsStateWithLifecycle()
    val scriptDevEnabled = ScriptToolDev.NAME in enabled

    // 联网搜索配置（工具中心 → 联网搜索）：改配置即时生效，web_search 每次执行时现读
    val searchKind by app.settings.searchProvider.collectAsStateWithLifecycle()
    val searchEndpoint by app.settings.searchEndpoint.collectAsStateWithLifecycle()
    val searchCount by app.settings.searchCount.collectAsStateWithLifecycle()
    val selectedSearchKind = searchKind ?: SearchProviderKind.BING
    var endpointText by remember { mutableStateOf("") }
    var countText by remember { mutableStateOf(searchCount.toString()) }
    var testQuery by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    LaunchedEffect(searchEndpoint) { endpointText = searchEndpoint.orEmpty() }
    LaunchedEffect(searchCount) { countText = searchCount.toString() }

    fun setEnabled(name: String, on: Boolean) {
        val next = if (on) enabled + name else enabled - name
        app.settings.setDefaultToolIds(ChatJson.json.encodeToString(next.sorted()))
    }

    FullPageScaffold(
        title = "工具中心",
        onBack = onBack,
        actions = {
            TextButton(onClick = { onEditTool(NEW_TOOL_ID) }) { Text("新建工具") }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = UiMetrics.contentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                GroupedSection(
                    title = "内置工具",
                    footer = "开启的内置工具会在新建会话中默认勾选。可在聊天输入栏的扳手按钮里按会话调整。",
                ) {
                    if (builtIns.isEmpty()) {
                        Text("暂无已注册工具", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                    builtIns.forEachIndexed { index, tool ->
                        if (index > 0) GroupDivider()
                        ToolToggleRow(
                            title = tool.displayName,
                            checked = tool.name in enabled,
                            onCheckedChange = { setEnabled(tool.name, it) },
                            supportingText = buildString {
                                appendLine(tool.name)
                                append(tool.description)
                                if (tool.needsApproval) append("\n每次调用前需确认。")
                            },
                        )
                    }
                }

                GroupedSection(
                    title = "自定义工具",
                    footer = "支持 HTTP 请求和 JavaScript 脚本。启用后会注册到工具列表，并在新建会话中默认勾选。",
                ) {
                    if (customTools.isEmpty()) {
                        Text(
                            "还没有自定义工具。使用标题栏的「新建工具」添加。",
                            Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    customTools.forEachIndexed { index, entity ->
                        if (index > 0) GroupDivider(indented = false)
                        CustomToolRow(
                            entity = entity,
                            onEdit = { onEditTool(entity.id) },
                            onEnabledChange = { on ->
                                scope.launch { dao.setEnabled(entity.id, on, System.currentTimeMillis()) }
                            },
                            onDelete = { pendingDelete = entity },
                        )
                    }
                }

                GroupedSection(title = "脚本开发工具") {
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            if (scriptDevEnabled) "已加入新会话的默认工具" else "未加入新会话的默认工具",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "可在内置工具中开启。聊天里生成的工具会出现在自定义工具列表中。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = { help = "脚本开发工具" to SCRIPT_TOOL_HELP }) {
                            Text("查看动作与确认说明")
                        }
                    }
                    GroupDivider()
                    ToolToggleRow(
                        title = "写操作免确认",
                        checked = scriptAutoApprove,
                        onCheckedChange = { app.settings.setScriptToolAutoApprove(it) },
                        supportingText = if (scriptAutoApprove) {
                            "新建、修改和删除工具时直接保存改动。"
                        } else {
                            "新建、修改和删除工具时会询问。查看、校验和切换启用状态直接执行。"
                        },
                    )
                }

                GroupedSection(title = "联网搜索", footer = "配置即时生效，搜索请求可在网络日志中查看。") {
                    Text(
                        "搜索源",
                        Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Column(Modifier.selectableGroup()) {
                        SearchProviders.all().forEach { provider ->
                            ToolChoiceRow(
                                title = provider.displayName,
                                selected = selectedSearchKind == provider.kind,
                                onClick = { app.settings.setSearchProvider(provider.kind) },
                            )
                        }
                    }
                    GroupDivider()
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (selectedSearchKind == SearchProviderKind.SEARXNG) {
                            OutlinedTextField(
                                value = endpointText,
                                onValueChange = {
                                    endpointText = it
                                    app.settings.setSearchEndpoint(it)
                                },
                                label = { Text("SearXNG 地址") },
                                singleLine = true,
                                supportingText = {
                                    Text("需开启 JSON 输出。手动确认后可访问局域网地址，本机、回环和链路本地地址除外。导入或旧配置可重新编辑确认。")
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        OutlinedTextField(
                            value = countText,
                            onValueChange = {
                                countText = it
                                it.trim().toIntOrNull()?.let { n -> app.settings.setSearchCount(n) }
                            },
                            label = { Text("默认返回条数") },
                            supportingText = { Text("1 到 10 条") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(onClick = { help = "联网搜索" to SEARCH_HELP }) { Text("查看搜索源说明") }
                    }
                }

                GroupedSection(title = "测试搜索") {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = testQuery,
                            onValueChange = { testQuery = it },
                            label = { Text("测试关键词") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            enabled = !testing && testQuery.isNotBlank(),
                            onClick = {
                                testing = true
                                testResult = null
                                scope.launch {
                                    val options = SearchOptions.fromSettings(app.settings)
                                    testResult = try {
                                        val result = SearchChain.search(options, testQuery, searchCount, null, null)
                                        buildString {
                                            append("命中源：${result.provider}（${result.items.size} 条）\n")
                                            result.items.take(3).forEach { item ->
                                                append("${item.index}. ${item.title}\n   ${item.url}\n")
                                            }
                                        }
                                    } catch (e: Exception) {
                                        "失败：${e.message?.take(300).orEmpty()}"
                                    }
                                    testing = false
                                }
                            },
                        ) { Text(if (testing) "搜索中…" else "测试搜索") }
                        testResult?.let { result -> ToolTestResult(result) }
                    }
                }

                GroupedSection(title = "工具调用说明") {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("工具调用适用于使用 OpenAI 兼容协议且启用了「工具调用」能力的模型。")
                        Text("模型根据需要自动调用选中的工具，调用过程会折叠在回复中。")
                        Text("JavaScript 在无网络、文件和 DOM 的沙箱里运行，单次最长 10 秒。")
                        Text("自定义 HTTP 工具发出的请求可在「设置 → 网络设置 → 网络日志」中查看。")
                    }
                }
            }
        }
    }

    help?.let { (title, message) ->
        HigAlertDialog(
            onDismissRequest = { help = null },
            confirmButton = { TextButton(onClick = { help = null }) { Text("关闭") } },
            title = { Text(title) },
            text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
        )
    }

    pendingDelete?.let { entity ->
        HigAlertDialog(
            onDismissRequest = { pendingDelete = null },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch { dao.deleteById(entity.id) }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
            title = { Text("删除工具") },
            text = { Text("删除「${entity.displayName}」后，它会从工具列表移除。历史会话里的调用记录仍会保留。") },
        )
    }
}

@Composable
private fun CustomToolRow(
    entity: CustomToolEntity,
    onEdit: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .clickable(onClickLabel = "编辑工具", role = Role.Button, onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(entity.displayName, style = MaterialTheme.typography.titleMedium)
        Text(
            "${entity.name} · ${if (entity.kind == CustomToolKind.HTTP) "HTTP 请求" else "JS 脚本"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (entity.description.isNotBlank()) {
            Text(entity.description, style = MaterialTheme.typography.bodyMedium)
        }
        if (entity.needsApproval) {
            Text("每次调用前需确认", style = MaterialTheme.typography.bodyMedium)
        }
        Text("编辑工具", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    ToolToggleRow(title = "启用工具", checked = entity.enabled, onCheckedChange = onEnabledChange)
    TextButton(onClick = onDelete, modifier = Modifier.padding(horizontal = 8.dp)) {
        Text("删除工具", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun ToolToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    supportingText: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            supportingText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun ToolChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
internal fun ToolTestResult(result: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            result,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
            modifier = Modifier.padding(12.dp),
        )
    }
}

private const val SCRIPT_TOOL_HELP = "模型可以在聊天中创建和试运行工具。生成的工具与手动新建的工具使用同一个列表和执行器。\n\n" +
    "create、update、delete 默认弹出确认框。list、get、validate 以及 enable、disable 直接执行。\n\n" +
    "JavaScript 试运行使用无网络、DOM 和文件访问的 QuickJS 沙箱，最长 10 秒。HTTP 试运行会发送实际请求，可在网络日志中查看。"

private const val SEARCH_HELP = "联网搜索无需密钥。默认源为 Bing，失败会回退到 DuckDuckGo。" +
    "自建 SearXNG 需启用 JSON 输出，公共实例可能限流。\n\n" +
    "模型勾选「联网搜索」工具时会使用此配置。搜索失败时会返回各搜索源的原因，可结合「设置 → 网络设置 → 网络日志」排查。"

/** 新建工具的路由参数（编辑页用它区分新建/编辑） */
const val NEW_TOOL_ID = -1L
