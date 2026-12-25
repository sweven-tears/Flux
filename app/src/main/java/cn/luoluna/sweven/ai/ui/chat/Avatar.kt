package cn.luoluna.sweven.ai.ui.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.net.FaviconLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * 头像组件。
 * - 用户头像：有 data URL 显示图片，否则按名字首字合成（配色按名字 hash 稳定）。
 * - 助手头像：占位符（机器人图标）；后续按模型 id 匹配，匹配不到回落厂商首字合成。
 */

/** 首字合成头像的稳定配色板（Material 调性，按名字 hash 取色） */
private val AVATAR_COLORS = listOf(
    Color(0xFF5C6BC0), Color(0xFF26A69A), Color(0xFFEF5350), Color(0xFFAB47BC),
    Color(0xFF42A5F5), Color(0xFFFF7043), Color(0xFF9CCC65), Color(0xFF8D6E63),
    Color(0xFF78909C), Color(0xFFD4E157), Color(0xFF7E57C2), Color(0xFF26C6DA),
)

private fun avatarColorFor(key: String): Color =
    AVATAR_COLORS[abs(key.hashCode()) % AVATAR_COLORS.size]

/** 取名字首字（中英文通用：取第一个非空白字符，大写） */
private fun initialOf(name: String): String =
    name.trim().firstOrNull()?.uppercase() ?: "?"

enum class ProviderAvatarLoadState { IDLE, LOADING, SUCCESS, FAILED }

fun providerAvatarLoadKey(mode: String, value: String?, baseUrl: String?): String =
    "$mode\u0000${value.orEmpty().trim()}\u0000${baseUrl.orEmpty().trim()}"

/** 首字合成圆形头像 */
@Composable
fun InitialAvatar(
    name: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = avatarColorFor(name.ifBlank { "?" }),
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                initialOf(name),
                style = if (size >= 32.dp) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.labelMedium
                },
                color = Color.White,
            )
        }
    }
}

/**
 * 厂商头像：自动直连官网获取图标、自定义图片或网站 URL、本地 data URL 或首字回落。
 * 不使用 Google 等第三方 favicon 代理服务。
 */
@Composable
fun ProviderAvatar(
    name: String,
    mode: String = "initial",
    value: String? = null,
    baseUrl: String? = null,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    onLoadStateChange: ((String, ProviderAvatarLoadState, String?) -> Unit)? = null,
    reloadToken: Int = 0,
) {
    val loadKey = providerAvatarLoadKey(mode, value?.trim(), baseUrl?.trim())
    val remoteInput: String? = when (mode) {
        "auto" -> baseUrl?.trim()?.takeIf { it.isNotBlank() }
        "url" -> value?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("data:", ignoreCase = true) }
        else -> null
    }
    val dataUrl = when (mode) {
        "local" -> value
        "url" -> value?.trim()?.takeIf { it.startsWith("data:image/", ignoreCase = true) }
        else -> null
    }
    val localDecodeState by rememberDataUrlDecode(dataUrl)
    val localBitmap = (localDecodeState as? DataUrlDecodeState.Ready)?.bitmap as? ImageBitmap
    var remoteBitmap by remember(loadKey) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(remoteInput, dataUrl, loadKey, reloadToken) {
        if (dataUrl != null) {
            remoteBitmap = null
            return@LaunchedEffect
        }
        if (remoteInput == null) {
            remoteBitmap = null
            val state = if (mode == "initial") ProviderAvatarLoadState.IDLE else ProviderAvatarLoadState.FAILED
            onLoadStateChange?.invoke(loadKey, state, if (state == ProviderAvatarLoadState.FAILED) "地址为空或格式不正确" else null)
            return@LaunchedEffect
        }
        onLoadStateChange?.invoke(loadKey, ProviderAvatarLoadState.LOADING, null)
        if (onLoadStateChange != null) delay(300) // 编辑弹窗输入防抖；切换/改值时旧协程在此被取消
        val result = try {
            when (mode) {
                "auto" -> FaviconLoader.loadForSite(remoteInput, forceReload = reloadToken != 0)
                else -> FaviconLoader.loadForImageUrl(remoteInput, forceReload = reloadToken != 0)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            FaviconLoader.FetchResult.NetworkError(e.message?.take(120) ?: "加载异常")
        }
        when (result) {
            is FaviconLoader.FetchResult.Success -> {
                remoteBitmap = result.bitmap
                onLoadStateChange?.invoke(loadKey, ProviderAvatarLoadState.SUCCESS, null)
            }
            FaviconLoader.FetchResult.NotFound -> {
                remoteBitmap = null
                onLoadStateChange?.invoke(loadKey, ProviderAvatarLoadState.FAILED, "能访问该网站，但未找到可用图标")
            }
            is FaviconLoader.FetchResult.NetworkError -> {
                remoteBitmap = null
                onLoadStateChange?.invoke(loadKey, ProviderAvatarLoadState.FAILED, result.reason)
            }
        }
    }
    LaunchedEffect(dataUrl, loadKey, localDecodeState, reloadToken) {
        if (dataUrl == null) {
            if (mode == "initial") onLoadStateChange?.invoke(loadKey, ProviderAvatarLoadState.IDLE, null)
            return@LaunchedEffect
        }
        val state = when (localDecodeState) {
            is DataUrlDecodeState.Loading -> ProviderAvatarLoadState.LOADING
            is DataUrlDecodeState.Ready -> ProviderAvatarLoadState.SUCCESS
            is DataUrlDecodeState.Failed -> ProviderAvatarLoadState.FAILED
            is DataUrlDecodeState.Idle -> ProviderAvatarLoadState.IDLE
        }
        val message = if (state == ProviderAvatarLoadState.FAILED) "本地图片解码失败" else null
        onLoadStateChange?.invoke(loadKey, state, message)
    }
    val bitmap = localBitmap ?: remoteBitmap?.asImageBitmap()
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "$name logo",
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(CircleShape),
        )
    } else {
        InitialAvatar(name = name, size = size, modifier = modifier)
    }
}

/**
 * 用户头像：有 data URL 显示图片，否则按名字首字合成。
 */
@Composable
fun UserAvatar(
    name: String?,
    avatarDataUrl: String?,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberDataUrlBitmap(avatarDataUrl).value
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "用户头像",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
        )
    } else {
        InitialAvatar(name = name?.ifBlank { null } ?: "我", size = size, modifier = modifier)
    }
}

/**
 * 助手头像：占位符（机器人图标）。
 * 后续按模型 id 匹配专属头像；匹配不到时回落厂商首字合成（[InitialAvatar]）。
 */
@Composable
fun AssistantAvatar(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    providerName: String? = null,
    logoMode: String = "initial",
    logoValue: String? = null,
    baseUrl: String? = null,
) {
    if (providerName != null) {
        ProviderAvatar(providerName, logoMode, logoValue, baseUrl, size, modifier)
        return
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.SmartToy,
                contentDescription = "助手头像",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.6f),
            )
        }
    }
}
