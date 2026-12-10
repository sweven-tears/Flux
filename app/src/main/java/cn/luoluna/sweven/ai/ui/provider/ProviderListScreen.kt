package cn.luoluna.sweven.ai.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.ProviderEntity
import cn.luoluna.sweven.ai.ui.common.HigTopBar
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.ReorderState
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import cn.luoluna.sweven.ai.ui.common.rememberReorderState
import cn.luoluna.sweven.ai.ui.common.reorderDragged
import cn.luoluna.sweven.ai.ui.common.reorderHandle
import kotlinx.coroutines.launch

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

    // 拖拽换位后的本地顺序，落库完成前临时覆盖 Flow 数据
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HigTopBar(
                title = { PageTitle("模型厂商") },
                actions = {
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Filled.Add, contentDescription = "添加厂商")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = UiMetrics.contentWidth).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(horizontal = UiMetrics.pagePadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (display.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ) {
                                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.padding(16.dp))
                            }
                            Text("还没有模型厂商", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                            Text(
                                "添加预设厂商（填 API Key 即用）或自定义厂商，随后即可拉取模型列表并开始对话",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(onClick = onAdd, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) {
                                Text("添加厂商")
                            }
                        }
                    }
                }
                items(display, key = { it.id }) { p ->
                    ProviderRow(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderRow(
    p: ProviderEntity,
    count: Int,
    enabled: Int,
    reorderState: ReorderState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().reorderDragged(reorderState, p.id),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(p.alias, style = MaterialTheme.typography.titleMedium)
                Text(
                    p.baseUrl,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("模型 $count 个（启用 $enabled）", style = MaterialTheme.typography.bodySmall)
                    if (p.isPreset) Text("预设", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!p.enabled) Text("已停用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                TestStatusDot(ok = p.lastTestOk, latencyMs = p.lastTestLatencyMs)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp).size(20.dp),
            )
            ProviderReorderHandle(reorderState, p.id)
        }
    }
}

@Composable
internal fun ProviderReorderHandle(state: ReorderState, key: Any) {
    Box(
        modifier = Modifier.size(UiMetrics.touchTarget).reorderHandle(state, key),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.DragIndicator,
            contentDescription = "长按拖动排序",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun TestStatusDot(ok: Boolean?, latencyMs: Long?) {
    val status = when (ok) {
        true -> "连接测试通过"
        false -> "连接测试失败"
        null -> "尚未测试连接"
    }
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(
                    color = when (ok) {
                        true -> MaterialTheme.colorScheme.primary
                        false -> MaterialTheme.colorScheme.error
                        null -> MaterialTheme.colorScheme.outline
                    },
                    shape = CircleShape,
                )
                .semantics { contentDescription = status },
        )
        if (ok == true && latencyMs != null) {
            Text(
                "${latencyMs}ms",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
