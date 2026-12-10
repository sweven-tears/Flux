package cn.luoluna.sweven.ai.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import cn.luoluna.sweven.ai.ui.chat.ChatViewModel
import cn.luoluna.sweven.ai.tools.ToolApproval
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cn.luoluna.sweven.ai.ui.chat.ChatHistoryScreen
import cn.luoluna.sweven.ai.ui.chat.ChatScreen
import cn.luoluna.sweven.ai.ui.chat.FreeCopyScreen
import cn.luoluna.sweven.ai.ui.chat.style.ChatStyleScreen
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.InAppBrowserPayload
import cn.luoluna.sweven.ai.ui.common.InAppBrowserScreen
import cn.luoluna.sweven.ai.ui.common.LocalInAppBrowser
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import cn.luoluna.sweven.ai.ui.lan.AuthDevicesScreen
import cn.luoluna.sweven.ai.ui.lan.LanScreen
import cn.luoluna.sweven.ai.ui.lan.ModelAbnormalScreen
import cn.luoluna.sweven.ai.ui.lan.RequestLogScreen
import cn.luoluna.sweven.ai.ui.provider.AddProviderScreen
import cn.luoluna.sweven.ai.ui.provider.BalanceScreen
import cn.luoluna.sweven.ai.ui.provider.ProviderDetailScreen
import cn.luoluna.sweven.ai.ui.provider.ProviderListScreen
import cn.luoluna.sweven.ai.ui.provider.SmartRouteScreen
import cn.luoluna.sweven.ai.ui.settings.CreationsScreen
import cn.luoluna.sweven.ai.ui.settings.NetworkLogDetailScreen
import cn.luoluna.sweven.ai.ui.settings.NetworkLogScreen
import cn.luoluna.sweven.ai.ui.settings.NetworkSettingsScreen
import cn.luoluna.sweven.ai.ui.settings.SettingsScreen
import cn.luoluna.sweven.ai.ui.tools.CustomToolEditorScreen
import cn.luoluna.sweven.ai.ui.tools.NEW_TOOL_ID
import cn.luoluna.sweven.ai.ui.tools.ToolsCenterScreen

object Routes {
    const val CHAT = "chat"
    const val PROVIDERS = "providers"
    const val ADD_PROVIDER = "add_provider"
    const val PROVIDER_DETAIL = "provider/{id}"
    const val PROVIDER_BALANCE = "provider_balance/{id}"
    const val SMART_ROUTE = "smart_route"
    const val REQUEST_LOG = "request_log"
    const val AUTH_DEVICES = "auth_devices"
    const val MODEL_ABNORMAL = "model_abnormal"
    const val LAN = "lan"
    const val SETTINGS = "settings"
    const val NETWORK_SETTINGS = "settings/network"
    const val CREATIONS = "creations"
    const val NETWORK_LOG = "network_log"
    const val NETWORK_LOG_DETAIL = "network_log_detail/{id}"
    const val FREE_COPY = "free_copy/{id}"
    const val CHAT_HISTORY = "chat_history/{conversationId}"
    const val CHAT_STYLE = "chat_style"
    const val IN_APP_BROWSER = "in_app_browser"
    const val TOOLS_CENTER = "tools_center"
    const val CUSTOM_TOOL_EDITOR = "custom_tool_editor/{toolId}"
}

private val TOP_ROUTES = setOf(Routes.CHAT, Routes.PROVIDERS, Routes.LAN)

@Composable
private fun PrimaryTabs(currentRoute: String?, onSelect: (String) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GroupDivider(indented = false)
            Row(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .widthIn(max = UiMetrics.contentWidth)
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                PrimaryTab("聊天", Icons.AutoMirrored.Outlined.Chat, currentRoute == Routes.CHAT) { onSelect(Routes.CHAT) }
                PrimaryTab("厂商", Icons.Outlined.Dns, currentRoute == Routes.PROVIDERS) { onSelect(Routes.PROVIDERS) }
                PrimaryTab("局域网", Icons.Outlined.Wifi, currentRoute == Routes.LAN) { onSelect(Routes.LAN) }
            }
        }
    }
}

@Composable
private fun RowScope.PrimaryTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (selected) colors.primary else colors.onSurfaceVariant
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val indicator = if (selected) Modifier.background(colors.primaryContainer, CircleShape) else Modifier
        Box(Modifier.size(width = 42.dp, height = 26.dp).then(indicator), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Text(
            label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneRouterApp(
    openLanTick: Int,
    openChatTick: Int = 0,
    openChatConversation: Long? = null,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // 通知点击要打开的会话，ChatScreen 消费后置空
    var pendingChatConversation by remember { mutableStateOf<Long?>(null) }
    // 内置浏览器页载荷：HTML/URL 体积大且不可序列化，不能进路由参数，导航前暂存于此
    var browserPayload by remember { mutableStateOf<InAppBrowserPayload?>(null) }

    // remember 保住引用稳定，避免 LocalInAppBrowser 值变化引发全树重组
    val openInAppBrowser = remember<(InAppBrowserPayload) -> Unit> {
        { payload ->
            browserPayload = payload
            navController.navigate(Routes.IN_APP_BROWSER) { launchSingleTop = true }
        }
    }

    LaunchedEffect(openLanTick) {
        if (openLanTick > 0) {
            navController.navigate(Routes.LAN) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    /**
     * 打开指定会话的聊天页：先注入 pending id，ChatScreen 消费后选中该会话。
     *
     * 注意不能用 saveState/restoreState：popUpTo(起点) 会把起点之上的页面（设置、我的创作）
     * 一起存进 saved state，restoreState 又把它们整套恢复回来，结果「后台已跳转、界面还停在原页」。
     * 这里直接清空起点之上的页面，保证界面一定回到聊天页。
     */
    fun openChat(conversationId: Long?) {
        pendingChatConversation = conversationId
        navController.navigate(Routes.CHAT) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = false
                inclusive = false
            }
            launchSingleTop = true
            restoreState = false
        }
    }

    LaunchedEffect(openChatTick) {
        if (openChatTick > 0) openChat(openChatConversation)
    }

    fun gotoTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalInAppBrowser provides openInAppBrowser) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0).union(WindowInsets.ime),
            bottomBar = {
                if (currentRoute in TOP_ROUTES && !WindowInsets.isImeVisible) {
                    PrimaryTabs(currentRoute, ::gotoTab)
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Routes.CHAT,
                // 外层负责页签或键盘的底部间距，各页面只处理剩余的系统边距。
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding),
            ) {
                composable(Routes.CHAT) {
                    val chatVm: ChatViewModel = viewModel()
                    // 监听真实导航事件：离开时同步封闭 owner，后台延迟调用也不能再入队。
                    // Compose 临时销毁只移除监听器；配置重建不误拒绝审批。
                    DisposableEffect(navController, chatVm) {
                        val listener = androidx.navigation.NavController.OnDestinationChangedListener { _, destination, _ ->
                            if (destination.route == Routes.CHAT) ToolApproval.activateOwner(chatVm.toolApprovalOwner)
                            else ToolApproval.deactivateOwner(chatVm.toolApprovalOwner)
                        }
                        navController.addOnDestinationChangedListener(listener)
                        onDispose { navController.removeOnDestinationChangedListener(listener) }
                    }
                    ChatScreen(
                        vm = chatVm,
                        onGoProviders = { gotoTab(Routes.PROVIDERS) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenFreeCopy = { id -> navController.navigate("free_copy/$id") },
                        onOpenChatHistory = { id -> navController.navigate("chat_history/$id") },
                        onOpenToolsCenter = { navController.navigate(Routes.TOOLS_CENTER) },
                        onOpenChatStyle = { navController.navigate(Routes.CHAT_STYLE) },
                        pendingConversationId = pendingChatConversation,
                        onConsumePendingConversation = { pendingChatConversation = null },
                        isChatRouteActive = currentRoute == Routes.CHAT,
                    )
                }
                composable(Routes.CHAT_STYLE) {
                    ChatStyleScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.TOOLS_CENTER) {
                    ToolsCenterScreen(
                        onBack = { navController.popBackStack() },
                        onEditTool = { id -> navController.navigate("custom_tool_editor/$id") },
                    )
                }
                composable(
                    Routes.CUSTOM_TOOL_EDITOR,
                    arguments = listOf(navArgument("toolId") { type = NavType.LongType }),
                ) { entry ->
                    CustomToolEditorScreen(
                        toolId = entry.arguments?.getLong("toolId") ?: NEW_TOOL_ID,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.PROVIDERS) {
                    ProviderListScreen(
                        onAdd = { navController.navigate(Routes.ADD_PROVIDER) },
                        onOpen = { id -> navController.navigate("provider/$id") },
                    )
                }
                composable(Routes.SMART_ROUTE) {
                    SmartRouteScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.ADD_PROVIDER) {
                    AddProviderScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { id ->
                            navController.navigate("provider/$id") {
                                popUpTo(Routes.PROVIDERS)
                            }
                        },
                    )
                }
                composable(
                    Routes.PROVIDER_DETAIL,
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    ProviderDetailScreen(
                        id = id,
                        onBack = { navController.popBackStack() },
                        onOpenBalance = { navController.navigate("provider_balance/$id") },
                    )
                }
                composable(
                    Routes.PROVIDER_BALANCE,
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    BalanceScreen(
                        id = id,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.LAN) {
                    LanScreen(
                        onSmartRoute = { navController.navigate(Routes.SMART_ROUTE) },
                        onModelAbnormal = { navController.navigate(Routes.MODEL_ABNORMAL) },
                        onAuthDevices = { navController.navigate(Routes.AUTH_DEVICES) },
                    )
                }
                composable(Routes.REQUEST_LOG) {
                    RequestLogScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.AUTH_DEVICES) {
                    AuthDevicesScreen(
                        onBack = { navController.popBackStack() },
                        onRequestLog = { navController.navigate(Routes.REQUEST_LOG) },
                    )
                }
                composable(Routes.MODEL_ABNORMAL) {
                    ModelAbnormalScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProvider = { id -> navController.navigate("provider/$id") },
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCreations = { navController.navigate(Routes.CREATIONS) },
                        onOpenNetworkSettings = { navController.navigate(Routes.NETWORK_SETTINGS) },
                    )
                }
                composable(Routes.NETWORK_SETTINGS) {
                    NetworkSettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenNetworkLog = { navController.navigate(Routes.NETWORK_LOG) },
                    )
                }
                composable(Routes.NETWORK_LOG) {
                    NetworkLogScreen(
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id -> navController.navigate("network_log_detail/$id") },
                    )
                }
                composable(
                    Routes.NETWORK_LOG_DETAIL,
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    NetworkLogDetailScreen(
                        id = id,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    Routes.FREE_COPY,
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    FreeCopyScreen(
                        id = id,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    Routes.CHAT_HISTORY,
                    arguments = listOf(navArgument("conversationId") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("conversationId") ?: 0L
                    ChatHistoryScreen(
                        conversationId = id,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.IN_APP_BROWSER) {
                    InAppBrowserScreen(
                        payload = browserPayload,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.CREATIONS) {
                    CreationsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenChat = { openChat(it) },
                    )
                }
            }
        }
    }
}
