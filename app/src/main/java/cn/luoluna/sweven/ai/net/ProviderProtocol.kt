package cn.luoluna.sweven.ai.net

import java.net.URI

/** 厂商接口协议（ProviderEntity.protocol 的取值）；自定义路径复用现有 String 字段。 */
object ProviderProtocol {
    /** OpenAI 兼容：/chat/completions，Bearer 鉴权 */
    const val OPENAI = "openai"
    /** OpenAI Responses：/responses，Bearer 鉴权 */
    const val OPENAI_RESPONSES = "openai_responses"
    /** Gemini 原生：generateContent / streamGenerateContent，x-goog-api-key 鉴权 */
    const val GEMINI = "gemini"
    /** Anthropic 原生：/messages，x-api-key + anthropic-version 鉴权 */
    const val ANTHROPIC = "anthropic"

    const val DEFAULT_CHAT_PATH = "/chat/completions"
    private const val CUSTOM_PREFIX = "custom:"
    private val SCHEME_PREFIX = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")
    private val PATH_CHARACTERS = Regex("[A-Za-z0-9/._~-]+")

    /** 上游是否能直接透传 Chat Completions 格式；未知旧值保持原有兼容行为。 */
    fun isOpenAiCompatible(protocol: String): Boolean =
        protocol != OPENAI_RESPONSES && protocol != GEMINI && protocol != ANTHROPIC

    fun supportsLocalTools(protocol: String): Boolean =
        protocol == OPENAI_RESPONSES || isOpenAiCompatible(protocol)

    fun isCustom(protocol: String): Boolean = protocol.startsWith(CUSTOM_PREFIX)

    /** 原样读出草稿，已保存的非法自定义值也应回显供修正，不能悄悄退回默认路径。 */
    fun customPath(protocol: String): String? =
        protocol.takeIf(::isCustom)?.removePrefix(CUSTOM_PREFIX)

    /** 只允许未编码的简单相对路径，拒绝编码后的分隔符/路径穿越及多层编码歧义。 */
    fun customPathError(path: String): String? = when {
        path.isEmpty() -> "请输入聊天接口相对路径"
        path.any { it.isWhitespace() || it.isISOControl() } -> "路径不能包含空白或控制字符"
        path.startsWith("//") || SCHEME_PREFIX.containsMatchIn(path) -> "仅支持相对路径，不能填写完整 URL 或 // 开头的地址"
        '?' in path || '#' in path -> "路径不能包含查询参数（?）或片段（#）"
        '\\' in path -> "路径请使用 /，不能包含反斜杠"
        '%' in path -> "路径不支持百分号编码，请直接填写未编码路径"
        !PATH_CHARACTERS.matches(path) -> "路径仅支持英文字母、数字和 / - _ . ~"
        path.split('/').any { it == "." || it == ".." } -> "路径不能包含 . 或 .. 路径段"
        "//" in path -> "路径不能包含连续的 /"
        path == "/" -> "请输入具体的聊天接口路径"
        else -> null
    }

    /** 保存前校验，并统一为 custom:/path；不修改请求体、响应或 Bearer 鉴权格式。 */
    fun custom(path: String): String {
        val error = customPathError(path)
        require(error == null) { error.orEmpty() }
        return CUSTOM_PREFIX + "/" + path.removePrefix("/")
    }

    /**
     * OpenAI 兼容聊天端点。直接追加路径，避免 URI.resolve 的根路径语义吞掉 Base URL 前缀。
     * 读取已存自定义值时再次校验，非法值应使请求失败，不能退回 /chat/completions。
     */
    fun openAiChatUrl(baseUrl: String, protocol: String = OPENAI): String {
        val base = baseUrl.trimEnd('/')
        val customPath = customPath(protocol)
        if (customPath != null) {
            val error = customPathError(customPath)
            require(error == null) { error.orEmpty() }
            val baseUri = runCatching { URI(base) }.getOrNull()
            require(
                baseUri != null &&
                    (baseUri.scheme.equals("http", ignoreCase = true) || baseUri.scheme.equals("https", ignoreCase = true)) &&
                    !baseUri.rawAuthority.isNullOrEmpty() && baseUri.rawQuery == null && baseUri.rawFragment == null
            ) { "自定义协议的 Base URL 必须是无查询参数或片段的 HTTP(S) 地址" }
        }
        return "$base/" + (customPath ?: DEFAULT_CHAT_PATH).removePrefix("/")
    }
}
