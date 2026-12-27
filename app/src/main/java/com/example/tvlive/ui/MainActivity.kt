package com.example.tvlive.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnLayout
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
import com.example.tvlive.model.QualityCategory
import com.example.tvlive.model.QualityClassifier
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
    private lateinit var categoryAdapter: CategoryAdapter
    private val repo by lazy { SourceRepository(this) }
    private var loadedKey: String? = null
    private var channels: List<Channel> = emptyList()
    private var categories: List<QualityCategory> = emptyList()
    private var currentIndex = -1
    private var currentCategoryId: String? = null
    private var menuLevel = 1 // 1=清晰度分类, 2=分类内播放源
    private var menuVisible = true
    private val failedUrls = HashSet<String>()
    private var skipCount = 0
    private var watchdog: Job? = null
    private var loadJob: Job? = null
    private var autoHideJob: Job? = null
    private var hintJob: Job? = null
    private var lastBackAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        try {
            binding.root.doOnLayout {
                val px = (binding.root.width * 0.30f).toInt()
                val lp = binding.menuPanel.layoutParams
                lp.width = px.coerceIn(dp(260), dp(620))
                binding.menuPanel.layoutParams = lp
            }

            initPlayer()

            categoryAdapter = CategoryAdapter { category -> showLevel2(category) }
            binding.categoryList.layoutManager = LinearLayoutManager(this)
            binding.categoryList.adapter = categoryAdapter

            adapter = ChannelAdapter { channel ->
                skipCount = 0
                val idx = channels.indexOfFirst { it.url == channel.url }
                if (idx >= 0) playAtIndex(idx)
            }
            binding.channelList.layoutManager = LinearLayoutManager(this)
            binding.channelList.adapter = adapter

            setupFocusButtons()
            binding.btnMenu.setOnClickListener { toggleMenu() }
            binding.btnFullscreen.setOnClickListener { enterFullscreen(showHint = true) }
            binding.btnSettings.setOnClickListener { openSettings() }
            binding.btnBackToCategories.setOnClickListener { showLevel1() }
            binding.playerView.setOnClickListener { toggleMenu() }

            loadChannels()
            showCrashLogIfAny()
        } catch (e: Throwable) {
            showFatalError(e)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun setupFocusButtons() {
        listOf(binding.btnMenu, binding.btnFullscreen, binding.btnSettings, binding.btnBackToCategories)
            .forEach { btn ->
                btn.setOnFocusChangeListener { _, focused ->
                    val s = if (focused) 1.08f else 1.0f
                    btn.scaleX = s
                    btn.scaleY = s
                }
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
                        // 播放成功后自动收起侧栏，进入全屏视频
                        scheduleAutoHide(2500)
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

    private fun scheduleAutoHide(delayMs: Long) {
        autoHideJob?.cancel()
        autoHideJob = lifecycleScope.launch {
            delay(delayMs)
            if (player?.isPlaying == true && menuVisible) {
                enterFullscreen(showHint = true)
            }
        }
    }

    /** 二级菜单：显示清晰度一级分类 */
    private fun showLevel1() {
        menuLevel = 1
        binding.categoryList.visibility = View.VISIBLE
        binding.channelContainer.visibility = View.GONE
        binding.btnBackToCategories.visibility = View.GONE
        binding.menuTitle.text = "清晰度分类"
        categoryAdapter.setSelected(currentCategoryId)
        focusList(binding.categoryList)
        scheduleAutoHide(9000)
    }

    /** 二级菜单：显示某清晰度下的播放源 */
    private fun showLevel2(category: QualityCategory) {
        if (category.channels.isEmpty()) {
            showHint("「${category.title}」当前没有频道\n请选其他清晰度分类或点「换源」")
            return
        }
        menuLevel = 2
        currentCategoryId = category.id
        binding.categoryList.visibility = View.GONE
        binding.channelContainer.visibility = View.VISIBLE
        binding.btnBackToCategories.visibility = View.VISIBLE
        binding.menuTitle.text = category.title
        binding.channelHeaderText.text = "二级菜单 · ${category.title}（${category.channels.size} 个）"
        adapter.submitList(category.channels)
        adapter.setSelected(channels.getOrNull(currentIndex) ?: category.channels.first())
        focusList(binding.channelList)
        scheduleAutoHide(9000)
    }

    private fun focusList(rv: androidx.recyclerview.widget.RecyclerView) {
        rv.post {
            rv.requestFocus()
            if (rv.childCount > 0) rv.getChildAt(0).requestFocus()
        }
    }

    /** 手动/返回呼出菜单 */
    private fun showMenu() {
        menuVisible = true
        autoHideJob?.cancel()
        binding.menuPanel.visibility = View.VISIBLE
        binding.topBar.visibility = View.VISIBLE
        binding.fullscreenHint.visibility = View.GONE
        hintJob?.cancel()
        setSystemBarsVisible(true)
        binding.btnMenu.text = "隐藏频道"
        if (menuLevel == 2) {
            focusList(binding.channelList)
        } else {
            focusList(binding.categoryList)
        }
        scheduleAutoHide(9000)
    }

    /** 收起侧栏并进入真正全屏播放 */
    private fun enterFullscreen(showHint: Boolean) {
        menuVisible = false
        autoHideJob?.cancel()
        binding.menuPanel.visibility = View.GONE
        binding.topBar.visibility = View.GONE
        binding.btnMenu.text = "频道"
        setSystemBarsVisible(false)
        binding.playerView.requestFocus()
        hintJob?.cancel()
        if (showHint) {
            binding.fullscreenHint.visibility = View.VISIBLE
            hintJob = lifecycleScope.launch {
                delay(2800)
                binding.fullscreenHint.visibility = View.GONE
            }
        } else {
            binding.fullscreenHint.visibility = View.GONE
        }
    }

    private fun toggleMenu() {
        if (menuVisible) enterFullscreen(showHint = false) else showMenu()
    }

    private fun setSystemBarsVisible(visible: Boolean) {
        try {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (visible) controller.show(WindowInsetsCompat.Type.systemBars())
            else controller.hide(WindowInsetsCompat.Type.systemBars())
            WindowCompat.setDecorFitsSystemWindows(window, false)
        } catch (_: Exception) {
            // 某些电视系统不支持时忽略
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
            categories = QualityClassifier.classify(channels)
            failedUrls.clear()
            skipCount = 0
            categoryAdapter.submitList(categories)
            binding.sourceText.text = result.sourceLabel
            binding.loading.visibility = View.GONE
            if (channels.isEmpty()) {
                showHint("没有加载到频道，请检查网络或点「换源」\n${result.errorMessage.orEmpty()}")
            } else {
                currentCategoryId = QualityClassifier.ID_ALL
                showLevel1()
                showMenu()
                if (result.usedFallback || result.errorMessage != null) {
                    showHint("在线源不可用，已切换内置频道（${result.sourceLabel}）")
                }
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
            val p = player ?: initPlayer().let { player }
            p?.let {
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

    /** 优先在当前清晰度分类内顺延，用完再跨分类尝试 */
    private fun findNextPlayable(): Int {
        val catUrls = categories.firstOrNull { it.id == currentCategoryId }
            ?.channels?.map { it.url }?.toHashSet() ?: emptySet()
        val ordered = (channels.indices).sortedWith(
            compareBy<Int> {
                val url = channels[it].url
                if (url in catUrls) 0 else 1
            }.thenBy {
                val rel = it - currentIndex - 1
                if (rel >= 0) rel else channels.size + rel
            }
        )
        return ordered.firstOrNull { channels[it].url !in failedUrls } ?: -1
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
        when (keyCode) {
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS,
            KeyEvent.KEYCODE_WINDOW, KeyEvent.KEYCODE_INFO -> {
                toggleMenu()
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                if (!menuVisible) {
                    showMenu()
                    return true
                }
                if (menuLevel == 2) {
                    showLevel1()
                    return true
                }
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackAt < 2200) {
                    finish()
                } else {
                    lastBackAt = now
                    enterFullscreen(showHint = true)
                    Toast.makeText(this, "全屏播放中 · 再按一次返回键退出", Toast.LENGTH_SHORT).show()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (!menuVisible) {
                    showMenu()
                    return true
                }
            }
        }
        if (menuVisible && keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) {
            scheduleAutoHide(9000)
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        watchdog?.cancel()
        loadJob?.cancel()
        autoHideJob?.cancel()
        hintJob?.cancel()
        player?.release()
        player = null
        super.onDestroy()
    }
}
