package cn.luoluna.sweven.ai.ui.provider

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import cn.luoluna.sweven.ai.data.db.ApiKeyEntity
import cn.luoluna.sweven.ai.data.db.ProviderEntity
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import cn.luoluna.sweven.ai.ui.common.maskKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 一次余额请求的状态：按密钥 id（厂商级查询用 null）分别记录 */
private sealed interface BalanceState {
    data object Loading : BalanceState
    data class Ok(val value: String) : BalanceState
    data class Err(val message: String) : BalanceState
}

/** 输入框改动到落库的防抖间隔（每敲一个字就写库会让数据库反复回推、光标抖动） */
private const val CONFIG_SAVE_DEBOUNCE_MS = 400L

/**
 * 账户余额：厂商级的余额查询配置与结果。
 * 配置项（URL / Header / 结果 JSON 键）持久化在 [ProviderEntity] 上，
 * 支持 {{baseUrl}} 与 {{apiKey}} 变量；多密钥独立查询时每把密钥各查一次。
 */
@Composable
fun BalanceScreen(id: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    val scope = rememberCoroutineScope()

    val provider by remember(id) { app.database.providerDao().observeById(id) }
        .collectAsStateWithLifecycle(initialValue = null)
    val keys by remember(id) { app.database.apiKeyDao().observeForProvider(id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val p = provider ?: run {
        FullPageScaffold(title = "账户余额", onBack = onBack) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("加载中…")
            }
        }
        return
    }

    var results by remember(id) { mutableStateOf<Map<Long?, BalanceState>>(emptyMap()) }
    // 编辑中的配置：本地状态为主，防抖后落库（避免逐字写库导致输入回弹）
    var urlText by remember(id) { mutableStateOf(p.balanceUrl) }
    var headers by remember(id) { mutableStateOf(parseBalanceHeaders(p.balanceHeaders)) }
    var jsonKeyText by remember(id) { mutableStateOf(p.balanceJsonKey) }

    LaunchedEffect(urlText) {
        delay(CONFIG_SAVE_DEBOUNCE_MS)
        app.database.providerDao().setBalanceUrl(id, urlText)
    }
    LaunchedEffect(headers) {
        delay(CONFIG_SAVE_DEBOUNCE_MS)
        app.database.providerDao().setBalanceHeaders(id, encodeBalanceHeaders(headers))
    }
    LaunchedEffect(jsonKeyText) {
        delay(CONFIG_SAVE_DEBOUNCE_MS)
        app.database.providerDao().setBalanceJsonKey(id, jsonKeyText)
    }

    // 单值模式使用的密钥：当前启用的，否则第一把
    val singleKey = keys.firstOrNull { it.id == p.activeKeyId } ?: keys.firstOrNull()

    fun query(target: ApiKeyEntity?) {
        val slot: Long? = if (p.balancePerKey) target?.id else null
        val headerText = encodeBalanceHeaders(headers)
        results = results + (slot to BalanceState.Loading)
        scope.launch {
            // 先落库编辑中的配置，再按同一份配置发请求，避免刷新用到旧值
            app.database.providerDao().setBalanceUrl(id, urlText)
            app.database.providerDao().setBalanceHeaders(id, headerText)
            app.database.providerDao().setBalanceJsonKey(id, jsonKeyText)
            app.providerClient.fetchBalance(
                baseUrl = p.baseUrl,
                apiKey = target?.key,
                urlTemplate = urlText,
                headersTemplate = headerText,
                jsonKey = jsonKeyText,
            ).onSuccess { value ->
                results = results + (slot to BalanceState.Ok(value))
            }.onFailure { e ->
                results = results + (slot to BalanceState.Err(e.message ?: "查询失败"))
            }
        }
    }

    fun refreshAll() {
        if (p.balancePerKey) {
            if (keys.isEmpty()) query(null) else keys.forEach { query(it) }
        } else {
            query(singleKey)
        }
    }

    FullPageScaffold(title = "账户余额", onBack = onBack) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = UiMetrics.contentWidth).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
                contentPadding = PaddingValues(horizontal = UiMetrics.pagePadding, vertical = 16.dp),
            ) {
                item(key = "switches") {
                    GroupedSection(title = "查询设置") {
                        BalanceToggleRow(
                            title = "获取账户余额",
                            subtitle = "关闭后隐藏查询结果，已填写的配置会保留",
                            checked = p.balanceEnabled,
                            onCheckedChange = { on ->
                                scope.launch { app.database.providerDao().update(p.copy(balanceEnabled = on)) }
                            },
                        )
                        GroupDivider()
                        BalanceToggleRow(
                            title = "多密钥独立查询",
                            subtitle = if (p.balancePerKey) "分别查看每把密钥的余额" else "使用当前默认密钥查询",
                            checked = p.balancePerKey,
                            enabled = p.balanceEnabled,
                            onCheckedChange = { on ->
                                results = emptyMap()
                                scope.launch { app.database.providerDao().update(p.copy(balancePerKey = on)) }
                            },
                        )
                    }
                }

                item(key = "results") {
                    GroupedSection(title = "查询结果") {
                        if (!p.balanceEnabled || keys.isEmpty()) {
                            Text(
                                if (!p.balanceEnabled) "开启「获取账户余额」后可查询" else "尚未配置 API Key",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else if (p.balancePerKey) {
                            keys.forEachIndexed { index, k ->
                                if (index > 0) GroupDivider()
                                BalanceResultRow(
                                    title = k.alias,
                                    subtitle = maskKey(k.key),
                                    state = results[k.id],
                                    onRefresh = { query(k) },
                                )
                            }
                        } else {
                            BalanceResultRow(
                                title = "当前余额",
                                subtitle = singleKey?.let { "使用密钥：${it.alias}" } ?: "使用默认密钥",
                                state = results[null],
                                onRefresh = { query(singleKey) },
                            )
                        }
                        GroupDivider()
                        TextButton(
                            onClick = { refreshAll() },
                            enabled = p.balanceEnabled,
                            modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                        ) { Text("全部刷新") }
                    }
                }

                item(key = "config") {
                    GroupedSection(title = "接口配置") {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = urlText,
                                onValueChange = { urlText = it },
                                label = { Text("URL") },
                                supportingText = { Text("支持 {{baseUrl}} 和 {{apiKey}}。相对路径会追加到 Base URL。") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = jsonKeyText,
                                onValueChange = { jsonKeyText = it },
                                label = { Text("结果 JSON 键") },
                                placeholder = { Text("如 data.total_usage") },
                                supportingText = { Text("支持点分路径和数组下标，如 data[0].balance。留空时显示原始响应。") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        GroupDivider()
                        HeaderEditor(headers = headers, onChange = { headers = it })
                        GroupDivider()
                        TextButton(
                            onClick = {
                                urlText = ProviderEntity.DEFAULT_BALANCE_URL
                                headers = parseBalanceHeaders(ProviderEntity.DEFAULT_BALANCE_HEADERS)
                                jsonKeyText = ProviderEntity.DEFAULT_BALANCE_JSON_KEY
                                results = emptyMap()
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                        ) { Text("重置为默认") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun BalanceResultRow(
    title: String,
    subtitle: String,
    state: BalanceState?,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.size(UiMetrics.touchTarget), contentAlignment = Alignment.Center) {
                if (state is BalanceState.Loading) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新$title")
                    }
                }
            }
        }
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            when (state) {
                null -> Text(
                    "尚未查询",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is BalanceState.Loading -> Text(
                    "查询中…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is BalanceState.Ok -> Text(
                    state.value,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = MonoFont,
                    color = MaterialTheme.colorScheme.primary,
                )
                is BalanceState.Err -> Text(
                    state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun HeaderEditor(
    headers: List<Pair<String, String>>,
    onChange: (List<Pair<String, String>>) -> Unit,
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading("请求头")
        Text(
            "支持 {{baseUrl}} 和 {{apiKey}}。API 密钥会随使用它的请求头发送到查询 URL。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        headers.forEachIndexed { index, (name, value) ->
            if (index > 0) GroupDivider(indented = false)
            OutlinedTextField(
                value = name,
                onValueChange = { v ->
                    onChange(headers.toMutableList().also { it[index] = v to value })
                },
                label = { Text("Header 名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = value,
                onValueChange = { v ->
                    onChange(headers.toMutableList().also { it[index] = name to v })
                },
                label = { Text("Header 值") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                onClick = { onChange(headers.toMutableList().also { it.removeAt(index) }) },
                modifier = Modifier.align(Alignment.End).heightIn(min = UiMetrics.touchTarget),
            ) { Text("删除 Header", color = MaterialTheme.colorScheme.error) }
        }
        TextButton(
            onClick = { onChange(headers + ("" to "")) },
            modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
        ) { Text("添加 Header") }
    }
}

/** "Name: Value" 每行一条 → 行列表（空行忽略，值里允许出现冒号） */
internal fun parseBalanceHeaders(text: String?): List<Pair<String, String>> {
    if (text.isNullOrBlank()) return emptyList()
    return text.lines().mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val idx = line.indexOf(':')
        if (idx <= 0) line.trim() to "" else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
    }
}

internal fun encodeBalanceHeaders(list: List<Pair<String, String>>): String =
    list.filter { it.first.isNotBlank() }
        .joinToString("\n") { (name, value) -> "${name.trim()}: ${value.trim()}" }
