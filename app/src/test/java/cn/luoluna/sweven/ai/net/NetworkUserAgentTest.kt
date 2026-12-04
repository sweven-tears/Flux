package cn.luoluna.sweven.ai.net

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkUserAgentTest {
    @Test
    fun emptyValuesFollowTheCurrentAppVersion() {
        assertEquals("Flux-Android/0.26.0", NetworkUserAgent.defaultValue("0.26.0"))
        assertEquals("Flux-Android/0.27.0", NetworkUserAgent.resolve("", NetworkUserAgent.defaultValue("0.27.0")))
        assertEquals("Flux-Android/0.27.0", NetworkUserAgent.resolve(" \t ", NetworkUserAgent.defaultValue("0.27.0")))
    }

    @Test
    fun customValueIsTrimmedAndInvalidPersistedValuesUseDefault() {
        assertEquals("CustomClient/1.0", NetworkUserAgent.normalize(" CustomClient/1.0 "))
        assertEquals("", NetworkUserAgent.normalize(" \t "))
        assertEquals("Flux-Android/1.0", NetworkUserAgent.resolve("unsafe\r\nInjected: true", "Flux-Android/1.0"))
        assertEquals("Flux-Android/1.0", NetworkUserAgent.resolve("中文", "Flux-Android/1.0"))
    }

    @Test
    fun headerValidationRejectsControlAndNonAsciiCharacters() {
        assertTrue(NetworkUserAgent.isValid("Agent/1.0 (Android; test)\tcompatible"))
        assertFalse(NetworkUserAgent.isValid("Agent\nInjected"))
        assertFalse(NetworkUserAgent.isValid("Agent\rInjected"))
        assertFalse(NetworkUserAgent.isValid("Agent\u0000"))
        assertFalse(NetworkUserAgent.isValid("Agent\u007f"))
        assertFalse(NetworkUserAgent.isValid("客户端"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun normalizationRejectsNewlinesEvenAtTheEnd() {
        NetworkUserAgent.normalize("Agent/1.0\n")
    }

    @Test
    fun reusedClientReadsTheLatestValueAndClearingRestoresDefault() {
        var custom = ""
        var observed: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor { NetworkUserAgent.resolve(custom, "Flux-Android/0.26.0") })
            .addInterceptor { chain ->
                observed = chain.request().header("User-Agent")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body("ok".toResponseBody()).build()
            }.build()
        val request = Request.Builder().url("https://example.com/test").build()
        client.newCall(request).execute().close()
        assertEquals("Flux-Android/0.26.0", observed)
        custom = "MyClient/2.0"
        client.newCall(request).execute().close()
        assertEquals("MyClient/2.0", observed)
        custom = ""
        client.newCall(request).execute().close()
        assertEquals("Flux-Android/0.26.0", observed)
    }

    @Test
    fun explicitRequestHeaderTakesPriorityOverGlobalDefault() {
        var observed: List<String> = emptyList()
        val client = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor { "Flux-Android/0.26.0" })
            .addInterceptor { chain ->
                observed = chain.request().headers.values("User-Agent")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body("ok".toResponseBody()).build()
            }.build()
        val request = Request.Builder().url("https://example.com/test")
            .header("user-agent", "ExplicitAgent/1.0").build()
        client.newCall(request).execute().close()
        assertEquals(listOf("ExplicitAgent/1.0"), observed)
    }
}
