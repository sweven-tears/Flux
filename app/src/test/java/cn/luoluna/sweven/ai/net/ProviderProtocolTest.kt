package cn.luoluna.sweven.ai.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderProtocolTest {
    @Test
    fun `自定义路径序列化并正确回显`() {
        assertEquals("custom:/api/chat", ProviderProtocol.custom("api/chat"))
        assertEquals("custom:/api/chat", ProviderProtocol.custom("/api/chat"))
        assertEquals("/api/chat", ProviderProtocol.customPath("custom:/api/chat"))
        assertNull(ProviderProtocol.customPath(ProviderProtocol.OPENAI))
        assertNull(ProviderProtocol.customPathError("/v1.0/chat_completions-v2~"))
    }

    @Test
    fun `拒绝外部URL查询片段空白路径穿越及编码歧义`() {
        val invalidPaths = listOf(
            "", "/", "https://example.com/chat", "HTTP:chat", "//example.com/chat",
            "/chat?key=value", "/chat#fragment", " /chat", "/chat ", "/api/\tchat",
            "/api/\nchat", "/api/\u00a0chat", "/api/\u0000chat", "\\api\\chat",
            ".", "..", "../chat", "/./chat", "/api/../chat", "/api/..", "/api//chat",
            "/%2e%2e/chat", "/api/%2Fchat", "/api/%252e%252e/chat", "/api/%3fkey=value",
        )
        invalidPaths.forEach { path ->
            assertNotNull("应拒绝路径：$path", ProviderProtocol.customPathError(path))
            assertThrows("不应保存路径：$path", IllegalArgumentException::class.java) {
                ProviderProtocol.custom(path)
            }
        }
    }

    @Test
    fun `自定义请求URL始终保留BaseURL路径前缀`() {
        val protocol = ProviderProtocol.custom("/api/chat")
        assertEquals("https://example.com/v1/api/chat", ProviderProtocol.openAiChatUrl("https://example.com/v1", protocol))
        assertEquals("https://example.com/gateway/v1/api/chat", ProviderProtocol.openAiChatUrl("https://example.com/gateway/v1/", protocol))
        assertEquals("http://[::1]:8080/api/chat", ProviderProtocol.openAiChatUrl("http://[::1]:8080/", protocol))
        assertEquals("https://example.com/v1/api/chat/", ProviderProtocol.openAiChatUrl("https://example.com/v1/", "custom:api/chat/"))
    }

    @Test
    fun `已存非法自定义值原样回显且请求失败而不静默回退`() {
        val protocol = "custom:/api/../chat"
        assertTrue(ProviderProtocol.isCustom(protocol))
        assertEquals("/api/../chat", ProviderProtocol.customPath(protocol))
        listOf(protocol, "custom:", "custom://example.com/chat").forEach { value ->
            assertThrows(IllegalArgumentException::class.java) {
                ProviderProtocol.openAiChatUrl("https://example.com/v1", value)
            }
        }
    }

    @Test
    fun `自定义URL拒绝带查询或片段的BaseURL`() {
        val protocol = ProviderProtocol.custom("/chat/completions")
        listOf(
            "https://example.com/v1?key=value", "https://example.com/v1#fragment",
            "https://example.com/v1?", "//example.com/v1", "ftp://example.com/v1",
        ).forEach { baseUrl ->
            assertThrows(IllegalArgumentException::class.java) {
                ProviderProtocol.openAiChatUrl(baseUrl, protocol)
            }
        }
    }

    @Test
    fun `OpenAI及未知旧值维持默认聊天路径和兼容分支`() {
        listOf(ProviderProtocol.OPENAI, "", "legacy-value").forEach { protocol ->
            assertEquals("https://example.com/v1/chat/completions", ProviderProtocol.openAiChatUrl("https://example.com/v1/", protocol))
            assertTrue(ProviderProtocol.isOpenAiCompatible(protocol))
        }
        assertTrue(ProviderProtocol.isOpenAiCompatible(ProviderProtocol.custom("/api/chat")))
        assertFalse(ProviderProtocol.isOpenAiCompatible(ProviderProtocol.GEMINI))
        assertFalse(ProviderProtocol.isOpenAiCompatible(ProviderProtocol.ANTHROPIC))
    }
}
