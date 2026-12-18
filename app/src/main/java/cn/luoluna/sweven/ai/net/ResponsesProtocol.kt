package cn.luoluna.sweven.ai.net

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Chat Completions 是 Flux 的内部格式；只在厂商边界转换成 Responses。 */
internal fun toResponsesBody(body: JsonObject): JsonObject = buildJsonObject {
    // 显式列出 Responses 支持的参数，不把 stream_options、presence_penalty 等旧字段直接传给上游。
    for (key in listOf("model", "stream", "temperature", "top_p", "metadata", "include", "instructions",
        "service_tier", "parallel_tool_calls", "text", "truncation", "store", "prompt_cache_key")) {
        body[key]?.takeUnless { it == JsonNull }?.let { put(key, it) }
    }
    if (body["store"] == null || body["store"] == JsonNull) put("store", false) // 历史随本次请求发送。
    sequenceOf("max_output_tokens", "max_completion_tokens", "max_tokens")
        .mapNotNull { body[it]?.takeUnless { value -> value == JsonNull } }.firstOrNull()
        ?.let { put("max_output_tokens", it) }
    val reasoning = body["reasoning"]?.takeUnless { it == JsonNull }
        ?: body["reasoning_effort"]?.takeUnless { it == JsonNull }?.let { effort ->
            buildJsonObject { put("effort", effort) }
        }
    reasoning?.let { put("reasoning", it) }

    val messages = (body["messages"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
    put("input", JsonArray(messages.flatMap(::responsesInputItems)))
    val tools = (body["tools"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull { tool ->
        if (tool.stringAt("type") != "function") {
            tool.takeIf { it.stringAt("type") != null } // Responses 原生工具可由自定义请求体提供。
        } else {
            val function = tool["function"] as? JsonObject
            if (function == null) tool else buildJsonObject {
                put("type", "function")
                for (key in listOf("name", "description", "parameters")) function[key]?.let { put(key, it) }
                put("strict", function["strict"] ?: JsonPrimitive(false))
            }
        }
    }
    if (tools.isNotEmpty()) {
        put("tools", JsonArray(tools))
        val choice = body["tool_choice"]?.takeUnless { it == JsonNull }
        val functionName = (choice as? JsonObject)?.stringAt("function", "name")
        if (functionName != null) {
            put("tool_choice", buildJsonObject { put("type", "function"); put("name", functionName) })
        } else {
            choice?.let { put("tool_choice", it) }
        }
    }
}

private fun responsesInputItems(message: JsonObject): List<JsonObject> = buildList {
    val role = message.stringAt("role") ?: return@buildList
    if (role == "tool") {
        val callId = message.stringAt("tool_call_id") ?: return@buildList
        add(buildJsonObject {
            put("type", "function_call_output")
            put("call_id", callId)
            put("output", message.stringAt("content") ?: message["content"]?.toString().orEmpty())
        })
        return@buildList
    }
    val assistant = role == "assistant"
    val textType = if (assistant) "output_text" else "input_text"
    fun textPart(text: String) = buildJsonObject {
        put("type", textType)
        put("text", text)
        if (assistant) put("annotations", JsonArray(emptyList()))
    }
    val content = when (val value = message["content"]) {
        is JsonPrimitive -> if (value == JsonNull || !value.isString) emptyList() else listOf(textPart(value.content))
        is JsonArray -> value.filterIsInstance<JsonObject>().mapNotNull { part ->
            when (part.stringAt("type")) {
                "text" -> part.stringAt("text")?.let(::textPart)
                "image_url" -> part.stringAt("image_url", "url")?.takeUnless { assistant }?.let { url ->
                    buildJsonObject {
                        put("type", "input_image")
                        put("image_url", url)
                        put("detail", part.stringAt("image_url", "detail") ?: "auto")
                    }
                }
                else -> null
            }
        }
        else -> emptyList()
    }
    if (content.isNotEmpty()) add(buildJsonObject {
        put("type", "message")
        put("role", role)
        if (assistant) put("status", "completed")
        put("content", JsonArray(content))
    })
    (message["tool_calls"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().forEach { call ->
        val id = call.stringAt("id") ?: return@forEach
        val name = call.stringAt("function", "name") ?: return@forEach
        add(buildJsonObject {
            put("type", "function_call")
            put("call_id", id)
            put("name", name)
            put("arguments", call.stringAt("function", "arguments") ?: "{}")
        })
    }
}

private fun JsonObject.outputItems() = (this["output"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

private fun JsonObject.asFunctionCall(): ToolCall? {
    if (stringAt("type") != "function_call") return null
    val id = stringAt("call_id") ?: return null
    val name = stringAt("name") ?: return null
    return ToolCall(name, stringAt("arguments") ?: "{}", id)
}

private fun JsonObject.responsesUsage(): UsageInfo? = (this["usage"] as? JsonObject)?.let { usage ->
    UsageInfo(
        promptTokens = usage.stringAt("input_tokens")?.toLongOrNull(),
        completionTokens = usage.stringAt("output_tokens")?.toLongOrNull(),
        cachedTokens = usage.stringAt("input_tokens_details", "cached_tokens")?.toLongOrNull(),
    )
}

private fun JsonObject.responseFailure() = stringAt("error", "message") ?: "Responses 请求失败"

internal fun responsesToChatCompletion(raw: JsonObject): JsonObject {
    if (raw.stringAt("status") in setOf("failed", "cancelled") || raw["error"]?.let { it != JsonNull } == true) {
        throw ApiException(SensitiveDataRedactor.redactUpstreamError(raw.responseFailure()))
    }
    val output = raw.outputItems()
    val content = output.filter { it.stringAt("type") == "message" }
        .flatMap { (it["content"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>() }
        .mapNotNull { part ->
            when (part.stringAt("type")) {
                "output_text" -> part.stringAt("text")
                "refusal" -> part.stringAt("refusal")
                else -> null
            }
        }.joinToString("")
    val reasoning = output.filter { it.stringAt("type") == "reasoning" }
        .flatMap { (it["summary"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>() }
        .mapNotNull { it.stringAt("text") }.joinToString("\n")
    val calls = if (raw.stringAt("status") == "incomplete") emptyList() else output.mapNotNull { it.asFunctionCall() }
    val finish = when {
        raw.stringAt("incomplete_details", "reason") == "max_output_tokens" -> "length"
        raw.stringAt("incomplete_details", "reason") == "content_filter" -> "content_filter"
        calls.isNotEmpty() -> "tool_calls"
        else -> "stop"
    }
    return buildJsonObject {
        put("id", raw.stringAt("id") ?: "chatcmpl-responses")
        put("object", "chat.completion")
        put("model", raw.stringAt("model").orEmpty())
        raw["created_at"]?.let { put("created", it) }
        put("choices", JsonArray(listOf(buildJsonObject {
            put("index", 0)
            put("finish_reason", finish)
            put("message", buildJsonObject {
                put("role", "assistant")
                put("content", content)
                if (reasoning.isNotEmpty()) put("reasoning_content", reasoning)
                if (calls.isNotEmpty()) put("tool_calls", JsonArray(calls.map { call ->
                    buildJsonObject {
                        put("id", call.id)
                        put("type", "function")
                        put("function", buildJsonObject { put("name", call.name); put("arguments", call.arguments) })
                    }
                }))
            })
        })))
        raw.responsesUsage()?.let { usage ->
            put("usage", buildJsonObject {
                usage.promptTokens?.let { put("prompt_tokens", it) }
                usage.completionTokens?.let { put("completion_tokens", it) }
                raw.stringAt("usage", "total_tokens")?.toLongOrNull()?.let { put("total_tokens", it) }
                usage.cachedTokens?.let { put("prompt_tokens_details", buildJsonObject { put("cached_tokens", it) }) }
            })
        }
    }
}

/** 工具仅在 response.completed 后发出，避免执行失败或截断的函数参数。 */
internal class ResponsesStream {
    var finished = false
        private set

    fun accept(payload: String): List<ChatEvent> {
        if (finished) return emptyList()
        val frame = runCatching { ChatJson.json.parseToJsonElement(payload) }.getOrNull() as? JsonObject
            ?: return emptyList()
        val response = frame["response"] as? JsonObject
        return buildList {
            val type = frame.stringAt("type")
            val delta = frame.stringAt("delta")?.takeIf { it.isNotEmpty() }
            when (type) {
                "response.output_text.delta", "response.refusal.delta" -> delta?.let { add(ChatEvent.Delta(it)) }
                "response.reasoning_summary_text.delta", "response.reasoning_text.delta" ->
                    delta?.let { add(ChatEvent.ReasoningDelta(it)) }
                "response.completed", "response.incomplete" -> {
                    response?.responsesUsage()?.let { add(ChatEvent.Usage(it)) }
                    if (type == "response.completed") {
                        val calls = response?.outputItems().orEmpty().mapNotNull { it.asFunctionCall() }
                        if (calls.isNotEmpty()) add(ChatEvent.ToolCalls(calls))
                    }
                    finished = true
                    add(ChatEvent.Done)
                }
                "response.failed", "error" -> {
                    finished = true
                    add(ChatEvent.Failed(response?.responseFailure() ?: frame.stringAt("message")
                        ?: frame.responseFailure()))
                }
            }
        }
    }
}
