package cn.luoluna.sweven.ai.net

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * 厂商 Logo 直连抓取器：不依赖任何第三方 favicon 服务（不使用 Google）。
 *
 * 自动获取 / 网站 URL 的查找顺序：
 * 1. 网页 HTML 中声明的内联图标（data:image/...;base64,...）直接本地解码，零额外网络开销；
 * 2. 源站 /favicon.ico（支持 ICO 容器拆解）与网页 <link rel="icon"> / apple-touch-icon；
 *    /favicon.ico 若返回 HTML 也会解析其中的图标链接；
 * 3. 若输入是 API 子域名（如 api.deepseek.com），继续尝试根域名与 www 根域名。
 *
 * 容错约定：除 CancellationException 外，任何请求/解析/解码异常（含 OOM）都只返回失败结果，
 * 绝不向 Compose 协程抛出导致应用崩溃。
 */
object FaviconLoader {

    sealed interface FetchResult {
        data class Success(val bitmap: Bitmap, val sourceUrl: String) : FetchResult
        /** 站点可以访问，但没有拿到可解码的图标 */
        data object NotFound : FetchResult
        /** 网络层异常（超时、连接失败、DNS 失败等） */
        data class NetworkError(val reason: String) : FetchResult
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(9, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor(NetworkLog.interceptor)
            .build()
    }

    /** 按解码后字节数限制内存缓存（最多 4MB），避免列表反复滚动时重复联网 */
    private val resultCache = object : LruCache<String, FetchResult>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: FetchResult): Int =
            (value as? FetchResult.Success)?.bitmap?.let { (it.width * it.height * 4).coerceAtLeast(1024) } ?: 1024
    }
    private val cacheMutex = Mutex()

    suspend fun loadForSite(rawInput: String, forceReload: Boolean = false): FetchResult =
        withContext(Dispatchers.IO) {
            safeFetch {
                val key = rawInput.trim()
                if (key.isEmpty()) return@safeFetch FetchResult.NotFound
                val cacheKey = "site|$key"
                if (!forceReload) cacheMutex.withLock { resultCache.get(cacheKey) }?.let { return@safeFetch it }
                val result = withTimeoutOrNull(30_000) { fetchSiteLogo(key) }
                    ?: FetchResult.NetworkError("获取超时（30 秒）")
                if (result is FetchResult.Success) cacheMutex.withLock { resultCache.put(cacheKey, result) }
                result
            }
        }

    suspend fun loadForImageUrl(rawUrl: String, forceReload: Boolean = false): FetchResult =
        withContext(Dispatchers.IO) {
            safeFetch {
                val key = rawUrl.trim()
                if (key.isEmpty()) return@safeFetch FetchResult.NotFound
                if (key.startsWith("data:", ignoreCase = true)) {
                    val bmp = decodeInlineDataUri(key)
                    return@safeFetch if (bmp != null) FetchResult.Success(bmp, "data:image")
                    else FetchResult.NotFound
                }
                val url = FaviconSupport.normalizeHttpUrl(key)
                    ?: return@safeFetch FetchResult.NetworkError("地址格式不正确")
                val cacheKey = "image|$url"
                if (!forceReload) cacheMutex.withLock { resultCache.get(cacheKey) }?.let { return@safeFetch it }

                val result = withTimeoutOrNull(30_000) {
                    // 先按图片直链下载；若返回 HTML（用户贴了网站地址）或下载失败，再走网站图标解析
                    when (val direct = fetchImage(url.toString(), maxBytes = 8 * 1024 * 1024)) {
                        is RawFetch.Bitmap -> FetchResult.Success(direct.bitmap, url.toString())
                        is RawFetch.Html -> {
                            // 用户填的地址返回了带内联图标的网页，先直接解析它
                            val inline = firstInlineBitmap(FaviconSupport.parseIconLinks(direct.html, direct.finalUrl))
                            inline?.let { FetchResult.Success(it.first, it.second) } ?: run {
                                val siteResult = fetchSiteLogo(url.toString())
                                mergeNotFound(siteResult)
                            }
                        }
                        else -> {
                            val siteResult = fetchSiteLogo(url.toString())
                            when {
                                siteResult is FetchResult.Success -> siteResult
                                direct is RawFetch.NetworkFailure && siteResult is FetchResult.NetworkError ->
                                    FetchResult.NetworkError("图片地址不可达：${direct.error.reason}")
                                else -> siteResult
                            }
                        }
                    }
                } ?: FetchResult.NetworkError("获取超时（30 秒）")

                if (result is FetchResult.Success) cacheMutex.withLock { resultCache.put(cacheKey, result) }
                result
            }
        }

    private fun mergeNotFound(result: FetchResult): FetchResult =
        if (result is FetchResult.NetworkError) FetchResult.NotFound else result

    private inline fun safeFetch(block: () -> FetchResult): FetchResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: OutOfMemoryError) {
        FetchResult.NotFound
    } catch (e: Exception) {
        FetchResult.NetworkError(e.message?.take(120) ?: e.javaClass.simpleName)
    }

    private suspend fun fetchSiteLogo(rawInput: String): FetchResult = coroutineScope {
        val pages = FaviconSupport.sitePagesFor(rawInput, maxSites = 4)
        if (pages.isEmpty()) return@coroutineScope FetchResult.NetworkError("无法解析网站地址")

        var anyNetworkReachable = false
        var lastNetworkError: FetchResult.NetworkError? = null
        val triedFavicons = HashSet<String>()
        val triedIcons = HashSet<String>()
        val inlineCandidates = ArrayList<String>()
        val remoteCandidates = LinkedHashSet<String>()

        for (page in pages) {
            val faviconUrl = FaviconSupport.originFaviconUrl(page)
            val fetchFavicon = faviconUrl !in triedFavicons
            if (fetchFavicon) triedFavicons.add(faviconUrl)

            val (favicon, pageRaw) = coroutineScope {
                val faviconDeferred = if (fetchFavicon) async { fetchImage(faviconUrl, maxBytes = 2 * 1024 * 1024) } else null
                val pageDeferred = async { fetchPageHtml(page.toString()) }
                Pair(faviconDeferred?.await(), pageDeferred.await())
            }

            // 收集 HTML 里的图标链接（同时处理首页 HTML 与 /favicon.ico 回退成的 HTML）
            val htmlSources = ArrayList<Pair<String, String>>()
            when (pageRaw) {
                is RawFetch.Html -> {
                    anyNetworkReachable = true
                    htmlSources.add(pageRaw.html to pageRaw.finalUrl)
                }
                is RawFetch.Bitmap -> {
                    anyNetworkReachable = true
                    remoteCandidates.add(pageRaw.finalUrl)
                }
                is RawFetch.HttpError -> anyNetworkReachable = true
                is RawFetch.NetworkFailure -> lastNetworkError = pageRaw.error
            }
            if (favicon is RawFetch.Html) htmlSources.add(favicon.html to favicon.finalUrl)
            else when (favicon) {
                is RawFetch.Bitmap -> anyNetworkReachable = true
                is RawFetch.HttpError -> anyNetworkReachable = true
                is RawFetch.NetworkFailure -> if (lastNetworkError == null) lastNetworkError = favicon.error
                else -> Unit
            }

            for ((html, baseUrl) in htmlSources) {
                for (link in FaviconSupport.parseIconLinks(html, baseUrl).take(8)) {
                    if (link.startsWith("data:", ignoreCase = true)) {
                        if (link !in inlineCandidates) inlineCandidates.add(link)
                    } else {
                        remoteCandidates.add(link)
                    }
                }
            }

            // 1. 内联 data:image 图标优先本地解码（无需网络请求，也绝不交给 OkHttp）
            val inlineHit = firstInlineBitmap(inlineCandidates)
            if (inlineHit != null) return@coroutineScope FetchResult.Success(inlineHit.first, inlineHit.second)

            // 2. 源站 /favicon.ico
            if (favicon is RawFetch.Bitmap) {
                return@coroutineScope FetchResult.Success(favicon.bitmap, faviconUrl)
            }

            // 3. 远程 <link> 图标候选（逐个尝试，非 http/https 一律跳过）
            for (iconUrl in remoteCandidates) {
                if (!triedIcons.add(iconUrl)) continue
                val bmp = fetchRemoteIconCandidate(iconUrl)
                if (bmp != null) return@coroutineScope FetchResult.Success(bmp, iconUrl)
            }
        }

        return@coroutineScope if (anyNetworkReachable) FetchResult.NotFound
        else lastNetworkError ?: FetchResult.NetworkError("网络请求失败")
    }

    private fun firstInlineBitmap(candidates: List<String>): Pair<Bitmap, String>? {
        for (candidate in candidates) {
            val bmp = decodeInlineDataUri(candidate)
            if (bmp != null) return bmp to candidate.take(32)
        }
        return null
    }

    private fun decodeInlineDataUri(uri: String): Bitmap? {
        val bytes = FaviconSupport.decodeDataUriBytes(uri) ?: return null
        return decodeBitmapSafely(bytes)
    }

    private suspend fun fetchRemoteIconCandidate(url: String): Bitmap? {
        if (!FaviconSupport.isHttpUrl(url)) return null
        val result = fetchImage(url.trim(), maxBytes = 6 * 1024 * 1024)
        return (result as? RawFetch.Bitmap)?.bitmap
    }

    private suspend fun fetchPageHtml(url: String): RawFetch =
        executeGet(url, maxBytes = 1024 * 1024, wantHtml = true)

    private suspend fun fetchImage(url: String, maxBytes: Int): RawFetch =
        executeGet(url, maxBytes = maxBytes, wantHtml = false)

    private suspend fun executeGet(url: String, maxBytes: Int, wantHtml: Boolean): RawFetch {
        return try {
            if (!FaviconSupport.isHttpUrl(url)) return RawFetch.HttpError(0, url)
            val request = Request.Builder()
                .url(url.trim())
                .header(
                    "Accept",
                    if (wantHtml) "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
                    else "image/avif,image/webp,image/apng,image/*,*/*;q=0.8",
                )
                // 部分官网/CDN 拦截非浏览器 UA 的 favicon 请求，显式使用常见浏览器 UA
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .build()
            val response = client.newCall(request).await()
            response.use { readResponse(it, maxBytes, wantHtml) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RawFetch.NetworkFailure(FetchResult.NetworkError(e.message ?: e.javaClass.simpleName))
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                if (cont.isCancelled) return
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isCancelled) {
                    response.close()
                    return
                }
                cont.resume(response)
            }
        })
    }

    private fun readResponse(response: Response, maxBytes: Int, wantHtml: Boolean): RawFetch {
        val body = response.body ?: return RawFetch.HttpError(response.code, response.request.url.toString())
        val finalUrl = response.request.url.toString()
        val contentType = body.contentType()?.toString() ?: response.header("Content-Type")
        if (!response.isSuccessful) {
            body.close()
            return RawFetch.HttpError(response.code, finalUrl)
        }
        val bytes = try {
            val source = body.source()
            source.request(maxBytes + 1L)
            val buffer = source.buffer
            val size = minOf(buffer.size, maxBytes.toLong()).toInt()
            buffer.clone().readByteArray(size.toLong())
        } catch (e: Exception) {
            return RawFetch.NetworkFailure(FetchResult.NetworkError(e.message ?: "读取响应超时"))
        } finally {
            body.close()
        }
        if (bytes.isEmpty()) return RawFetch.HttpError(response.code, finalUrl)
        if (FaviconSupport.looksLikeHtml(contentType, bytes)) {
            return RawFetch.Html(FaviconSupport.decodeHtml(bytes, contentType), finalUrl)
        }
        if (wantHtml && contentType.orEmpty().contains("text", ignoreCase = true)) {
            return RawFetch.Html(FaviconSupport.decodeHtml(bytes, contentType), finalUrl)
        }
        val bitmap = decodeBitmapSafely(bytes)
        return if (bitmap != null) RawFetch.Bitmap(bitmap, finalUrl) else RawFetch.HttpError(response.code, finalUrl)
    }

    /** 解码并限制最大边长（防超大图 OOM，也控制内存缓存体积）；兼容 ICO 容器拆解 */
    private fun decodeBitmapSafely(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        decodeSampled(bytes)?.let { return it }
        val icoParts = FaviconSupport.extractIcoCandidates(bytes)
        if (icoParts.size == 1 && icoParts[0].contentEquals(bytes)) return null
        for (part in icoParts) {
            decodeSampled(part)?.let { return it }
        }
        return null
    }

    private fun decodeSampled(bytes: ByteArray): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            val maxDim = MAX_BITMAP_DIMENSION
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private sealed interface RawFetch {
        data class Bitmap(val bitmap: android.graphics.Bitmap, val finalUrl: String) : RawFetch
        data class Html(val html: String, val finalUrl: String) : RawFetch
        data class HttpError(val code: Int, val finalUrl: String) : RawFetch
        data class NetworkFailure(val error: FetchResult.NetworkError) : RawFetch
    }

    private const val MAX_BITMAP_DIMENSION = 192
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
}
