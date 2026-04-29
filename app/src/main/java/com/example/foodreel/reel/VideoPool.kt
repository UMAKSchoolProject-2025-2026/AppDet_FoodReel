package com.example.foodreel.feed

import android.util.Log
import com.example.foodreel.data.ReelRepository
import com.example.foodreel.reel.ReelItem

class VideoPool(private val repository: ReelRepository) {
    // VideoPool sits between ReelRepository and the UI
    // it keeps a queue of preloaded ReelItems so when the
    // user swipes to the next reel it's already in memory
    // instead of waiting for a network fetch

    private val pool = ArrayDeque<ReelItem>()
    // ArrayDeque is a double-ended queue
    // we add to the back and remove from the front
    // so videos are served in the order they were fetched

    private var isFetching = false
    // flag to prevent multiple simultaneous fetches
    // if the pool is low and we're already fetching,
    // don't start another fetch on top of it

    companion object {
        private const val POOL_SIZE = 10
        // how many videos to fetch per batch
        private const val REFILL_THRESHOLD = 3
        // when the pool drops to this many videos left
        // we trigger a background refill so the user
        // never sees a loading state between reels
    }

    fun prefetch(onReady: () -> Unit) {
        // called once when FeedActivity starts
        // fills the pool with the first batch so
        // the feed has something to show immediately
        fetchMore(onReady)
    }

    fun next(): ReelItem? {
        val item = pool.removeFirstOrNull()
        // removeFirstOrNull() takes the next video from the front
        // of the queue, or returns null if the pool is empty

        Log.d("VideoPool", "Pool size after next(): ${pool.size}")

        if (pool.size <= REFILL_THRESHOLD) {
            fetchMore(null)
            // silently refill in the background when running low
            // null callback means we don't need to notify anyone
            // the new items just get added to the back of the queue
        }

        return item
    }

    fun peek(index: Int): ReelItem? {
        // returns the item at position without removing it
        // used by the ViewPager adapter to look ahead
        // and preload the next video's ExoPlayer instance
        return pool.getOrNull(index)
    }

    fun size(): Int = pool.size
    // lets FeedActivity check if there's anything
    // in the pool before trying to show the feed

    private fun fetchMore(onComplete: (() -> Unit)?) {
        if (isFetching) return
        // already fetching, don't start another request

        isFetching = true
        Log.d("VideoPool", "Fetching more videos...")

        repository.fetchBatch(POOL_SIZE) { items, error ->
            isFetching = false

            if (error != null) {
                Log.e("VideoPool", "Fetch failed: $error")
                onComplete?.invoke()
                return@fetchBatch
            }

            items.forEach { pool.addLast(it) }
            // addLast() appends each new video to the back
            // of the queue so existing videos play first

            Log.d("VideoPool", "Pool refilled, size: ${pool.size}")
            onComplete?.invoke()
            // notify caller that the pool is ready
            // used by prefetch() to tell FeedActivity
            // it can now show the feed
        }
    }
}