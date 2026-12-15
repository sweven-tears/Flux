package cn.luoluna.sweven.ai.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.ProviderEntity
import cn.luoluna.sweven.ai.ui.common.ReorderState
import cn.luoluna.sweven.ai.ui.common.rememberReorderState
import cn.luoluna.sweven.ai.ui.common.reorderDragged
import cn.luoluna.sweven.ai.ui.common.reorderHandle
import cn.luoluna.sweven.ai.ui.theme.GlassCard as Card
import cn.luoluna.sweven.ai.ui.theme.GlassScaffold as Scaffold
import cn.luoluna.sweven.ai.ui.theme.GlassTopAppBar as TopAppBar
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProviderListScreen(
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as App
    val providers by remember { app.database.providerDao().observeAll() }
        .collectAsStateWithLifecycle(emptyList())
    val models by remember { app.database.modelDao().observeAll() }
        .collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()

    // 拖拽换位后的本地顺序，落库完成前临时覆盖 Flow 数据。
    var localOrder by remember { mutableStateOf<List<ProviderEntity>?>(null) }
    val display = localOrder ?: providers
    val listState = rememberLazyListState()
    val reorderState = rememberReorderState(listState) { fromKey, toKey ->
        val from = display.indexOfFirst { it.id == fromKey }
        val to = display.indexOfFirst { it.id == toKey }
        if (from < 0 || to < 0 || from == to) return@rememberReorderState
        val reordered = display.toMutableList().apply { add(to, removeAt(from)) }
            .mapIndexed { index, p -> p.copy(sortOrder = index) }
        localOrder = reordered
        scope.launch {
            app.database.providerDao().updateAll(reordered)
            localOrder = null
        }
    }

    val modelCount = models.groupingBy { it.providerId }.eachCount()
    val enabledCount = models.filter { it.enabled }.groupingBy { it.providerId }.eachCount()
    val enabledProviders = providers.count { it.enabled }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("模型厂商", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Filled.Add, contentDescription = "添加厂商")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "provider_overview") {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "连接你的 AI 世界",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "统一管理模型连接，让每一次请求各有所长。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                ProviderStat(value = "${providers.size}", label = "已接入厂商")
                                ProviderStat(value = "${models.size}", label = "已配置模型")
                                ProviderStat(value = "${models.count { it.enabled }}", label = "已启用模型")
                            }
                            if (providers.isNotEmpty()) {
                                Text(
                                    "$enabledProviders 家厂商已启用 · 连接状态取自最近一次测试",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (display.isEmpty()) {
                    item(key = "provider_empty") {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), RoundedCornerShape(24.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Dns,
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    "从第一个连接开始",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "选择预设厂商并填写 API Key，或添加自定义接口。接入后即可拉取模型并开始对话。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(onClick = onAdd, modifier = Modifier.padding(top = 4.dp)) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("添加模型厂商", modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    }
                } else {
                    item(key = "provider_section") {
                        Column(
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "我的厂商",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "点击管理模型与密钥 · 长按右侧手柄调整路由顺序",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(display, key = { it.id }) { p ->
                        ProviderCard(
                            p = p,
                            count = modelCount[p.id] ?: 0,
                            enabled = enabledCount[p.id] ?: 0,
                            reorderState = reorderState,
                            modifier = Modifier.animateItem(),
                            onClick = { onOpen(p.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderStat(value: String, label: String) {
    Column(
        modifier = Modifier.widthIn(min = 88.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProviderCard(
    p: ProviderEntity,
    count: Int,
    enabled: Int,
    reorderState: ReorderState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .reorderDragged(reorderState, p.id)
            .alpha(if (p.enabled) 1f else 0.72f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(48.dp).background(
                        brush = Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                            ),
                        ),
                        shape = RoundedCornerShape(16.dp),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        p.alias.trim().firstOrNull()?.uppercase() ?: "F",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    p.alias,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                // 独立的 40dp 手柄保留原有长按排序手势，不占用名称与状态的同一行。
                Box(
                    modifier = Modifier.size(40.dp).reorderHandle(reorderState, p.id),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.DragIndicator,
                        contentDescription = "长按拖动排序",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                p.baseUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProviderBadge("$count 个模型 · $enabled 个启用")
                if (p.isPreset) ProviderBadge("预设厂商")
                if (!p.enabled) ProviderBadge("已停用")
                if (p.circuitOpen) ProviderBadge("已熔断", isError = true)
            }
            TestStatusDot(ok = p.lastTestOk, latencyMs = p.lastTestLatencyMs)
        }
    }
}

@Composable
private fun ProviderBadge(text: String, isError: Boolean = false) {
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.09f)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
fun TestStatusDot(ok: Boolean?, latencyMs: Long?) {
    val color = when (ok) {
        true -> MaterialTheme.colorScheme.primary
        false -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(
            when (ok) {
                true -> if (latencyMs != null) "最近连接成功 · ${latencyMs}ms" else "最近连接成功"
                false -> "最近连接失败"
                null -> "尚未测试连接"
            },
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}
