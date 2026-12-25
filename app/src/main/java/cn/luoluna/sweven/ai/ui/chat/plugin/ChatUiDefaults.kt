package cn.luoluna.sweven.ai.ui.chat.plugin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import cn.luoluna.sweven.ai.ui.chat.PickerModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import cn.luoluna.sweven.ai.ui.theme.GlassCard
import cn.luoluna.sweven.ai.ui.theme.GlassSurface
import cn.luoluna.sweven.ai.ui.theme.GlassTopAppBar as TopAppBar
import cn.luoluna.sweven.ai.ui.theme.glassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role as SemanticRole
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale
import cn.luoluna.sweven.ai.data.db.ConversationEntity
import cn.luoluna.sweven.ai.data.db.FolderEntity
import cn.luoluna.sweven.ai.data.db.MessageEntity
import cn.luoluna.sweven.ai.data.db.PresetEntity
import cn.luoluna.sweven.ai.data.db.Role
import cn.luoluna.sweven.ai.data.repo.SmartAi
import cn.luoluna.sweven.ai.data.repo.label
import cn.luoluna.sweven.ai.net.ChatJson
import cn.luoluna.sweven.ai.net.ThinkingDepth
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import cn.luoluna.sweven.ai.ui.chat.ChatError
import cn.luoluna.sweven.ai.ui.chat.ChatItem
import cn.luoluna.sweven.ai.ui.chat.ConversationHit
import cn.luoluna.sweven.ai.ui.chat.ErrorDetailSheet
import cn.luoluna.sweven.ai.ui.chat.MarkdownText
import cn.luoluna.sweven.ai.ui.chat.ReasoningSection
import cn.luoluna.sweven.ai.ui.chat.buildChatTurns
import cn.luoluna.sweven.ai.ui.chat.parseToolCalls
import cn.luoluna.sweven.ai.ui.chat.toolCallNamesOf
import cn.luoluna.sweven.ai.ui.chat.produceUriBitmap
import cn.luoluna.sweven.ai.ui.chat.rememberDataUrlBitmap
import cn.luoluna.sweven.ai.ui.chat.rememberVideoFrame
import cn.luoluna.sweven.ai.ui.chat.FluxVideoPlayer
import cn.luoluna.sweven.ai.ui.chat.style.BubbleStyle
import cn.luoluna.sweven.ai.ui.chat.style.ChatBubble
import cn.luoluna.sweven.ai.ui.chat.style.ChatMessageRow
import cn.luoluna.sweven.ai.ui.chat.style.ChatStyleConfig
import cn.luoluna.sweven.ai.ui.chat.style.ChatStylePreset
import cn.luoluna.sweven.ai.ui.chat.style.slotFor
import cn.luoluna.sweven.ai.ui.chat.timeline.ExecutionTimeline
import cn.luoluna.sweven.ai.ui.chat.timeline.buildExecutionNodes
import cn.luoluna.sweven.ai.ui.chat.timeline.isTurnRunning
import cn.luoluna.sweven.ai.ui.chat.timeline.withLiveNodes
import cn.luoluna.sweven.ai.ui.common.ConfirmDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.openImageExternally
import cn.luoluna.sweven.ai.ui.common.openVideoExternally
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 默认槽位实现：现有 ChatScreen 各区域原样抽出的公共实现。
 * default 插件全部使用这里；其他插件覆写个别槽位时，未覆写区域也回落到这里。
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
object ChatUiDefaults {

    // ---------------- 抽屉 ----------------

    @Composable
    fun Drawer(env: ChatUiEnv) {
        var searchOpen by remember { mutableStateOf(false) }
        var searchFocused by remember { mutableStateOf(false) }
        var groupExpanded by remember { mutableStateOf(true) }
        var showAllByFolder by remember { mutableStateOf(emptySet<Long?>()) }
        var now by remember { mutableStateOf(System.currentTimeMillis()) }
        val focusRequester = remember { FocusRequester() }
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val closeSearch: () -> Unit = {
            if (searchFocused) {
                keyboard?.hide()
                focusManager.clearFocus()
            }
            searchOpen = false
            env.vm.setSearchQuery("")
        }
        val openConversation: (Long) -> Unit = { id ->
            closeSearch()
            env.vm.selectConversation(id)
            env.scope.launch { env.drawerState.close() }
        }
        val newConversation: (Long?) -> Unit = { folderId ->
            closeSearch()
            env.vm.newConversation(folderId)
            env.scope.launch { env.drawerState.close() }
        }
        val folderId = env.selectedFolderTab
        val activeFolder = folderId?.takeIf { id -> env.drawer.folders.any { it.id == id } }
        LaunchedEffect(folderId, activeFolder) {
            if (folderId != activeFolder) {
                env.onSelectFolderTab(null)
                groupExpanded = true
                showAllByFolder = showAllByFolder - folderId
            }
        }
        LaunchedEffect(env.drawerState.isOpen) {
            if (env.drawerState.isOpen) {
                while (true) {
                    now = System.currentTimeMillis()
                    delay(30_000L)
                }
            } else if (searchOpen) {
                closeSearch()
            }
        }

        ModalDrawerSheet(
            modifier = Modifier
                .glassPanel(shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                // 抽屉需要承载长列表与文字，比普通卡片更不透明，避免底层界面透出干扰阅读
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                ),
            drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
            drawerContainerColor = Color.Transparent,
            drawerTonalElevation = 0.dp,
        ) {
            // 顶部：头像 + 昵称，点击编辑资料
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = SemanticRole.Button, onClickLabel = "编辑个人资料", onClick = {
                        closeSearch()
                        env.editUserProfile()
                    })
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            ) {
                cn.luoluna.sweven.ai.ui.chat.UserAvatar(
                    name = env.userName,
                    avatarDataUrl = env.userAvatar,
                    size = 40.dp,
                )
                Text(
                    env.userName?.ifBlank { null } ?: "我",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp),
            ) {
                Text("聊天记录", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { if (searchOpen) closeSearch() else searchOpen = true }) {
                    Icon(
                        if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = if (searchOpen) "关闭搜索" else "搜索对话",
                    )
                }
                // 新建文件夹：样式类似参考图（卡片 + 加号）
                IconButton(onClick = {
                    closeSearch()
                    env.showNewFolder()
                }) {
                    Icon(
                        painter = painterResource(cn.luoluna.sweven.ai.R.drawable.ic_folder_add_outline),
                        contentDescription = "新建文件夹",
                    )
                }
                IconButton(onClick = { newConversation(null) }) {
                    Icon(Icons.Filled.Add, contentDescription = "新建对话")
                }
            }
            if (searchOpen) {
                OutlinedTextField(
                    value = env.searchQuery,
                    onValueChange = env.vm::setSearchQuery,
                    placeholder = { Text("搜索对话与消息…", style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = {
                        if (env.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { env.vm.setSearchQuery("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "清空关键词", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { searchFocused = it.hasFocus },
                )
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                    keyboard?.show()
                }
            }
            HorizontalDivider()
            if (searchOpen && env.searchQuery.isNotBlank()) {
                LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(env.searchResults, key = { it.conversation.id }) { hit ->
                        SearchHitItem(
                            hit = hit,
                            folderName = env.drawer.folders
                                .firstOrNull { it.id == hit.conversation.folderId }?.name,
                            selected = hit.conversation.id == env.current?.id,
                            onClick = { openConversation(hit.conversation.id) },
                        )
                    }
                    if (env.searchResults.isEmpty()) {
                        item(key = "no-result") {
                            Text(
                                "没有匹配的对话",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
                    // 默认分组始终存在；其他行来自真实文件夹数据。
                    val groups: List<FolderEntity?> = listOf(null) + env.drawer.folders
                    groups.forEach { folder ->
                        val groupId = folder?.id
                        val groupKey = groupId?.toString() ?: "default"
                        val expanded = groupExpanded && groupId == activeFolder
                        val conversations = env.drawer.conversationsByFolder[groupId].orEmpty()
                        val presets = groupId?.let { env.drawer.presetsByFolder[it] }.orEmpty()
                        item(key = "folder-$groupKey") {
                            WorkspaceFolderRow(
                                folder = folder,
                                expanded = expanded,
                                conversationCount = conversations.size,
                                onToggle = {
                                    if (groupId == activeFolder) {
                                        groupExpanded = !groupExpanded
                                    } else {
                                        env.onSelectFolderTab(groupId)
                                        groupExpanded = true
                                    }
                                },
                                onNewPreset = { if (groupId != null) env.editPreset(groupId, null) },
                                onRename = { if (folder != null) env.renameFolder(folder) },
                                onDelete = { if (folder != null) env.deleteFolder(folder) },
                            )
                        }
                        if (expanded) {
                            item(key = "new-$groupKey") {
                                WorkspaceChildAction("新会话", Icons.Filled.Add) { newConversation(groupId) }
                            }
                            items(presets, key = { "preset-${it.id}" }) { preset ->
                                PresetDrawerItem(
                                    preset = preset,
                                    onUse = {
                                        closeSearch()
                                        env.vm.startFromPreset(preset)
                                        env.scope.launch { env.drawerState.close() }
                                    },
                                    onEdit = { env.editPreset(preset.folderId, preset) },
                                )
                            }
                            val showAll = groupId in showAllByFolder
                            val visibleConversations = if (showAll) conversations else conversations.take(5)
                            items(visibleConversations, key = { "conversation-${it.id}" }) { conversation ->
                                ConversationDrawerItem(
                                    conv = conversation,
                                    selected = conversation.id == env.current?.id,
                                    now = now,
                                    onSelect = { openConversation(conversation.id) },
                                    onMove = { env.moveConversation(conversation) },
                                    onDelete = { env.vm.deleteConversation(conversation.id) },
                                )
                            }
                            if (conversations.size > 5) {
                                item(key = "more-$groupKey") {
                                    WorkspaceChildAction(
                                        label = if (showAll) "收起其余会话" else "展开其余 ${conversations.size - 5} 个会话",
                                        icon = if (showAll) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    ) {
                                        showAllByFolder = if (showAll) showAllByFolder - groupId else showAllByFolder + groupId
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            NavigationDrawerItem(
                icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                label = { Text("设置") },
                selected = false,
                onClick = {
                    closeSearch()
                    env.scope.launch { env.drawerState.close() }
                    env.onOpenSettings()
                },
            )
        }
    }

    // ---------------- 顶栏 ----------------

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
    @Composable
    fun TopBar(env: ChatUiEnv) {
        Column(Modifier.fillMaxWidth()) {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { env.scope.launch { env.drawerState.open() } }) {
                        Icon(Icons.Filled.Menu, contentDescription = "会话列表")
                    }
                },
                title = {
                    Text(
                        env.current?.title ?: "Flux",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(
                            enabled = env.current != null,
                            onClick = env.editConversationTitle,
                        ),
                    )
                },
                actions = {
                    IconButton(onClick = { env.vm.newConversation(env.selectedFolderTab) }) {
                        Icon(Icons.Filled.Add, contentDescription = "新对话")
                    }
                    Box {
                        var menuOpen by remember { mutableStateOf(false) }
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            env.current?.let { conv ->
                                DropdownMenuItem(
                                    text = { Text("重命名对话") },
                                    onClick = {
                                        menuOpen = false
                                        env.editConversationTitle()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("系统提示词") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Description,
                                            contentDescription = null,
                                            tint = if (conv.systemPrompt != null) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        env.openSystemPrompt()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("聊天记录") },
                                    onClick = {
                                        menuOpen = false
                                        env.onOpenHistory(conv.id)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("界面风格") },
                                onClick = {
                                    menuOpen = false
                                    env.openChatStyle()
                                },
                            )
                        }
                    }
                },
            )
            // 模型独立成行，避免 360dp 与大字体下被顶栏操作挤压。
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .clickable(onClick = env.openModelPicker),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .background(MaterialTheme.colorScheme.tertiary, CircleShape),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                env.isSmartAi -> SmartAi.MODEL_NAME
                                env.currentGroup != null -> env.currentGroup.routeName
                                env.currentPicker != null -> env.currentPicker.displayId
                                else -> "选择一个模型，开始对话"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (env.modelFallback) {
                            Text(
                                "原模型不可用，已切换至可用模型",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = "切换模型",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    // ---------------- 空态 ----------------

    @Composable
    fun EmptyState(env: ChatUiEnv) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            // 用 Top 对齐：360dp 窄屏放不下时从顶部自然滚动，不会被上下同时裁切
            verticalArrangement = Arrangement.Top,
        ) {
            // Flux 品牌标记：冰蓝渐变底、光束与青绿核心点
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary,
                            ),
                        ),
                        RoundedCornerShape(22.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Bolt,
                    contentDescription = "Flux",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(34.dp),
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(11.dp)
                        .size(6.dp)
                        .background(Color.White.copy(alpha = 0.92f), CircleShape),
                )
            }
            Text(
                "FLUX  ·  AI CHAT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                "灵感，从这里开始",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                if (env.currentTarget == null) "选择模型后开始对话。"
                else "把复杂问题讲清楚，让每一个想法更进一步。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "从一个问题开始",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                    )
                    listOf("帮我把一个想法整理成计划", "用简单的话解释一段代码")
                        .forEach { suggestion ->
                            AssistChip(
                                onClick = { env.onInputChange(suggestion) },
                                label = { Text(suggestion) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                }
            }
            if (env.currentTarget == null) {
                TextButton(
                    onClick = env.onGoProviders,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text("添加 AI 厂商")
                }
            } else {
                Text(
                    "点击建议填入输入框，编辑后即可发送。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }

    // ---------------- 消息列表 ----------------

    @Composable
    fun MessageList(env: ChatUiEnv, contentPadding: PaddingValues) {
        var showErrorDetail by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            // 派生数据按"消息列表实例"记忆：Room 每次发射新列表实例，等价于一次内容变更；
            // 放在 items 外面，避免每个列表项重组时都重算一遍（旧实现还会每条 tool 消息全表遍历找工具名）
            val turns = remember(env.messages) { buildChatTurns(env.messages) }
            val toolNames = remember(env.messages) { toolCallNamesOf(env.messages) }
            LazyColumn(
                state = env.listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(turns, key = { it.key }) { item ->
                    when (item) {
                        is ChatItem.Single -> env.renderMessageBubble(item.message, toolNames)
                        is ChatItem.ToolTurn -> env.renderToolTurn(item)
                    }
                }
                if (env.streaming) {
                    item(key = "streaming") {
                        env.renderStreamingBubble()
                    }
                }
                env.error?.let { err ->
                    item(key = "error") {
                        ErrorBar(
                            error = err,
                            onShowDetail = { showErrorDetail = true },
                            onDismiss = { env.vm.dismissError() },
                        )
                    }
                }
                env.notice?.let { note ->
                    item(key = "notice") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp),
                            ) {
                                Text(
                                    note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { env.vm.dismissNotice() }) {
                                    Icon(Icons.Filled.Close, contentDescription = "关闭")
                                }
                            }
                        }
                    }
                }
            }
            MessageQuickNav(
                listState = env.listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp),
            )
            // 用户上翻看历史时来新内容：不抢滚动，改为提示一条可点的浮标
            if (!env.stickToBottom && env.streaming) {
                FilledTonalButton(
                    onClick = env.onJumpToLatest,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    Text("有新进度 ↓")
                }
            }
        }
        if (showErrorDetail) {
            env.error?.let { err ->
                ErrorDetailSheet(error = err, onDismiss = { showErrorDetail = false })
            }
        }
    }

    /** 错误条：整条可点击打开详情半窗；行内按钮复制完整错误文本 */
    @Composable
    private fun ErrorBar(
        error: ChatError,
        onShowDetail: () -> Unit,
        onDismiss: () -> Unit,
    ) {
        val context = LocalContext.current
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onShowDetail),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                ) {
                    // 分类标签：区分「请求参数问题」（换模型也没用）与「候选全部不可用」（上游的锅）
                    error.kind?.let { kind ->
                        Text(
                            kind.label(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                        )
                    }
                    Text(
                        error.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = {
                    copyText(context, error.detailText())
                    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = "复制错误信息",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭")
                }
            }
        }
    }

    // ---------------- 单条消息（用户/助手共用一套组件） ----------------

    /**
     * 消息头：头像 + 名字。**用户与助手共用这一个组件**，只有顺序不同
     * （助手 = 头像在左，用户 = 名字在左）；左右对齐由 [ChatMessageRow] 的 RoleProfile 决定。
     */
    @Composable
    fun MessageHeader(env: ChatUiEnv, message: MessageEntity) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            if (message.role == Role.USER) {
                Text(
                    env.userName?.ifBlank { null } ?: "我",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                cn.luoluna.sweven.ai.ui.chat.UserAvatar(
                    name = env.userName,
                    avatarDataUrl = env.userAvatar,
                    size = 24.dp,
                    modifier = Modifier.padding(start = 6.dp),
                )
            } else {
                // 按消息记录的模型显示当时回复者，而非当前选中模型
                val recorded = message.providerId?.let { pid ->
                    message.modelName?.let { name -> env.modelsByKey[pid to name] }
                }
                if (recorded != null) {
                    cn.luoluna.sweven.ai.ui.chat.ProviderAvatar(
                        name = recorded.provider.alias,
                        mode = recorded.provider.logoMode,
                        value = recorded.provider.logoValue,
                        baseUrl = recorded.provider.baseUrl,
                        size = 24.dp,
                    )
                } else {
                    if (!message.modelName.isNullOrBlank()) {
                        cn.luoluna.sweven.ai.ui.chat.InitialAvatar(name = message.modelName, size = 24.dp)
                    } else cn.luoluna.sweven.ai.ui.chat.AssistantAvatar(size = 24.dp)
                }
                Text(
                    when {
                        recorded != null -> recorded.displayName
                        // 模型已删除：保留原始模型名，头像无法匹配回落机器人
                        message.modelName != null -> message.modelName
                        // 旧数据未记录模型：诚实显示"助手"，不按会话当前模型猜测
                        else -> "助手"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }

    /** 正文文字样式：样式表开了等宽就用等宽字体（唯一入口，别在各处再写一遍 if monospace） */
    @Composable
    fun bodyTextStyle(style: BubbleStyle): TextStyle =
        if (style.monospace) {
            MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont)
        } else {
            MaterialTheme.typography.bodyMedium
        }

    /** 流式消息头：机器人头像 + 状态文案 */
    @Composable
    fun StreamingMessageHeader(generatingImage: Boolean, picker: PickerModel? = null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            if (picker != null) {
                cn.luoluna.sweven.ai.ui.chat.ProviderAvatar(
                    picker.provider.alias, picker.provider.logoMode, picker.provider.logoValue, picker.provider.baseUrl, size = 24.dp,
                )
            } else cn.luoluna.sweven.ai.ui.chat.AssistantAvatar(size = 24.dp)
            Text(
                if (generatingImage) "生成中" else "回复中",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }

    /**
     * 工具名查表：由 [MessageList] 用 `remember(messages)` 算好传入（[toolCallNamesOf] 全表遍历一次），
     * 不再每条工具消息各算一遍。找不到（旧数据/被删）返回 null，界面回落只显示「工具」。
     */
    private fun toolNameFor(toolNames: Map<String, String>, toolCallId: String?): String? {
        if (toolCallId.isNullOrBlank()) return null
        return toolNames[toolCallId]
    }

    /** 助手消息请求的工具名列表（插件单条渲染时的提示行；默认路径已由工具链折叠段呈现） */
    private fun toolNamesOf(message: MessageEntity): List<String> =
        parseToolCalls(message.toolCallsJson).map { it.name }

    /** 工具结果气泡：紧凑卡片，显示工具名与结果摘要，点击展开全文（样式来自 slotFor(TOOL)） */
    @Composable
    fun ToolMessageBubble(env: ChatUiEnv, message: MessageEntity, toolNames: Map<String, String>) {
        var expanded by remember { mutableStateOf(false) }
        val slot = env.chatStyle.slotFor(Role.TOOL)
        val name = toolNameFor(toolNames, message.toolCallId)
        ChatMessageRow(profile = slot.profile) {
            ChatBubble(
                style = slot.style,
                modifier = Modifier.clickable { expanded = !expanded },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        if (name != null) "工具结果 · $name" else "工具结果",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(start = 4.dp),
                    )
                }
                Text(
                    message.content,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFont),
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    if (expanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }

    /**
     * 单条消息气泡：**用户消息与助手消息走同一个组件、同一条代码路径**。
     * 差异只来自 [ChatStyleConfig.slotFor]（样式 / 布局档案 / 对齐），内容顺序也完全一致：
     * 工具提示行 → 图片行 → 思考折叠 + 正文气泡。
     */
    @Composable
    fun MessageBubble(env: ChatUiEnv, message: MessageEntity, toolNames: Map<String, String>) {
        if (message.role == Role.TOOL) {
            ToolMessageBubble(env, message, toolNames)
            return
        }
        val slot = env.chatStyle.slotFor(message.role)
        ChatMessageRow(
            profile = slot.profile,
            header = { MessageHeader(env, message) },
            footer = {
                MessageActionsRow(
                    alignEnd = slot.alignEnd,
                    enabled = !env.streaming,
                    onCopy = { env.copyMessage(message) },
                    onRegenerate = { env.vm.regenerateFrom(message) },
                    onMore = { env.showMessageActions(message) },
                    copyEnabled = message.images.isEmpty(),
                )
                MessageUsageRow(message, alignEnd = slot.alignEnd)
            },
        ) {
            // 本轮该消息请求调用的工具（只有助手消息有数据，用户消息为空 → 自动不渲染）
            toolNamesOf(message).takeIf { it.isNotEmpty() }?.let { names ->
                Text(
                    "调用工具：${names.joinToString("、")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            // 图片行：用户（附图提问）与助手（生图）完全一致
            if (message.images.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    message.images.forEach { url ->
                        MessageImage(url = url, onClick = env.showImage, openExternal = env.imageOpenExternal)
                    }
                }
            }
            if (message.content.isNotBlank() || !message.reasoning.isNullOrBlank()) {
                ChatBubble(
                    style = slot.style,
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = { env.showDetail(message) },
                    ),
                ) {
                    // 用户消息没有 reasoning（null）→ 只有助手侧渲染
                    if (!message.reasoning.isNullOrBlank()) {
                        ReasoningSection(message.reasoning, inProgress = false)
                    }
                    MarkdownText(message.content, style = bodyTextStyle(slot.style))
                }
            }
        }
    }

    /**
     * 逻辑轮次项：一个 AI 执行轨迹（多次工具调用折叠成时间线）+ 该轮最终答复，
     * 共用一个头像与操作行。展开状态用 rememberSaveable：LazyColumn 为带 key 的 item 提供
     * SaveableStateHolder，滚出屏幕再回来不丢展开状态，也不会与其他轮次串台。
     * 没有最终答复（轮数上限/中断/报错）时只显示轨迹与提示，内容不丢。
     */
    @Composable
    fun ToolTurnItem(env: ChatUiEnv, turn: ChatItem.ToolTurn) {
        val config = env.chatStyle
        val slot = config.slotFor(Role.ASSISTANT)
        val target = turn.answer ?: turn.steps.last().assistant
        val running = isTurnRunning(turn, env.streaming)
        val nodes = withLiveNodes(
            nodes = buildExecutionNodes(turn),
            liveToolCalls = env.liveToolCalls,
            running = running,
        )
        var expanded by rememberSaveable(turn.key) { mutableStateOf(false) }
        ChatMessageRow(
            profile = slot.profile,
            header = { MessageHeader(env, target) },
            footer = {
                MessageActionsRow(
                    alignEnd = false,
                    enabled = !env.streaming,
                    onCopy = { env.copyMessage(target) },
                    // 整轮重生成：从本轮第一条消息起删除（含工具调用与结果），避免留下孤立 tool 消息
                    onRegenerate = {
                        env.vm.regenerateToolTurn(target.conversationId, turn.steps.first().assistant.id)
                    },
                    onMore = { env.showMessageActions(target) },
                    copyEnabled = target.images.isEmpty(),
                )
                MessageUsageRow(target, alignEnd = false)
            },
        ) {
            ChatBubble(
                style = slot.style,
                modifier = Modifier.combinedClickable(
                    onClick = {},
                    onLongClick = { env.showDetail(target) },
                ),
            ) {
                ExecutionTimeline(
                    nodes = nodes,
                    turnRunning = running,
                    expanded = expanded,
                    onToggleExpanded = { expanded = !expanded },
                    config = config,
                    onShowDetail = env.showDetail,
                )
                val answer = turn.answer
                if (answer == null && !running) {
                    Text(
                        "工具调用已结束，本轮未产生答复（可用下方「重新生成」重试）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (answer != null && answer.images.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        answer.images.forEach { url ->
                            MessageImage(
                                url = url,
                                onClick = env.showImage,
                                openExternal = env.imageOpenExternal,
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------------- 流式气泡 ----------------

    /**
     * 流式气泡容器：在列表项内部收集流式文本，
     * 使状态变化只重组这一个列表项，而不是整个页面。
     */
    @Composable
    fun StreamingBubble(env: ChatUiEnv) {
        val reasoning by env.vm.streamingReasoning.collectAsStateWithLifecycle()
        val content by env.vm.streamingText.collectAsStateWithLifecycle()
        val generatingImage by env.vm.generatingImage.collectAsStateWithLifecycle()

        // 跟随滚动：视口已接近底部时才自动下滚到最新内容，避免打断用户上翻
        LaunchedEffect(content, reasoning, generatingImage) {
            val info = env.listState.layoutInfo
            val last = info.totalItemsCount - 1
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@LaunchedEffect
            if (lastVisible >= last - 1) env.listState.scrollBy(1_000_000f)
        }

        Column(Modifier.fillMaxWidth()) {
            val slot = env.chatStyle.slotFor(Role.ASSISTANT)
            ChatMessageRow(profile = slot.profile) {
                StreamingBubbleContent(
                    reasoning = reasoning,
                    content = content,
                    style = slot.style,
                    generatingImage = generatingImage,
                    picker = env.currentPicker,
                )
            }
        }
    }

    @Composable
    fun StreamingBubbleContent(
        reasoning: String,
        content: String,
        style: BubbleStyle,
        generatingImage: Boolean = false,
        picker: PickerModel? = null,
    ) {
        val bodyStyle = bodyTextStyle(style)
        Column(Modifier.fillMaxWidth()) {
            StreamingMessageHeader(generatingImage, picker)
            ChatBubble(style = style) {
                if (generatingImage) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            "正在生成图片，请稍候…",
                            style = bodyStyle,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                } else {
                    if (reasoning.isNotBlank()) {
                        ReasoningSection(reasoning, inProgress = content.isEmpty())
                    }
                    if (content.isNotEmpty()) {
                        Text(content + " ▍", style = bodyStyle)
                    }
                }
            }
        }
    }

    // ---------------- 附件行 ----------------

    @Composable
    fun AttachmentRow(env: ChatUiEnv) {
        if (env.editAttachments.isEmpty() && env.attachments.isEmpty() && env.attachmentDataUrls.isEmpty()) return
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            env.editAttachments.forEach { url ->
                DataUrlThumb(url = url, onRemove = { env.removeEditAttachment(url) })
            }
            env.attachmentDataUrls.forEach { url ->
                DataUrlThumb(url = url, onRemove = { env.removeAttachmentDataUrl(url) })
            }
            env.attachments.forEach { uri ->
                AttachmentThumb(uri = uri, onRemove = { env.removeAttachment(uri) })
            }
        }
    }

    // ---------------- 输入栏（底部输入面板） ----------------

    @Composable
    fun InputBar(env: ChatUiEnv) {
        var expandOpen by remember { mutableStateOf(false) }
        val onPanel = MaterialTheme.colorScheme.onSurfaceVariant
        val canSend = env.input.isNotBlank() || env.attachments.isNotEmpty() ||
            env.editAttachments.isNotEmpty() || env.attachmentDataUrls.isNotEmpty()

        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
            ) {
                // 瞬态行：上下文用量 / 编辑提示 / 待发送附件
                env.contextEstimateText?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (env.contextEstimateLevel) {
                            2 -> MaterialTheme.colorScheme.error
                            1 -> MaterialTheme.colorScheme.tertiary
                            else -> onPanel
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                    )
                }
                if (env.editingMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp),
                        ) {
                            Text(
                                "正在编辑消息，发送后将替换原消息并重发",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = env.cancelEditing) {
                                Icon(Icons.Filled.Close, contentDescription = "取消编辑")
                            }
                        }
                    }
                }
                env.renderAttachmentRow()

                // 主输入框：玻璃面板内的柔和内嵌区域
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.48f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    TextField(
                        value = env.input,
                        onValueChange = env.onInputChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("输入消息与AI聊天", color = onPanel) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                        ),
                        maxLines = 5,
                        trailingIcon = {
                            IconButton(onClick = { expandOpen = true }) {
                                Icon(
                                    Icons.Filled.CloseFullscreen,
                                    contentDescription = "展开输入",
                                    tint = onPanel,
                                )
                            }
                        },
                    )
                }

                // 底部工具栏：左（模型/思考）右（加号/发送）
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // 单模型目标显示厂商 logo；聚合路由没有固定厂商时使用助手头像。
                        IconButton(onClick = env.openModelPicker) {
                            val picker = env.currentPicker
                            if (picker != null) {
                                cn.luoluna.sweven.ai.ui.chat.ProviderAvatar(
                                    name = picker.provider.alias,
                                    mode = picker.provider.logoMode,
                                    value = picker.provider.logoValue,
                                    baseUrl = picker.provider.baseUrl,
                                    size = 26.dp,
                                )
                            } else cn.luoluna.sweven.ai.ui.chat.AssistantAvatar(size = 26.dp)
                        }
                        // TODO 搜索功能未开发，先隐藏（原跳转抽屉搜索框，等独立搜索功能做好再放出）
                        // IconButton(onClick = { env.scope.launch { env.drawerState.open() } }) {
                        //     Icon(Icons.Filled.Search, contentDescription = "搜索", tint = onPanel)
                        // }
                        // 思考模式：仅具备推理能力的模型显示（smartAi 按候选并集判断）
                        if (env.showReasoning) {
                            Box {
                                var thinkMenuOpen by remember { mutableStateOf(false) }
                                val thinkingOn = env.effectiveThinkingDepth != ThinkingDepth.OFF
                                IconButton(onClick = { thinkMenuOpen = true }) {
                                    Box(Modifier.size(26.dp)) {
                                        Icon(
                                            Icons.Filled.Lightbulb,
                                            contentDescription = "思考模式",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                        if (thinkingOn) {
                                            Box(
                                                Modifier
                                                    .size(7.dp)
                                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                                                    .align(Alignment.TopEnd),
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = thinkMenuOpen,
                                    onDismissRequest = { thinkMenuOpen = false },
                                ) {
                                    ThinkingDepth.LABELS.forEach { (value, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            leadingIcon = {
                                                if (env.effectiveThinkingDepth == value) {
                                                    Icon(
                                                        Icons.Filled.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            },
                                            onClick = {
                                                env.vm.setThinkingDepth(value)
                                                thinkMenuOpen = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        // 工具：仅当前目标支持工具调用时显示（模型能力 + OpenAI 兼容协议）；
                        // 点开半窗勾选本次会话可用的本地工具，已选数量以角标提示
                        if (env.showTools) {
                            Box {
                                IconButton(onClick = env.openToolPicker) {
                                    Box(Modifier.size(26.dp)) {
                                        Icon(
                                            Icons.Outlined.Build,
                                            contentDescription = "工具",
                                            tint = if (env.selectedToolCount > 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                onPanel
                                            },
                                            modifier = Modifier.size(22.dp),
                                        )
                                        if (env.selectedToolCount > 0) {
                                            Box(
                                                Modifier
                                                    .size(7.dp)
                                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                                                    .align(Alignment.TopEnd),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // 加号（添加图片等）：仅支持图片输入的模型显示（smartAi 按候选并集判断）
                        if (env.showImageInput) {
                            IconButton(onClick = env.pickImages) {
                                Icon(Icons.Filled.Add, contentDescription = "添加图片", tint = onPanel)
                            }
                        }
                        if (env.streaming) {
                            // 流式中变为停止按钮；二次点击确认逻辑在 vm.onStopTap，首点居中提示
                            IconButton(onClick = { env.vm.onStopTap() }) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .background(MaterialTheme.colorScheme.error, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "停止",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        } else {
                            IconButton(onClick = env.send, enabled = canSend) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .background(
                                            if (canSend) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.ArrowUpward,
                                        contentDescription = "发送",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 上拉展开的大输入框
        if (expandOpen) {
            ModalBottomSheet(
                onDismissRequest = { expandOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    OutlinedTextField(
                        value = env.input,
                        onValueChange = env.onInputChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        placeholder = { Text("输入消息与AI聊天") },
                    )
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        TextButton(onClick = { expandOpen = false }) { Text("收起") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                expandOpen = false
                                env.send()
                            },
                            enabled = canSend && !env.streaming,
                        ) { Text("发送") }
                    }
                }
            }
        }
    }

    // ---------------- 可复用组件 ----------------

    /** 气泡下方操作行：复制 / 重新生成 / 更多；copyEnabled=false 时复制置灰（媒体消息无文本可复制） */
    @Composable
    fun MessageActionsRow(
        alignEnd: Boolean,
        enabled: Boolean,
        onCopy: () -> Unit,
        onRegenerate: () -> Unit,
        onMore: () -> Unit,
        copyEnabled: Boolean = true,
    ) {
        // 重新生成会删除其后回复（或助手消息自身），不可逆，先弹确认
        var pendingRegenerate by remember { mutableStateOf(false) }
        Row(
            horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SmallMessageAction(Icons.Filled.ContentCopy, "复制", enabled && copyEnabled, onCopy)
            SmallMessageAction(Icons.Filled.Refresh, "重新生成", enabled) { pendingRegenerate = true }
            SmallMessageAction(Icons.Filled.MoreVert, "更多", enabled, onMore)
        }
        if (pendingRegenerate) {
            ConfirmDialog(
                title = "重新生成",
                text = "将删除该消息之后的回复并重新请求，当前未完成的内容会被丢弃。确定？",
                onDismiss = { pendingRegenerate = false },
                onConfirm = {
                    pendingRegenerate = false
                    onRegenerate()
                },
            )
        }
    }

    /**
     * 助手消息正下方的 token 消耗行：上传 / 下载 / 速度 / 生成耗时。
     * 无 usage 数据（旧消息、生图、厂商不回传）时不渲染。
     */
    @Composable
    fun MessageUsageRow(message: MessageEntity, alignEnd: Boolean) {
        val prompt = message.promptTokens
        val completion = message.completionTokens
        if (prompt == null && completion == null) return
        val totalSec = message.totalMs?.takeIf { it > 0 }?.let { it / 1000.0 }
        Row(
            horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
        ) {
            if (prompt != null) {
                UsageItem(
                    icon = Icons.Filled.ArrowUpward,
                    text = buildString {
                        append(formatTokenCount(prompt))
                        append(" tokens")
                        message.cachedTokens?.takeIf { it > 0 }?.let {
                            append(" (${formatTokenCount(it)} cached)")
                        }
                    },
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (completion != null) {
                UsageItem(
                    icon = Icons.Filled.ArrowDownward,
                    text = "${formatTokenCount(completion)} tokens",
                    modifier = Modifier.weight(1f, fill = false),
                )
                // 速度 = 输出 token ÷ 总耗时（与厂商口径一致的端到端速度）
                if (totalSec != null) {
                    UsageItem(
                        icon = Icons.Filled.Bolt,
                        text = String.format(Locale.US, "%.1f tok/s", completion / totalSec),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            if (totalSec != null) {
                UsageItem(
                    icon = Icons.Filled.Schedule,
                    text = String.format(Locale.US, "%.1fs", totalSec),
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }

    @Composable
    private fun UsageItem(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
        // 调用处传入 weight(fill=false)：短内容保持固有宽度，超长项被压进均分宽度内跑马灯滚动
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .padding(start = 3.dp, end = 12.dp)
                    .basicMarquee(),
            )
        }
    }

    /** token 数紧凑格式：≥1000 转 K 保留一位小数（去尾零），如 3.3K / 514 */
    private fun formatTokenCount(n: Long): String = if (n >= 1000) {
        val k = n / 1000.0
        if (k % 1.0 == 0.0) "${k.toInt()}K" else String.format(Locale.US, "%.1fK", k)
    } else {
        n.toString()
    }

    @Composable
    fun SmallMessageAction(
        icon: ImageVector,
        description: String,
        enabled: Boolean,
        onClick: () -> Unit,
    ) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(28.dp)) {
            Icon(
                icon,
                contentDescription = description,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                },
                modifier = Modifier.size(16.dp),
            )
        }
    }

    /**
     * 消息区右侧快速导航（垂直居中，从上到下）：
     * 顶 = 回到列表顶部；上 = 当前消息顶部（已在其顶部则跳上一条消息）；
     * 下 = 露出当前消息最下面（底部已可见则跳到下一条消息）；底 = 回到底部（已在底部则不响应）。
     * 「当前消息」取视口顶部可见的消息。滑动列表时隐藏；停止滚动且不在顶部/底部时显示，3 秒后淡出隐藏，再次滑动立即隐藏。
     */
    @Composable
    fun MessageQuickNav(listState: LazyListState, modifier: Modifier = Modifier) {
        val scope = rememberCoroutineScope()
        // 判定"已贴着当前消息顶部/底部"的容差
        val tolerancePx = with(LocalDensity.current) { 16.dp.toPx() }

        val scrolling = listState.isScrollInProgress
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(scrolling) {
            if (scrolling) {
                visible = false
            } else if (listState.canScrollBackward && listState.canScrollForward) {
                // 停止滚动且不在顶部/底部：显示，3 秒后淡出；期间再次滑动会走上面分支立即隐藏
                visible = true
                delay(3000)
                visible = false
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = modifier,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                QuickNavButton("顶", "回到顶部", filled = true) {
                    scope.launch { listState.animateScrollToItem(0) }
                }
                QuickNavButton("上", "跳到当前消息顶部，已在顶部则跳上一条消息", filled = false) {
                    scope.launch {
                        val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
                            ?: return@launch
                        val target = if (first.offset >= -tolerancePx) first.index - 1 else first.index
                        if (target >= 0) listState.animateScrollToItem(target)
                    }
                }
                QuickNavButton("下", "跳到当前消息最下面，底部已可见则跳下一条消息", filled = false) {
                    scope.launch {
                        val layout = listState.layoutInfo
                        val first = layout.visibleItemsInfo.firstOrNull() ?: return@launch
                        // 当前消息底边与视口底边的距离；还有距离则只滚到消息末尾
                        val distance = first.offset + first.size - layout.viewportEndOffset
                        if (distance > tolerancePx) {
                            listState.animateScrollBy(distance.toFloat())
                        } else if (first.index < layout.totalItemsCount - 1) {
                            listState.animateScrollToItem(first.index + 1)
                        }
                    }
                }
                QuickNavButton("底", "回到底部", filled = true) {
                    scope.launch {
                        // 已在底部则不响应
                        if (!listState.canScrollForward) return@launch
                        listState.animateScrollToItem(listState.layoutInfo.totalItemsCount - 1)
                        // 最后一条消息可能高于视口；大步长滚动，LazyList 会在真正的底部停下
                        listState.animateScrollBy(1_000_000f)
                    }
                }
            }
        }
    }

    @Composable
    fun QuickNavButton(label: String, desc: String, filled: Boolean, onClick: () -> Unit) {
        val buttonModifier = Modifier
            .size(38.dp)
            .semantics { contentDescription = desc }
        if (filled) {
            FilledIconButton(onClick = onClick, modifier = buttonModifier) {
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        } else {
            FilledTonalIconButton(onClick = onClick, modifier = buttonModifier) {
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    @Composable
    fun MessageImage(url: String, onClick: (androidx.compose.ui.graphics.ImageBitmap) -> Unit, openExternal: Boolean = false) {
        // 视频消息（视频生成结果）：封面帧 + 播放角标，点击原位内嵌播放（设置外部打开则直接交系统播放器）
        if (MessageEntity.isVideo(url)) {
            VideoBubble(url.removePrefix(MessageEntity.VIDEO_PREFIX), openExternal)
            return
        }
        // 「我的创作」里被清理的图片：原位渲染占位块，告知资源已删除
        if (MessageEntity.isDeletedImage(url)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.size(140.dp),
                ) {
                    Icon(
                        Icons.Filled.HideImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        "资源已被清理",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            return
        }
        val context = LocalContext.current
        val bitmap = rememberDataUrlBitmap(url).value
        Surface(shape = RoundedCornerShape(10.dp)) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            // 设置「图片用系统应用打开」：点击直接交系统查看器
                            if (openExternal) openImageExternally(context, url) else onClick(bitmap)
                        },
                )
            } else {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(140.dp)) {}
            }
        }
    }

    /** 视频消息气泡：封面帧（缺帧用占位）+ 播放角标，点击原位展开 VideoView 播放器（设置外部打开则直接交系统播放器） */
    @Composable
    private fun VideoBubble(path: String, openExternal: Boolean) {
        var playing by remember(path) { mutableStateOf(false) }
        val context = LocalContext.current
        val frame = rememberVideoFrame(path)
        Box(
            Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(10.dp))
                .then(
                    if (playing) {
                        Modifier
                    } else {
                        Modifier.clickable {
                            if (openExternal) openVideoExternally(context, java.io.File(path)) else playing = true
                        }
                    },
                ),
        ) {
            if (playing) {
                FluxVideoPlayer(
                    path,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(frame?.let { it.width.toFloat() / it.height } ?: 16f / 9f),
                )
            } else {
                if (frame != null) {
                    Image(
                        bitmap = frame,
                        contentDescription = "视频封面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(frame.width.toFloat() / frame.height),
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .background(Color(0x80000000), CircleShape)
                        .padding(4.dp),
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "播放视频",
                        tint = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }

    @Composable
    fun AttachmentThumb(uri: android.net.Uri, onRemove: () -> Unit) {        val context = LocalContext.current
        val bitmap = produceUriBitmap(context, uri).value
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = RoundedCornerShape(8.dp)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp),
                    )
                } else {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(72.dp)) {}
                }
            }
            TextButton(onClick = onRemove) { Text("移除", style = MaterialTheme.typography.labelSmall) }
        }
    }

    /** 编辑态保留的原图附件（已是压缩过的 data URL，直接解码展示） */
    @Composable
    fun DataUrlThumb(url: String, onRemove: () -> Unit) {
        val bitmap = rememberDataUrlBitmap(url).value
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = RoundedCornerShape(8.dp)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp),
                    )
                } else {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(72.dp)) {}
                }
            }
            TextButton(onClick = onRemove) { Text("移除", style = MaterialTheme.typography.labelSmall) }
        }
    }

    /** 工作区树的一级分组行；文件夹操作与展开按钮各自保留独立的触摸目标。 */
    @Composable
    private fun WorkspaceFolderRow(
        folder: FolderEntity?,
        expanded: Boolean,
        conversationCount: Int,
        onToggle: () -> Unit,
        onNewPreset: () -> Unit,
        onRename: () -> Unit,
        onDelete: () -> Unit,
    ) {
        var menuOpen by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = SemanticRole.Button, onClick = onToggle)
                    .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Icon(
                    if (expanded) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                    contentDescription = null,
                    tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    folder?.name ?: "聊天",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (conversationCount > 0) {
                    Text(
                        conversationCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (folder != null) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "${folder.name} 文件夹菜单",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("新建预设") },
                            onClick = { menuOpen = false; onNewPreset() },
                        )
                        DropdownMenuItem(
                            text = { Text("重命名文件夹") },
                            onClick = { menuOpen = false; onRename() },
                        )
                        DropdownMenuItem(
                            text = { Text("删除文件夹") },
                            onClick = { menuOpen = false; onDelete() },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun WorkspaceChildAction(label: String, icon: ImageVector, onClick: () -> Unit) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
                .padding(start = 36.dp, end = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = SemanticRole.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }

    @Composable
    fun PresetDrawerItem(
        preset: PresetEntity,
        onUse: () -> Unit,
        onEdit: () -> Unit,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth().padding(start = 36.dp, end = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = SemanticRole.Button, onClickLabel = "使用预设", onClick = onUse)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp),
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    preset.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("预设", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "编辑预设 ${preset.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }

    /** 搜索结果项：会话标题 + 命中片段/所在文件夹 */
    @Composable
    fun SearchHitItem(
        hit: ConversationHit,
        folderName: String?,
        selected: Boolean,
        onClick: () -> Unit,
    ) {
        val snippet = hit.snippet
        val subtitle = when {
            snippet != null -> snippet.replace('\n', ' ').take(60) +
                (folderName?.let { "  ·  $it" } ?: "")
            folderName != null -> "「$folderName」中的对话"
            else -> "标题命中"
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .clickable(role = SemanticRole.Button, onClick = onClick)
                .semantics { this.selected = selected }
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                hit.conversation.title.ifBlank { "未命名会话" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    @Composable
    fun ConversationDrawerItem(
        conv: ConversationEntity,
        selected: Boolean,
        onSelect: () -> Unit,
        onMove: () -> Unit,
        onDelete: () -> Unit,
        now: Long = System.currentTimeMillis(),
    ) {
        var menuOpen by remember { mutableStateOf(false) }
        val title = conv.title.ifBlank { "未命名会话" }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 36.dp, end = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f)
                    .clickable(role = SemanticRole.Button, onClickLabel = "打开会话", onClick = onSelect)
                    .semantics { this.selected = selected }
                    .heightIn(min = 48.dp)
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    relativeConversationTime(conv.updatedAt, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "$title 会话菜单",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("移动到文件夹…") },
                        onClick = { menuOpen = false; onMove() },
                    )
                    DropdownMenuItem(
                        text = { Text("删除对话") },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }

    private fun relativeConversationTime(updatedAt: Long, now: Long): String {
        val minutes = (now - updatedAt).coerceAtLeast(0) / 60_000
        val hours = minutes / 60
        val days = hours / 24
        return when {
            minutes == 0L -> "刚刚"
            hours == 0L -> "${minutes}分钟前"
            days == 0L -> "${hours}小时前"
            days < 7 -> "${days}天前"
            days < 30 -> "${days / 7}周前"
            days < 365 -> "${days / 30}个月前"
            else -> "${days / 365}年前"
        }
    }

    fun copyText(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Flux", text))
    }
}

/**
 * 插件间槽位互调的内部桥：messageList 里渲染单条气泡时回落到插件覆写或默认。
 * 宿主在构建 Env 后注入当前激活插件，供默认实现内部调用。
 * 扩展属性无 backing field，实际存储在 [activePluginStore]。
 */
private val activePluginStore = java.util.WeakHashMap<ChatUiEnv, ChatUiPlugin>()

internal var ChatUiEnv.activePlugin: ChatUiPlugin?
    get() = activePluginStore[this]
    set(value) {
        if (value != null) activePluginStore[this] = value else activePluginStore.remove(this)
    }

/**
 * 当前生效的样式表：自定义 JSON 覆盖 > 插件自带 [ChatUiPlugin.chatStyle] > 按插件 id 映射的内置预设。
 * 所有默认绘制路径都从这里取样式，**禁止**在绘制代码里硬编码颜色/圆角/内边距。
 */
internal val ChatUiEnv.chatStyle: ChatStyleConfig
    get() = styleOverride
        ?: activePlugin?.chatStyle
        ?: ChatStylePreset.of(activePlugin?.id).config()

@Composable
internal fun ChatUiEnv.renderMessageBubble(message: MessageEntity, toolNames: Map<String, String>) {
    val plugin = activePlugin
    val slot = plugin?.messageBubble
    if (slot != null) {
        // 插件接管时由插件自理（槽位签名保持不变，第三方皮肤不受影响）
        slot(this, message)
    } else {
        ChatUiDefaults.MessageBubble(this, message, toolNames)
    }
}

@Composable
internal fun ChatUiEnv.renderStreamingBubble() {
    val plugin = activePlugin
    val slot = plugin?.streamingBubble
    if (slot != null) slot(this) else ChatUiDefaults.StreamingBubble(this)
}

/**
 * 工具轮次项（工具链 + 最终答复）的插件分发：与 [renderMessageBubble] 同理，
 * 皮肤插件覆写 toolTurn 才能让「带工具调用的回复」与普通回复保持同一风格。
 */
@Composable
internal fun ChatUiEnv.renderToolTurn(turn: ChatItem.ToolTurn) {
    val plugin = activePlugin
    val slot = plugin?.toolTurn
    if (slot != null) slot(this, turn) else ChatUiDefaults.ToolTurnItem(this, turn)
}

@Composable
internal fun ChatUiEnv.renderAttachmentRow() {
    val plugin = activePlugin
    val slot = plugin?.attachmentRow
    if (slot != null) slot(this) else ChatUiDefaults.AttachmentRow(this)
}
