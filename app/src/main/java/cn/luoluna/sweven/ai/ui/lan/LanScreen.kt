package cn.luoluna.sweven.ai.ui.lan

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import cn.luoluna.sweven.ai.ui.theme.GlassCard as Card
import cn.luoluna.sweven.ai.ui.theme.GlassScaffold as Scaffold
import cn.luoluna.sweven.ai.ui.theme.GlassTopAppBar as TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.luoluna.sweven.ai.data.AppSettings
import cn.luoluna.sweven.ai.data.db.AuthDeviceEntity
import cn.luoluna.sweven.ai.data.repo.SmartAi
import cn.luoluna.sweven.ai.ui.common.InfoIconWithPopup
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.SectionCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

private fun fmtTime(ts: Long?): String =
    if (ts == null) "-" else timeFmt.format(Date(ts))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LanScreen(
    onSmartRoute: () -> Unit = {},
    onModelAbnormal: () -> Unit = {},
    onAuthDevices: () -> Unit = {},
    vm: LanViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lanEnabled by vm.lanEnabled.collectAsStateWithLifecycle()
    val lanPort by vm.lanPort.collectAsStateWithLifecycle()
    val smartAiEnabled by vm.lanSmartAiEnabled.collectAsStateWithLifecycle()
    val openAllModels by vm.lanOpenAllModels.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    val serverError by vm.serverError.collectAsStateWithLifecycle()
    val lanHostnameLabel by vm.lanHostnameLabel.collectAsStateWithLifecycle()
    val mdnsHost by vm.mdnsHost.collectAsStateWithLifecycle()
    val pending by vm.pendingDevices.collectAsStateWithLifecycle()
    val approvedPairingToken by vm.approvedPairingToken.collectAsStateWithLifecycle()
    val authorized by vm.authorizedDevices.collectAsStateWithLifecycle()
    val blocked by vm.blockedDevices.collectAsStateWithLifecycle()
    val pendingAbnormals by vm.pendingAbnormals.collectAsStateWithLifecycle()

    val ips = remember { vm.lanIps() }
    var portDialog by remember { mutableStateOf(false) }
    var hostnameDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AuthDeviceEntity?>(null) }

    approvedPairingToken?.let { (deviceId, token) ->
        AlertDialog(
            onDismissRequest = { vm.dismissApprovedPairingToken() },
            title = { Text("设备批准成功") },
            text = {
                Column {
                    Text("请立即复制并配置到客户端。完整令牌只显示这一次；关闭后若丢失，请撤销设备授权并重新配对。")
                    Text(
                        "设备：$deviceId",
                        modifier = Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    OutlinedTextField(
                        value = token,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { copyText(context, token) }) { Text("复制令牌") }
                    TextButton(onClick = { vm.dismissApprovedPairingToken() }) { Text("完成") }
                }
            },
        )
    }

    /** 配置的 mDNS 主机名：自定义前缀 → <前缀>.flux.local，默认 flux.local */
    val mdnsName = lanHostnameLabel?.let { "$it.${AppSettings.DEFAULT_LAN_HOST}.local" }
        ?: "${AppSettings.DEFAULT_LAN_HOST}.local"

    // 电池优化豁免：ON_RESUME 时刷新，从系统弹窗/设置页返回后立即更新
    var batteryIgnored by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                batteryIgnored = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Android 13+ 通知权限：开启服务时申请
    var pendingEnable by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { vm.setEnabled(pendingEnable); pendingEnable = false }

    fun toggle(on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= 33 && !hasNotifPermission(context)) {
            pendingEnable = true
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setEnabled(on)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("局域网路由") },
                actions = {
                    IconButton(onClick = onSmartRoute) {
                        Icon(Icons.Filled.AltRoute, contentDescription = "智能路由")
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
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    Icons.Filled.Wifi,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    when {
                                        running -> "服务运行中"
                                        !serverError.isNullOrBlank() -> "服务异常"
                                        lanEnabled -> "正在启动服务"
                                        else -> "服务已停止"
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                )
                                Text(
                                    if (running) "OpenAI 兼容接口 · 端口 $lanPort" else "开启后，同一 Wi-Fi 下的设备即可连接手机上的模型。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = lanEnabled, onCheckedChange = { toggle(it) })
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            LanStat(value = authorized.size, label = "已授权设备")
                            LanStat(value = pending.size, label = "待审批设备", alert = pending.isNotEmpty())
                            LanStat(value = blocked.size, label = "已拒绝设备")
                        }
                        serverError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                SectionCard(
                    title = "连接与地址",
                    actions = {
                        InfoIconWithPopup(
                            title = "聚合路由服务说明",
                            text = buildString {
                                append("· 聚合路由服务：开启后，同一 Wi-Fi 下的设备可用 OpenAI 兼容接口（/v1）调用本机聚合模型；关闭即停止服务。\n")
                                append("· 服务端口：接口监听端口（默认 ${AppSettings.DEFAULT_PORT}，可选 1024-65535），修改后服务自动重启生效。\n")
                                append("· mDNS 主机名：支持 mDNS 的设备（iOS/macOS/Win10+）可直接用主机名访问，改后立即生效；默认 ${AppSettings.DEFAULT_LAN_HOST}.local。\n")
                                append("· 开放 ${SmartAi.MODEL_NAME} 聚合路由：客户端请求 model=${SmartAi.MODEL_NAME} 时，按「厂商顺序 × 模型顺序」聚合全部启用模型，自动挑出适合本次请求的候选，失败/超时自动切换。\n")
                                append("· 开放所有模型：开启后客户端可直接按「厂商别名/模型名」自由选择全部模型；关闭则只暴露路由分组与 ${SmartAi.MODEL_NAME} 聚合路由。")
                            },
                        )
                    },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (running) {
                            ips.forEach { ip ->
                                val address = "http://$ip:$lanPort/v1"
                                LanAddress(address = address, onCopy = { copyText(context, address) })
                            }
                            mdnsHost?.let { host ->
                                val address = "http://$host:$lanPort/v1"
                                LanAddress(address = address, onCopy = { copyText(context, address) })
                            }
                            if (ips.isEmpty()) {
                                Text(
                                    "未获取到局域网 IP，请确认已连接 Wi-Fi",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        } else {
                            Text(
                                "开启服务后，这里会显示可复制的客户端 Base URL。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LanConfigItem(label = "服务端口", value = "$lanPort", onEdit = { portDialog = true })
                        LanConfigItem(label = "mDNS 主机名", value = mdnsName, onEdit = { hostnameDialog = true })
                    }
                }

                SectionCard(title = "模型开放") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("开放 ${SmartAi.MODEL_NAME} 聚合路由", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "按厂商与模型顺序自动选择候选，失败或超时后切换。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = smartAiEnabled, onCheckedChange = { vm.setSmartAiEnabled(it) })
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("开放所有模型", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "允许客户端使用「厂商别名/模型名」选择单个模型。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = openAllModels, onCheckedChange = { vm.setOpenAllModels(it) })
                        }
                        TextButton(onClick = onSmartRoute, contentPadding = PaddingValues(horizontal = 0.dp)) {
                            Icon(Icons.Filled.AltRoute, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("管理智能路由", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }

            // 后台稳定运行：退后台被电池策略限流是其他应用接入慢/超时的主因
            if (!batteryIgnored) {
                SectionCard(title = "后台稳定运行") {
                    Text(
                        "应用退到后台后，系统电池策略可能限制网络，导致网关响应慢、客户端超时。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            )
                        }
                    }) { Text("申请忽略电池优化") }
                    Text(
                        "部分系统还需在系统设置中为本应用允许「自启动 / 后台联网 / 电池不限」，无统一入口需手动设置",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 待授权申请
            if (pending.isNotEmpty()) {
                SectionCard(title = "待授权申请（${pending.size}）") {
                    pending.forEachIndexed { index, d ->
                        if (index > 0) androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        DeviceRow(
                            device = d,
                            onRename = { renameTarget = d },
                            primaryAction = "批准" to { vm.approve(d.deviceId) },
                            secondaryAction = "拒绝" to { vm.deny(d.deviceId) },
                        )
                    }
                }
            }

            // 设备管理：设备列表与请求日志都收在这一页，长按设备卡片管理（撤销/拉黑/响应模式/备注）
            SectionCard(title = "设备管理") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAuthDevices),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (authorized.isEmpty()) "暂无已授权设备" else "共 ${authorized.size} 台",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "已授权设备管理 + 请求日志；长按设备卡片：撤销授权 / 拉黑 / 响应模式 / 备注",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 模型异常记录：上游失败如实落库，用户手动决策（可重试 / 熔断）后由智能路由执行
            SectionCard(title = "模型异常记录") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onModelAbnormal),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (pendingAbnormals == 0) "暂无待决策记录" else "待决策 $pendingAbnormals 条",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (pendingAbnormals > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            "模型请求失败（连接失败 / 超时 / HTTP 错误）如实记录，" +
                                "可标记「可重试」或「熔断」，结论直接作用于智能路由",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 已拉黑
            if (blocked.isNotEmpty()) {
                SectionCard(title = "已拒绝设备（${blocked.size}）") {
                    blocked.forEachIndexed { index, d ->
                        if (index > 0) androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        DeviceRow(
                            device = d,
                            onRename = { renameTarget = d },
                            primaryAction = "解除" to { vm.unblock(d.deviceId) },
                            secondaryAction = null,
                        )
                    }
                }
            }

            // 使用说明
            SectionCard(title = "使用说明") {
                Text(
                    buildString {
                        append("1. 手机与客户端设备连同一个 Wi-Fi\n")
                        append("2. 客户端 Base URL 填上方地址（如 http://192.168.1.5:$lanPort/v1）\n")
                        append("   支持 mDNS 的设备（iOS/macOS/Win10+）可直接填 http://$mdnsName:$lanPort/v1\n")
                        append("3. API Key 随意填写（如 sk-phone），真正的鉴权是设备令牌\n")
                        append(
                            "4. 模型名：单个模型写「厂商别名/模型名」（需开启上方「开放所有模型」），" +
                                "聚合路由写 ${SmartAi.MODEL_NAME} 或 flux-组名；完整列表见 GET /v1/models\n",
                        )
                        append("5. 新设备首次访问会产生「待授权申请」；批准后一次性复制令牌并配置给客户端\n")
                        append("6. 客户端使用稳定的 X-Device-Id，并发送 X-Device-Token: <令牌>；也可用 Authorization: Bearer <令牌>\n")
                        append("7. 忘记令牌时撤销授权并重新批准；旧版已授权设备须重新配对\n")
                        append("8. 进入「设备管理」页长按设备卡片，可撤销/拉黑或单独设置响应模式，${SmartAi.MODEL_NAME} 请求按设备生效\n")
                        append(
                            "9. 视频生成（Sora 兼容）：POST /v1/videos {\"model\":\"厂商别名/模型名\",\"prompt\":\"...\"} " +
                                "→ 轮询 GET /v1/videos/{id} 至 completed → GET /v1/videos/{id}/content 下载 mp4" +
                                "（model 须为标记了视频输出的模型，且已开启「开放所有模型」）",
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.SansSerif,
                    lineHeight = MaterialTheme.typography.bodySmall.lineHeight,
                )
            }
            }
        }
    }

    if (portDialog) {
        var portText by remember { mutableStateOf(lanPort.toString()) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { portDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val p = portText.toIntOrNull()
                    if (p == null || p < 1024 || p > 65535) err = "端口需在 1024 - 65535 之间"
                    else {
                        vm.setPort(p)
                        portDialog = false
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { portDialog = false }) { Text("取消") } },
            title = { Text("修改服务端口") },
            text = {
                Column {
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it },
                        singleLine = true,
                    )
                    err?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
        )
    }

    renameTarget?.let { device ->
        cn.luoluna.sweven.ai.ui.common.TextFieldDialog(
            title = "设备备注",
            initial = device.label.orEmpty(),
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                vm.setDeviceLabel(device.deviceId, name)
                renameTarget = null
            },
        )
    }

    if (hostnameDialog) {
        cn.luoluna.sweven.ai.ui.common.TextFieldDialog(
            title = "自定义 mDNS 主机名",
            initial = lanHostnameLabel.orEmpty(),
            onDismiss = { hostnameDialog = false },
            onValidate = { input ->
                val v = input.trim().lowercase()
                when {
                    // 空输入 = 恢复默认 flux.local
                    v.isEmpty() -> null
                    v.length > 63 -> "前缀最长 63 个字符"
                    !v.matches(Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$")) ->
                        "仅支持小写字母、数字、中划线，须以字母或数字开头结尾"
                    else -> null
                }
            },
            onConfirm = { input ->
                vm.setHostnameLabel(input.trim().lowercase().takeIf { it.isNotEmpty() })
                hostnameDialog = false
            },
        )
    }
}

@Composable
private fun LanStat(value: Int, label: String, alert: Boolean = false) {
    Column(Modifier.widthIn(min = 88.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "$value",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LanAddress(address: String, onCopy: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            address,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = MonoFont,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onCopy) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "复制地址", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun LanConfigItem(label: String, value: String, onEdit: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Filled.Edit, contentDescription = "修改$label", modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceRow(
    device: AuthDeviceEntity,
    onRename: () -> Unit,
    primaryAction: Pair<String, () -> Unit>,
    secondaryAction: Pair<String, (() -> Unit)>?,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            device.label ?: device.deviceId,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = MonoFont,
        )
        Text(
            "IP ${device.lastIp} · ${device.requestCount} 次请求\n首次 ${fmtTime(device.firstSeenAt)} · 最近 ${fmtTime(device.lastSeenAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = primaryAction.second) {
                Text(primaryAction.first, style = MaterialTheme.typography.labelMedium)
            }
            if (secondaryAction != null) {
                TextButton(onClick = secondaryAction.second) {
                    Text(secondaryAction.first, style = MaterialTheme.typography.labelMedium)
                }
            }
            TextButton(onClick = onRename) {
                Text("备注", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun hasNotifPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 33) {
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    } else true

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("url", text))
}
