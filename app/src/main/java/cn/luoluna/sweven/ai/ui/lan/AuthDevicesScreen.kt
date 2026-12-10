package cn.luoluna.sweven.ai.ui.lan

import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.SmartModes
import cn.luoluna.sweven.ai.data.db.AuthDeviceEntity
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigBottomSheet
import cn.luoluna.sweven.ai.ui.common.ModeSelectDialog
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.TextFieldDialog
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 设备管理页（局域网页「设备管理」卡片进入）：
 * 卡片只读展示设备信息，长按弹半窗选择操作（响应模式 / 备注 / 拉黑 / 撤销授权）；
 * 顶栏的请求日志入口也收在这一页（局域网页首页只留一张入口卡）。
 */
class AuthDevicesViewModel(app: Application) : AndroidViewModel(app) {
    private val authDao = (app as App).database.authDeviceDao()

    val devices: StateFlow<List<AuthDeviceEntity>> =
        authDao.observeByStatus(AuthDeviceEntity.STATUS_AUTHORIZED)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 撤销授权：直接删除设备记录，设备再访问会重新走待授权申请 */
    fun revoke(deviceId: String) = viewModelScope.launch {
        authDao.delete(deviceId)
    }

    fun block(deviceId: String) = viewModelScope.launch {
        authDao.byId(deviceId)?.let {
            authDao.upsert(it.copy(status = AuthDeviceEntity.STATUS_BLOCKED))
        }
    }

    fun setLabel(deviceId: String, label: String) = viewModelScope.launch {
        authDao.setLabel(deviceId, label.trim().takeIf { it.isNotEmpty() })
    }

    fun setMode(deviceId: String, mode: String) = viewModelScope.launch {
        if (!SmartModes.isKnown(mode)) return@launch
        authDao.setResponseMode(deviceId, mode)
    }
}

private val authTimeFmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

private fun fmtAuthTime(ts: Long?): String =
    if (ts == null) "-" else authTimeFmt.format(Date(ts))

@Composable
fun AuthDevicesScreen(
    onBack: () -> Unit,
    onRequestLog: () -> Unit = {},
    vm: AuthDevicesViewModel = viewModel(),
) {
    val devices by vm.devices.collectAsStateWithLifecycle()
    var sheetTarget by remember { mutableStateOf<AuthDeviceEntity?>(null) }
    var renameTarget by remember { mutableStateOf<AuthDeviceEntity?>(null) }
    var modeTarget by remember { mutableStateOf<AuthDeviceEntity?>(null) }

    FullPageScaffold(title = "设备管理", onBack = onBack) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = UiMetrics.contentWidth).fillMaxSize(),
                contentPadding = PaddingValues(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "request-log") {
                    GroupedSection(modifier = Modifier.padding(bottom = UiMetrics.sectionSpacing - 8.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = UiMetrics.touchTarget)
                                .clickable(role = Role.Button, onClick = onRequestLog)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("请求日志", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item(key = "authorized-heading") {
                    SectionHeading(
                        "已授权设备（${devices.size}）",
                        Modifier.padding(horizontal = 16.dp),
                    )
                }
                if (devices.isEmpty()) {
                    item(key = "empty") {
                        GroupedSection {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("暂无已授权设备", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "新设备首次访问网关后，可在「局域网」页批准授权申请。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(devices, key = { "device-${it.deviceId}" }) { device ->
                        AuthDeviceCard(device = device, onManage = { sheetTarget = device })
                    }
                }
            }
        }
    }

    sheetTarget?.let { d ->
        DeviceActionSheet(
            device = d,
            onDismiss = { sheetTarget = null },
            onMode = { modeTarget = d },
            onRename = { renameTarget = d },
            onBlock = { vm.block(d.deviceId) },
            onRevoke = { vm.revoke(d.deviceId) },
        )
    }

    renameTarget?.let { device ->
        TextFieldDialog(
            title = "设备备注",
            initial = device.label.orEmpty(),
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                vm.setLabel(device.deviceId, name)
                renameTarget = null
            },
        )
    }

    modeTarget?.let { device ->
        ModeSelectDialog(
            title = "响应模式（${device.label ?: device.deviceId}）",
            current = device.responseMode,
            onDismiss = { modeTarget = null },
            onSelect = { mode ->
                vm.setMode(device.deviceId, mode)
                modeTarget = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AuthDeviceCard(device: AuthDeviceEntity, onManage: () -> Unit) {
    GroupedSection {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = UiMetrics.touchTarget)
                .combinedClickable(
                    onClickLabel = "管理设备",
                    role = Role.Button,
                    onLongClick = onManage,
                    onClick = onManage,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(device.label ?: device.deviceId, style = MaterialTheme.typography.titleMedium)
            Text(
                "IP ${device.lastIp} · ${device.requestCount} 次请求",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "首次 ${fmtAuthTime(device.firstSeenAt)} · 最近 ${fmtAuthTime(device.lastSeenAt)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "响应模式 · ${SmartModes.labelOf(device.responseMode)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("管理设备", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceActionSheet(
    device: AuthDeviceEntity,
    onDismiss: () -> Unit,
    onMode: () -> Unit,
    onRename: () -> Unit,
    onBlock: () -> Unit,
    onRevoke: () -> Unit,
) {
    HigBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = UiMetrics.contentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(UiMetrics.pagePadding),
            verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
        ) {
            Text(
                device.label ?: device.deviceId,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            GroupedSection(title = "设备设置") {
                DeviceActionRow(
                    icon = Icons.Filled.Speed,
                    label = "响应模式",
                    supporting = "当前模式 · ${SmartModes.labelOf(device.responseMode)}",
                ) {
                    onDismiss()
                    onMode()
                }
                GroupDivider()
                DeviceActionRow(Icons.Filled.Edit, "设备备注") {
                    onDismiss()
                    onRename()
                }
            }
            GroupedSection(title = "访问权限") {
                DeviceActionRow(
                    icon = Icons.Filled.Block,
                    label = "拉黑",
                    supporting = "拒绝该设备后续访问。",
                    destructive = true,
                ) {
                    onDismiss()
                    onBlock()
                }
                GroupDivider()
                DeviceActionRow(
                    icon = Icons.Filled.LinkOff,
                    label = "撤销授权",
                    supporting = "删除设备记录。设备再次访问时需要重新配对。",
                    destructive = true,
                ) {
                    onDismiss()
                    onRevoke()
                }
            }
        }
    }
}

@Composable
private fun DeviceActionRow(
    icon: ImageVector,
    label: String,
    supporting: String? = null,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = color)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
