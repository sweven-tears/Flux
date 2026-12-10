package cn.luoluna.sweven.ai.ui.lan

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.ButtonDefaults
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
import cn.luoluna.sweven.ai.data.db.AbnormalDecision
import cn.luoluna.sweven.ai.data.db.AbnormalStats
import cn.luoluna.sweven.ai.data.db.AbnormalVia
import cn.luoluna.sweven.ai.data.db.ModelAbnormalEntity
import cn.luoluna.sweven.ai.data.db.ProviderEntity
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.UiMetrics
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
 * 模型异常记录页：模型请求失败（连接失败 / 超时 / HTTP 错误 / 流中断）如实落库的列表，
 * 用户逐条标记「可重试」或「熔断」，结论写回厂商表（retryable / circuitOpen）并立即作用于智能路由。
 * 网关自判的校验失败不在此列——那些不是厂商的问题。
 */
class ModelAbnormalViewModel(app: Application) : AndroidViewModel(app) {
    private val db = (app as App).database
    private val dao = db.modelAbnormalDao()
    private val providerDao = db.providerDao()

    /** 「今日」起点（本地时区零点） */
    private val todayStart: Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val stats: StateFlow<AbnormalStats> =
        dao.observeStats(todayStart, AbnormalDecision.PENDING, AbnormalDecision.BREAK)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AbnormalStats(0, 0, 0))

    val records: StateFlow<List<ModelAbnormalEntity>> =
        dao.observeRecent(300)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 厂商当前状态（别名、手动熔断标记）；记录对应厂商已被删除时不在表中 */
    val providers: StateFlow<Map<Long, ProviderEntity>> =
        providerDao.observeAll()
            .map { list -> list.associateBy { it.id } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /**
     * 当前处于手动熔断状态的厂商。单独列出来是必要的：熔断标记存在厂商表上，
     * 记录清空后若这里不展示，用户就没有入口解除熔断。
     */
    val brokenProviders: StateFlow<List<ProviderEntity>> =
        providerDao.observeAll()
            .map { list -> list.filter { it.circuitOpen } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 标记可重试：解除该厂商的手动熔断并恢复其参与重试链 */
    fun markRetryable(id: Long, providerId: Long) = viewModelScope.launch {
        dao.markDecision(id, AbnormalDecision.RETRYABLE, System.currentTimeMillis())
        providerDao.setCircuitOpen(providerId, false, null)
        providerDao.setRetryable(providerId, true)
    }

    /** 标记熔断：该厂商的全部候选被智能路由直接跳过（同时不再参与重试链） */
    fun markBreak(id: Long, providerId: Long) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        dao.markDecision(id, AbnormalDecision.BREAK, now)
        providerDao.setCircuitOpen(providerId, true, now)
        providerDao.setRetryable(providerId, false)
    }

    /** 直接解除某厂商的熔断（已熔断厂商列表里的入口，不依赖具体某条记录） */
    fun releaseBreaker(providerId: Long) = viewModelScope.launch {
        providerDao.setCircuitOpen(providerId, false, null)
        providerDao.setRetryable(providerId, true)
    }

    fun clear() = viewModelScope.launch { dao.clear() }
}

private val abnormalTimeFmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())

@Composable
fun ModelAbnormalScreen(
    onBack: () -> Unit,
    onOpenProvider: (Long) -> Unit = {},
    vm: ModelAbnormalViewModel = viewModel(),
) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val providers by vm.providers.collectAsStateWithLifecycle()
    val brokenProviders by vm.brokenProviders.collectAsStateWithLifecycle()
    var clearConfirm by remember { mutableStateOf(false) }

    FullPageScaffold(
        title = "模型异常记录",
        onBack = onBack,
        actions = {
            IconButton(onClick = { clearConfirm = true }) {
                Icon(Icons.Filled.Delete, contentDescription = "清空记录")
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
                item(key = "stats") {
                    GroupedSection(
                        modifier = Modifier.padding(bottom = UiMetrics.sectionSpacing - 8.dp),
                        title = "异常统计",
                        footer = "「熔断」会让该厂商的所有候选退出智能路由。「可重试」会解除熔断并恢复重试。",
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("今日 ${stats.today} 条异常", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "待决策 ${stats.pending} 条 · 已熔断 ${stats.broken} 条",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (brokenProviders.isNotEmpty()) {
                    item(key = "breakers") {
                        GroupedSection(
                            modifier = Modifier.padding(bottom = UiMetrics.sectionSpacing - 8.dp),
                            title = "手动熔断中的厂商",
                        ) {
                            brokenProviders.forEachIndexed { index, provider ->
                                if (index > 0) GroupDivider()
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(provider.alias, style = MaterialTheme.typography.titleMedium)
                                    TextButton(onClick = { vm.releaseBreaker(provider.id) }) { Text("解除熔断") }
                                }
                            }
                        }
                    }
                }
                item(key = "recent") {
                    SectionHeading("最近异常", Modifier.padding(horizontal = 16.dp))
                }
                if (records.isEmpty()) {
                    item(key = "empty") {
                        GroupedSection {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("还没有异常记录", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "App 内聊天和局域网请求的连接失败、超时、HTTP 错误或流中断会记录在这里。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(records, key = { it.id }) { record ->
                        AbnormalRow(
                            record = record,
                            provider = providers[record.providerId],
                            onOpenProvider = { onOpenProvider(record.providerId) },
                            onRetryable = { vm.markRetryable(record.id, record.providerId) },
                            onBreak = { vm.markBreak(record.id, record.providerId) },
                        )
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
            title = { Text("清空模型异常记录") },
            text = { Text("历史异常记录将全部删除，无法恢复。厂商当前的熔断和可重试设置会保留。") },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbnormalRow(
    record: ModelAbnormalEntity,
    provider: ProviderEntity?,
    onOpenProvider: () -> Unit,
    onRetryable: () -> Unit,
    onBreak: () -> Unit,
) {
    val response = record.httpCode?.let { "HTTP $it" } ?: "无响应"
    val decision = when (record.decision) {
        AbnormalDecision.RETRYABLE -> "已标记可重试"
        AbnormalDecision.BREAK -> "已标记熔断"
        else -> "待决策"
    }
    GroupedSection {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = UiMetrics.touchTarget)
                .then(
                    if (provider != null) {
                        Modifier.clickable(onClickLabel = "查看厂商", role = Role.Button, onClick = onOpenProvider)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("${record.providerAlias}/${record.modelName}", style = MaterialTheme.typography.titleMedium)
            Text(
                if (record.count > 1) "$response · ${record.count} 次" else response,
                style = MaterialTheme.typography.labelLarge,
                color = if ((record.httpCode ?: 0) >= 400) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                buildString {
                    append(abnormalTimeFmt.format(Date(record.at)))
                    append(if (record.via == AbnormalVia.LAN) " · 局域网" else " · App 内")
                    if (provider == null) {
                        append(" · 厂商已删除")
                    } else {
                        if (provider.circuitOpen) append(" · 厂商已熔断")
                        if (!provider.retryable) append(" · 不参与重试")
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            record.error?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = MonoFont,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (provider != null) {
                Text("查看厂商", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        GroupDivider()
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                decision,
                style = MaterialTheme.typography.labelLarge,
                color = if (record.decision == AbnormalDecision.BREAK) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRetryable, enabled = provider != null) { Text("可重试") }
                TextButton(
                    onClick = onBreak,
                    enabled = provider != null,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("熔断") }
            }
        }
    }
}
