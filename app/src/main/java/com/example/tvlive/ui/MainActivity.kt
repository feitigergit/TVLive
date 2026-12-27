package com.example.tvlive.ui

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tvlive.data.SourceRepository
import com.example.tvlive.databinding.ActivityMainBinding
import com.example.tvlive.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var player: ExoPlayer? = null
    private lateinit var adapter: ChannelAdapter
    private val repo by lazy { SourceRepository(this) }
    private var loadedKey: String? = null
    private var channels: List<Channel> = emptyList()
    private var currentIndex = -1
    private val failedUrls = HashSet<String>()
    private var skipCount = 0
    private var watchdog: Job? = null
    private var loadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        try {
            initPlayer()
            adapter = ChannelAdapter { channel ->
                skipCount = 0
                val idx = channels.indexOfFirst { it.url == channel.url }
                if (idx >= 0) playAtIndex(idx)
            }
            binding.channelList.layoutManager = LinearLayoutManager(this)
            binding.channelList.adapter = adapter

            binding.btnSettings.setOnClickListener { openSettings() }
            binding.btnSettings.setOnFocusChangeListener { _, focused ->
                val s = if (focused) 1.08f else 1.0f
                binding.btnSettings.scaleX = s
                binding.btnSettings.scaleY = s
            }

            loadChannels()
            showCrashLogIfAny()
        } catch (e: Throwable) {
            showFatalError(e)
        }
    }

    private fun initPlayer() {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(SourceRepository.UA)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12000)
            .setReadTimeoutMs(15000)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory)
        val renderersFactory = DefaultRenderersFactory(this).setEnableDecoderFallback(true)
        val p = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setRenderersFactory(renderersFactory)
            .build()
        player = p
        binding.playerView.player = p
        binding.playerView.useController = false
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_READY -> {
                        watchdog?.cancel()
                        skipCount = 0
                        binding.loading.visibility = View.GONE
                        binding.statusHint.visibility = View.GONE
                    }
                    Player.STATE_BUFFERING -> startBufferingWatchdog()
                    Player.STATE_ENDED -> handlePlaybackError("直播流结束")
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                handlePlaybackError(error.message ?: "解码或网络异常")
            }
        })
    }

    private fun startBufferingWatchdog() {
        watchdog?.cancel()
        watchdog = lifecycleScope.launch {
            delay(12000)
            if (player?.playbackState == Player.STATE_BUFFERING) {
                handlePlaybackError("连接超时")
            }
        }
    }

    private fun loadChannels() {
        val key = repo.getSourceUrl()
        loadedKey = key
        binding.loading.visibility = View.VISIBLE
        binding.statusHint.visibility = View.GONE
        binding.sourceText.text = if (key == SourceRepository.CUSTOM_NONE) "正在加载直播源..." else "自定义源"
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { repo.loadChannels() }
            channels = result.channels
            failedUrls.clear()
            skipCount = 0
            adapter.submitList(channels)
            binding.sourceText.text = result.sourceLabel
            binding.loading.visibility = View.GONE
            if (channels.isEmpty()) {
                showHint("没有加载到频道，请检查网络或点「换源」\n${result.errorMessage.orEmpty()}")
            } else {
                if (result.usedFallback || result.errorMessage != null) {
                    showHint("在线源不可用，已切换内置频道（${result.sourceLabel}）")
                }
                binding.channelList.requestFocus()
                playAtIndex(0)
            }
        }
    }

    private fun playAtIndex(index: Int) {
        val channel = channels.getOrNull(index) ?: return
        currentIndex = index
        adapter.setSelected(channel)
        binding.channelTitle.text = channel.name
        binding.loading.visibility = View.VISIBLE
        binding.statusHint.visibility = View.GONE
        startBufferingWatchdog()
        try {
            val p = player
            if (p == null) {
                initPlayer()
            }
            player?.let {
                it.setMediaItem(MediaItem.fromUri(channel.url))
                it.prepare()
                it.playWhenReady = true
            }
        } catch (e: Exception) {
            handlePlaybackError("播放器异常：${e.message}")
        }
    }

    private fun handlePlaybackError(reason: String) {
        watchdog?.cancel()
        binding.loading.visibility = View.GONE
        val current = channels.getOrNull(currentIndex)
        if (current != null) failedUrls.add(current.url)
        val next = findNextPlayable()
        if (next >= 0 && skipCount < 12) {
            skipCount++
            showHint("当前频道不可用（${reason.take(48)}），自动尝试下一条...")
            playAtIndex(next)
        } else {
            showHint("暂无可用频道：$reason\n点「换源」或按【菜单】键更换直播源")
            Toast.makeText(this, "播放失败：$reason", Toast.LENGTH_LONG).show()
        }
    }

    private fun findNextPlayable(): Int {
        val from = if (currentIndex < 0) 0 else currentIndex + 1
        for (i in from until channels.size) {
            if (channels[i].url !in failedUrls) return i
        }
        for (i in 0 until from.coerceAtMost(channels.size)) {
            if (channels[i].url !in failedUrls) return i
        }
        return -1
    }

    private fun showHint(text: String) {
        binding.statusHint.visibility = View.VISIBLE
        binding.statusHint.text = text
    }

    private fun openSettings() {
        try {
            startActivity(Intent(this, SettingsActivity::class.java))
        } catch (e: Exception) {
            showHint("无法打开设置：${e.message}")
        }
    }

    private fun showCrashLogIfAny() {
        val file = File(filesDir, "crash.log")
        if (!file.exists()) return
        val text = try {
            val content = file.readText().take(2500)
            file.delete()
            content
        } catch (_: Exception) {
            ""
        }
        if (text.isBlank()) return
        try {
            AlertDialog.Builder(this)
                .setTitle("上次运行异常信息（截图反馈可定位问题）")
                .setMessage(text)
                .setPositiveButton("知道了", null)
                .show()
        } catch (_: Exception) {
            // 忽略对话框异常
        }
    }

    private fun showFatalError(e: Throwable) {
        val sw = StringWriter()
        e.printStackTrace(PrintWriter(sw))
        try {
            File(filesDir, "crash.log").writeText(sw.toString())
        } catch (_: Exception) {
            // 忽略
        }
        binding.loading.visibility = View.GONE
        showHint("初始化失败：${e.message}\n${sw.toString().take(600)}")
    }

    override fun onResume() {
        super.onResume()
        if (loadedKey != null && loadedKey != repo.getSourceUrl()) loadChannels()
        player?.play()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_SETTINGS) {
            openSettings()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        watchdog?.cancel()
        loadJob?.cancel()
        player?.release()
        player = null
        super.onDestroy()
    }
}
