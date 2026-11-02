package com.example.tvlive.data

import com.example.tvlive.model.Channel

/**
 * 极简 m3u / m3u8 解析器，支持 #EXTINF 的 tvg-name / tvg-logo / group-title 属性。
 */
object M3UParser {

    fun parse(text: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        var pendingName: String? = null
        var pendingLogo: String? = null
        var pendingGroup: String? = null

        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF")) {
                pendingName = line.substringAfterLast(",").trim().ifEmpty { null }
                pendingLogo = attr(line, "tvg-logo")
                pendingGroup = attr(line, "group-title")
            } else if (line.startsWith("#")) {
                // 其它指令（#EXTM3U / #EXT-X-...）忽略
            } else {
                // 资源地址行
                if (pendingName != null) {
                    channels.add(Channel(pendingName, line, pendingLogo, pendingGroup))
                }
                pendingName = null
                pendingLogo = null
                pendingGroup = null
            }
        }
        return channels
    }

    private fun attr(line: String, key: String): String? {
        val i = line.indexOf("$key=\"")
        if (i < 0) return null
        val start = i + key.length + 2
        val end = line.indexOf("\"", start)
        return if (end > start) line.substring(start, end) else null
    }
}
