package cn.luoluna.sweven.ai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.data.db.PresetEntity
import cn.luoluna.sweven.ai.data.db.ref
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.UiMetrics

/** 预设对话编辑：名称 + 系统提示词（人设）+ 指定模型（可空 = 使用上次模型） */
@Composable
fun PresetDialog(
    existing: PresetEntity?,
    models: List<PickerModel>,
    onDismiss: () -> Unit,
    onSave: (name: String, systemPrompt: String?, providerId: Long?, modelName: String?) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var systemPrompt by remember { mutableStateOf(existing?.systemPrompt ?: "") }
    var selected by remember {
        mutableStateOf(
            existing?.providerId?.let { pid ->
                models.firstOrNull { it.provider.id == pid && it.model.ref == existing?.modelName }
            }
        )
    }
    var showPicker by remember { mutableStateOf(false) }
    var showNameError by remember { mutableStateOf(false) }
    val invalidName = showNameError && name.isBlank()
    val colors = MaterialTheme.colorScheme
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.surfaceContainerLow,
        unfocusedContainerColor = colors.surfaceContainerLow,
        unfocusedBorderColor = colors.outlineVariant,
    )

    HigAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        showNameError = true
                    } else {
                        onSave(name, systemPrompt, selected?.provider?.id, selected?.model?.ref)
                    }
                },
                modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
            ) { Text("保存", style = MaterialTheme.typography.titleMedium) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) {
                Text("取消", style = MaterialTheme.typography.bodyLarge)
            }
        },
        title = { PageTitle(if (existing == null) "新建预设对话" else "编辑预设对话") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称 *") },
                    placeholder = { Text("如：周报助手 / 翻译助手") },
                    singleLine = true,
                    isError = invalidName,
                    supportingText = if (invalidName) {
                        { Text("请填写预设名称") }
                    } else {
                        null
                    },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = fieldColors,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                )
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("系统提示词（人设，可选）") },
                    placeholder = { Text("如：你是一名严谨的技术翻译，只输出译文…") },
                    minLines = 3,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = fieldColors,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                GroupedSection(footer = "点击抽屉中的预设即可用它开新对话") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceContainerLow)
                            .heightIn(min = UiMetrics.touchTarget)
                            .clickable(role = Role.Button) { showPicker = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("指定模型（可选）", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                            Text(
                                selected?.let { it.aggregateId + if (it.enabled) "" else "（已禁用）" }
                                    ?: "未指定（使用上次选择的模型）",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = if (selected != null) MonoFont else null,
                                color = if (selected == null) colors.onSurfaceVariant else colors.primary,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.primary)
                    }
                }
                if (onDelete != null && existing != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) {
                        Text("删除", style = MaterialTheme.typography.bodyLarge, color = colors.error)
                    }
                }
            }
        },
    )

    if (showPicker) {
        ModelPickerSheet(
            onDismiss = { showPicker = false },
            models = models,
            selectedProviderId = selected?.provider?.id,
            selectedModelName = selected?.model?.ref,
            onSelect = {
                selected = it
                showPicker = false
            },
            onGoProviders = { showPicker = false },
        )
    }
}
