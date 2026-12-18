package cn.luoluna.sweven.ai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.ui.chat.MarkdownText
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.SectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

private const val USER_GUIDE_ASSET = "user-guide.zh-CN.md"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    val assets = context.assets
    val guide by produceState<Result<String>?>(initialValue = null, key1 = assets) {
        value = withContext(Dispatchers.IO) {
            try {
                Result.success(assets.open(USER_GUIDE_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
            } catch (e: IOException) {
                Result.failure(e)
            }
        }
    }

    FullPageScaffold(title = "关于", onBack = onBack) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SectionCard(modifier = Modifier.fillMaxWidth(), title = "Flux") {
                    Text(
                        "版本 ${versionName.ifBlank { "未知" }} · AGPL-3.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "在手机上连接多家模型厂商，直接对话，或为局域网设备提供 OpenAI 兼容接口。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                SectionCard(modifier = Modifier.fillMaxWidth(), title = "使用指南（可离线阅读）") {
                    val document = guide
                    when {
                        document == null -> Text("正在加载指南…", style = MaterialTheme.typography.bodyMedium)
                        document.isFailure -> Text(
                            "无法读取内置使用指南。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        else -> MarkdownText(
                            text = document.getOrThrow(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
