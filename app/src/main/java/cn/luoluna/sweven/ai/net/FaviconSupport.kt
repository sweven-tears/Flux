package cn.luoluna.sweven.ai.net

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.Locale
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * 站点图标解析的纯函数工具（不依赖 android.*，便于 JVM 单测）。
 * 全程直连目标站点本身，不使用任何第三方 favicon 代理服务。
 */
internal object FaviconSupport {

    /** 常见二级公共后缀，用于从 api.xxx.com.cn 推导根域名 xxx.com.cn */
    private val SECOND_LEVEL_SUFFIXES = setOf(
        "com.cn", "net.cn", "org.cn", "gov.cn", "edu.cn", "ac.cn",
        "co.uk", "org.uk", "ac.uk", "com.au", "net.au", "co.jp", "ne.jp", "or.jp",
        "com.hk", "com.tw", "com.sg", "co.kr",
    )

    /** 把用户输入规范成 http(s) URL；裸域名补 https:// */
    fun normalizeHttpUrl(raw: String): HttpUrl? {
        var text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        if (!text.startsWith("http://", ignoreCase = true) && !text.startsWith("https://", ignoreCase = true)) {
            if (text.startsWith("//")) text = "https:$text" else text = "https://$text"
        }
        val url = text.toHttpUrlOrNull() ?: return null
        if (url.host.isBlank()) return null
        return url
    }

    /** 输入是否像可用的网站或图片地址（用于编辑弹窗前置校验） */
    fun looksLikeSiteOrImageInput(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("data:image/", ignoreCase = true)) return true
        return normalizeHttpUrl(trimmed) != null
    }

    fun originOf(url: HttpUrl): String = buildString {
        append(url.scheme).append("://").append(url.host)
        val defaultPort = if (url.scheme == "https") 443 else 80
        if (url.port != defaultPort) append(':').append(url.port)
    }

    /** 推导根域名（如 api.deepseek.com -> deepseek.com，open.bigmodel.cn -> bigmodel.cn）；IP/localhost 原样返回 */
    fun rootHostOf(host: String): String {
        val h = host.lowercase(Locale.ROOT).trimEnd('.')
        if (h == "localhost" || h.all { it.isDigit() || it == '.' } || ':' in h) return h
        val labels = h.split('.').filter { it.isNotEmpty() }
        if (labels.size <= 2) return h
        val lastTwo = labels.takeLast(2).joinToString(".")
        return if (lastTwo in SECOND_LEVEL_SUFFIXES && labels.size >= 3) {
            labels.takeLast(3).joinToString(".")
        } else {
            lastTwo
        }
    }

    /**
     * 构造站点抓取入口页面（按优先级去重，最多 maxSites 个）：
     * 1. 输入 URL 本身（可能是具体页面，HTML 里有 link 图标）
     * 2. 输入 URL 的源站根路径（scheme://host[:port]/）
     * 3. 若输入是子域名（如 api.deepseek.com），补根域名与 www 根域名
     */
    fun sitePagesFor(raw: String, maxSites: Int = 4): List<HttpUrl> {
        val start = normalizeHttpUrl(raw) ?: return emptyList()
        val result = LinkedHashSet<String>()
        val out = ArrayList<HttpUrl>()

        fun add(url: HttpUrl?) {
            if (url != null && out.size < maxSites && result.add(url.toString())) out.add(url)
        }

        // 优先源站首页（最可能有 <link rel="icon">），再尝试原路径页面
        val originRoot = start.newBuilder().encodedPath("/").query(null).fragment(null).build()
        add(originRoot)
        add(start)

        val rootHost = rootHostOf(start.host)
        if (!rootHost.equals(start.host, ignoreCase = true)) {
            val scheme = start.scheme
            add("$scheme://$rootHost/".toHttpUrlOrNull())
            if (!rootHost.startsWith("www.")) {
                add("$scheme://www.$rootHost/".toHttpUrlOrNull())
            }
        }
        return out
    }

    /** 源站根目录 favicon.ico 地址 */
    fun originFaviconUrl(url: HttpUrl): String = originOf(url).trimEnd('/') + "/favicon.ico"

    /**
     * 解析 HTML 中的图标链接（支持大小写、单/双/无引号、<base href>、相对路径、实体反转义、data:image）。
     * 过滤 SVG（BitmapFactory 无法直接解码）与 mask-icon，按尺寸提示从大到小排序。
     */
    fun parseIconLinks(html: String, pageUrl: String): List<String> {
        val pageHttpUrl = normalizeHttpUrl(pageUrl) ?: return emptyList()
        val baseTag = BASE_TAG_REGEX.find(html)?.let { TAG_ATTR_REGEX.findAll(it.value) }
            ?.firstOrNull { it.groupValues[1].equals("href", ignoreCase = true) }
            ?.let { attrValue(it) }
        val baseUrl: HttpUrl = baseTag?.let { unescapeEntities(it).trim() }?.let { pageHttpUrl.resolve(it) } ?: pageHttpUrl

        data class Candidate(val url: String, val priority: Int, val size: Int, val order: Int)

        val candidates = ArrayList<Candidate>()
        var order = 0
        for (match in LINK_TAG_REGEX.findAll(html)) {
            val tag = match.value
            var rel: String? = null
            var href: String? = null
            var sizes: String? = null
            for (attr in TAG_ATTR_REGEX.findAll(tag)) {
                when (attr.groupValues[1].lowercase(Locale.ROOT)) {
                    "rel" -> rel = attrValue(attr)
                    "href" -> href = attrValue(attr)
                    "sizes" -> sizes = attrValue(attr)
                }
            }
            val relTokens = rel.orEmpty().lowercase(Locale.ROOT).split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
            val rawHref = href?.let { unescapeEntities(it).trim() }.orEmpty()
            val currentOrder = order++
            if (rawHref.isEmpty()) continue
            val isApple = relTokens.any { it == "apple-touch-icon" || it == "apple-touch-icon-precomposed" }
            val isIcon = isApple || relTokens.any { it == "icon" || it == "shortcut" }
            val isMask = relTokens.contains("mask-icon")
            if (!isIcon || isMask) continue
            if (isSvgUrl(rawHref)) continue
            if (rawHref.startsWith("data:", ignoreCase = true)) {
                // 支持 base64 内联图标（常见 data:image/x-icon、image/png），并限制单条长度防止超大脏数据
                if (isSupportedInlineDataUri(rawHref)) {
                    candidates.add(Candidate(rawHref, if (isApple) 3 else 2, 32, currentOrder))
                }
                continue
            }
            val resolved = baseUrl.resolve(rawHref)?.toString() ?: continue
            if (isSvgUrl(resolved)) continue
            val declaredSize = SIZES_REGEX.find(sizes.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 32
            val priority = when {
                isApple -> 3
                relTokens.contains("shortcut") -> 2
                else -> 2
            }
            candidates.add(Candidate(resolved, priority, declaredSize.coerceAtMost(512), currentOrder))
        }
        return candidates
            .sortedWith(compareByDescending<Candidate> { it.priority }.thenByDescending { it.size }.thenBy { it.order })
            .map { it.url }
            .distinct()
    }

    fun isSvgUrl(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return path.endsWith(".svg") || url.lowercase(Locale.ROOT).startsWith("data:image/svg")
    }

    /** 解码 data:image/...;base64,... 为原始字节；非 base64、非图片或非法返回 null */
    fun decodeDataUriBytes(uri: String): ByteArray? {
        if (!isSupportedInlineDataUri(uri)) return null
        val comma = uri.indexOf(',')
        return runCatching { Base64.getMimeDecoder().decode(uri.substring(comma + 1).trim()) }.getOrNull()
    }

    fun isSupportedInlineDataUri(raw: String): Boolean {
        val uri = raw.trim()
        if (uri.length > MAX_INLINE_URI_LENGTH) return false
        if (!uri.startsWith("data:image/", ignoreCase = true)) return false
        val comma = uri.indexOf(',')
        if (comma <= 0) return false
        val header = uri.substring(5, comma).lowercase(Locale.ROOT)
        if (header.startsWith("image/svg")) return false
        return header.contains("base64")
    }

    /** 是否是可交给 OkHttp 发起的 http/https 链接（过滤 blob:/javascript:/data: 等） */
    fun isHttpUrl(value: String): Boolean {
        val trimmed = value.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) return false
        return trimmed.toHttpUrlOrNull() != null
    }

    /** 从候选列表中挑出内联 data:image 并解码成字节，供本地解码（不发网络请求） */
    fun firstInlineImageBytes(candidates: List<String>): ByteArray? {
        for (candidate in candidates) {
            val bytes = decodeDataUriBytes(candidate)
            if (bytes != null && bytes.isNotEmpty()) return bytes
        }
        return null
    }

    fun looksLikeHtml(contentType: String?, bytes: ByteArray): Boolean {
        val ct = contentType.orEmpty().lowercase(Locale.ROOT)
        if (ct.contains("image/")) return false
        if (ct.contains("text/html") || ct.contains("application/xhtml")) return true
        val head = bytes.take(256).toByteArray().toString(Charsets.ISO_8859_1).trimStart().lowercase(Locale.ROOT)
        return head.startsWith("<!doctype html") || head.startsWith("<html") || head.startsWith("<head") ||
            (ct.contains("text/") && head.contains('<'))
    }

    fun decodeHtml(bytes: ByteArray, contentType: String?): String {
        val charsetName = contentType?.let { HEADER_CHARSET_REGEX.find(it)?.groupValues?.get(1)?.trim('"', '\'') }
        val charset = charsetName?.let { name -> runCatching { charset(name) }.getOrNull() } ?: Charsets.UTF_8
        return String(bytes, charset)
    }

    /**
     * 若 bytes 是 ICO 容器（常见 /favicon.ico），拆出内部 PNG 或封装为 BMP 文件字节（大图优先）；
     * 若不是 ICO 则原样返回单元素列表。解决 BitmapFactory 不支持 ICO 容器的问题。
     */
    fun extractIcoCandidates(bytes: ByteArray): List<ByteArray> {
        if (bytes.size < 6 || u16le(bytes, 0) != 0 || u16le(bytes, 2) != 1) return listOf(bytes)
        val count = u16le(bytes, 4)
        if (count <= 0 || count > 64 || 6L + count * 16L > bytes.size) return listOf(bytes)

        data class Entry(val width: Int, val height: Int, val offset: Int, val size: Int)

        val entries = ArrayList<Entry>()
        for (i in 0 until count) {
            val p = 6 + i * 16
            val w = (bytes[p].toInt() and 0xFF).let { if (it == 0) 256 else it }
            val h = (bytes[p + 1].toInt() and 0xFF).let { if (it == 0) 256 else it }
            val sizeLong = u32le(bytes, p + 8)
            val offsetLong = u32le(bytes, p + 12)
            if (sizeLong <= 0L || sizeLong > Int.MAX_VALUE || offsetLong < 0L || offsetLong > Int.MAX_VALUE) continue
            val size = sizeLong.toInt()
            val offset = offsetLong.toInt()
            if (offset.toLong() + size > bytes.size) continue
            entries.add(Entry(w, h, offset, size))
        }
        if (entries.isEmpty()) return listOf(bytes)
        val ordered = entries.sortedByDescending { it.width * it.height }

        val out = ArrayList<ByteArray>()
        for (e in ordered) {
            val slice = bytes.copyOfRange(e.offset, e.offset + e.size)
            when {
                isPng(slice) -> out.add(slice)
                isBmpFile(slice) -> out.add(slice)
                else -> dibToBmpFile(slice)?.let { out.add(it) }
            }
        }
        return out.ifEmpty { listOf(bytes) }
    }

    fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 8 && (bytes[0].toInt() and 0xFF) == 0x89 && bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() && bytes[3] == 'G'.code.toByte()

    fun isBmpFile(bytes: ByteArray): Boolean = bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()

    /** 将 ICO 内的 DIB（高度含 XOR 加倍）包装为标准 BMP 文件 */
    private fun dibToBmpFile(dib: ByteArray): ByteArray? {
        if (dib.size < 40) return null
        val headerSizeLong = u32le(dib, 0)
        if (headerSizeLong < 40 || headerSizeLong > Int.MAX_VALUE) return null
        val headerSize = headerSizeLong.toInt()
        if (headerSize > dib.size) return null
        val heightLong = i32le(dib, 8)
        val actualHeight = if (heightLong > 1 && heightLong % 2L == 0L) heightLong / 2 else heightLong
        if (actualHeight <= 0 || actualHeight > 4096) return null
        val bpp = u16le(dib, 14)
        val clrUsed = u32le(dib, 32)
        val paletteEntries = when {
            clrUsed in 1L..256L -> clrUsed
            clrUsed == 0L && bpp in 1..8 -> 1L shl bpp
            else -> 0L
        }
        val pixelStart = (headerSize.toLong() + paletteEntries * 4L).coerceAtMost(dib.size.toLong()).toInt()
        val fileSize = 14L + dib.size
        if (fileSize > Int.MAX_VALUE) return null

        val out = ByteArrayOutputStream(fileSize.toInt())
        out.write(byteArrayOf('B'.code.toByte(), 'M'.code.toByte()))
        out.write(leBytes(fileSize, 4))
        out.write(byteArrayOf(0, 0, 0, 0))
        out.write(leBytes((14L + pixelStart), 4))

        val patched = dib.copyOf()
        leBytes(actualHeight, 4).copyInto(patched, destinationOffset = 8)
        out.write(patched)
        return out.toByteArray()
    }

    private fun u16le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun u32le(b: ByteArray, off: Int): Long =
        (b[off].toLong() and 0xFF) or
            ((b[off + 1].toLong() and 0xFF) shl 8) or
            ((b[off + 2].toLong() and 0xFF) shl 16) or
            ((b[off + 3].toLong() and 0xFF) shl 24)

    private fun i32le(b: ByteArray, off: Int): Long = u32le(b, off).toInt().toLong()

    private fun leBytes(value: Long, count: Int): ByteArray = ByteArray(count) { i -> ((value ushr (8 * i)) and 0xFF).toByte() }

    private fun attrValue(match: MatchResult): String =
        match.groupValues[2].ifEmpty { match.groupValues[3].ifEmpty { match.groupValues[4] } }

    private fun unescapeEntities(text: String): String {
        if ('&' !in text) return text
        var s = text.replace("&amp;", "&", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'", ignoreCase = true)
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
        NUMERIC_ENTITY_REGEX.findAll(s).toList().asReversed().forEach { m ->
            val code = if (m.groupValues[1].startsWith("x", ignoreCase = true)) {
                m.groupValues[1].drop(1).toIntOrNull(16)
            } else {
                m.groupValues[1].toIntOrNull()
            }
            if (code != null && code in 1..0x10FFFF) {
                val replacement = if (code <= 0xFFFF) {
                    code.toChar().toString()
                } else {
                    val cp = code - 0x10000
                    charArrayOf(((cp ushr 10) + 0xD800).toChar(), ((cp and 0x3FF) + 0xDC00).toChar()).concatToString()
                }
                s = s.replaceRange(m.range, replacement)
            }
        }
        return s
    }

    private val LINK_TAG_REGEX = Regex("<link\\b[^>]*>", setOf(RegexOption.IGNORE_CASE))
    private val BASE_TAG_REGEX = Regex("<base\\b[^>]*>", setOf(RegexOption.IGNORE_CASE))
    private val TAG_ATTR_REGEX = Regex("([a-zA-Z][a-zA-Z0-9-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val SIZES_REGEX = Regex("(\\d+)\\s*x\\s*\\d+", RegexOption.IGNORE_CASE)
    private val HEADER_CHARSET_REGEX = Regex("charset\\s*=\\s*([^;\\s]+)", RegexOption.IGNORE_CASE)
    private val NUMERIC_ENTITY_REGEX = Regex("&#(x[0-9a-fA-F]+|[0-9]+);")
    private const val MAX_INLINE_URI_LENGTH = 2 * 1024 * 1024
}
