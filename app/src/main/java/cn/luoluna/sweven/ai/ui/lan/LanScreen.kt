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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.luoluna.sweven.ai.data.AppSettings
import cn.luoluna.sweven.ai.data.db.AuthDeviceEntity
import cn.luoluna.sweven.ai.data.repo.SmartAi
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.HigTopBar
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

private fun fmtTime(ts: Long?): String =
    if (ts == null) "-" else timeFmt.format(Date(ts))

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
        HigAlertDialog(
            onDismissRequest = { vm.dismissApprovedPairingToken() },
            title = { Text("设备批准成功") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("请立即复制并配置到客户端。完整令牌只显示这一次。关闭后若丢失，请撤销设备授权并重新配对。")
                    Text("设备：$deviceId", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = token,
                        onValueChange = {},
                        label = { Text("设备令牌") },
                        readOnly = true,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { copyText(context, token) }) { Text("复制令牌") }
            },
            confirmButton = {
                TextButton(onClick = { vm.dismissApprovedPairingToken() }) { Text("完成") }
            },
        )
    }

    val mdnsName = lanHostnameLabel?.let { "$it.${AppSettings.DEFAULT_LAN_HOST}.local" }
        ?: "${AppSettings.DEFAULT_LAN_HOST}.local"

    // 从系统弹窗或设置页返回后刷新电池优化状态。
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

    // Android 13+ 通知权限在开启服务时申请。
    var pendingEnable by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        vm.setEnabled(pendingEnable)
        pendingEnable = false
    }

    fun toggle(on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= 33 && !hasNotifPermission(context)) {
            pendingEnable = true
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setEnabled(on)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HigTopBar(
                title = { PageTitle("局域网路由") },
                actions = {
                    IconButton(onClick = onSmartRoute) {
                        Icon(Icons.Filled.AltRoute, contentDescription = "智能路由")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = UiMetrics.contentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                GroupedSection(
                    title = "聚合路由服务",
                    footer = "开启后，同一 Wi-Fi 下的设备可通过 OpenAI 兼容接口调用本机聚合模型。关闭即停止服务。",
                ) {
                    LanToggleRow(
                        title = "开启服务",
                        supporting = if (running) "运行中 · 端口 $lanPort" else "已停止",
                        checked = lanEnabled,
                        onCheckedChange = ::toggle,
                    )
                    serverError?.let { message ->
                        GroupDivider()
                        Text(
                            message,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                if (pending.isNotEmpty()) {
                    GroupedSection(title = "待授权申请（${pending.size}）") {
                        pending.forEachIndexed { index, device ->
                            if (index > 0) GroupDivider()
                            DeviceRow(
                                device = device,
                                onRename = { renameTarget = device },
                                primaryAction = "批准" to { vm.approve(device.deviceId) },
                                reject = { vm.deny(device.deviceId) },
                            )
                        }
                    }
                }

                if (running) {
                    GroupedSection(title = "连接地址", footer = "将地址复制到客户端的 Base URL。") {
                        ips.forEachIndexed { index, ip ->
                            if (index > 0) GroupDivider()
                            LanAddressRow("http://$ip:$lanPort/v1") { copyText(context, it) }
                        }
                        mdnsHost?.let { host ->
                            if (ips.isNotEmpty()) GroupDivider()
                            LanAddressRow("http://$host:$lanPort/v1") { copyText(context, it) }
                        }
                        if (ips.isEmpty()) {
                            if (mdnsHost != null) GroupDivider()
                            Text(
                                "未获取到局域网 IP，请确认已连接 Wi-Fi",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                GroupedSection(title = "连接设置") {
                    LanLinkRow("服务端口", lanPort.toString(), onClick = { portDialog = true })
                    GroupDivider()
                    LanLinkRow("mDNS 主机名", mdnsName, onClick = { hostnameDialog = true })
                }

                GroupedSection(title = "开放给客户端的模型") {
                    LanToggleRow(
                        title = "开放 ${SmartAi.MODEL_NAME} 聚合路由",
                        supporting = "按厂商和模型顺序选择候选，失败或超时后自动切换。",
                        checked = smartAiEnabled,
                        onCheckedChange = { vm.setSmartAiEnabled(it) },
                    )
                    GroupDivider()
                    LanToggleRow(
                        title = "开放所有模型",
                        supporting = "允许客户端按「厂商别名/模型名」直接选择模型。",
                        checked = openAllModels,
                        onCheckedChange = { vm.setOpenAllModels(it) },
                    )
                }

                GroupedSection(title = "管理") {
                    LanLinkRow(
                        title = "设备管理",
                        supporting = if (authorized.isEmpty()) {
                            "暂无已授权设备 · 请求日志"
                        } else {
                            "${authorized.size} 台已授权设备 · 请求日志"
                        },
                        onClick = onAuthDevices,
                    )
                    GroupDivider()
                    LanLinkRow(
                        title = "模型异常记录",
                        supporting = if (pendingAbnormals == 0) "暂无待决策记录" else "待决策 $pendingAbnormals 条",
                        emphasized = pendingAbnormals > 0,
                        onClick = onModelAbnormal,
                    )
                }

                if (blocked.isNotEmpty()) {
                    GroupedSection(title = "已拒绝设备（${blocked.size}）") {
                        blocked.forEachIndexed { index, device ->
                            if (index > 0) GroupDivider()
                            DeviceRow(
                                device = device,
                                onRename = { renameTarget = device },
                                primaryAction = "解除" to { vm.unblock(device.deviceId) },
                            )
                        }
                    }
                }

                if (!batteryIgnored) {
                    GroupedSection(
                        title = "后台运行",
                        footer = "部分系统还需手动允许自启动、后台联网或设置电池不限。",
                    ) {
                        LanLinkRow(
                            title = "申请忽略电池优化",
                            supporting = "系统电池策略可能限制后台联网，导致网关响应变慢或客户端超时。",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        },
                                    )
                                }
                            },
                        )
                    }
                }

                GroupedSection(title = "客户端接入说明") {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("1. 将手机和客户端设备连接到同一 Wi-Fi。")
                        Text("2. Base URL 填上方地址。支持 mDNS 的设备（iOS/macOS/Win10+）也可填写 http://$mdnsName:$lanPort/v1。")
                        Text("3. API Key 可填写任意值，例如 sk-phone。设备鉴权使用设备令牌。")
                        Text(
                            "4. 单个模型写「厂商别名/模型名」，并开启「开放所有模型」。聚合路由写 ${SmartAi.MODEL_NAME} 或 flux-组名。" +
                                "完整列表见 GET /v1/models。",
                        )
                        Text("5. 新设备首次访问会产生待授权申请。批准后请复制一次性显示的令牌并配置到客户端。")
                        Text("6. 客户端使用稳定的 X-Device-Id，并发送 X-Device-Token: <令牌> 或 Authorization: Bearer <令牌>。")
                        Text("7. 忘记令牌时撤销授权并重新批准。旧版已授权设备须重新配对。")
                        Text("8. 在「设备管理」中可撤销授权、拉黑或设置响应模式。${SmartAi.MODEL_NAME} 请求按设备使用对应模式。")
                        Text(
                            "9. 视频生成（Sora 兼容）：POST /v1/videos {\"model\":\"厂商别名/模型名\",\"prompt\":\"...\"}，" +
                                "轮询 GET /v1/videos/{id} 至 completed，再通过 GET /v1/videos/{id}/content 下载 MP4。" +
                                "模型须标记视频输出，并开启「开放所有模型」。",
                        )
                    }
                }
            }
        }
    }

    if (portDialog) {
        var portText by remember { mutableStateOf(lanPort.toString()) }
        var err by remember { mutableStateOf<String?>(null) }
        HigAlertDialog(
            onDismissRequest = { portDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val p = portText.toIntOrNull()
                    if (p == null || p < 1024 || p > 65535) {
                        err = "端口需在 1024 - 65535 之间"
                    } else {
                        vm.setPort(p)
                        portDialog = false
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { portDialog = false }) { Text("取消") } },
            title = { Text("修改服务端口") },
            text = {
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it },
                    label = { Text("端口") },
                    singleLine = true,
                    isError = err != null,
                    supportingText = { Text(err ?: "默认 ${AppSettings.DEFAULT_PORT}，修改后服务自动重启。") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }

    renameTarget?.let { device ->
        TextFieldDialog(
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
        TextFieldDialog(
            title = "自定义 mDNS 主机名",
            initial = lanHostnameLabel.orEmpty(),
            onDismiss = { hostnameDialog = false },
            onValidate = { input ->
                val v = input.trim().lowercase()
                when {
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
private fun LanToggleRow(
    title: String,
    supporting: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun LanLinkRow(
    title: String,
    supporting: String,
    emphasized: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                supporting,
                style = MaterialTheme.typography.bodyMedium,
                color = if (emphasized) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LanAddressRow(address: String, onCopy: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(address, style = MaterialTheme.typography.bodyMedium, fontFamily = MonoFont)
        TextButton(onClick = { onCopy(address) }) { Text("复制地址") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceRow(
    device: AuthDeviceEntity,
    onRename: () -> Unit,
    primaryAction: Pair<String, () -> Unit>,
    reject: (() -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(device.label ?: device.deviceId, style = MaterialTheme.typography.titleMedium)
        Text(
            "IP ${device.lastIp} · ${device.requestCount} 次请求",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "首次 ${fmtTime(device.firstSeenAt)} · 最近 ${fmtTime(device.lastSeenAt)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = primaryAction.second) { Text(primaryAction.first) }
            if (reject != null) {
                TextButton(onClick = reject) { Text("拒绝", color = MaterialTheme.colorScheme.error) }
            }
            TextButton(onClick = onRename) { Text("备注") }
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
