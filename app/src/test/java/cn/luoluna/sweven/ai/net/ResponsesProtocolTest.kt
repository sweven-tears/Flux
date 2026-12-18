package cn.luoluna.sweven.ai.net

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsesProtocolTest {
    private val protocol = ProviderProtocol.OPENAI_RESPONSES
    private fun json(text: String) = ChatJson.json.parseToJsonElement(text).jsonObject

    @Test
    fun `构造 Responses URL Bearer 和原生请求体`() {
        val body = json("""{
            "model":"demo", "stream":true, "max_completion_tokens":80, "reasoning_effort":"low",
            "stream_options":{"include_usage":true}, "presence_penalty":0.4,
            "messages":[
                {"role":"system","content":"Keep it short"},
                {"role":"user","content":[{"type":"text","text":"describe"},{"type":"image_url","image_url":{"url":"https://example.test/cat.png","detail":"low"}}]},
                {"role":"assistant","content":"Checking","tool_calls":[{"id":"call_1","type":"function","function":{"name":"describe","arguments":"{}"}}]},
                {"role":"tool","tool_call_id":"call_1","content":"cat"}
            ],
            "tools":[{"type":"function","function":{"name":"describe","parameters":{"type":"object"}}}],
            "tool_choice":{"type":"function","function":{"name":"describe"}}
        }""")
        val request = ProviderClient().newStreamingCall("https://example.test/gateway/v1/", "test-only", body,
            protocol = protocol).request()
        assertEquals("https://example.test/gateway/v1/responses", request.url.toString())
        assertEquals("Bearer test-only", request.header("Authorization"))
        val buffer = Buffer()
        request.body!!.writeTo(buffer)
        val sent = json(buffer.readUtf8())
        assertEquals("80", sent.stringAt("max_output_tokens"))
        assertEquals("low", sent.stringAt("reasoning", "effort"))
        assertEquals("false", sent.stringAt("store"))
        for (key in listOf("messages", "stream_options", "presence_penalty", "reasoning_effort")) assertFalse(key in sent)
        val input = sent.getValue("input").jsonArray.map { it.jsonObject }
        assertEquals(listOf("message", "message", "message", "function_call", "function_call_output"),
            input.map { it.stringAt("type") })
        assertEquals("system", input[0].stringAt("role"))
        val image = input[1].getValue("content").jsonArray[1].jsonObject
        assertEquals("input_image", image.stringAt("type"))
        assertEquals("https://example.test/cat.png", image.stringAt("image_url"))
        assertEquals("output_text", input[2].getValue("content").jsonArray[0].jsonObject.stringAt("type"))
        assertEquals("call_1", input[3].stringAt("call_id"))
        assertEquals("cat", input[4].stringAt("output"))
        assertEquals("describe", sent.getValue("tools").jsonArray[0].jsonObject.stringAt("name"))
        assertEquals("describe", sent.stringAt("tool_choice", "name"))
        assertFalse(ProviderProtocol.isOpenAiCompatible(protocol))
        assertTrue(ProviderProtocol.supportsLocalTools(protocol))
    }

    @Test
    fun `非流式正文思考工具和用量归一化`() {
        val result = toOpenAiChatResponse(protocol, json(RESPONSE))
        assertEquals("A cat", extractMessageContent(result))
        assertEquals(listOf(ToolCall("describe", "{}", "call_1")), extractToolCalls(result))
        assertEquals(12L to 4L, extractUsage(result))
        assertEquals(2L, parseOpenAiUsage(result.toString())?.cachedTokens)
        val choice = result.getValue("choices").jsonArray[0].jsonObject
        assertEquals("tool_calls", choice.stringAt("finish_reason"))
        assertEquals("Checking", choice.stringAt("message", "reasoning_content"))
    }

    @Test
    fun `流式 SSE 转发增量并在完成事件才派发工具`() = runBlocking {
        val frames = listOf(
            """{"type":"response.reasoning_summary_text.delta","delta":"Checking"}""",
            """{"type":"response.output_text.delta","delta":"A cat"}""",
            """{"type":"response.function_call_arguments.delta","delta":"{"}""",
            """{"type":"response.completed","response":$RESPONSE}""",
        )
        val events = ProviderClient().chatEvents(responseFor(frames), protocol).toList()
        assertEquals(listOf(ChatEvent.ReasoningDelta("Checking"), ChatEvent.Delta("A cat"),
            ChatEvent.Usage(UsageInfo(12, 4, 2)), ChatEvent.ToolCalls(listOf(ToolCall("describe", "{}", "call_1"))),
            ChatEvent.Done), events)
    }

    @Test
    fun `SSE 失败或连接截断不会派发工具或报告完成`() = runBlocking {
        val failure = ProviderClient().chatEvents(responseFor(listOf(
            """{"type":"response.failed","response":{"error":{"message":"model unavailable"}}}""",
        )), protocol).toList().single() as ChatEvent.Failed
        assertEquals("model unavailable", failure.message)
        val truncated = ProviderClient().chatEvents(responseFor(listOf(
            """{"type":"response.output_item.done","item":{"type":"function_call","name":"describe","call_id":"call_1","arguments":"{}"}}""",
        )), protocol).toList().single()
        assertTrue(truncated is ChatEvent.Failed)
    }

    private fun responseFor(frames: List<String>): Response {
        val request = ProviderClient().newStreamingCall("https://example.test/v1", null, JsonObject(emptyMap()),
            protocol = protocol).request()
        return Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(frames.joinToString("") { "data: $it\n\n" }.toResponseBody("text/event-stream".toMediaType()))
            .build()
    }

    private companion object {
        const val RESPONSE = """{"id":"resp_1","model":"demo","status":"completed","output":[{"type":"reasoning","summary":[{"type":"summary_text","text":"Checking"}]},{"type":"message","content":[{"type":"output_text","text":"A cat"}]},{"type":"function_call","name":"describe","call_id":"call_1","arguments":"{}"}],"usage":{"input_tokens":12,"output_tokens":4,"total_tokens":16,"input_tokens_details":{"cached_tokens":2}}}"""
    }
}
