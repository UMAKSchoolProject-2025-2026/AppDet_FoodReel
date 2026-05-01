package com.example.foodreel.feed

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.example.foodreel.R
import com.example.foodreel.auth.AuthRepository
import com.example.foodreel.auth.LoginActivity
import com.example.foodreel.data.ReelRepository
import com.example.foodreel.reel.ReelFragment
import com.example.foodreel.reel.ReelItem
import com.example.foodreel.upload.UploadBottomSheet
import com.google.android.material.bottomnavigation.BottomNavigationView

class FeedActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var adapter: ReelPagerAdapter

    // pool of 3 players — previous, current, next
    // same concept as your prototype
    private val playerPool = mutableListOf<ExoPlayer>()
    private val playerCache = mutableMapOf<Int, ExoPlayer>()
    // playerCache maps position → assigned player
    // e.g. { 0: playerA, 1: playerB, 2: playerC }
    // when user swipes to position 2, position 0's player
    // gets released back to the pool and reassigned to position 3

    private val reelList = mutableListOf<ReelItem>()
    private var savedPosition = 0

    private val POOL_SIZE = 3
    // 3 covers previous + current + next
    // same as your prototype

    private val playerListeners = mutableMapOf<Int, Player.Listener>()

    private val videoPool by lazy { VideoPool(ReelRepository()) }
    private val authRepository by lazy { AuthRepository() }

    private val uploadCompleteReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
            // called when UploadBottomSheet reports a successful upload
            // reload the feed from scratch so the new video appears
            refreshFeed()
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_feed)

        initializePlayerPool()
        setupViewPager()
        setupBottomNav()
        loadInitialReels()
    }

    private fun initializePlayerPool() {
        if (playerPool.isNotEmpty()) return
        // guard against double initialization

        repeat(POOL_SIZE) {
            val player = ExoPlayer.Builder(this).build()
            player.repeatMode = Player.REPEAT_MODE_ONE
            // each player loops its assigned video
            playerPool.add(player)
        }
        Log.d("FeedActivity", "Player pool initialized with $POOL_SIZE players")
    }

    private fun setupViewPager() {
        viewPager = findViewById(R.id.viewPager)
        adapter = ReelPagerAdapter(this, reelList)
        viewPager.adapter = adapter
        viewPager.offscreenPageLimit = 1
        // keep neighbours alive in memory

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                savedPosition = position
                updatePlayerAssignment(position)
                // reassign players whenever page changes
            }
        })
    }

    private fun setupBottomNav() {
        bottomNav = findViewById(R.id.bottomNav)
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    viewPager.currentItem = 0
                    true
                }
                R.id.nav_upload -> {
                    val sheet = UploadBottomSheet.newInstance()
                    sheet.show(supportFragmentManager, "UploadBottomSheet")
                    true
                }
                R.id.nav_profile -> {
                    showProfileMenu()
                    true
                }
                else -> false
            }
        }
    }

    private fun loadInitialReels() {
        videoPool.prefetch {
            if (videoPool.size() == 0) {
                Toast.makeText(this, "No videos found", Toast.LENGTH_SHORT).show()
                return@prefetch
            }

            val initialReels = mutableListOf<ReelItem>()
            repeat(videoPool.size()) {
                videoPool.next()?.let { initialReels.add(it) }
            }

            reelList.addAll(initialReels)
            adapter.notifyDataSetChanged()

            viewPager.post {
                viewPager.setCurrentItem(savedPosition, false)
                updatePlayerAssignment(savedPosition)
                // post() ensures ViewPager2 has finished
                // laying out before we try to assign players
            }
        }
    }

    private fun updatePlayerAssignment(currentPosition: Int) {
        if (reelList.isEmpty()) return

        // build the window of positions we want players for
        val wanted = mutableSetOf<Int>()
        wanted.add(currentPosition)
        if (currentPosition > 0) wanted.add(currentPosition - 1)
        if (currentPosition < reelList.size - 1) wanted.add(currentPosition + 1)
        // same window logic as your prototype

        // release players outside the window back to pool
        val toRemove = playerCache.keys.filter { it !in wanted }
        toRemove.forEach { pos ->
            val player = playerCache[pos]
            val playerView = getPlayerViewAt(pos)
            playerView?.player = null
            player?.stop()
            player?.clearMediaItems()
            playerListeners[pos]?.let { player?.removeListener(it) }
            playerListeners.remove(pos)
            playerCache.remove(pos)
            Log.d("FeedActivity", "Released player at position $pos")
        }

        // assign pooled players to positions in the window
        wanted.forEach { pos ->
            if (!playerCache.containsKey(pos)) {
                val available = findAvailablePlayer() ?: return@forEach
                val url = reelList.getOrNull(pos)?.videoUrl ?: return@forEach
                available.setMediaItem(MediaItem.fromUri(url))
                available.prepare()
                available.volume = 0f
                available.playWhenReady = false
                // preload silently — don't play yet
                playerCache[pos] = available
                Log.d("FeedActivity", "Assigned player to position $pos")
            }
        }

        // attach players to their fragment views
        wanted.forEach { pos ->
            val player = playerCache[pos] ?: return@forEach
            val playerView = getPlayerViewAt(pos) ?: return@forEach

            playerView.player = player

            if (pos == currentPosition) {
                player.volume = 1f
                player.playWhenReady = true
                player.play()

            } else {
                player.volume = 0f
                player.playWhenReady = false
            }
        }

        // refill pool if running low
        if (reelList.size - currentPosition <= 3) {
            loadMoreReels()
        }
    }

    private fun findAvailablePlayer(): ExoPlayer? {
        // find a player not currently in use by the cache
        return playerPool.firstOrNull { !playerCache.containsValue(it) }
    }

    private fun getPlayerViewAt(position: Int): PlayerView? {
        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
            ?: return null
        val viewHolder = recyclerView.findViewHolderForAdapterPosition(position)
            ?: return null
        // try to get it from the fragment directly first
        val fragment = supportFragmentManager
            .findFragmentByTag("f$position") as? ReelFragment
        return fragment?.getPlayerView()
            ?: viewHolder.itemView.findViewById(R.id.playerView)
        // fallback to findViewById if fragment isn't available yet
    }

    private fun loadMoreReels() {
        videoPool.next()?.let { reel ->
            reelList.add(reel)
            adapter.notifyItemInserted(reelList.size - 1)
        }
    }

    private fun showProfileMenu() {
        val anchor = bottomNav.findViewById<View>(R.id.nav_profile)
        val popup = PopupMenu(this, anchor)
        popup.menu.add("Sign Out")
        popup.setOnMenuItemClickListener { menuItem ->
            if (menuItem.title == "Sign Out") {
                handleSignOut()
                true
            } else false
        }
        popup.show()
    }

    private fun handleSignOut() {
        authRepository.signOut { success ->
            if (success) {
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            } else {
                Toast.makeText(this, "Sign out failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun refreshFeed() {
        // stop all players and clear everything
        playerPool.forEach { it.stop(); it.clearMediaItems() }
        playerCache.clear()
        playerListeners.clear()

        // clear the reel list and reset the adapter
        reelList.clear()
        adapter.notifyDataSetChanged()

        // reload from scratch
        loadInitialReels()
        Log.d("FeedActivity", "Feed refreshed after upload")
    }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    override fun onStart() {
        super.onStart()
        if (reelList.isNotEmpty()) {
            updatePlayerAssignment(savedPosition)
        }
    }

    override fun onResume() {
        super.onResume()
        androidx.localbroadcastmanager.content.LocalBroadcastManager
            .getInstance(this)
            .registerReceiver(
                uploadCompleteReceiver,
                android.content.IntentFilter("UPLOAD_COMPLETE")
            )
        if (reelList.isNotEmpty()) {
            updatePlayerAssignment(viewPager.currentItem)
        }
    }

    override fun onPause() {
        super.onPause()
        androidx.localbroadcastmanager.content.LocalBroadcastManager
            .getInstance(this)
            .unregisterReceiver(uploadCompleteReceiver)
        playerPool.forEach { it.pause() }
    }

    override fun onStop() {
        super.onStop()
        playerPool.forEach { it.stop(); it.clearMediaItems() }
        playerCache.clear()
    }

    override fun onDestroy() {
        super.onDestroy()
        playerPool.forEach { it.release() }
        playerPool.clear()
        playerCache.clear()
    }
}