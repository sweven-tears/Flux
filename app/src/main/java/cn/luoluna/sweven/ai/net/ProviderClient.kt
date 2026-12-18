package cn.luoluna.sweven.ai.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.util.concurrent.TimeUnit

data class TestResult(
    val ok: Boolean,
    val latencyMs: Long,
    val modelCount: Int,
    val message: String,
)

/** 生图最终结果：图片字节 + MIME + 上游附带的改写提示（若有） */
class GeneratedImage(
    val bytes: ByteArray,
    val mimeType: String,
    val revisedText: String?,
)

sealed interface ChatEvent {
    data class Delta(val text: String) : ChatEvent
    data class ReasoningDelta(val text: String) : ChatEvent

    /** 上游 usage 统计（流式中可能多次出现，各字段可空；消费方按「最后非空值」逐字段合并） */
    data class Usage(val info: UsageInfo) : ChatEvent

    /**
     * 本轮模型请求的工具调用（OpenAI 兼容流式：delta.tool_calls 分片聚合后于流结束时发出一次）。
     * 收到该事件即表示本轮以工具调用收尾，调用方执行工具后携带结果发起下一轮。
     */
    data class ToolCalls(val calls: List<ToolCall>) : ChatEvent

    /** 流式失败；HTTP 错误时附带状态码与原始响应体，供聊天页错误详情展示 */
    class Failed(
        message: String,
        val httpCode: Int? = null,
        rawBody: String? = null,
        /** 429 上游要求的等待时长（Retry-After 折算为毫秒），用于给该候选设定冷却 */
        val retryAfterMs: Long? = null,
        knownSecrets: Iterable<String> = emptyList(),
    ) : ChatEvent {
        val message: String = SensitiveDataRedactor.redactText(message, knownSecrets, maxLength = 300)
        val rawBody: String? = rawBody?.let { SensitiveDataRedactor.redactText(it, knownSecrets, maxLength = 300) }
    }
    data object Done : ChatEvent
}

/**
 * 调用模型厂商接口，按厂商协议分发：
 * - openai：{base}/chat/completions、{base}/models，Bearer 鉴权
 * - openai_responses：{base}/responses、{base}/models，Bearer 鉴权
 * - gemini：{base}/models/{model}:streamGenerateContent、{base}/models，x-goog-api-key 鉴权
 * - anthropic：{base}/messages、{base}/models，x-api-key + anthropic-version 鉴权
 *
 * 调用方始终传规范 OpenAI 形态请求体，本类在边界处转换为各协议原生请求体，
 * 并把流式/非流式响应归一化为 ChatEvent / OpenAI chat completion 形态。
 */
class ProviderClient {

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        // 全局网络日志打点（设置页开关，关闭时零开销直通）；streamHttp 由本 client 派生自动继承
        .addInterceptor(NetworkUserAgent.interceptor)
        .addInterceptor(NetworkLog.interceptor)
        .build()

    // 流式请求读超时置 0，避免长回复被截断
    private val streamHttp: OkHttpClient = http.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    /**
     * 模型列表内存缓存：同一 baseUrl+协议+Key 30 分钟内直接复用，
     * 避免重复进详情页就打一次 /models（部分中转站限流）。进程内存级，失败不写缓存。
     */
    private val MODEL_LIST_TTL_MS = 30 * 60_000L

    private class ListCacheEntry(val at: Long, val models: List<RemoteModel>)

    private val listCache = java.util.concurrent.ConcurrentHashMap<String, ListCacheEntry>()

    private fun listCacheKey(baseUrl: String, apiKey: String?, protocol: String): String =
        "${baseUrl.trimEnd('/')}|$protocol|${apiKey ?: ""}"

    /** 现存缓存的年龄（毫秒）；无缓存返回 null。UI 用于「用了 N 分钟前的缓存」提示 */
    fun listModelsCacheAge(baseUrl: String, apiKey: String?, protocol: String = ProviderProtocol.OPENAI): Long? {
        val entry = listCache[listCacheKey(baseUrl, apiKey, protocol)] ?: return null
        val age = System.currentTimeMillis() - entry.at
        return age.takeIf { it < MODEL_LIST_TTL_MS }
    }

    suspend fun listModels(
        baseUrl: String,
        apiKey: String?,
        extraHeaders: Map<String, String> = emptyMap(),
        protocol: String = ProviderProtocol.OPENAI,
        forceRefresh: Boolean = false,
    ): Result<List<RemoteModel>> {
        val key = listCacheKey(baseUrl, apiKey, protocol)
        if (!forceRefresh) {
            listCache[key]?.let { entry ->
                if (System.currentTimeMillis() - entry.at < MODEL_LIST_TTL_MS) {
                    return Result.success(entry.models)
                }
            }
        }
        return fetchModels(baseUrl, apiKey, extraHeaders, protocol)
            .onSuccess { listCache[key] = ListCacheEntry(System.currentTimeMillis(), it) }
    }

    /** 无缓存直连拉取（连接测试走这条路径，测出的延迟才是真实的） */
    private suspend fun fetchModels(
        baseUrl: String,
        apiKey: String?,
        extraHeaders: Map<String, String>,
        protocol: String,
    ): Result<List<RemoteModel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = baseUrl.trimEnd('/')
                val url = when (protocol) {
                    ProviderProtocol.GEMINI -> "$base/models?pageSize=1000"
                    ProviderProtocol.ANTHROPIC -> "$base/models?limit=1000"
                    else -> "$base/models"
                }
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .apply {
                        applyAuth(protocol, apiKey)
                        extraHeaders.forEach { (k, v) -> header(k, v) }
                    }
                    .get()
                    .build()
                http.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw ApiException(parseErrorMessage(resp.code, body, listOfNotNull(apiKey)))
                    extractModelInfos(normalizeModelsBody(protocol, body))
                }
            }
        }

    suspend fun testConnection(
        baseUrl: String,
        apiKey: String?,
        extraHeaders: Map<String, String> = emptyMap(),
        protocol: String = ProviderProtocol.OPENAI,
    ): TestResult {
        val start = System.currentTimeMillis()
        return try {
            val models = fetchModels(baseUrl, apiKey, extraHeaders, protocol).getOrThrow()
            TestResult(
                ok = true,
                latencyMs = System.currentTimeMillis() - start,
                modelCount = models.size,
                message = "连接成功，发现 ${models.size} 个模型",
            )
        } catch (e: Exception) {
            val msg = when (e) {
                is ApiException -> e.message ?: "请求失败"
                else -> "连接失败: ${e.message ?: e.javaClass.simpleName}"
            }
            TestResult(
                ok = false,
                latencyMs = System.currentTimeMillis() - start,
                modelCount = 0,
                message = msg,
            )
        }
    }

    /** 打开流式/非流式 chat completion 连接，调用方负责 close */
    suspend fun openChat(
        baseUrl: String,
        apiKey: String?,
        body: JsonObject,
        extraHeaders: Map<String, String> = emptyMap(),
        protocol: String = ProviderProtocol.OPENAI,
    ): Response =
        withContext(Dispatchers.IO) {
            streamHttp.newCall(chatRequest(protocol, baseUrl, apiKey, body, extraHeaders)).execute()
        }

    /** 构建未执行的流式请求 Call（供调用方在超时时 cancel 整个请求，如智能路由） */
    fun newStreamingCall(
        baseUrl: String,
        apiKey: String?,
        body: JsonObject,
        extraHeaders: Map<String, String> = emptyMap(),
        protocol: String = ProviderProtocol.OPENAI,
    ): Call = streamHttp.newCall(chatRequest(protocol, baseUrl, apiKey, body, extraHeaders))

    private fun Request.Builder.applyAuth(protocol: String, apiKey: String?): Request.Builder = apply {
        when (protocol) {
            ProviderProtocol.GEMINI -> header("x-goog-api-key", apiKey.orEmpty())
            ProviderProtocol.ANTHROPIC -> {
                header("x-api-key", apiKey.orEmpty())
                header("anthropic-version", ANTHROPIC_VERSION)
            }
            else -> header("Authorization", "Bearer ${apiKey.orEmpty()}")
        }
    }

    private fun chatRequest(
        protocol: String,
        baseUrl: String,
        apiKey: String?,
        body: JsonObject,
        extraHeaders: Map<String, String>,
    ): Request {
        val base = baseUrl.trimEnd('/')
        val url = when (protocol) {
            // gemini 流式与否由端点决定，body 中不含 stream 键
            ProviderProtocol.GEMINI -> {
                val model = body.stringAt("model").orEmpty().removePrefix("models/")
                val action = if (streamFlagOf(body)) "streamGenerateContent?alt=sse" else "generateContent"
                "$base/models/$model:$action"
            }
            ProviderProtocol.ANTHROPIC -> "$base/messages"
            ProviderProtocol.OPENAI_RESPONSES -> "$base/responses"
            else -> ProviderProtocol.openAiChatUrl(baseUrl, protocol)
        }
        val jsonBody = toUpstreamBody(protocol, body).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        return Request.Builder()
            .url(url)
            .header("Accept", "text/event-stream, application/json")
            .apply {
                applyAuth(protocol, apiKey)
                extraHeaders.forEach { (k, v) -> header(k, v) }
            }
            .post(jsonBody)
            .build()
    }

    /** 非流式：读取完整响应体文本（可能为上游错误信息） */
    suspend fun readBody(resp: Response): String = withContext(Dispatchers.IO) {
        resp.body?.string().orEmpty()
    }

    /** 读取 SSE 原始 data 载荷（不含 [DONE]），供局域网代理对 OpenAI 兼容上游逐行透传 */
    fun ssePayloads(resp: Response): Flow<String> = flow {
        val source = resp.body!!.source()
        while (true) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.substring(5).trim()
            if (payload == "[DONE]") break
            if (payload.isEmpty()) continue
            emit(sanitizeSseErrorPayload(payload))
        }
    }.flowOn(Dispatchers.IO)

    private fun sanitizeSseErrorPayload(payload: String): String {
        val root = runCatching { ChatJson.json.parseToJsonElement(payload) }.getOrNull() as? JsonObject ?: return payload
        if (root["error"] == null) return payload
        return buildJsonObject {
            put("error", buildJsonObject { put("message", "上游请求失败，请查看服务端日志") })
        }.toString()
    }

    private fun extractRequestApiKey(request: Request): List<String> = buildList {
        request.headers.names().forEach { name ->
            if (Regex("(?i)(authorization|api[-_]?key|token|secret|credential)").containsMatchIn(name)) {
                request.headers.values(name).forEach { value ->
                    add(value.removePrefix("Bearer ").removePrefix("bearer "))
                    add(value)
                }
            }
        }
        request.url.queryParameterNames.forEach { name ->
            if (Regex("(?i)(api[-_]?key|token|auth|signature|secret|credential)").containsMatchIn(name)) {
                request.url.queryParameterValues(name).filterNotNull().forEach { add(it) }
            }
        }
    }.filter { it.length >= 4 }

    /** 聊天流式输出（App 内聊天使用） */
    fun chatDeltas(
        baseUrl: String,
        apiKey: String?,
        body: JsonObject,
        extraHeaders: Map<String, String> = emptyMap(),
        protocol: String = ProviderProtocol.OPENAI,
    ): Flow<ChatEvent> = flow {
        val resp = try {
            openChat(baseUrl, apiKey, body, extraHeaders, protocol)
        } catch (e: Exception) {
            emit(ChatEvent.Failed("连接失败: ${e.message ?: e.javaClass.simpleName}"))
            return@flow
        }
        chatEvents(resp, protocol).collect { emit(it) }
    }.flowOn(Dispatchers.IO)

    /** 从已打开的响应读取流式事件（负责 close，供智能路由等复用）；按协议解析 SSE 帧并归一化 */
    fun chatEvents(resp: Response, protocol: String = ProviderProtocol.OPENAI): Flow<ChatEvent> = flow {
        resp.use { r ->
            if (!r.isSuccessful) {
                val body = readBody(r)
                emit(
                    ChatEvent.Failed(
                        parseErrorMessage(r.code, body, extractRequestApiKey(r.request)),
                        r.code,
                        body.takeIf { it.isNotBlank() }?.let { SensitiveDataRedactor.redactText(it, extractRequestApiKey(r.request), maxLength = 300) },
                        parseRetryAfterMs(r.header("Retry-After")),
                        extractRequestApiKey(r.request),
                    )
                )
                return@flow
            }
            val source = r.body?.source()
            if (source == null) {
                emit(ChatEvent.Failed("响应为空"))
                return@flow
            }
            val toolCalls = ToolCallAccumulator()
            val responsesStream = if (protocol == ProviderProtocol.OPENAI_RESPONSES) ResponsesStream() else null
            loop@ while (true) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val payload = line.substring(5).trim()
                if (payload.isEmpty()) continue
                when (protocol) {
                    ProviderProtocol.OPENAI_RESPONSES -> {
                        val events = responsesStream!!.accept(payload)
                        for (event in events) {
                            if (event is ChatEvent.Failed) {
                                emit(ChatEvent.Failed(event.message, knownSecrets = extractRequestApiKey(r.request)))
                                return@flow
                            }
                            if (event == ChatEvent.Done) break@loop
                            emit(event)
                        }
                    }
                    ProviderProtocol.GEMINI -> {
                        val chunk = parseGeminiChunk(payload)
                        if (chunk.error != null) {
                            emit(ChatEvent.Failed(chunk.error))
                            return@flow
                        }
                        chunk.reasoning?.let { emit(ChatEvent.ReasoningDelta(it)) }
                        chunk.text?.let { emit(ChatEvent.Delta(it)) }
                        chunk.usage?.let { emit(ChatEvent.Usage(it)) }
                    }
                    ProviderProtocol.ANTHROPIC -> {
                        val chunk = parseAnthropicChunk(payload)
                        when {
                            chunk.error != null -> {
                                emit(ChatEvent.Failed(chunk.error))
                                return@flow
                            }
                            chunk.done -> break@loop
                            else -> {
                                chunk.reasoning?.let { emit(ChatEvent.ReasoningDelta(it)) }
                                chunk.text?.let { emit(ChatEvent.Delta(it)) }
                                chunk.usage?.let { emit(ChatEvent.Usage(it)) }
                            }
                        }
                    }
                    else -> {
                        if (payload == "[DONE]") break@loop
                        toolCalls.accept(parseToolCallDeltas(payload))
                        val reasoning = parseReasoningContent(payload)
                        if (!reasoning.isNullOrEmpty()) emit(ChatEvent.ReasoningDelta(reasoning))
                        val delta = parseDeltaContent(payload)
                        if (!delta.isNullOrEmpty()) emit(ChatEvent.Delta(delta))
                        parseOpenAiUsage(payload)?.let { emit(ChatEvent.Usage(it)) }
                    }
                }
            }
            if (responsesStream != null && !responsesStream.finished) {
                emit(ChatEvent.Failed("Responses 流未收到结束事件"))
                return@flow
            }
            // 工具调用在流结束时统一发出：分片聚合完成后才可执行
            if (!toolCalls.isEmpty) {
                val calls = toolCalls.build()
                if (calls.isNotEmpty()) emit(ChatEvent.ToolCalls(calls))
            }
            emit(ChatEvent.Done)
        }
    }.flowOn(Dispatchers.IO)

    /** 非流式聊天：请求并返回完整响应 JSON；原生协议响应归一化为 OpenAI chat completion 形态 */
    suspend fun chatOnce(
        baseUrl: String,
        apiKey: String?,
        body: JsonObject,
        extraHeaders: Map<String, String> = emptyMap(),
        protocol: String = ProviderProtocol.OPENAI,
    ): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            val request = chatRequest(protocol, baseUrl, apiKey, body, extraHeaders)
            http.newCall(request).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw HttpApiException(
                        resp.code, respBody, parseErrorMessage(resp.code, respBody, listOfNotNull(apiKey)),
                        parseRetryAfterMs(resp.header("Retry-After")), listOfNotNull(apiKey),
                    )
                }
                toOpenAiChatResponse(protocol, ChatJson.json.parseToJsonElement(respBody).jsonObject)
            }
        }
    }

    /**
     * 文生图：openai 走 {base}/images/generations；gemini 走 generateContent + responseModalities。
     * Anthropic 无生图接口（调用方提前拦截）。返回字节结果；上游回临时 URL 时立即下载，避免过期。
     */
    suspend fun generateImage(
        baseUrl: String,
        apiKey: String?,
        model: String,
        prompt: String,
        extraHeaders: Map<String, String> = emptyMap(),
        protocol: String = ProviderProtocol.OPENAI,
    ): Result<GeneratedImage> = withContext(Dispatchers.IO) {
        runCatching {
            val base = baseUrl.trimEnd('/')
            val (url, body) = when (protocol) {
                ProviderProtocol.GEMINI -> "$base/models/${model.removePrefix("models/")}:generateContent" to
                    buildJsonObject {
                        put(
                            "contents",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("parts", buildJsonArray { add(buildJsonObject { put("text", prompt) }) })
                                    },
                                )
                            },
                        )
                        put(
                            "generationConfig",
                            buildJsonObject {
                                put(
                                    "responseModalities",
                                    buildJsonArray { add(JsonPrimitive("TEXT")); add(JsonPrimitive("IMAGE")) },
                                )
                            },
                        )
                    }
                else -> "$base/images/generations" to buildJsonObject {
                    put("model", model)
                    put("prompt", prompt)
                    put("n", 1)
                }
            }
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .apply {
                    applyAuth(protocol, apiKey)
                    extraHeaders.forEach { (k, v) -> header(k, v) }
                }
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(request).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw HttpApiException(resp.code, respBody, parseErrorMessage(resp.code, respBody, listOfNotNull(apiKey)), knownSecrets = listOfNotNull(apiKey))
                }
                val payload = parseImageResponse(protocol, respBody)
                when {
                    payload.bytes != null ->
                        GeneratedImage(payload.bytes, payload.mimeType ?: "image/png", payload.revisedText)
                    payload.url != null -> {
                        val (bytes, mime) = downloadImageBytes(payload.url)
                        GeneratedImage(bytes, mime, payload.revisedText)
                    }
                    else -> throw ApiException("响应中没有图片内容")
                }
            }
        }
    }

    /**
     * 账户余额查询：按用户配置的 URL 模板 / 请求头模板 / 结果键取一个可展示的字符串。
     * 模板支持 {{baseUrl}} 与 {{apiKey}}；结果键为点分路径（可带 [n] 下标），空表示直接显示响应文本。
     */
    suspend fun fetchBalance(
        baseUrl: String,
        apiKey: String?,
        urlTemplate: String,
        headersTemplate: String?,
        jsonKey: String?,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = baseUrl.trimEnd('/')
            val raw = urlTemplate.trim().ifBlank { "{{baseUrl}}/credits" }
            val resolved = substituteVars(raw, base, apiKey)
            val url = when {
                resolved.startsWith("http://") || resolved.startsWith("https://") -> resolved
                else -> "$base/" + resolved.trimStart('/')
            }
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .apply {
                    resolveHeaderLines(headersTemplate, base, apiKey).forEach { (k, v) -> header(k, v) }
                }
                .get()
                .build()
            http.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw ApiException(parseErrorMessage(resp.code, body, listOfNotNull(apiKey)))
                val path = jsonKey?.trim().orEmpty()
                if (path.isEmpty()) {
                    body.trim().take(200).ifEmpty { "（响应为空）" }
                } else {
                    val root = runCatching { ChatJson.json.parseToJsonElement(body) }.getOrNull()
                        ?: throw ApiException("响应不是 JSON，无法按「$path」取值")
                    val element = digJsonPath(root, path)
                        ?: throw ApiException("结果中没有「$path」")
                    jsonScalarText(element)
                }
            }
        }
    }

    private fun substituteVars(template: String, baseUrl: String, apiKey: String?): String =
        template.replace("{{baseUrl}}", baseUrl).replace("{{apiKey}}", apiKey.orEmpty())

    /** 余额请求头模板：每行 "Name: Value"，允许 Authorization（与聊天请求的 customHeaders 规则不同） */
    private fun resolveHeaderLines(
        template: String?,
        baseUrl: String,
        apiKey: String?,
    ): Map<String, String> {
        if (template.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        template.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx <= 0) return@forEach
            val name = substituteVars(line.substring(0, idx).trim(), baseUrl, apiKey)
            val value = substituteVars(line.substring(idx + 1).trim(), baseUrl, apiKey)
            if (name.isNotEmpty() && value.isNotEmpty()) out[name] = value
        }
        return out
    }

    /** 点分路径取值，支持 a.b[0].c；任一段缺失返回 null */
    private fun digJsonPath(root: JsonElement, path: String): JsonElement? {
        var current: JsonElement = root
        path.split('.').forEach { segment ->
            var name = segment.trim()
            if (name.isEmpty()) return@forEach
            var index: Int? = null
            val open = name.indexOf('[')
            if (open >= 0 && name.endsWith("]")) {
                index = name.substring(open + 1, name.length - 1).trim().toIntOrNull()
                name = name.substring(0, open).trim()
            }
            if (name.isNotEmpty()) {
                current = (current as? JsonObject)?.get(name) ?: return null
            }
            if (index != null) {
                current = (current as? JsonArray)?.getOrNull(index) ?: return null
            }
        }
        return current
    }

    /** 结果值转显示文本：字符串去引号，对象/数组保持 JSON 文本 */
    private fun jsonScalarText(element: JsonElement): String = when (element) {
        is JsonPrimitive -> element.content
        else -> element.toString()
    }

    /** 下载厂商返回的临时图片 URL 为字节（部分厂商的 url 短时会过期） */
    private suspend fun downloadImageBytes(url: String): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            if (!resp.isSuccessful) throw ApiException("图片下载失败（HTTP ${resp.code}）")
            val bytes = resp.body?.bytes() ?: throw ApiException("图片下载失败（空响应）")
            val mime = resp.body?.contentType()?.let { "${it.type}/${it.subtype}" } ?: "image/png"
            bytes to mime
        }
    }
}
