package com.example.tvlive.data

import android.content.Context
import com.example.tvlive.R
import com.example.tvlive.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class LoadResult(
    val channels: List<Channel>,
    val sourceLabel: String,
    val errorMessage: String? = null,
    val usedFallback: Boolean = false
)

/**
 * 直播源仓库：默认多源自动轮换，任一源可用即加载；失败则切到内置实测兜底频道。
 */
class SourceRepository(private val context: Context) {

    fun getSourceUrl(): String =
        context.getSharedPreferences("tvlive", Context.MODE_PRIVATE)
            .getString(KEY_SOURCE_URL, CUSTOM_NONE) ?: CUSTOM_NONE

    fun setSourceUrl(url: String) {
        context.getSharedPreferences("tvlive", Context.MODE_PRIVATE)
            .edit().putString(KEY_SOURCE_URL, url.trim()).apply()
    }

    fun clearCustomSource() {
        context.getSharedPreferences("tvlive", Context.MODE_PRIVATE)
            .edit().remove(KEY_SOURCE_URL).apply()
    }

    suspend fun loadChannels(): LoadResult = withContext(Dispatchers.IO) {
        val custom = getSourceUrl()
        if (custom != CUSTOM_NONE) {
            return@withContext try {
                val parsed = parseUrl(custom)
                if (parsed.isNotEmpty()) {
                    LoadResult(parsed, "自定义源")
                } else {
                    LoadResult(fallbackChannels(), "内置兜底（在线源为空）", "自定义源未解析出有效频道", true)
                }
            } catch (e: Exception) {
                LoadResult(
                    fallbackChannels(),
                    "内置兜底（在线源失败）",
                    "自定义源加载失败：${e.message}",
                    true
                )
            }
        }

        val errors = mutableListOf<String>()
        for (source in DEFAULT_SOURCES) {
            try {
                val parsed = parseUrl(source.url)
                if (parsed.isNotEmpty()) {
                    return@withContext LoadResult(parsed, source.label)
                }
                errors += "${source.label}: 空列表"
            } catch (e: Exception) {
                errors += "${source.label}: ${e.message}"
            }
        }
        LoadResult(
            fallbackChannels(),
            "内置兜底（在线源失败）",
            errors.joinToString("；").take(300),
            true
        )
    }

    private fun parseUrl(url: String): List<Channel> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            requestMethod = "GET"
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "*/*")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw RuntimeException("HTTP ${conn.responseCode}")
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return M3UParser.parse(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun fallbackChannels(): List<Channel> {
        return try {
            val text = context.resources.openRawResource(R.raw.default_source)
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            M3UParser.parse(text)
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        const val KEY_SOURCE_URL = "source_url"
        const val CUSTOM_NONE = "__AUTO__"
        const val UA =
            "Mozilla/5.0 (Linux; Android 12; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

        val DEFAULT_SOURCES = listOf(
            Source("晴熊实测源（央视/卫视）", "https://raw.githubusercontent.com/Qingyxiong/live-sources/main/live.m3u"),
            Source("DailyIPTV 验活源", "https://raw.githubusercontent.com/mymsnn/DailyIPTV/main/outputs/full_validated.m3u"),
            Source("jsDelivr 国内镜像", "https://cdn.jsdelivr.net/gh/Qingyxiong/live-sources@main/live.m3u"),
            Source("IPTV-org CN", "https://iptv-org.github.io/iptv/countries/cn.m3u")
        )

        data class Source(val label: String, val url: String)
    }
}
