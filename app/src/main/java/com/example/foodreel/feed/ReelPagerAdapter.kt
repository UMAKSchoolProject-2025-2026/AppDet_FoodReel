package com.example.foodreel.feed

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.foodreel.reel.ReelFragment
import com.example.foodreel.reel.ReelItem

class ReelPagerAdapter(
    activity: FragmentActivity,
    private val reels: MutableList<ReelItem>
) : FragmentStateAdapter(activity) {
    // FragmentStateAdapter is ViewPager2's adapter
    // it manages creating and destroying fragments
    // as the user swipes through the feed
    // we pass MutableList so we can add more reels
    // when the pool refills without recreating the adapter

    override fun getItemCount(): Int = reels.size
    // tells ViewPager2 how many pages there are
    // called every time notifyDataSetChanged() is called

    override fun createFragment(position: Int): Fragment {
        return ReelFragment.newInstance(reels[position])
        // creates a new ReelFragment for each position
        // ViewPager2 calls this lazily — only when it needs
        // to show or preload a page, not all at once
    }

    fun addReels(newReels: List<ReelItem>) {
        val startPosition = reels.size
        reels.addAll(newReels)
        notifyItemRangeInserted(startPosition, newReels.size)
        // notifyItemRangeInserted tells ViewPager2 exactly
        // which positions were added so it only updates
        // those pages instead of redrawing everything
        // more efficient than notifyDataSetChanged()
    }
}