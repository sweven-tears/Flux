package cn.luoluna.sweven.ai.ui.lan

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.DeviceUsageStat
import cn.luoluna.sweven.ai.data.db.LogStats
import cn.luoluna.sweven.ai.data.db.RequestLogEntity
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import cn.luoluna.sweven.ai.ui.common.formatTokens
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/**
 * 请求日志页：今日整体统计 + 按设备用量 + 最近 200 条请求明细。
 * 数据来自局域网网关的打点（request_logs），用于接入排查与用量感知。
 */
class RequestLogViewModel(app: Application) : AndroidViewModel(app) {
    private val db = (app as App).database

    /** 「今日」起点（本地时区零点） */
    private val todayStart: Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val stats: StateFlow<LogStats> =
        db.requestLogDao().observeStatsSince(todayStart)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LogStats(0, 0, 0, 0))

    val usageByDevice: StateFlow<List<DeviceUsageStat>> =
        db.requestLogDao().observeUsageByDeviceSince(todayStart)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<RequestLogEntity>> =
        db.requestLogDao().observeRecent(200)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 设备备注名，展示时优先于设备 ID */
    val deviceLabels: StateFlow<Map<String, String>> =
        db.authDeviceDao().observeAll()
            .map { list -> list.mapNotNull { d -> d.label?.takeIf { it.isNotBlank() }?.let { d.deviceId to it } }.toMap() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun clear() = viewModelScope.launch { db.requestLogDao().clear() }
}

private val logTimeFmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())

@Composable
fun RequestLogScreen(
    onBack: () -> Unit,
    vm: RequestLogViewModel = viewModel(),
) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val usageByDevice by vm.usageByDevice.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val deviceLabels by vm.deviceLabels.collectAsStateWithLifecycle()
    var clearConfirm by remember { mutableStateOf(false) }

    FullPageScaffold(
        title = "请求日志",
        onBack = onBack,
        actions = {
            IconButton(onClick = { clearConfirm = true }) {
                Icon(Icons.Filled.Delete, contentDescription = "清空日志")
            }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = UiMetrics.contentWidth).fillMaxSize(),
                contentPadding = PaddingValues(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (logs.isNotEmpty()) {
                    item(key = "stats") {
                        GroupedSection(
                            modifier = Modifier.padding(bottom = UiMetrics.sectionSpacing - 8.dp),
                            title = "今日统计",
                            footer = "Token 用量以客户端收到的 usage 为准，上游未返回时不计。",
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("${stats.total} 次请求", style = MaterialTheme.typography.titleLarge)
                                Text("成功 ${stats.okCount} 次 · 失败 ${stats.total - stats.okCount} 次")
                                Text(
                                    "Token 输入 ${formatTokens(stats.promptTokens)} · 输出 ${formatTokens(stats.completionTokens)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (usageByDevice.isNotEmpty()) {
                        item(key = "usage") {
                            GroupedSection(
                                modifier = Modifier.padding(bottom = UiMetrics.sectionSpacing - 8.dp),
                                title = "今日设备用量",
                            ) {
                                usageByDevice.forEachIndexed { index, device ->
                                    if (index > 0) GroupDivider()
                                    Column(
                                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            deviceLabels[device.deviceId] ?: device.deviceId,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            "${device.requests} 次请求 · Token 输入 ${formatTokens(device.promptTokens)} · " +
                                                "输出 ${formatTokens(device.completionTokens)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "recent") {
                    SectionHeading("最近请求", Modifier.padding(horizontal = 16.dp))
                }
                if (logs.isEmpty()) {
                    item(key = "empty") {
                        GroupedSection {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("还没有请求记录", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "局域网设备接入后，每次 /v1/chat/completions 请求（含失败）都会记录在这里。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        LogRow(log = log, deviceLabel = deviceLabels[log.deviceId])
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
            title = { Text("清空请求日志") },
            text = { Text("全部请求记录（含历史）将被删除，无法恢复。") },
        )
    }
}

@Composable
private fun LogRow(log: RequestLogEntity, deviceLabel: String?) {
    var expanded by remember { mutableStateOf(false) }
    val hasDetails = log.error != null || log.ip.isNotBlank()
    val detailAction = if (expanded) "收起请求详情" else "查看请求详情"
    GroupedSection {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = UiMetrics.touchTarget)
                .then(
                    if (hasDetails) {
                        Modifier.clickable(onClickLabel = detailAction, role = Role.Button) { expanded = !expanded }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(log.model, style = MaterialTheme.typography.titleMedium)
            Text(
                if (log.ok) "成功" else "失败",
                style = MaterialTheme.typography.labelLarge,
                color = if (log.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Text(
                "${logTimeFmt.format(Date(log.at))} · ${if (log.stream) "流式" else "非流式"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                buildString {
                    append(deviceLabel ?: log.deviceId)
                    log.via?.let { append(" · $it") }
                    if (log.stream) {
                        log.ttftMs?.let { append(" · 首字 ${fmtMs(it)}") }
                    }
                    log.totalMs?.let { append(" · 共 ${fmtMs(it)}") }
                    if (log.promptTokens != null || log.completionTokens != null) {
                        append(" · ${formatTokens(log.promptTokens ?: 0)}+${formatTokens(log.completionTokens ?: 0)} tok")
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hasDetails) {
                Text(
                    detailAction,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (expanded && hasDetails) {
                GroupDivider(indented = false)
                if (log.ip.isNotBlank()) {
                    Text("IP ${log.ip}", style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
                }
                Text("设备 ${log.deviceId}", style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
                log.error?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (log.ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/** 耗时显示：850ms / 12s / 1m05s */
private fun fmtMs(ms: Long): String = when {
    ms >= 60_000 -> "${ms / 60_000}m${java.util.Locale.ROOT.let { "%02d".format(it, (ms % 60_000) / 1000) }}s"
    ms >= 10_000 -> "${ms / 1000}s"
    else -> "${ms}ms"
}
