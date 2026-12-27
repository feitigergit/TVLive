package com.example.tvlive.data

import android.content.Context
import android.content.SharedPreferences
import com.example.tvlive.R
import com.example.tvlive.model.Channel
import java.net.HttpURLConnection
import java.net.URL

/**
 * 直播源仓库：负责读取用户设置的源地址、拉取并解析 m3u、提供本地兜底源。
 */
class SourceRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("tvlive", Context.MODE_PRIVATE)

    fun getSourceUrl(): String =
        prefs.getString(KEY_SOURCE_URL, DEFAULT_SOURCE) ?: DEFAULT_SOURCE

    fun setSourceUrl(url: String) =
        prefs.edit().putString(KEY_SOURCE_URL, url.trim()).apply()

    fun loadChannels(): List<Channel> {
        return try {
            val text = fetch(getSourceUrl())
            val parsed = M3UParser.parse(text)
            if (parsed.isNotEmpty()) parsed else fallback()
        } catch (e: Exception) {
            fallback()
        }
    }

    private fun fetch(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            requestMethod = "GET"
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (TVLive)")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw RuntimeException("HTTP ${conn.responseCode}")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun fallback(): List<Channel> {
        return try {
            val text = context.resources.openRawResource(R.raw.default_source)
                .bufferedReader().use { it.readText() }
            M3UParser.parse(text)
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        const val KEY_SOURCE_URL = "source_url"
        const val DEFAULT_SOURCE = "https://live.fanmingming.com/tv.m3u"
    }
}
