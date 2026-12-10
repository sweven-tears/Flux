package cn.luoluna.sweven.ai.ui.provider

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.data.db.ModelEntity
import cn.luoluna.sweven.ai.data.db.ModelType
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigBottomSheet
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.UiMetrics

private val EDITOR_TABS = listOf("基本信息", "高级设置", "内置工具")

/** 在底部表单中编辑基本信息、高级设置与内置工具。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModelEditorSheet(
    providerId: Long,
    isGeminiPreset: Boolean,
    existing: ModelEntity?,
    initialName: String? = null,
    /** 本模型绑定的密钥：手动新建时由厂商详情页传入 */
    apiKeyId: Long? = null,
    /** 同厂商已占用的引用名（含自身 id 之外的全部模型），用于实时冲突校验 */
    takenRefs: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onSave: (ModelEntity) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }

    // 基本信息
    var name by remember { mutableStateOf(existing?.name ?: initialName.orEmpty()) }
    // 区分名：跨密钥同名时用户手动填写（上游 id 永远不动）；空 = 与模型 id 相同
    var refName by remember { mutableStateOf(existing?.refName.orEmpty()) }
    var alias by remember { mutableStateOf(existing?.alias.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: ModelType.CHAT) }
    var inText by remember { mutableStateOf(existing?.inputText ?: true) }
    var inImage by remember { mutableStateOf(existing?.inputImage ?: false) }
    var inVideo by remember { mutableStateOf(existing?.inputVideo ?: false) }
    var outText by remember { mutableStateOf(existing?.outputText ?: true) }
    var outImage by remember { mutableStateOf(existing?.outputImage ?: false) }
    var outVideo by remember { mutableStateOf(existing?.outputVideo ?: false) }
    var tools by remember { mutableStateOf(existing?.capabilityTools ?: true) }
    var reasoning by remember { mutableStateOf(existing?.capabilityReasoning ?: false) }

    // 高级设置
    var temperature by remember { mutableStateOf(existing?.temperature?.toString() ?: "") }
    var topP by remember { mutableStateOf(existing?.topP?.toString() ?: "") }
    var maxTokens by remember { mutableStateOf(existing?.maxTokens?.toString() ?: "") }
    var presence by remember { mutableStateOf(existing?.presencePenalty?.toString() ?: "") }
    var frequency by remember { mutableStateOf(existing?.frequencyPenalty?.toString() ?: "") }
    var contextWindow by remember { mutableStateOf(existing?.contextWindow?.toString() ?: "") }
    var customHeaders by remember { mutableStateOf(existing?.customHeaders.orEmpty()) }
    var customBody by remember { mutableStateOf(existing?.customBody.orEmpty()) }

    // 内置工具
    var googleSearch by remember { mutableStateOf(existing?.builtinGoogleSearch ?: false) }
    var urlContext by remember { mutableStateOf(existing?.builtinUrlContext ?: false) }
    var imageGen by remember { mutableStateOf(existing?.builtinImageGen ?: false) }

    var error by remember { mutableStateOf<String?>(null) }

    fun parseNum(s: String): Double? = s.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()

    fun save() {
        val finalName = name.trim()
        if (finalName.isEmpty()) {
            error = "请填写模型 id"
            tab = 0
            return
        }
        val finalRef = refName.trim().ifEmpty { finalName }
        // 同厂商内对外引用名必须唯一：两条同名模型（不同密钥）靠这里区分
        if (finalRef in takenRefs) {
            error = "区分名「$finalRef」已被其它密钥下的模型占用，请填写唯一的区分名"
            tab = 0
            return
        }
        val temp = parseNum(temperature)
        val top = parseNum(topP)
        val pres = parseNum(presence)
        val freq = parseNum(frequency)
        val maxTok = maxTokens.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        val ctxWin = contextWindow.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        if ((temperature.isNotBlank() && temp == null) ||
            (topP.isNotBlank() && top == null) ||
            (presence.isNotBlank() && pres == null) ||
            (frequency.isNotBlank() && freq == null) ||
            (maxTokens.isNotBlank() && maxTok == null)
        ) {
            error = "高级参数必须是数字（留空表示使用 API 默认值）"
            tab = 1
            return
        }
        if (contextWindow.isNotBlank() && (ctxWin == null || ctxWin <= 0)) {
            error = "上下文窗口必须是正整数（tokens）"
            tab = 1
            return
        }
        if (customBody.isNotBlank()) {
            try {
                cn.luoluna.sweven.ai.net.ChatJson.json.parseToJsonElement(customBody)
            } catch (_: Exception) {
                error = "自定义 body 不是合法 JSON"
                tab = 1
                return
            }
        }
        onSave(
            (existing ?: ModelEntity(providerId = providerId, name = finalName)).copy(
                providerId = providerId,
                name = finalName,
                refName = finalRef,
                apiKeyId = existing?.apiKeyId ?: apiKeyId,
                alias = alias.trim().takeIf { it.isNotEmpty() },
                type = type,
                inputText = inText,
                inputImage = inImage,
                inputVideo = inVideo,
                outputText = outText,
                outputImage = outImage,
                outputVideo = outVideo,
                capabilityTools = tools,
                capabilityReasoning = reasoning,
                builtinGoogleSearch = googleSearch,
                builtinUrlContext = urlContext,
                builtinImageGen = imageGen,
                customHeaders = customHeaders.trim().takeIf { it.isNotEmpty() },
                customBody = customBody.trim().takeIf { it.isNotEmpty() },
                temperature = temp,
                topP = top,
                maxTokens = maxTok,
                presencePenalty = pres,
                frequencyPenalty = freq,
                contextWindow = ctxWin,
            )
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.86f
    val formScroll = rememberScrollState()
    LaunchedEffect(tab, error) { formScroll.scrollTo(0) }

    HigBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().height(sheetHeight).imePadding()) {
            Column(Modifier.padding(horizontal = UiMetrics.pagePadding, vertical = 4.dp)) {
                PageTitle(if (existing == null) "添加模型" else "编辑模型")
            }
            ScrollableTabRow(
                selectedTabIndex = tab,
                edgePadding = 4.dp,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                EDITOR_TABS.forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                    ) {
                        Text(title, Modifier.padding(horizontal = 12.dp, vertical = 12.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(formScroll)
                    .padding(horizontal = UiMetrics.pagePadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                when (tab) {
                    0 -> BasicInfoTab(
                        name, { name = it }, alias, { alias = it },
                        refName, { refName = it }, takenRefs, type,
                        inText, { inText = it }, inImage, { inImage = it }, inVideo, { inVideo = it },
                        outText, { outText = it }, outImage, { outImage = it }, outVideo, { outVideo = it },
                        tools, { tools = it }, reasoning, { reasoning = it },
                        onTypeChange = { newType ->
                            type = newType
                            when (newType) {
                                ModelType.EMBEDDING -> {
                                    inText = true; inImage = false; inVideo = false
                                    outText = false; outImage = false; outVideo = false
                                    tools = false; reasoning = false
                                }
                                ModelType.IMAGE -> {
                                    inText = true; outText = false; outImage = true; outVideo = false
                                }
                                else -> {
                                    outText = true; outImage = false; outVideo = false
                                }
                            }
                        },
                    )
                    1 -> AdvancedTab(
                        temperature, { temperature = it },
                        topP, { topP = it },
                        maxTokens, { maxTokens = it },
                        presence, { presence = it },
                        frequency, { frequency = it },
                        contextWindow, { contextWindow = it },
                        customHeaders, { customHeaders = it },
                        customBody, { customBody = it },
                    )
                    else -> ToolsTab(
                        isGeminiPreset,
                        googleSearch, { googleSearch = it },
                        urlContext, { urlContext = it },
                        imageGen, { imageGen = it },
                    )
                }
            }
            GroupDivider(indented = false)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiMetrics.pagePadding, vertical = 8.dp),
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) { Text("取消") }
                Button(onClick = ::save, modifier = Modifier.heightIn(min = UiMetrics.touchTarget)) { Text("保存") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BasicInfoTab(
    name: String, onName: (String) -> Unit,
    alias: String, onAlias: (String) -> Unit,
    refName: String, onRefName: (String) -> Unit,
    takenRefs: Set<String>,
    type: String,
    inText: Boolean, onInText: (Boolean) -> Unit,
    inImage: Boolean, onInImage: (Boolean) -> Unit,
    inVideo: Boolean, onInVideo: (Boolean) -> Unit,
    outText: Boolean, onOutText: (Boolean) -> Unit,
    outImage: Boolean, onOutImage: (Boolean) -> Unit,
    outVideo: Boolean, onOutVideo: (Boolean) -> Unit,
    tools: Boolean, onTools: (Boolean) -> Unit,
    reasoning: Boolean, onReasoning: (Boolean) -> Unit,
    onTypeChange: (String) -> Unit,
) {
    EditorGroup("模型标识") {
        OutlinedTextField(
            value = name,
            onValueChange = onName,
            label = { Text("模型 ID（必填）") },
            placeholder = { Text("如 glm-5") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = alias,
            onValueChange = onAlias,
            label = { Text("显示名称") },
            supportingText = { Text("留空时显示区分名。") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = refName,
            onValueChange = onRefName,
            label = { Text("区分名") },
            supportingText = { Text("会话和网关使用此名称。同厂商内须唯一，留空时使用模型 ID。") },
            singleLine = true,
            isError = refName.trim().ifEmpty { name.trim() } in takenRefs,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    EditorGroup("模型类型和能力") {
        SectionHeading("模型类型")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TypeChip("聊天", type == ModelType.CHAT) { onTypeChange(ModelType.CHAT) }
            TypeChip("图像", type == ModelType.IMAGE) { onTypeChange(ModelType.IMAGE) }
            TypeChip("嵌入", type == ModelType.EMBEDDING) { onTypeChange(ModelType.EMBEDDING) }
        }
        SectionHeading("输入模态")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalityChip("文本", inText, onInText)
            ModalityChip("图片", inImage, onInImage)
            ModalityChip("视频", inVideo, onInVideo)
        }
        SectionHeading("输出模态")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalityChip("文本", outText, onOutText)
            ModalityChip("图片", outImage, onOutImage)
            ModalityChip("视频", outVideo, onOutVideo)
        }
        SectionHeading("能力")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalityChip("工具", tools, onTools)
            ModalityChip("推理", reasoning, onReasoning)
        }
    }
}

@Composable
private fun AdvancedTab(
    temperature: String, onTemperature: (String) -> Unit,
    topP: String, onTopP: (String) -> Unit,
    maxTokens: String, onMaxTokens: (String) -> Unit,
    presence: String, onPresence: (String) -> Unit,
    frequency: String, onFrequency: (String) -> Unit,
    contextWindow: String, onContextWindow: (String) -> Unit,
    customHeaders: String, onCustomHeaders: (String) -> Unit,
    customBody: String, onCustomBody: (String) -> Unit,
) {
    EditorGroup("生成参数") {
        NumberField("temperature", temperature, onTemperature, KeyboardType.Decimal)
        NumberField("top_p", topP, onTopP, KeyboardType.Decimal)
        NumberField("max_tokens", maxTokens, onMaxTokens, KeyboardType.Number)
        NumberField("presence_penalty", presence, onPresence, KeyboardType.Decimal)
        NumberField("frequency_penalty", frequency, onFrequency, KeyboardType.Decimal)
        OutlinedTextField(
            value = contextWindow, onValueChange = onContextWindow,
            label = { Text("上下文窗口") },
            supportingText = { Text("单位为 tokens。用于显示会话用量和截断超长消息。") },
            placeholder = { Text("128000") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    EditorGroup("自定义请求") {
        OutlinedTextField(
            value = customHeaders, onValueChange = onCustomHeaders,
            label = { Text("请求头") },
            supportingText = { Text("每行填写一条，格式为 Name: Value。") },
            placeholder = { Text("X-Title: Flux") },
            minLines = 2, maxLines = 5,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = customBody, onValueChange = onCustomBody,
            label = { Text("请求体") },
            supportingText = { Text("填写 JSON 对象，其中的键值可以覆盖默认参数。") },
            placeholder = { Text("{ \"top_k\": 50 }") },
            minLines = 2, maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun NumberField(label: String, value: String, onValueChange: (String) -> Unit, keyboardType: KeyboardType) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

@Composable
private fun EditorGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    GroupedSection(title = title) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun ToolsTab(
    isGeminiPreset: Boolean,
    googleSearch: Boolean, onGoogleSearch: (Boolean) -> Unit,
    urlContext: Boolean, onUrlContext: (Boolean) -> Unit,
    imageGen: Boolean, onImageGen: (Boolean) -> Unit,
) {
    GroupedSection(
        title = "Gemini 内置工具",
        footer = if (isGeminiPreset) "这些工具由 Gemini API 执行。" else "这些设置仅在 Gemini 官方预设中生效。",
    ) {
        ToolSwitchRow("Google 搜索", "google_search", googleSearch, onGoogleSearch)
        GroupDivider()
        ToolSwitchRow("URL 上下文处理", "url_context", urlContext, onUrlContext)
        GroupDivider()
        ToolSwitchRow("图像生成", "modalities: image", imageGen, onImageGen)
    }
}

@Composable
private fun ToolSwitchRow(
    title: String,
    apiName: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UiMetrics.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(apiName, style = MaterialTheme.typography.bodySmall, fontFamily = MonoFont, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun TypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.padding(0.dp)) }
        } else null,
    )
}

@Composable
private fun ModalityChip(label: String, selected: Boolean, onClick: (Boolean) -> Unit) {
    FilterChip(
        selected = selected,
        onClick = { onClick(!selected) },
        label = { Text(label) },
    )
}
