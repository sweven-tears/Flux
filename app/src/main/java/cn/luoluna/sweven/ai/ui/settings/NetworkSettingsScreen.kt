package cn.luoluna.sweven.ai.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.SectionCard
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog

@Composable
fun NetworkSettingsScreen(
    onBack: () -> Unit,
    onOpenNetworkLog: () -> Unit,
) {
    val context = LocalContext.current
    val settings = remember { (context.applicationContext as App).settings }
    val userAgent by settings.userAgent.collectAsStateWithLifecycle()
    val defaultUserAgent = settings.defaultUserAgent
    val logRequestsEnabled by settings.logRequestsEnabled.collectAsStateWithLifecycle()
    val networkLogEnabled by settings.networkLogEnabled.collectAsStateWithLifecycle()
    val networkLogKeep by settings.networkLogKeep.collectAsStateWithLifecycle()
    var showUserAgentEdit by remember { mutableStateOf(false) }
    var showLogKeepEdit by remember { mutableStateOf(false) }

    FullPageScaffold(title = "网络设置", onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = "User-Agent") {
                Text(
                    userAgent.ifBlank { defaultUserAgent },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "网络请求的默认 User-Agent；留空或清空后使用：$defaultUserAgent。" +
                        "模型或工具显式配置的 User-Agent 请求头优先。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showUserAgentEdit = true }) { Text("编辑") }
                    TextButton(
                        onClick = { settings.setUserAgent("") },
                        enabled = userAgent.isNotBlank(),
                    ) { Text("恢复默认") }
                }
            }
            SectionCard(title = "局域网") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("记录请求日志", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "记录每次局域网请求的设备、模型、耗时与用量，供「局域网 → 请求日志」页查看",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = logRequestsEnabled,
                        onCheckedChange = { settings.setLogRequestsEnabled(it) },
                    )
                }
            }
            SectionCard(title = "网络日志") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("记录全局网络日志", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "记录 App 发出的每条网络请求（聊天/模型列表/生图/视频任务等）的" +
                                "地址、请求头、请求体与响应；流式响应记录帧原文前缀",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = networkLogEnabled,
                        onCheckedChange = { settings.setNetworkLogEnabled(it) },
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNetworkLog),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("查看网络日志", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "按时间倒序查看每条请求详情，JSON 可视化展开折叠",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("保留条数", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showLogKeepEdit = true }) { Text("$networkLogKeep 条  修改") }
                }
            }
        }
    }

    if (showUserAgentEdit) {
        TextFieldDialog(
            title = "User-Agent（留空使用 $defaultUserAgent）",
            initial = userAgent,
            onDismiss = { showUserAgentEdit = false },
            onValidate = { value ->
                if (value.any { it != '\t' && it !in ' '..'~' }) {
                    "仅支持可见 ASCII 字符、空格和 Tab，不能包含换行"
                } else {
                    null
                }
            },
            onConfirm = { value ->
                settings.setUserAgent(value)
                showUserAgentEdit = false
            },
        )
    }

    if (showLogKeepEdit) {
        TextFieldDialog(
            title = "网络日志保留条数",
            initial = networkLogKeep.toString(),
            onDismiss = { showLogKeepEdit = false },
            onValidate = { v ->
                val n = v.trim().toIntOrNull()
                when {
                    n == null -> "请输入数字"
                    n < 50 || n > 2000 -> "范围 50 ~ 2000 条"
                    else -> null
                }
            },
            onConfirm = { v ->
                v.trim().toIntOrNull()?.let { settings.setNetworkLogKeep(it) }
                showLogKeepEdit = false
            },
        )
    }
}
