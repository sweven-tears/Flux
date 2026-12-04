package cn.luoluna.sweven.ai.ui.provider

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.net.ProviderProtocol
import cn.luoluna.sweven.ai.ui.common.MonoFont

private val PROTOCOL_OPTIONS = listOf(
    ProviderProtocol.OPENAI to "OpenAI 兼容",
    ProviderProtocol.GEMINI to "Gemini 原生",
    ProviderProtocol.ANTHROPIC to "Claude 原生",
)

/** 自定义选择先编辑草稿，只有确认有效路径后才通知调用方保存。 */
@OptIn(ExperimentalMaterial3Api::class)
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

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
        ) {
            OutlinedTextField(
                value = label,
                onValueChange = {},
                readOnly = true,
                label = { Text("接口协议") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                PROTOCOL_OPTIONS.forEach { (value, optionLabel) ->
                    DropdownMenuItem(
                        text = { Text(optionLabel) },
                        onClick = {
                            expanded = false
                            onProtocolChange(value)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("自定义") },
                    onClick = {
                        expanded = false
                        showCustomEdit = true
                    },
                )
            }
        }
        if (customPath != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "聊天路径：$customPath",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = MonoFont,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { showCustomEdit = true }) { Text("修改路径") }
            }
            Text(
                "自定义仅更改聊天路径；请求体、响应（含流式 SSE）和 Bearer 鉴权沿用 OpenAI 兼容格式。模型列表仍使用 /models。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ProviderProtocol.customPathError(customPath)?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义协议") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "仅自定义聊天接口相对路径。请求体、响应（含流式 SSE）和 Bearer Token 鉴权须兼容 OpenAI Chat Completions。模型列表仍使用 /models，生图、视频等接口保持原有规则。",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("聊天接口相对路径") },
                    placeholder = { Text("/chat/completions 或 /api/chat") },
                    singleLine = true,
                    isError = pathError != null,
                    supportingText = {
                        Text(pathError ?: "可省略开头的 /；支持英文字母、数字和 / - _ . ~，不支持百分号编码。")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "路径会追加到 Base URL 后，并保留已有路径前缀。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                resolvedUrl?.getOrNull()?.let { url ->
                    Text(url, style = MaterialTheme.typography.bodySmall, fontFamily = MonoFont)
                }
                baseError?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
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
