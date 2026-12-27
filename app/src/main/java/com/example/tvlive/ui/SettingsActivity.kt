package com.example.tvlive.ui

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.tvlive.R
import com.example.tvlive.data.SourceRepository

class SettingsActivity : AppCompatActivity() {

    private lateinit var repo: SourceRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        repo = SourceRepository(this)

        val input = findViewById<EditText>(R.id.urlInput)
        input.setText(repo.getSourceUrl())

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val url = input.text.toString().trim()
            if (url.isNotEmpty()) {
                repo.setSourceUrl(url)
                Toast.makeText(this, "已保存，返回后自动重载", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, "地址不能为空", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnFan).setOnClickListener {
            input.setText("https://live.fanmingming.com/tv.m3u")
        }

        findViewById<Button>(R.id.btnIptv).setOnClickListener {
            input.setText("https://iptv-org.github.io/iptv/cn.m3u")
        }
    }
}
