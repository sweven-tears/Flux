package cn.luoluna.sweven.ai.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import cn.luoluna.sweven.ai.ui.common.ConfirmDialog
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.InfoIconWithPopup
import cn.luoluna.sweven.ai.ui.common.ModalityTag
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.SectionCard
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/**
 * 工具中心：管理本地工具。
 *
 * - 内置工具：开关即全局默认（`AppSettings.defaultToolIds`），新建会话默认勾选
 * - 自定义工具：启用开关写 `custom_tools.enabled`（与全局默认解耦）——启用即注册进注册表并默认勾选进新会话；
 *   禁用后从注册表移除（工具中心仍可编辑/试运行）。列表直接读 DAO，所以禁用项也能看到
 * - 单个会话的勾选在聊天输入栏的扳手按钮里调整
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
    // 脚本开发工具：写操作确认策略（false = create/update/delete 弹窗确认）
    val scriptAutoApprove by app.settings.scriptToolAutoApprove.collectAsStateWithLifecycle()
    val scriptDevEnabled = ScriptToolDev.NAME in enabled

    // 联网搜索配置（工具中心 → 联网搜索）：改配置即时生效，web_search 每次执行时现读
    val searchKind by app.settings.searchProvider.collectAsStateWithLifecycle()
    val searchEndpoint by app.settings.searchEndpoint.collectAsStateWithLifecycle()
    val searchCount by app.settings.searchCount.collectAsStateWithLifecycle()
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

    FullPageScaffold(title = "工具中心", onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = "内置工具") {
                Text(
                    "为新会话设置默认工具；可在聊天中单独调整。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                if (builtIns.isEmpty()) {
                    Text(
                        "暂无已注册工具",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                builtIns.forEach { tool ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tool.displayName, style = MaterialTheme.typography.bodyLarge)
                                InfoIconWithPopup(
                                    title = tool.displayName,
                                    text = buildString {
                                        append(tool.description)
                                        append("\n\n函数名：")
                                        append(tool.name)
                                        if (tool.needsApproval) append("\n该工具每次调用前都会弹窗确认")
                                    },
                                )
                            }
                            Text(
                                tool.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = tool.name in enabled,
                            onCheckedChange = { setEnabled(tool.name, it) },
                        )
                    }
                }
            }

            SectionCard(
                title = "脚本开发工具",
                actions = {
                    InfoIconWithPopup(
                        title = "脚本开发工具",
                        text = "可在聊天中创建、修改和试运行自定义工具。新建、修改、删除默认需要确认，启用和停用直接生效。\n\n" +
                            "JS 在沙箱内运行；HTTP 试运行会发出真实请求。",
                    )
                },
            ) {
                Text(
                    if (scriptDevEnabled) "已开启" else "未开启 · 可在「内置工具」中启用",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (scriptDevEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("写操作免确认", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "开启后模型可直接新建、修改或删除工具。仅在信任模型时开启。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = scriptAutoApprove,
                        onCheckedChange = { app.settings.setScriptToolAutoApprove(it) },
                    )
                }
            }

            SectionCard(
                title = "联网搜索",
                actions = {
                    InfoIconWithPopup(
                        title = "联网搜索",
                        text = "聊天中启用「联网搜索」后生效。默认使用 Bing，失败时回退 DuckDuckGo；可在此测试所选来源。",
                    )
                },
            ) {
                Text(
                    "搜索源",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    SearchProviders.all().forEach { provider ->
                        FilterChip(
                            selected = (searchKind ?: SearchProviderKind.BING) == provider.kind,
                            onClick = { app.settings.setSearchProvider(provider.kind) },
                            label = { Text(provider.displayName) },
                        )
                    }
                }
                if ((searchKind ?: SearchProviderKind.BING) == SearchProviderKind.SEARXNG) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = endpointText,
                        onValueChange = {
                            endpointText = it
                            app.settings.setSearchEndpoint(it)
                        },
                        label = { Text("SearXNG 实例地址") },
                        singleLine = true,
                        supportingText = { Text("需开启 json 输出；手动修改后可访问 LAN，禁止本机/回环/链路本地。导入或旧配置请重新编辑确认。") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = countText,
                    onValueChange = {
                        countText = it
                        it.trim().toIntOrNull()?.let { n -> app.settings.setSearchCount(n) }
                    },
                    label = { Text("默认返回条数（1-10）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = testQuery,
                    onValueChange = { testQuery = it },
                    label = { Text("测试关键词") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Spacer(Modifier.height(0.dp))
                }
                testResult?.let { result ->
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            result,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFont),
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }

            SectionCard(
                title = "自定义工具",
                actions = {
                    TextButton(onClick = { onEditTool(NEW_TOOL_ID) }) { Text("新建工具") }
                },
            ) {
                Text(
                    "启用的 HTTP 或 JS 工具会默认加入新会话。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                if (customTools.isEmpty()) {
                    Text(
                        "还没有自定义工具，点右上角「新建工具」开始",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                customTools.forEach { entity ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditTool(entity.id) }
                            .padding(vertical = 6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entity.displayName, style = MaterialTheme.typography.bodyLarge)
                                ModalityTag(if (entity.kind == CustomToolKind.HTTP) "HTTP" else "JS")
                                InfoIconWithPopup(
                                    title = entity.displayName,
                                    text = buildString {
                                        if (entity.description.isNotBlank()) {
                                            append(entity.description)
                                            append("\n\n")
                                        }
                                        append("函数名：")
                                        append(entity.name)
                                        append("\n执行方式：")
                                        append(if (entity.kind == CustomToolKind.HTTP) "HTTP 请求" else "JS 脚本")
                                        if (entity.needsApproval) append("\n该工具每次调用前都会弹窗确认")
                                    },
                                )
                            }
                            Text(
                                entity.name + if (entity.enabled) "" else "（已禁用）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = entity.enabled,
                            onCheckedChange = { on ->
                                scope.launch {
                                    dao.setEnabled(entity.id, on, System.currentTimeMillis())
                                }
                            },
                        )
                        IconButton(onClick = { pendingDelete = entity }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "删除 ${entity.displayName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

        }
    }

    pendingDelete?.let { entity ->
        ConfirmDialog(
            title = "删除工具",
            text = "删除「${entity.displayName}」后，它会从工具列表移除；历史会话里的调用记录仍保留。确定删除？",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                scope.launch { dao.deleteById(entity.id) }
            },
        )
    }
}

/** 新建工具的路由参数（编辑页用它区分新建/编辑） */
const val NEW_TOOL_ID = -1L
