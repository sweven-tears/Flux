package cn.luoluna.sweven.ai.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.AppSettings
import cn.luoluna.sweven.ai.data.BackupManager
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val backupTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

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

    FullPageScaffold(title = "设置", onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = UiMetrics.contentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                GroupedSection(title = "连接与工具") {
                    SettingsEntryRow(
                        title = "网络设置",
                        summary = "User-Agent、局域网请求日志、全局网络日志",
                        onClick = onOpenNetworkSettings,
                    )
                    GroupDivider()
                    SettingsEntryRow(
                        title = "单次提问最多调用轮数",
                        value = if (toolMaxRounds <= 0) "不限" else "$toolMaxRounds 轮",
                        summary = "达到上限时停止继续调用，已产生的调用与结果完整保留。",
                        onClick = { showToolRoundsEdit = true },
                    )
                }
                GroupedSection(title = "文件与创作") {
                    SettingsSwitchRow(
                        title = "图片用系统应用打开",
                        checked = imageOpenExternal,
                        summary = "关闭时使用内置图片预览。",
                        onCheckedChange = settings::setImageOpenExternal,
                    )
                    GroupDivider()
                    SettingsSwitchRow(
                        title = "视频用系统应用打开",
                        checked = videoOpenExternal,
                        summary = "关闭时使用内置视频播放器。",
                        onCheckedChange = settings::setVideoOpenExternal,
                    )
                    GroupDivider()
                    SettingsEntryRow(
                        title = "我的创作",
                        summary = "查看、保存到相册或清理 AI 生成的图像与视频",
                        onClick = onOpenCreations,
                    )
                }
                GroupedSection(
                    title = "配置备份",
                    footer = "备份厂商、API Key、模型、智能路由、分组预设与路由参数。" +
                        "导入时全量替换当前配置。聊天记录不包含在内。系统云备份和设备迁移已关闭，换机请先手动导出。",
                ) {
                    SettingsEntryRow(title = "导出配置", onClick = {
                        exportIncludeKeys = false
                        showExportDialog = true
                    })
                    GroupDivider()
                    SettingsEntryRow(title = "导入配置", onClick = {
                        importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/*"))
                    })
                }
                GroupedSection(title = "关于") {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Flux", style = MaterialTheme.typography.titleMedium)
                        Text("版本 $versionName", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "把手机上配置的模型厂商聚合为 OpenAI 兼容接口，供局域网内其他设备调用。也可在本机直接对话。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        HigAlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("导出配置") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = UiMetrics.touchTarget)
                        .toggleable(value = exportIncludeKeys, role = Role.Checkbox) {
                            if (it) showIncludeKeysWarning = true else exportIncludeKeys = false
                        },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = exportIncludeKeys, onCheckedChange = null)
                    Column(Modifier.weight(1f)) {
                        Text("包含 API Key", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "默认不导出 API Key 列表。自定义请求头、URL 和工具脚本仍可能含有你嵌入的凭证，备份文件请勿外传。勾选后将额外导出全部 API Key 明文。",
                            style = MaterialTheme.typography.bodySmall,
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
        HigAlertDialog(
            onDismissRequest = { showIncludeKeysWarning = false },
            title = { Text("确认包含明文密钥") },
            text = { Text("导出的文件将包含全部 API Key 明文，任何拿到该文件的人都能使用你的额度。请勿发送到群聊、Issue 或不可信存储。确定要包含吗？") },
            confirmButton = { TextButton(onClick = {
                exportIncludeKeys = true
                showIncludeKeysWarning = false
            }) { Text("仍然包含", color = MaterialTheme.colorScheme.error) } },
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
            HigAlertDialog(
                onDismissRequest = { pendingImportText = null },
                title = { Text("导入配置") },
                text = {
                    Text(
                        buildString {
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
                    }) { Text("导入", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { pendingImportText = null }) { Text("取消") } },
            )
        }
    }
}
