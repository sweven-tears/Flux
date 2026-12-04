package cn.luoluna.sweven.ai.net

import okhttp3.Interceptor
import okhttp3.Response

/** 所有出站 HTTP 客户端共用的默认 User-Agent；每次请求读取最新设置。 */
object NetworkUserAgent {
    fun defaultValue(versionName: String): String = "Flux-Android/$versionName"

    /** OkHttp 请求头允许可见 ASCII 与水平制表符；空值代表跟随应用版本。 */
    fun isValid(value: String): Boolean = value.all { it == '\t' || it in ' '..'~' }

    fun normalize(value: String): String {
        require(isValid(value)) { "User-Agent 只能包含可见 ASCII 字符或制表符" }
        return value.trim()
    }

    fun resolve(value: String, defaultValue: String): String =
        value.takeIf { isValid(it) }?.trim()?.takeIf { it.isNotEmpty() } ?: defaultValue

    @Volatile
    private var valueProvider: () -> String = { defaultValue("unknown") }

    fun configure(provider: () -> String) {
        valueProvider = provider
    }

    val interceptor: Interceptor = UserAgentInterceptor { valueProvider() }
}

/** 显式的模型/工具请求头优先，避免覆盖搜索抓取等场景要求的浏览器 UA。 */
internal class UserAgentInterceptor(private val valueProvider: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val request = if (original.header("User-Agent").isNullOrBlank()) {
            original.newBuilder().header("User-Agent", valueProvider()).build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}
