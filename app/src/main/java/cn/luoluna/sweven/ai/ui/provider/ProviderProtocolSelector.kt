package cn.luoluna.sweven.ai.ui.provider

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.net.ProviderProtocol
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.UiMetrics

private val PROTOCOL_OPTIONS = listOf(
    ProviderProtocol.OPENAI to "OpenAI 兼容",
    ProviderProtocol.GEMINI to "Gemini 原生",
    ProviderProtocol.ANTHROPIC to "Claude 原生",
)

/** 自定义选择先编辑草稿，只有确认有效路径后才通知调用方保存。 */
@Composable
fun ProviderProtocolSelector(
    protocol: String,
    baseUrl: String,
    onProtocolChange: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var showCustomEdit by remember(protocol) { mutableStateOf(false) }
    val customPath = ProviderProtocol.customPath(protocol)
    val label = if (customPath != null) "自定义" else
        PROTOCOL_OPTIONS.firstOrNull { it.first == protocol }?.second ?: "OpenAI 兼容"

    Column {
        Box(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = UiMetrics.touchTarget)
                    .clickable(role = Role.Button, onClickLabel = "选择接口协议") { expanded = true }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("接口协议", style = MaterialTheme.typography.bodyLarge)
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                PROTOCOL_OPTIONS.forEach { (value, optionLabel) ->
                    ProtocolMenuItem(optionLabel, selected = label == optionLabel) {
                        expanded = false
                        onProtocolChange(value)
                    }
                }
                ProtocolMenuItem("自定义", selected = customPath != null) {
                    expanded = false
                    showCustomEdit = true
                }
            }
        }
        if (customPath != null) {
            GroupDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("聊天路径", style = MaterialTheme.typography.bodyLarge)
                Text(customPath, style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
                Text(
                    "请求体、流式响应和 Bearer 鉴权沿用 OpenAI 兼容格式。模型列表使用 /models。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProviderProtocol.customPathError(customPath)?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(
                onClick = { showCustomEdit = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
            ) { Text("修改路径") }
        }
    }

    if (showCustomEdit) {
        CustomProtocolDialog(
            initialPath = customPath ?: ProviderProtocol.DEFAULT_CHAT_PATH,
            baseUrl = baseUrl,
            onDismiss = { showCustomEdit = false },
            onConfirm = { value ->
                onProtocolChange(value)
                showCustomEdit = false
            },
        )
    }
}

@Composable
private fun ProtocolMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        modifier = Modifier.heightIn(min = UiMetrics.touchTarget).semantics { this.selected = selected },
        trailingIcon = if (selected) {{ Icon(Icons.Filled.Check, contentDescription = null) }} else null,
    )
}

@Composable
private fun CustomProtocolDialog(
    initialPath: String,
    baseUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var path by remember(initialPath) { mutableStateOf(initialPath) }
    val pathError = ProviderProtocol.customPathError(path)
    val resolvedUrl = if (pathError == null) runCatching {
        ProviderProtocol.openAiChatUrl(baseUrl, ProviderProtocol.custom(path))
    } else null
    val baseError = resolvedUrl?.exceptionOrNull()?.message
    HigAlertDialog(
        onDismissRequest = onDismiss,
        title = { PageTitle("自定义协议") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("聊天接口相对路径") },
                    placeholder = { Text("/chat/completions") },
                    singleLine = true,
                    isError = pathError != null,
                    supportingText = {
                        Text(pathError ?: "可省略开头的 /。支持英文字母、数字及 / - _ . ~。")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                resolvedUrl?.getOrNull()?.let { url ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("聊天请求地址", style = MaterialTheme.typography.titleSmall)
                        Text(url, style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
                    }
                }
                baseError?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "路径会追加到 Base URL 并保留已有前缀。聊天请求和 Bearer Token 鉴权需兼容 OpenAI Chat Completions。模型列表使用 /models。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(ProviderProtocol.custom(path)) },
                enabled = pathError == null && resolvedUrl?.isSuccess == true,
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
