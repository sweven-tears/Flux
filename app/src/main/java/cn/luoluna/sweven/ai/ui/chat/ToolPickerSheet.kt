package cn.luoluna.sweven.ai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.tools.FluxTool
import cn.luoluna.sweven.ai.tools.ToolRegistry
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.HigBottomSheet
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.UiMetrics

/** 会话工具选择半窗：开关即时生效并随会话持久化，「管理」跳转工具中心。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolPickerSheet(
    selected: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tools = ToolRegistry.all()
    val (builtIns, customs) = tools.partition { ToolRegistry.isBuiltIn(it.name) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.6f - 48.dp).coerceAtLeast(180.dp)

    HigBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().height(sheetHeight)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiMetrics.pagePadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { PageTitle("选择工具") }
                TextButton(onClick = onManage, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) {
                    Text("管理", style = MaterialTheme.typography.bodyLarge)
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(
                    start = UiMetrics.pagePadding,
                    top = 8.dp,
                    end = UiMetrics.pagePadding,
                    bottom = UiMetrics.sectionSpacing,
                ),
            ) {
                item(key = "description") {
                    Text(
                        "仅本次会话生效；模型支持工具调用时才会实际调用",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
                if (tools.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "暂无已注册工具",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                listOf("内置工具" to builtIns, "自定义工具" to customs).forEach { (title, group) ->
                    if (group.isNotEmpty()) {
                        item(key = "group_$title") {
                            SectionHeading(
                                title,
                                Modifier.padding(
                                    start = 16.dp,
                                    top = if (group === customs && builtIns.isNotEmpty()) UiMetrics.sectionSpacing else 0.dp,
                                    bottom = 8.dp,
                                ),
                            )
                        }
                        itemsIndexed(group, key = { _, tool -> "tool_${tool.name}" }) { index, tool ->
                            ToolPickerRow(
                                tool = tool,
                                checked = tool.name in selected,
                                first = index == 0,
                                last = index == group.lastIndex,
                                onToggle = { onToggle(tool.name, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolPickerRow(
    tool: FluxTool,
    checked: Boolean,
    first: Boolean,
    last: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val topRadius = if (first) 16.dp else 0.dp
    val bottomRadius = if (last) 16.dp else 0.dp
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topRadius, topRadius, bottomRadius, bottomRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UiMetrics.touchTarget)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tool.displayName, style = MaterialTheme.typography.bodyLarge)
                Text(
                    tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = null)
        }
        if (!last) GroupDivider()
    }
}
