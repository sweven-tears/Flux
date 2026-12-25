package cn.luoluna.sweven.ai.ui.provider

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import cn.luoluna.sweven.ai.ui.theme.GlassScaffold as Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import cn.luoluna.sweven.ai.ui.theme.GlassTopAppBar as TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import cn.luoluna.sweven.ai.App
import cn.luoluna.sweven.ai.data.db.ApiKeyEntity
import cn.luoluna.sweven.ai.data.db.ProviderEntity
import cn.luoluna.sweven.ai.data.preset.Presets
import cn.luoluna.sweven.ai.net.ProviderProtocol
import cn.luoluna.sweven.ai.net.TestResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddProviderScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var mode by rememberSaveable { mutableStateOf(0) } // 0 预设 / 1 自定义
    var selectedPresetId by rememberSaveable { mutableStateOf<String?>(null) }

    var alias by rememberSaveable { mutableStateOf("") }
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var protocol by rememberSaveable { mutableStateOf(ProviderProtocol.OPENAI) }
    var remark by rememberSaveable { mutableStateOf("") }
    var logoMode by rememberSaveable { mutableStateOf("initial") }
    var logoValue by rememberSaveable { mutableStateOf<String?>(null) }
    var keyAlias by rememberSaveable { mutableStateOf("默认 Key") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var keyVisible by rememberSaveable { mutableStateOf(false) }

    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<TestResult?>(null) }
    var saving by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    fun applyPreset(id: String) {
        val preset = Presets.all.firstOrNull { it.id == id } ?: return
        selectedPresetId = id
        if (alias.isBlank() || Presets.all.any { it.name == alias }) alias = preset.name
        baseUrl = preset.baseUrl
        protocol = preset.protocol
        testResult = null
        formError = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("添加厂商") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {
                        keyboard?.hide()
                        focusManager.clearFocus()
                    })
                }
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = mode == 0,
                    onClick = { if (mode != 0) { mode = 0; selectedPresetId = null } },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) { Text("预设厂商") }
                SegmentedButton(
                    selected = mode == 1,
                    onClick = { if (mode != 1) { mode = 1; selectedPresetId = null } },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) { Text("手动填写") }
            }

            if (mode == 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Presets.all.forEach { p ->
                        FilterChip(
                            selected = selectedPresetId == p.id,
                            onClick = { applyPreset(p.id) },
                            label = { Text(p.name) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = alias,
                onValueChange = { alias = it },
                label = { Text("厂商别名 *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it; testResult = null },
                label = { Text("Base URL *") },
                placeholder = { Text("https://api.example.com/v1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("厂商 Logo", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("auto" to "自动", "url" to "图片/网站", "initial" to "字母", "local" to "本地").forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = logoMode == option.first,
                        onClick = { logoMode = option.first; if (option.first != "local") logoValue = null },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 4),
                    ) { Text(option.second) }
                }
            }
            when (logoMode) {
                "auto" -> Text("根据 Base URL 自动获取网站图标；获取失败时显示厂商首字。", style = MaterialTheme.typography.bodySmall)
                "url" -> OutlinedTextField(
                    value = logoValue.orEmpty(), onValueChange = { logoValue = it },
                    label = { Text("图片或网站 URL") }, placeholder = { Text("https://example.com/logo.png") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                "local" -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val scope = rememberCoroutineScope()
                    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        if (uri != null) scope.launch {
                            logoValue = cn.luoluna.sweven.ai.ui.chat.ChatImages.uriToDataUrl(context, uri, maxDim = 256, quality = 85)
                        }
                    }
                    OutlinedButton(onClick = { picker.launch("image/*") }) { Text(if (logoValue == null) "选择本地图片" else "已选择本地图片 · 更换") }
                }
            }
            ProviderProtocolSelector(
                protocol = protocol,
                baseUrl = baseUrl,
                onProtocolChange = { protocol = it; testResult = null; formError = null },
            )
            OutlinedTextField(
                value = remark,
                onValueChange = { remark = it },
                label = { Text("备注") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = keyAlias,
                onValueChange = { keyAlias = it },
                label = { Text("API Key 别名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it; testResult = null },
                label = { Text("API Key") },
                visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { keyVisible = !keyVisible }) {
                        Text(if (keyVisible) "隐藏" else "显示")
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        testing = true
                        val url = baseUrl.trim()
                        val key = apiKey.ifBlank { null }
                        val proto = protocol
                        scope.launch {
                            testResult = app.providerClient.testConnection(url, key, protocol = proto)
                            testing = false
                        }
                    },
                    enabled = baseUrl.isNotBlank() && !testing,
                ) {
                    if (testing) {
                        CircularProgressIndicator(
                            Modifier
                                .padding(end = 8.dp)
                                .size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    Text("测试连接")
                }
                Button(
                    onClick = {
                        formError = null
                        val finalAlias = alias.trim()
                        val finalUrl = baseUrl.trim()
                        if (finalAlias.isEmpty() || finalUrl.isEmpty()) {
                            formError = "请填写厂商别名和 Base URL"
                            return@Button
                        }
                        val finalProtocol = protocol
                        if (ProviderProtocol.isCustom(finalProtocol)) {
                            runCatching { ProviderProtocol.openAiChatUrl(finalUrl, finalProtocol) }.exceptionOrNull()?.let {
                                formError = it.message
                                return@Button
                            }
                        }
                        saving = true
                        scope.launch {
                            val dup = app.database.providerDao().countAliasExcluding(finalAlias, 0)
                            if (dup > 0) {
                                formError = "厂商别名「$finalAlias」已存在"
                                saving = false
                                return@launch
                            }
                            val isPreset = mode == 0 && selectedPresetId != null
                            val nextSort = app.database.providerDao().all().maxOfOrNull { it.sortOrder } ?: -1
                            val providerId = app.database.providerDao().insert(
                                ProviderEntity(
                                    alias = finalAlias,
                                    baseUrl = finalUrl,
                                    logoMode = logoMode,
                                    logoValue = logoValue,
                                    remark = remark.trim().ifBlank { null },
                                    isPreset = isPreset,
                                    presetId = if (isPreset) selectedPresetId else null,
                                    protocol = finalProtocol,
                                    sortOrder = nextSort + 1,
                                )
                            )
                            if (apiKey.isNotBlank()) {
                                val keyId = app.database.apiKeyDao().insert(
                                    ApiKeyEntity(
                                        providerId = providerId,
                                        alias = keyAlias.ifBlank { "默认 Key" },
                                        key = apiKey.trim(),
                                    )
                                )
                                app.database.providerDao().setActiveKey(providerId, keyId)
                            }
                            saving = false
                            onSaved(providerId)
                        }
                    },
                    enabled = !saving,
                ) { Text("保存") }
            }

            testResult?.let { r ->
                Text(
                    (if (r.ok) "✓ " else "✗ ") + r.message,
                    color = if (r.ok) Color(0xFF16A34A) else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            formError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
