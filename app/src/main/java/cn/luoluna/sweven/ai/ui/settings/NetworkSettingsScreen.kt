package cn.luoluna.sweven.ai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.net.NetworkUserAgent
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog
import cn.luoluna.sweven.ai.ui.common.UiMetrics

@Composable
fun NetworkSettingsScreen(
    onBack: () -> Unit,
    onOpenNetworkLog: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val settings = remember { (context.applicationContext as App).settings }
    var userAgent by rememberSaveable { mutableStateOf(settings.userAgent.value) }
    val userAgentInvalid = !NetworkUserAgent.isValid(userAgent)
    val defaultUserAgent = settings.defaultUserAgent
    val logRequestsEnabled by settings.logRequestsEnabled.collectAsStateWithLifecycle()
    val networkLogEnabled by settings.networkLogEnabled.collectAsStateWithLifecycle()
    val networkLogKeep by settings.networkLogKeep.collectAsStateWithLifecycle()
    var showLogKeepEdit by remember { mutableStateOf(false) }

    FullPageScaffold(title = "网络设置", onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = UiMetrics.contentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                GroupedSection(
                    title = "请求标识",
                    footer = "留空时使用默认 User-Agent。模型或工具显式配置的 User-Agent 请求头优先。",
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        OutlinedTextField(
                            value = userAgent,
                            onValueChange = { value ->
                                userAgent = value
                                if (NetworkUserAgent.isValid(value)) settings.setUserAgent(value)
                            },
                            label = { Text("User-Agent") },
                            placeholder = { Text(defaultUserAgent) },
                            singleLine = true,
                            isError = userAgentInvalid,
                            supportingText = if (userAgentInvalid) {
                                { Text("仅支持可见 ASCII 字符、空格和 Tab，不能包含换行") }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            modifier = Modifier.align(Alignment.End).heightIn(min = UiMetrics.touchTarget),
                            onClick = {
                                userAgent = ""
                                settings.setUserAgent("")
                                focusManager.clearFocus()
                            },
                        ) {
                            Text("重置")
                        }
                    }
                }
                GroupedSection(title = "局域网") {
                    SettingsSwitchRow(
                        title = "记录请求日志",
                        checked = logRequestsEnabled,
                        summary = "记录设备、模型、耗时与用量，在「局域网 → 设备管理 → 请求日志」查看。",
                        onCheckedChange = settings::setLogRequestsEnabled,
                    )
                }
                GroupedSection(title = "全局网络日志") {
                    SettingsSwitchRow(
                        title = "记录全局网络日志",
                        checked = networkLogEnabled,
                        summary = "记录 App 发出的网络请求及响应。流式响应会记录帧原文前缀。",
                        onCheckedChange = settings::setNetworkLogEnabled,
                    )
                    GroupDivider()
                    SettingsEntryRow(
                        title = "查看网络日志",
                        summary = "按时间倒序查看请求详情，可展开和折叠 JSON。",
                        onClick = onOpenNetworkLog,
                    )
                    GroupDivider()
                    SettingsEntryRow(
                        title = "保留条数",
                        value = "$networkLogKeep 条",
                        onClick = { showLogKeepEdit = true },
                    )
                }
            }
        }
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
