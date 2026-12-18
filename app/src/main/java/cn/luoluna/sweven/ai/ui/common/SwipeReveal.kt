package cn.luoluna.sweven.ai.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 侧滑露出的一个动作按钮（圆角色块：图标 + 文字，如 删除/禁用） */
data class SwipeAction(
    val label: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color,
    val onClick: () -> Unit,
)

/**
 * 左滑露出操作按钮的容器（各列表页统一实现，以厂商详情页模型行为基准）：
 * - 动作按钮为圆角色块（图标 + 文字），宽度 [actionWidth]，多块之间留缝；
 * - 透明前景也只露出滑开的部分：被完全遮挡的动作不进入组合或无障碍树；
 * - 单个 Animatable 跟手横移，松手按过半阈值决定开/合；
 * - [isOpen]/[onOpenChange] 由外部提升状态，保证同一时间至多一行滑开；
 *   调用方另负责滚动列表时把 openId 置空（自动收回）；
 * - 滑开状态下点前景空白处收回；点动作按钮先收回再执行动作。
 */
@Composable
fun SwipeRevealActions(
    actions: List<SwipeAction>,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    actionWidth: Dp = 84.dp,
    content: @Composable () -> Unit,
) {
    val gap = 6.dp
    val density = LocalDensity.current
    val actionWidthPx = with(density) { actionWidth.roundToPx() }
    val gapPx = with(density) { gap.roundToPx() }
    val revealPx = (actionWidthPx * actions.size + gapPx * (actions.size - 1).coerceAtLeast(0)).toFloat()
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen, revealPx) {
        if (!dragging) offsetX.animateTo(if (isOpen) -revealPx else 0f, tween(200))
    }

    Box(modifier) {
        BoxWithConstraints(Modifier.matchParentSize()) {
            // 与前景使用同一像素偏移，圆角内的透明区域也不会漏出动作。
            val exposedPx = (-offsetX.value.roundToInt()).coerceIn(0, constraints.maxWidth)
            if (exposedPx > 0) {
                val viewConfiguration = LocalViewConfiguration.current
                val actionViewConfiguration = remember(viewConfiguration) {
                    object : ViewConfiguration by viewConfiguration {
                        // 部分露出时，避免 Compose 的最小点击热区扩到被覆盖的区域。
                        override val minimumTouchTargetSize = DpSize.Zero
                    }
                }
                CompositionLocalProvider(LocalViewConfiguration provides actionViewConfiguration) {
                    Row(
                        Modifier.matchParentSize(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        actions.forEachIndexed { index, action ->
                            val distanceFromEnd = (actions.lastIndex - index) * (actionWidthPx + gapPx)
                            val widthPx = (exposedPx - distanceFromEnd).coerceIn(0, actionWidthPx)
                            if (widthPx > 0) {
                                val exposedWidth = if (widthPx == actionWidthPx) actionWidth else with(density) { widthPx.toDp() }
                                ExposedSwipeAction(action, actionWidth, exposedWidth) {
                                    onOpenChange(false)
                                    action.onClick()
                                }
                                if (index < actions.lastIndex) Spacer(Modifier.width(gap))
                            }
                        }
                    }
                }
            }
        }
        // 前景内容：跟手横移；滑开时点空白处收回
        Box(
            Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = isOpen,
                ) { onOpenChange(false) }
                .pointerInput(revealPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            scope.launch {
                                offsetX.snapTo((offsetX.value + amount).coerceIn(-revealPx, 0f))
                            }
                        },
                        onDragEnd = {
                            dragging = false
                            val open = offsetX.value <= -revealPx / 2f
                            scope.launch {
                                offsetX.animateTo(if (open) -revealPx else 0f, tween(200))
                            }
                            onOpenChange(open)
                        },
                        onDragCancel = {
                            dragging = false
                            val open = offsetX.value <= -revealPx / 2f
                            scope.launch {
                                offsetX.animateTo(if (open) -revealPx else 0f, tween(200))
                            }
                            onOpenChange(open)
                        },
                    )
                },
        ) {
            content()
        }
    }
}

@Composable
private fun ExposedSwipeAction(
    action: SwipeAction,
    fullWidth: Dp,
    exposedWidth: Dp,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    Box(
        Modifier
            .width(exposedWidth)
            .fillMaxHeight()
            .then(if (exposedWidth == fullWidth) Modifier.clip(shape) else Modifier.clipToBounds())
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = action.label },
    ) {
        // 保持按钮原尺寸并从尾端裁切，图标和文字随侧滑逐渐露出而不被挤压。
        Column(
            Modifier
                .fillMaxHeight()
                .wrapContentWidth(align = Alignment.End, unbounded = true)
                .width(fullWidth)
                .clip(shape)
                .background(action.container)
                .clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(action.icon, contentDescription = null, tint = action.content)
            Text(action.label, style = MaterialTheme.typography.labelMedium, color = action.content)
        }
    }
}
