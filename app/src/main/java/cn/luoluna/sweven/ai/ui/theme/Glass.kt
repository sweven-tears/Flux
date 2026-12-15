package cn.luoluna.sweven.ai.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold as MaterialScaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar as MaterialTopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** 静态环境光，Android 8+ 都可绘制；避免实时模糊影响长列表和流式聊天的性能。 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) {
    val dark = LocalGlassDark.current
    val base = MaterialTheme.colorScheme.background
    Canvas(modifier.fillMaxSize()) {
        drawRect(base)
        drawRect(Brush.linearGradient(
            if (dark) listOf(Color(0xFF142E43), base, Color(0xFF122A32))
            else listOf(Color(0xFFE4F0FC), Color(0xFFF1F7FC), Color(0xFFE9F5F0)),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ))
        val radius = maxOf(size.width, size.height) * 0.63f
        val blue = if (dark) Color(0xFF398AB6).copy(alpha = 0.17f) else Color(0xFF91C4ED).copy(alpha = 0.28f)
        val mint = if (dark) Color(0xFF3C9B8E).copy(alpha = 0.12f) else Color(0xFF9BDDCB).copy(alpha = 0.24f)
        val center = Offset(size.width * 0.95f, size.height * 0.16f)
        drawCircle(Brush.radialGradient(listOf(blue, Color.Transparent), center, radius), radius, center)
        val mintCenter = Offset(size.width * 0.05f, size.height * 0.76f)
        drawCircle(Brush.radialGradient(listOf(mint, Color.Transparent), mintCenter, radius), radius, mintCenter)
    }
}

/** 只对面板背景加透明度，不对正文、按钮或语义树施加 alpha。 */
fun Modifier.glassPanel(shape: Shape = RoundedCornerShape(24.dp)): Modifier = composed {
    val dark = LocalGlassDark.current
    val scheme = MaterialTheme.colorScheme
    val highlight = if (dark) Color(0xFF97CBE0).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.78f)
    val edge = if (dark) Color(0xFF9CC9DF).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.92f)
    this
        .shadow(8.dp, shape, clip = false,
            ambientColor = Color(0xFF18364E).copy(alpha = 0.06f),
            spotColor = Color(0xFF18364E).copy(alpha = 0.06f))
        .clip(shape)
        .background(scheme.surface.copy(alpha = if (dark) 0.82f else 0.68f))
        .background(Brush.linearGradient(listOf(highlight, Color.Transparent)))
        .border(BorderStroke(1.dp, Brush.linearGradient(listOf(edge, edge.copy(alpha = edge.alpha * 0.35f)))), shape)
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.glassPanel(shape),
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
    val panel = modifier.glassPanel(shape).background(containerColor.copy(alpha = 0.06f))
    if (onClick == null) {
        MaterialCard(modifier = panel, shape = shape, colors = colors, content = content)
    } else {
        MaterialCard(onClick = onClick, modifier = panel, shape = shape, colors = colors, content = content)
    }
}

/** 次级页面自动继承相同环境光和表面；保留 Material 的 insets/键盘处理。 */
@Composable
fun GlassScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {
    Box(modifier) {
        GlassBackdrop(Modifier.matchParentSize())
        MaterialScaffold(
            topBar = topBar,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            containerColor = containerColor,
            contentColor = contentColor,
            contentWindowInsets = contentWindowInsets,
        ) { padding ->
            // 表单与日志避免在平板上无限拉伸，窄屏仍使用全部宽度。
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 1100.dp).fillMaxSize()) { content(padding) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
    ),
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val dark = LocalGlassDark.current
    MaterialTopAppBar(
        title = title,
        modifier = modifier
            .padding(horizontal = 8.dp)
            .background(
                Brush.verticalGradient(listOf(
                    MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.50f else 0.48f),
                    Color.Transparent,
                )),
                RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            ),
        navigationIcon = navigationIcon,
        actions = actions,
        windowInsets = windowInsets,
        colors = colors,
        scrollBehavior = scrollBehavior,
    )
}
