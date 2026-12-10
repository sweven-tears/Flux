package cn.luoluna.sweven.ai.ui.chat.style

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.UiMetrics

/** 自定义样式 JSON 编辑框。校验通过后才可保存，未填写的字段继承默认值。 */
@Composable
fun StyleJsonDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
) {
    val template = remember { ChatStyleCodec.encode(ChatStylePreset.FLAT.config()) }
    var text by remember { mutableStateOf(initial.ifBlank { template }) }
    val valid = remember(text) { ChatStyleCodec.decode(text) != null }
    val colors = MaterialTheme.colorScheme
    HigAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onSave(text) },
                enabled = valid,
                modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
            ) { Text("保存", style = MaterialTheme.typography.titleMedium) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) {
                Text("取消", style = MaterialTheme.typography.bodyLarge)
            }
        },
        title = { PageTitle("自定义样式 JSON") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "只填写要改的字段。缺省字段和无效的枚举值会使用默认值。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("样式 JSON") },
                    isError = !valid,
                    supportingText = if (!valid) {
                        { Text("JSON 格式错误，无法保存") }
                    } else {
                        null
                    },
                    minLines = 6,
                    maxLines = 10,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainerLow,
                        unfocusedContainerColor = colors.surfaceContainerLow,
                        errorContainerColor = colors.surfaceContainerLow,
                        unfocusedBorderColor = colors.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                GroupedSection {
                    StyleActionRow("填入默认模板", onClick = { text = template })
                    GroupDivider()
                    StyleActionRow("清除自定义", destructive = true, onClick = onReset)
                }
            }
        },
    )
}
