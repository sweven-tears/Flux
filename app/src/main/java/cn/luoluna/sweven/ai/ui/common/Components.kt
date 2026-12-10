package cn.luoluna.sweven.ai.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.data.db.ModelEntity

object UiMetrics {
    val pagePadding = 20.dp
    val contentWidth = 720.dp
    val sectionSpacing = 24.dp
    val touchTarget = 48.dp
}

@Composable
fun SectionHeading(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        modifier = modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
fun GroupedSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) SectionHeading(title, Modifier.padding(horizontal = 16.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(content = content)
        }
        if (footer != null) {
            Text(
                text = footer,
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun GroupDivider(indented: Boolean = true) {
    HorizontalDivider(
        modifier = if (indented) Modifier.padding(start = 16.dp) else Modifier,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

object ModalityLabel {
    const val TEXT = "文本"
    const val IMAGE = "图像"
    const val VIDEO = "视频"
}

fun inputTags(m: ModelEntity): List<String> = buildList {
    if (m.inputText) add(ModalityLabel.TEXT)
    if (m.inputImage) add(ModalityLabel.IMAGE)
    if (m.inputVideo) add(ModalityLabel.VIDEO)
}

fun outputTags(m: ModelEntity): List<String> = buildList {
    if (m.outputText) add(ModalityLabel.TEXT)
    if (m.outputImage) add(ModalityLabel.IMAGE)
    if (m.outputVideo) add(ModalityLabel.VIDEO)
}

/** 高级参数摘要，如 "温度 0.7 · top_p 0.9 · max_tokens 4096"，无配置返回 null */
fun paramsSummary(m: ModelEntity): String? = buildList {
    m.temperature?.let { add("温度 $it") }
    m.topP?.let { add("top_p $it") }
    m.maxTokens?.let { add("max_tokens $it") }
    m.presencePenalty?.let { add("presence $it") }
    m.frequencyPenalty?.let { add("frequency $it") }
}.takeIf { it.isNotEmpty() }?.joinToString(" · ")

@Composable
fun ModalityTag(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondaryContainer) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color,
        contentColor = when (color) {
            MaterialTheme.colorScheme.primaryContainer -> MaterialTheme.colorScheme.onPrimaryContainer
            MaterialTheme.colorScheme.tertiaryContainer -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onSecondaryContainer
        },
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

fun typeLabel(type: String): String = when (type) {
    cn.luoluna.sweven.ai.data.db.ModelType.IMAGE -> "图像"
    cn.luoluna.sweven.ai.data.db.ModelType.EMBEDDING -> "嵌入"
    else -> "聊天"
}

fun capabilityTags(m: ModelEntity): List<String> = buildList {
    if (m.capabilityTools) add("工具")
    if (m.capabilityReasoning) add("推理")
}

/** 模型的类型/模态/能力徽标（两行紧凑展示） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelBadgesRow(m: ModelEntity, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ModalityTag(typeLabel(m.type), color = MaterialTheme.colorScheme.primaryContainer)
            capabilityTags(m).forEach {
                ModalityTag(it, color = MaterialTheme.colorScheme.tertiaryContainer)
            }
            if (m.builtinGoogleSearch || m.builtinUrlContext || m.builtinImageGen) {
                ModalityTag("内置工具", color = MaterialTheme.colorScheme.tertiaryContainer)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("入", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            inputTags(m).forEach { ModalityTag(it) }
            Text("出", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            outputTags(m).forEach { ModalityTag(it, color = MaterialTheme.colorScheme.secondaryContainer) }
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                actions()
            }
            content()
        }
    }
}

fun maskKey(key: String): String = when {
    key.length <= 8 -> key.take(2) + "****"
    else -> key.take(6) + "****" + key.takeLast(4)
}

/** 模型搜索归一化：小写、去掉 -_. 分隔符，模糊匹配用 */
fun normalizeModelId(s: String): String =
    s.lowercase().replace(Regex("[-_. ]"), "")

/** token 数的紧凑显示：800 → "800"，12345 → "12.3k"，128000 → "128k" */
fun formatTokens(tokens: Long): String = when {
    tokens >= 1_000_000L -> "%.1fM".format(java.util.Locale.ROOT, tokens / 1_000_000f)
    tokens >= 10_000L -> "${tokens / 1000}k"
    tokens >= 1000L -> "%.1fk".format(java.util.Locale.ROOT, tokens / 1000f)
    else -> "$tokens"
}

val MonoFont = FontFamily.Monospace
