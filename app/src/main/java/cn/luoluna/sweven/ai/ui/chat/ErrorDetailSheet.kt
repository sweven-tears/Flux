package cn.luoluna.sweven.ai.ui.chat

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.data.repo.label
import cn.luoluna.sweven.ai.net.SensitiveDataRedactor
import cn.luoluna.sweven.ai.ui.common.HigBottomSheet
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.UiMetrics

/** 错误详情半窗：展示错误分类、HTTP 状态与响应体，支持选择响应文本或复制全部。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrorDetailSheet(error: ChatError, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val message = remember(error) { SensitiveDataRedactor.redactText(error.message) }
    val body = remember(error) {
        error.rawBody?.takeIf { it.isNotBlank() }?.let { SensitiveDataRedactor.redactUpstreamError(it) }
    }
    val colors = MaterialTheme.colorScheme
    val groupStyle = Modifier
        .fillMaxWidth()
        .background(colors.surfaceContainerLow, MaterialTheme.shapes.medium)
        .padding(16.dp)

    HigBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiMetrics.pagePadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { PageTitle("错误详情") }
                TextButton(
                    onClick = {
                        copyMessageText(context, SensitiveDataRedactor.redactText(error.detailText()))
                        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
                ) { Text("复制全部", style = MaterialTheme.typography.bodyLarge) }
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = UiMetrics.pagePadding)
                    .padding(top = 8.dp, bottom = UiMetrics.sectionSpacing),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                Column(groupStyle, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    error.kind?.let { kind ->
                        Text(kind.label(), style = MaterialTheme.typography.titleSmall, color = colors.error)
                    }
                    error.httpCode?.let {
                        Text(
                            "HTTP $it",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error,
                            fontFamily = MonoFont,
                        )
                    }
                    Text(message, style = MaterialTheme.typography.bodyLarge)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading("上游原始响应", Modifier.padding(horizontal = 16.dp))
                    SelectionContainer {
                        Text(
                            body ?: "（无响应体）",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = if (body != null) MonoFont else null,
                            color = if (body != null) colors.onSurface else colors.onSurfaceVariant,
                            modifier = groupStyle,
                        )
                    }
                }
            }
        }
    }
}
