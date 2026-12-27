package com.example.tvlive.data

import com.example.tvlive.model.Channel

/**
 * 解析 m3u / m3u8 播放列表，支持 #EXTINF 的 tvg-name / tvg-logo / group-title 及 #EXTGRP。
 * 只保留 http/https 流（ExoPlayer 无法播放 rtp/udp 组播），并按 URL 去重。
 */
object M3UParser {

    fun parse(text: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        val seenUrls = HashSet<String>()
        var pendingName: String? = null
        var pendingLogo: String? = null
        var pendingGroup: String? = null

        for (raw in text.lineSequence()) {
            val line = raw.trim().trimStart('\uFEFF')
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF") -> {
                    val comma = line.indexOf(',')
                    val display = if (comma >= 0) {
                        line.substring(comma + 1).substringBefore(" #").trim()
                    } else ""
                    pendingName = attr(line, "tvg-name")?.takeIf { it.isNotBlank() }
                        ?: display.ifEmpty { null }
                    pendingLogo = attr(line, "tvg-logo")
                    pendingGroup = attr(line, "group-title")
                }
                line.startsWith("#EXTGRP:") -> {
                    pendingGroup = line.substringAfter(":").trim().ifEmpty { null }
                }
                line.startsWith("#") -> {
                    // 其余指令忽略
                }
                else -> {
                    val name = pendingName
                    if (name != null && isPlayable(line) && seenUrls.add(line)) {
                        channels.add(Channel(name, line, pendingLogo, pendingGroup))
                    }
                    pendingName = null
                    pendingLogo = null
                    pendingGroup = null
                }
            }
        }
        return channels
    }

    private fun isPlayable(url: String): Boolean {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return false
        val lower = url.lowercase()
        return !lower.contains("localhost") && !lower.contains("127.0.0.1")
    }

    private fun attr(line: String, key: String): String? {
        val i = line.indexOf("$key=\"")
        if (i < 0) return null
        val start = i + key.length + 2
        val end = line.indexOf('"', start)
        return if (end > start) line.substring(start, end).trim().ifEmpty { null } else null
    }
}
