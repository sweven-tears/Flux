package cn.luoluna.sweven.ai.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import cn.luoluna.sweven.ai.ui.theme.GlassCard as Card
import cn.luoluna.sweven.ai.ui.theme.GlassScaffold as Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import cn.luoluna.sweven.ai.ui.theme.GlassTopAppBar as TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.AppSettings
import cn.luoluna.sweven.ai.data.BackupManager
import cn.luoluna.sweven.ai.ui.common.SectionCard
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val backupTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCreations: () -> Unit,
    onOpenNetworkSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val settings = remember { (context.applicationContext as App).settings }
    val backup = remember { BackupManager(context.applicationContext as App) }
    val scope = rememberCoroutineScope()
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }
    val imageOpenExternal by settings.imageOpenExternal.collectAsStateWithLifecycle()
    val videoOpenExternal by settings.videoOpenExternal.collectAsStateWithLifecycle()
    val toolMaxRounds by settings.toolMaxRounds.collectAsStateWithLifecycle()

    // 导出：先弹配置弹窗（是否含 Key），再走系统保存文件
    var showExportDialog by remember { mutableStateOf(false) }
    var exportIncludeKeys by remember { mutableStateOf(false) }
    var showIncludeKeysWarning by remember { mutableStateOf(false) }
    // 导入：选文件解析校验后暂存文本，确认弹窗展示摘要再落库
    var pendingImportText by remember { mutableStateOf<String?>(null) }
    // 工具调用轮数上限编辑
    var showToolRoundsEdit by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val content = backup.export(exportIncludeKeys)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入所选位置")
                    }
                }.onSuccess {
                    Toast.makeText(context, "配置已导出", Toast.LENGTH_LONG).show()
                }.onFailure {
                    Toast.makeText(context, "导出失败: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("无法读取所选文件")
                    }
                    backup.parse(text)
                    text
                }.onSuccess { pendingImportText = it }
                    .onFailure {
                        Toast.makeText(context, "导入失败: ${it.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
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
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "让 Flux 更合心意",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    )
                    Text(
                        "连接、创作与数据，都在你的掌控之中。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SectionCard(title = "连接与工具") {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        SettingsLink(
                            icon = Icons.Filled.NetworkCheck,
                            title = "网络设置",
                            description = "User-Agent、局域网请求日志与全局网络日志",
                            onClick = onOpenNetworkSettings,
                        )
                        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SettingsIcon(Icons.Filled.Build)
                                Text("工具调用轮数", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            }
                            Text(
                                "一次提问内连续调用工具的轮数上限。达到上限后停止继续调用，保留已产生的调用与结果。0 表示不限，由模型自行收敛。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { showToolRoundsEdit = true }) {
                                Text(if (toolMaxRounds <= 0) "当前不限 · 修改" else "当前 $toolMaxRounds 轮 · 修改")
                            }
                        }
                    }
                }
                SectionCard(title = "配置与备份") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "备份厂商、API Key、模型、智能路由、分组预设与路由参数到文件；导入时全量替换当前配置。不包含聊天记录。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TextButton(onClick = { exportIncludeKeys = false; showExportDialog = true }) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("导出配置", modifier = Modifier.padding(start = 8.dp))
                            }
                            TextButton(onClick = {
                                importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/*"))
                            }) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("导入配置", modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                        Text(
                            "系统云备份和设备迁移已关闭，换机前请先手动导出。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                SectionCard(title = "媒体与创作") {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        SettingsToggle(
                            icon = Icons.Filled.Image,
                            title = "图片用系统应用打开",
                            description = "关闭时使用内置预览；开启后交给系统图片查看器。",
                            checked = imageOpenExternal,
                            onCheckedChange = { settings.setImageOpenExternal(it) },
                        )
                        SettingsToggle(
                            icon = Icons.Filled.PlayCircleOutline,
                            title = "视频用系统应用打开",
                            description = "关闭时使用内置播放器；开启后交给系统视频播放器。",
                            checked = videoOpenExternal,
                            onCheckedChange = { settings.setVideoOpenExternal(it) },
                        )
                        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        SettingsLink(
                            icon = Icons.Filled.Collections,
                            title = "我的创作",
                            description = "查看、保存或清理图像与视频；清理后聊天中会显示资源已清理占位。",
                            onClick = onOpenCreations,
                        )
                    }
                }
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SettingsIcon(Icons.Filled.AutoAwesome)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Flux", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                Text("版本 $versionName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            "局域网聚合路由网关与 AI 聊天客户端。将手机上的模型厂商聚合为 OpenAI 兼容接口，供局域网设备调用，也可直接在本机对话。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("导出配置") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (exportIncludeKeys) exportIncludeKeys = false else showIncludeKeysWarning = true },
                ) {
                    Checkbox(checked = exportIncludeKeys, onCheckedChange = {
                        if (it) showIncludeKeysWarning = true else exportIncludeKeys = false
                    })
                    Column(Modifier.weight(1f)) {
                        Text("包含 API Key", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "默认不导出 API Key 列表。自定义请求头、URL 和工具脚本仍可能含有你嵌入的凭证，备份文件请勿外传。勾选后将额外导出全部 API Key 明文。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                    val name = if (exportIncludeKeys) "Flux-backup-含密钥-$stamp.json" else "Flux-backup-$stamp.json"
                    exportLauncher.launch(name)
                }) { Text("导出") }
            },
            dismissButton = { TextButton(onClick = { showExportDialog = false }) { Text("取消") } },
        )
    }

    if (showIncludeKeysWarning) {
        AlertDialog(
            onDismissRequest = { showIncludeKeysWarning = false },
            title = { Text("确认包含明文密钥") },
            text = { Text("导出的文件将包含全部 API Key 明文，任何拿到该文件的人都能使用你的额度。请勿发送到群聊、Issue 或不可信存储。确定要包含吗？") },
            confirmButton = { TextButton(onClick = {
                exportIncludeKeys = true
                showIncludeKeysWarning = false
            }) { Text("仍然包含") } },
            dismissButton = { TextButton(onClick = { showIncludeKeysWarning = false }) { Text("取消") } },
        )
    }

    if (showToolRoundsEdit) {
        TextFieldDialog(
            title = "单次提问最多调用轮数",
            initial = toolMaxRounds.toString(),
            onDismiss = { showToolRoundsEdit = false },
            onValidate = { v ->
                val n = v.trim().toIntOrNull()
                when {
                    n == null -> "请输入数字"
                    n == 0 -> null
                    n < 0 || n > AppSettings.MAX_TOOL_ROUNDS_LIMIT ->
                        "0 = 不限，或填 1 ~ ${AppSettings.MAX_TOOL_ROUNDS_LIMIT}"
                    else -> null
                }
            },
            onConfirm = { v ->
                v.trim().toIntOrNull()?.let { settings.setToolMaxRounds(it) }
                showToolRoundsEdit = false
            },
        )
    }

    pendingImportText?.let { text ->
        val parsed = remember(text) { runCatching { backup.parse(text) }.getOrNull() }
        if (parsed == null) {
            LaunchedEffect(text) {
                Toast.makeText(context, "备份文件无法识别", Toast.LENGTH_LONG).show()
                pendingImportText = null
            }
        } else {
            val summary = remember(text) { backup.summaryOf(parsed) }
            AlertDialog(
                onDismissRequest = { pendingImportText = null },
                title = { Text("导入配置") },
                text = {
                    Text(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        text = buildString {
                            summary.exportedAt?.let {
                                append("备份导出于 ${backupTimeFmt.format(Date(it))}。\n\n")
                            }
                            append(
                                "包含厂商 ${summary.providers} 家、API Key ${summary.apiKeys} 个、" +
                                    "模型 ${summary.models} 个、智能路由候选 ${summary.smartRoutes} 个、" +
                                    "路由分组 ${summary.smartRouteGroups} 个、" +
                                    "分组 ${summary.folders} 个、预设 ${summary.presets} 个、" +
                                    "自定义工具 ${summary.customTools} 个、" +
                                    "设备记录 ${summary.authDevices} 台（导入后需重新配对）。\n\n"
                            )
                            if (summary.ignoredSecuritySettings.isNotEmpty()) {
                                append("将忽略 ${summary.ignoredSecuritySettings.size} 项安全设置（${summary.ignoredSecuritySettings.joinToString("、")}），请手动确认。\n\n")
                            }
                            append("导入的自定义工具将要求审批，内网搜索端点需手动重新保存。\n\n")
                            append("导入将替换当前全部配置（不影响聊天记录），且无法撤销。确定导入？")
                        }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val dto = parsed
                        pendingImportText = null
                        scope.launch {
                            runCatching { backup.import(dto) }
                                .onSuccess {
                                    val notice = if (summary.ignoredSecuritySettings.isEmpty()) "配置已导入，设备需重新配对" else
                                        "配置已导入；已忽略 ${summary.ignoredSecuritySettings.size} 项安全设置（${summary.ignoredSecuritySettings.joinToString("、")}）"
                                    Toast.makeText(context, notice, Toast.LENGTH_LONG).show()
                                }
                                .onFailure {
                                    Toast.makeText(context, "导入失败: ${it.message}", Toast.LENGTH_LONG).show()
                                }
                        }
                    }) { Text("导入") }
                },
                dismissButton = { TextButton(onClick = { pendingImportText = null }) { Text("取消") } },
            )
        }
    }
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingsLink(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIcon(icon)
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsToggle(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIcon(icon)
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
