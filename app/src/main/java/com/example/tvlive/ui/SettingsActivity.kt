package com.example.tvlive.ui

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.tvlive.R
import com.example.tvlive.data.SourceRepository

class SettingsActivity : AppCompatActivity() {

    private lateinit var repo: SourceRepository
    private lateinit var input: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        repo = SourceRepository(this)

        input = findViewById(R.id.urlInput)
        status = findViewById(R.id.statusText)
        val saved = repo.getSourceUrl()
        input.setText(if (saved == SourceRepository.CUSTOM_NONE) "" else saved)
        refreshStatus()

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val url = input.text.toString().trim()
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                repo.setSourceUrl(url)
                Toast.makeText(this, "已保存，返回后自动重载", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, "请输入以 http:// 或 https:// 开头的 m3u 地址", Toast.LENGTH_LONG).show()
            }
        }

        findViewById<Button>(R.id.btnAuto).setOnClickListener {
            repo.clearCustomSource()
            input.setText("")
            refreshStatus()
            Toast.makeText(this, "已恢复多源自动模式，返回后重载", Toast.LENGTH_SHORT).show()
        }

        val presets = mapOf(
            R.id.btnQingy to SourceRepository.DEFAULT_SOURCES[0].url,
            R.id.btnDaily to SourceRepository.DEFAULT_SOURCES[1].url,
            R.id.btnJsDelivr to SourceRepository.DEFAULT_SOURCES[2].url,
            R.id.btnIptv to SourceRepository.DEFAULT_SOURCES[3].url,
            R.id.btnFan to "https://live.fanmingming.com/tv.m3u"
        )
        presets.forEach { (id, url) ->
            findViewById<Button>(id).setOnClickListener { input.setText(url) }
        }
    }

    private fun refreshStatus() {
        val custom = repo.getSourceUrl() != SourceRepository.CUSTOM_NONE
        status.text = "当前模式：" + if (custom) {
            "自定义单源（${repo.getSourceUrl()}）"
        } else {
            "多源自动轮换（推荐）\n依次尝试：晴熊实测源 → DailyIPTV → jsDelivr镜像 → IPTV-org CN\n全部失败时使用应用内实测兜底频道"
        }
    }
}
