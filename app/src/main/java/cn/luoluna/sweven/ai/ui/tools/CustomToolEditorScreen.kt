package cn.luoluna.sweven.ai.ui.tools

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.CustomToolEntity
import cn.luoluna.sweven.ai.data.db.CustomToolKind
import cn.luoluna.sweven.ai.net.ChatJson
import cn.luoluna.sweven.ai.tools.ToolRegistry
import cn.luoluna.sweven.ai.tools.custom.CustomToolLoader
import cn.luoluna.sweven.ai.tools.custom.CustomToolSpec
import cn.luoluna.sweven.ai.tools.custom.HttpToolConfig
import cn.luoluna.sweven.ai.tools.custom.JsToolConfig
import cn.luoluna.sweven.ai.ui.common.FullPageScaffold
import cn.luoluna.sweven.ai.ui.common.GroupDivider
import cn.luoluna.sweven.ai.ui.common.GroupedSection
import cn.luoluna.sweven.ai.ui.common.HigAlertDialog
import cn.luoluna.sweven.ai.ui.common.MonoFont
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject

/**
 * 自定义工具编辑页（toolId <= 0 = 新建）。
 *
 * - 校验规则与装载器共用 [CustomToolSpec] / [HttpToolConfig] / [JsToolConfig]，保存即「编辑页通过 → 装载器能注册」
 * - 「试运行」用当前表单（**含未保存的改动**）构造临时工具真跑一次，便于调 URL/占位符/结果路径
 * - 保存后由 [CustomToolLoader] 自动同步进 ToolRegistry（注册表是 mutableStateMap，UI 即时刷新）
 */
@Composable
fun CustomToolEditorScreen(toolId: Long, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()
    val dao = app.database.customToolDao()
    val isNew = toolId <= 0

    var loaded by remember { mutableStateOf(false) }
    var originalName by remember { mutableStateOf("") }
    var originalCreatedAt by remember { mutableStateOf(System.currentTimeMillis()) }

    var displayName by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var noParameters by remember { mutableStateOf(true) }
    var parameters by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(CustomToolKind.HTTP) }
    var needsApproval by remember { mutableStateOf(true) }
    var enabled by remember { mutableStateOf(true) }

    // HTTP 配置
    var method by remember { mutableStateOf("GET") }
    var url by remember { mutableStateOf("") }
    var headers by remember { mutableStateOf("") }
    var bodyTemplate by remember { mutableStateOf("") }
    var timeoutSeconds by remember { mutableStateOf("15") }
    var maxChars by remember { mutableStateOf("8000") }
    var resultPath by remember { mutableStateOf("") }

    // JS 配置
    var code by remember { mutableStateOf("") }

    var error by remember { mutableStateOf<String?>(null) }
    var testArgs by remember { mutableStateOf("{\n  \"query\": \"测试\"\n}") }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(toolId) {
        if (!isNew) {
            dao.byId(toolId)?.let { e ->
                originalName = e.name
                originalCreatedAt = e.createdAt
                displayName = e.displayName
                name = e.name
                description = e.description
                kind = e.kind
                needsApproval = e.needsApproval
                enabled = e.enabled
                noParameters = e.parametersJson.isNullOrBlank()
                parameters = e.parametersJson.orEmpty()
                when (e.kind) {
                    CustomToolKind.HTTP -> runCatching { HttpToolConfig.parse(e.configJson) }.onSuccess { c ->
                        method = c.method
                        url = c.url
                        headers = c.headersJson.orEmpty()
                        bodyTemplate = c.bodyTemplate.orEmpty()
                        timeoutSeconds = (c.timeoutMs / 1000).toString()
                        maxChars = c.maxChars.toString()
                        resultPath = c.resultPath.orEmpty()
                    }

                    else -> runCatching { JsToolConfig.parse(e.configJson) }.onSuccess { c ->
                        code = c.code
                    }
                }
            }
        }
        loaded = true
    }

    fun configJson(): String = if (kind == CustomToolKind.HTTP) {
        HttpToolConfig(
            method = method,
            url = url.trim(),
            headersJson = headers.takeIf { it.isNotBlank() },
            bodyTemplate = bodyTemplate.takeIf { it.isNotBlank() },
            timeoutMs = (timeoutSeconds.trim().toLongOrNull() ?: 15L) * 1000L,
            maxChars = maxChars.trim().toIntOrNull() ?: 8000,
            resultPath = resultPath.takeIf { it.isNotBlank() },
        ).toJson()
    } else {
        JsToolConfig(code).toJson()
    }

    /** 表单 → 实体；[validate] 时校验并写 [error]（保存路径），试运行路径只校验配置本身 */
    fun fail(message: String): CustomToolEntity? {
        error = message
        return null
    }

    fun buildEntity(validate: Boolean): CustomToolEntity? {
        val taken = ToolRegistry.takenNames().filterNot { it == originalName }
        val parametersJson = if (noParameters) null else parameters
        if (validate) {
            if (displayName.isBlank()) return fail("展示名不能为空")
            CustomToolSpec.nameError(name, taken)?.let { return fail(it) }
            CustomToolSpec.parametersError(parametersJson)?.let { return fail(it) }
        }
        val config = configJson()
        val configError = when (kind) {
            CustomToolKind.HTTP -> runCatching { HttpToolConfig.parse(config) }.exceptionOrNull()?.message
            else -> runCatching { JsToolConfig.parse(config) }.exceptionOrNull()?.message
        }
        if (configError != null) return fail(configError)
        error = null
        return CustomToolEntity(
            id = if (isNew) 0 else toolId,
            name = name.ifBlank { "preview_tool" },
            displayName = displayName.ifBlank { name.ifBlank { "未命名工具" } },
            description = description,
            parametersJson = parametersJson?.takeIf { it.isNotBlank() },
            kind = kind,
            configJson = config,
            needsApproval = needsApproval,
            enabled = enabled,
            createdAt = originalCreatedAt,
            updatedAt = System.currentTimeMillis(),
        )
    }

    FullPageScaffold(
        title = if (isNew) "新建工具" else "编辑工具",
        onBack = onBack,
        actions = {
            TextButton(
                enabled = loaded,
                onClick = {
                    val entity = buildEntity(validate = true) ?: return@TextButton
                    scope.launch {
                        if (isNew) dao.insert(entity) else dao.update(entity)
                        Toast.makeText(app, "已保存", Toast.LENGTH_SHORT).show()
                        onBack()
                    }
                },
            ) { Text("保存") }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (!loaded) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            Column(
                Modifier
                    .widthIn(max = UiMetrics.contentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(UiMetrics.sectionSpacing),
            ) {
                EditorFields(title = "基本信息") {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it; error = null },
                        label = { Text("展示名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("函数名") },
                        singleLine = true,
                        enabled = isNew,
                        supportingText = {
                            Text(
                                if (isNew) {
                                    "使用 1 到 64 个字母、数字或下划线，例如 get_weather。函数名须唯一。"
                                } else {
                                    "函数名保存后不可修改。"
                                },
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it; error = null },
                        label = { Text("工具说明") },
                        minLines = 2,
                        supportingText = { Text("告诉模型应在什么时候调用这个工具。") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                GroupedSection(title = "参数") {
                    ToolToggleRow(
                        title = "无参数",
                        checked = noParameters,
                        onCheckedChange = { noParameters = it },
                        supportingText = "开启时，模型可直接调用工具。",
                    )
                    if (!noParameters) {
                        GroupDivider()
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = parameters,
                                onValueChange = { parameters = it; error = null },
                                label = { Text("参数定义") },
                                minLines = 5,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                                supportingText = { Text("使用 JSON Schema 描述模型需要提供的参数。") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TextButton(onClick = { parameters = CustomToolSpec.SAMPLE_PARAMETERS }) {
                                Text("插入示例")
                            }
                        }
                    }
                }

                GroupedSection(title = "执行方式") {
                    Column(Modifier.selectableGroup()) {
                        ToolChoiceRow(
                            title = "HTTP 请求",
                            selected = kind == CustomToolKind.HTTP,
                            onClick = { kind = CustomToolKind.HTTP },
                        )
                        GroupDivider()
                        ToolChoiceRow(
                            title = "JS 脚本",
                            selected = kind == CustomToolKind.JS,
                            onClick = { kind = CustomToolKind.JS },
                        )
                    }
                }

                if (kind == CustomToolKind.HTTP) {
                    EditorFields(title = "HTTP 请求") {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it; error = null },
                            label = { Text("请求 URL") },
                            singleLine = true,
                            supportingText = { Text("支持 {参数名} 占位，例如 https://api.example.com/search?q={query}。") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = method,
                            onValueChange = { method = it.uppercase(); error = null },
                            label = { Text("请求方法") },
                            singleLine = true,
                            supportingText = { Text("GET、POST、PUT、PATCH、DELETE 或 HEAD") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = headers,
                            onValueChange = { headers = it; error = null },
                            label = { Text("请求头") },
                            minLines = 2,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                            supportingText = {
                                Text("支持 JSON 对象或每行一个 Key: Value。值里的 {参数名} 会被替换，例如 Bearer {token}。")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = bodyTemplate,
                            onValueChange = { bodyTemplate = it; error = null },
                            label = { Text("请求体模板") },
                            minLines = 3,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                            supportingText = { Text("留空时，需要请求体的方法会把模型给出的参数作为 JSON 发送。") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    EditorFields(title = "响应设置") {
                        OutlinedTextField(
                            value = resultPath,
                            onValueChange = { resultPath = it; error = null },
                            label = { Text("结果路径") },
                            singleLine = true,
                            supportingText = { Text("例如 data.items[0].text。留空时返回完整响应。") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = timeoutSeconds,
                            onValueChange = { timeoutSeconds = it },
                            label = { Text("超时秒数") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = maxChars,
                            onValueChange = { maxChars = it },
                            label = { Text("字符上限") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    EditorFields(title = "JS 脚本") {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it; error = null },
                            label = { Text("代码") },
                            minLines = 6,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                            supportingText = {
                                Text("通过 args 读取参数，用 return 返回结果，例如 return args.a + args.b。沙箱无网络和 DOM，单次最长 10 秒。")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                GroupedSection(title = "启用与确认") {
                    ToolToggleRow(
                        title = "启用工具",
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        supportingText = "启用后会注册到工具列表，并在新建会话中默认勾选。可在聊天输入栏按会话调整。",
                    )
                    GroupDivider()
                    ToolToggleRow(
                        title = "执行前需确认",
                        checked = needsApproval,
                        onCheckedChange = { needsApproval = it },
                        supportingText = "每次调用前显示参数和代码摘要，等待你确认。涉及隐私或会改变设备状态的工具建议开启。",
                    )
                }

                EditorFields(title = "试运行") {
                    OutlinedTextField(
                        value = testArgs,
                        onValueChange = { testArgs = it },
                        label = { Text("参数 JSON") },
                        minLines = 3,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                        supportingText = { Text("使用当前表单和这些参数实际执行一次，表单改动仍可继续编辑。") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        enabled = !testing,
                        onClick = {
                            val entity = buildEntity(validate = false) ?: return@Button
                            val tool = CustomToolLoader.buildTool(entity)
                            if (tool == null) {
                                error = "配置不完整，无法运行"
                                return@Button
                            }
                            val args = runCatching {
                                ChatJson.json.parseToJsonElement(testArgs).let { it as? JsonObject ?: JsonObject(emptyMap()) }
                            }.getOrElse {
                                error = "参数不是合法 JSON 对象：${it.message?.take(120).orEmpty()}"
                                return@Button
                            }
                            error = null
                            testing = true
                            testResult = null
                            scope.launch {
                                val started = System.currentTimeMillis()
                                val result = withTimeoutOrNull(TEST_TIMEOUT_MS) { tool.execute(args) }
                                    ?: "{\"error\":\"执行超时（${TEST_TIMEOUT_MS / 1000}s）\"}"
                                testResult = "耗时 ${System.currentTimeMillis() - started} ms\n$result"
                                testing = false
                            }
                        },
                    ) { Text(if (testing) "运行中…" else "运行测试") }
                    testResult?.let { ToolTestResult(it) }
                }

                if (!isNew) {
                    GroupedSection {
                        TextButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = UiMetrics.touchTarget),
                        ) { Text("删除该工具", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }

    error?.let { message ->
        HigAlertDialog(
            onDismissRequest = { error = null },
            confirmButton = { TextButton(onClick = { error = null }) { Text("返回编辑") } },
            title = { Text("检查工具配置") },
            text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
        )
    }

    if (confirmDelete) {
        HigAlertDialog(
            onDismissRequest = { confirmDelete = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        dao.deleteById(toolId)
                        Toast.makeText(app, "已删除", Toast.LENGTH_SHORT).show()
                        onBack()
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
            title = { Text("删除工具") },
            text = { Text("删除后，该工具会从工具列表移除。历史会话里的调用记录仍会保留。") },
        )
    }
}

@Composable
private fun EditorFields(title: String, content: @Composable ColumnScope.() -> Unit) {
    GroupedSection(title = title) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

private const val TEST_TIMEOUT_MS = 60_000L
