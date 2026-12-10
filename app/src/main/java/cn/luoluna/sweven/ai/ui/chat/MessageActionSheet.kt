package cn.luoluna.sweven.ai.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role as ActionRole
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.data.db.MessageEntity
import cn.luoluna.sweven.ai.data.db.Role
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.HigBottomSheet
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.UiMetrics

/** 「更多」弹层的动作集合；onEdit 仅用户消息传入（编辑并重发）；onDownload/onAttach/onOpenExternally 仅媒体消息 */
data class MessageActions(
    val onFreeCopy: () -> Unit,
    val onWebRender: () -> Unit,
    val onEdit: (() -> Unit)? = null,
    val onBranch: () -> Unit,
    val onDelete: () -> Unit,
    /** 下载（保存到相册），媒体消息必传 */
    val onDownload: (() -> Unit)? = null,
    /** 添加到对话（作为待发附件）；attachEnabled=false 时置灰（当前助手不支持图像输入） */
    val onAttach: (() -> Unit)? = null,
    val attachEnabled: Boolean = true,
    /** 打开方式…（交给系统图片查看器/视频播放器）；媒体消息必传 */
    val onOpenExternally: (() -> Unit)? = null,
)

/** 消息「更多」弹层。根据消息类型显示媒体或文本操作，再提供分支、删除等会话操作。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionSheet(
    message: MessageEntity,
    onDismiss: () -> Unit,
    actions: MessageActions,
) {
    val isAssistantMedia = message.role != Role.USER && message.images.isNotEmpty()
    HigBottomSheet(onDismissRequest = onDismiss) {
        val groupStyle = Modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UiMetrics.pagePadding)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageTitle(if (message.role == Role.USER) "用户消息" else "助手消息")
            Column(groupStyle) {
                if (isAssistantMedia) {
                    MessageActionRow(Icons.Filled.OpenWith, "打开方式…") {
                        onDismiss()
                        actions.onOpenExternally?.invoke()
                    }
                    GroupDivider()
                    MessageActionRow(Icons.Filled.Download, "下载（保存到相册）") {
                        onDismiss()
                        actions.onDownload?.invoke()
                    }
                    GroupDivider()
                    MessageActionRow(
                        Icons.Filled.AddPhotoAlternate,
                        "添加到对话",
                        enabled = actions.attachEnabled,
                        detail = if (actions.attachEnabled) null else "当前助手不支持图像输入",
                    ) {
                        onDismiss()
                        actions.onAttach?.invoke()
                    }
                } else {
                    MessageActionRow(Icons.Filled.ContentCopy, "复制（自由选择）") {
                        onDismiss()
                        actions.onFreeCopy()
                    }
                    if (message.role == Role.USER && actions.onEdit != null) {
                        GroupDivider()
                        MessageActionRow(Icons.Filled.Edit, "编辑并重发") {
                            onDismiss()
                            actions.onEdit.invoke()
                        }
                    }
                    GroupDivider()
                    MessageActionRow(Icons.Filled.Web, "网页视图渲染") {
                        onDismiss()
                        actions.onWebRender()
                    }
                }
                GroupDivider()
                MessageActionRow(Icons.Filled.AccountTree, "创建分支") {
                    onDismiss()
                    actions.onBranch()
                }
            }
            MessageActionRow(
                Icons.Filled.Delete,
                "删除（不可恢复）",
                modifier = groupStyle,
                destructive = true,
            ) {
                onDismiss()
                actions.onDelete()
            }
            TextButton(
                onClick = onDismiss,
                modifier = groupStyle.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
            ) { Text("取消", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    detail: String? = null,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val labelColor = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        destructive -> colors.error
        else -> colors.onSurface
    }
    val iconTint = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.38f)
        destructive -> colors.error
        else -> colors.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .clickable(enabled = enabled, role = ActionRole.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconTint,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = labelColor)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

internal fun copyMessageText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Flux", text))
}

/** 删除消息的确认弹窗（物理删除，不可恢复） */
@Composable
fun DeleteMessageDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    HigAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) {
                Text("删除", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) {
                Text("取消", style = MaterialTheme.typography.bodyLarge)
            }
        },
        title = { PageTitle("删除消息") },
        text = {
            Text(
                "这条消息将从会话中删除，后续对话不再携带它，且无法恢复。确定删除？",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
    )
}
