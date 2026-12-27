package com.example.tvlive.model

/**
 * 一级菜单：按清晰度划分的播放源大类。
 * 二级菜单：各大类下的具体频道/播放源。
 */
data class QualityCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val channels: List<Channel>
)

object QualityClassifier {

    const val ID_8K = "8K"
    const val ID_4K = "4K"
    const val ID_1K = "1K"
    const val ID_720P = "720P"
    const val ID_SD = "SD"
    const val ID_ALL = "ALL"

    private val DEFINITIONS = listOf(
        ID_8K to ("8K 超高清" to "7680P / 超高清"),
        ID_4K to ("4K 超高清" to "2160P / UHD / 超高清"),
        ID_1K to ("1K 全高清" to "1080P / 1080I / 全高清 · 未标注默认归入"),
        ID_720P to ("720P 高清" to "720P / 高清"),
        ID_SD to ("标清 / 其他" to "480P / 576P / SD"),
        ID_ALL to ("全部频道" to "当前直播源的所有频道")
    )

    private val RE_8K = Regex("(?i)(?<![0-9])8\\s*k(?![0-9])|7680|4320|8k超高清")
    private val RE_4K = Regex("(?i)(?<![0-9])4\\s*k(?![0-9])|2160|uhd|超高清")
    private val RE_1K = Regex("(?i)1080|(?<![0-9])1\\s*k(?![0-9])|全高清|蓝光|fhd|(?<![a-z])hd(?![a-z0-9])")
    private val RE_720 = Regex("(?i)720|高清|(?<![a-z0-9])hd(?![a-z0-9])")
    private val RE_SD = Regex("(?i)480|576|标清|普清|(?<![a-z0-9])sd(?![a-z0-9])")

    fun classify(channels: List<Channel>): List<QualityCategory> {
        val buckets = DEFINITIONS.associate { it.first to mutableListOf<Channel>() }
        for (channel in channels) {
            val tier = detectTier(channel)
            buckets[tier]?.add(channel)
            buckets[ID_ALL]?.add(channel)
        }
        return DEFINITIONS.map { (id, label) ->
            QualityCategory(id, label.first, label.second, buckets.getValue(id).toList())
        }
    }

    private fun detectTier(channel: Channel): String {
        val text = buildString {
            append(channel.name).append(' ')
            append(channel.group.orEmpty()).append(' ')
            append(channel.url)
        }
        return when {
            RE_8K.containsMatchIn(text) -> ID_8K
            RE_4K.containsMatchIn(text) -> ID_4K
            RE_1K.containsMatchIn(text) -> ID_1K
            RE_720.containsMatchIn(text) -> ID_720P
            RE_SD.containsMatchIn(text) -> ID_SD
            else -> ID_1K // 未标注清晰度的电视流默认归入 1K 全高清，避免频道"消失"
        }
    }
}
