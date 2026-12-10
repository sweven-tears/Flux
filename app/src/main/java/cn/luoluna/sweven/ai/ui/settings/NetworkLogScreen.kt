package cn.luoluna.sweven.ai.ui.settings

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.NetworkLogEntity
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.JsonViewer
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import cn.luoluna.sweven.ai.ui.common.isJsonText
import cn.luoluna.sweven.ai.ui.common.prettyJson
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 全局网络日志页：App 发出的每条出站 HTTP 请求（开关在「设置 → 网络设置」打开后开始记录）。
 * 列表按时间倒序；点条目进请求详情页，请求/响应体 JSON 提供树形可视化。
 */
class NetworkLogViewModel(app: Application) : AndroidViewModel(app) {
    private val db = (app as App).database

    val logs: StateFlow<List<NetworkLogEntity>> =
        db.networkLogDao().observeRecent(1000)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clear() = viewModelScope.launch { db.networkLogDao().clear() }
}

private val logTimeFmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())

@Composable
fun NetworkLogScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    vm: NetworkLogViewModel = viewModel(),
) {
    val logs by vm.logs.collectAsStateWithLifecycle()
    var clearConfirm by remember { mutableStateOf(false) }

    FullPageScaffold(
        title = "网络日志",
        onBack = onBack,
        actions = {
            IconButton(onClick = { clearConfirm = true }, modifier = Modifier.size(UiMetrics.touchTarget)) {
                Icon(Icons.Filled.Delete, contentDescription = "清空日志")
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = UiMetrics.contentWidth).fillMaxSize(),
                contentPadding = PaddingValues(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (logs.isEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = UiMetrics.sectionSpacing),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("还没有网络请求记录", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "在「设置 → 网络设置」打开「记录全局网络日志」后，App 发出的请求会记录在这里。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        NetworkLogRow(log = log, onClick = { onOpenDetail(log.id) })
                    }
                }
            }
        }
    }

    if (clearConfirm) {
        HigAlertDialog(
            onDismissRequest = { clearConfirm = false },
            confirmButton = {
                TextButton(onClick = {
                    vm.clear()
                    clearConfirm = false
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { clearConfirm = false }) { Text("取消") } },
            title = { Text("清空网络日志") },
            text = { Text("全部网络请求记录将被删除，无法恢复。确定清空？") },
        )
    }
}

@Composable
private fun NetworkLogRow(log: NetworkLogEntity, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    log.url.substringAfter("://").substringBefore('?'),
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = MonoFont,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${log.method} · ${logTimeFmt.format(Date(log.at))} · ${log.tag}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    buildString {
                        append(log.httpCode?.let { "HTTP $it" } ?: "未收到响应")
                        log.durationMs?.let { append(" · ${fmtMs(it)}") }
                        log.error?.let { append(" · $it") }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (log.ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 请求详情页：基本信息 + 请求头/体 + 响应头/体，JSON 提供树形/原文切换，各段可复制 */
@Composable
fun NetworkLogDetailScreen(id: Long, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    var loaded by remember(id) { mutableStateOf(false) }
    val log by remember(id) {
        app.database.networkLogDao().observeById(id).onEach { loaded = true }
    }.collectAsStateWithLifecycle(initialValue = null)

    FullPageScaffold(title = "请求详情", onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = UiMetrics.contentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                val entry = log
                if (entry == null) {
                    Text(
                        if (loaded) "该记录已被清除" else "加载中…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    InfoSection(entry)
                    entry.requestHeaders?.let { BodySection("请求头", it) }
                    entry.requestBody?.let { BodySection("请求体", it) }
                    entry.responseHeaders?.let { BodySection("响应头", it) }
                    entry.responseBody?.let { BodySection("响应体", it) }
                }
            }
        }
    }
}

@Composable
private fun InfoSection(log: NetworkLogEntity) {
    GroupedSection(title = "基本信息") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoLine("时间", logTimeFmt.format(Date(log.at)))
            InfoLine("类别", log.tag)
            InfoLine("方法", log.method)
            InfoLine(
                "状态",
                log.httpCode?.let { "HTTP $it" } ?: "未收到响应",
                color = if (log.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
            )
            log.durationMs?.let { InfoLine("耗时", fmtMs(it)) }
            InfoLine("URL", log.url)
            CopyButton("复制 URL", log.url)
            log.error?.let { InfoLine("错误", it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont, color = color)
    }
}

/** 请求与响应正文支持树形、原文以及复制。 */
@Composable
private fun BodySection(title: String, text: String) {
    val isJson = remember(text) { isJsonText(text) }
    var showTree by rememberSaveable(title, isJson) { mutableStateOf(isJson) }
    GroupedSection(title = title) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isJson) {
                    TextButton(
                        onClick = { showTree = !showTree },
                        modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
                    ) {
                        Text(if (showTree) "查看原文" else "查看树形")
                    }
                }
                CopyButton("复制$title", prettyJson(text))
            }
            if (isJson && showTree) {
                JsonViewer(text)
            } else {
                MonoTextBlock(prettyJson(text))
            }
        }
    }
}

@Composable
private fun CopyButton(label: String, text: String) {
    val context = LocalContext.current
    IconButton(onClick = { copyText(context, text) }, modifier = Modifier.size(UiMetrics.touchTarget)) {
        Icon(Icons.Filled.ContentCopy, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonoTextBlock(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = MonoFont,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
        )
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Flux", text))
    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
}

/** 耗时显示：850ms / 12s / 1m05s */
private fun fmtMs(ms: Long): String = when {
    ms >= 60_000 -> "${ms / 60_000}m${"%02d".format(Locale.ROOT, (ms % 60_000) / 1000)}s"
    ms >= 10_000 -> "${ms / 1000}s"
    else -> "${ms}ms"
}
