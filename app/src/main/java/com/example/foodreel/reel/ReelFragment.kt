package com.example.foodreel.reel

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide
import com.example.foodreel.R
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

class ReelFragment : Fragment() {
    // fragment is now just a display container
    // FeedActivity owns and manages all players
    // this fragment just shows the UI and thumbnail

    private lateinit var playerView: PlayerView
    private lateinit var tvCaption: TextView
    private lateinit var tvPrice: TextView
    private lateinit var chipGroupReel: ChipGroup
    private lateinit var ibLike: ImageButton

    private var reelItem: ReelItem? = null
    private var isLiked = false

    companion object {
        fun newInstance(reelItem: ReelItem): ReelFragment {
            val fragment = ReelFragment()
            fragment.reelItem = reelItem
            return fragment
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_reel, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        playerView = view.findViewById(R.id.playerView)
        tvCaption = view.findViewById(R.id.tvCaption)
        tvPrice = view.findViewById(R.id.tvPrice)
        chipGroupReel = view.findViewById(R.id.chipGroupReel)
        ibLike = view.findViewById(R.id.ibLike)

        bindData()

        ibLike.setOnClickListener { toggleLike() }
    }

    private fun bindData() {
        val reel = reelItem ?: return

        tvCaption.text = reel.dishName
        tvPrice.text = "₱${reel.price}"

        // build tag chips
        chipGroupReel.removeAllViews()
        reel.tags.forEach { tagName ->
            val chip = Chip(requireContext())
            chip.text = tagName
            chip.isCheckable = false
            chip.setTextColor(resources.getColor(android.R.color.white, null))
            chipGroupReel.addView(chip)
        }
    }

    fun getPlayerView(): PlayerView = playerView
    // FeedActivity calls this to get the PlayerView
    // so it can attach the correct player to it
    // this replaces the old attachPlayer/detachPlayer pattern

    fun getReelItem(): ReelItem? = reelItem

    private fun toggleLike() {
        isLiked = !isLiked
        ibLike.setImageResource(
            if (isLiked) android.R.drawable.btn_star_big_on
            else android.R.drawable.btn_star_big_off
        )
    }
}