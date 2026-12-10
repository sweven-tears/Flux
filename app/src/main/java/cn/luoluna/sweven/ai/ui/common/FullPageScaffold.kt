package cn.luoluna.sweven.ai.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 共用次级页面的标题栏、返回入口与系统安全区。 */
@Composable
fun FullPageScaffold(
    onBack: () -> Unit,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HigTopBar(
                title = title,
                navigationIcon = { BackButton(onBack) },
                actions = actions,
            )
        },
        content = content,
    )
}

@Composable
fun FullPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    FullPageScaffold(
        onBack = onBack,
        title = { PageTitle(title) },
        modifier = modifier,
        actions = actions,
        content = content,
    )
}
