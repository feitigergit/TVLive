package com.example.tvlive.ui

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tvlive.data.SourceRepository
import com.example.tvlive.databinding.ActivityMainBinding
import com.example.tvlive.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var player: ExoPlayer
    private lateinit var adapter: ChannelAdapter
    private val repo = SourceRepository(this)
    private var loadedUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        player = ExoPlayer.Builder(this).build()
        binding.playerView.player = player
        binding.playerView.useController = false
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) binding.loading.visibility = View.GONE
            }

            override fun onPlayerError(error: PlaybackException) {
                binding.loading.visibility = View.GONE
                Toast.makeText(
                    this@MainActivity,
                    "播放失败，请换一个频道或直播源",
                    Toast.LENGTH_SHORT
                ).show()
            }
        })

        adapter = ChannelAdapter { playChannel(it) }
        binding.channelList.layoutManager = LinearLayoutManager(this)
        binding.channelList.adapter = adapter

        loadChannels()
    }

    private fun loadChannels() {
        val url = repo.getSourceUrl()
        loadedUrl = url
        binding.loading.visibility = View.VISIBLE
        lifecycleScope.launch {
            val channels = withContext(Dispatchers.IO) { repo.loadChannels() }
            withContext(Dispatchers.Main) {
                binding.loading.visibility = View.GONE
                if (channels.isEmpty()) {
                    binding.emptyHint.visibility = View.VISIBLE
                    Toast.makeText(
                        this@MainActivity,
                        "加载失败，请检查网络或在设置中更换源",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    binding.emptyHint.visibility = View.GONE
                    adapter.submitList(channels)
                    playChannel(channels.first())
                }
            }
        }
    }

    private fun playChannel(channel: Channel) {
        adapter.setSelected(channel)
        binding.loading.visibility = View.VISIBLE
        player.setMediaItem(MediaItem.fromUri(channel.url))
        player.prepare()
        player.playWhenReady = true
    }

    override fun onResume() {
        super.onResume()
        if (loadedUrl != null && loadedUrl != repo.getSourceUrl()) loadChannels()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(Intent(this, SettingsActivity::class.java))
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        super.onDestroy()
        player.release()
    }
}
