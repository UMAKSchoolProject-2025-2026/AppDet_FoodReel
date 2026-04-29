package com.example.foodreel.reel

import kotlinx.serialization.Serializable

@Serializable
data class ReelItem(
    val videoId: String,
    // unique ID of the video, matches the id column in videos table
    // used by VideoPool to track which videos are already loaded
    // and by InteractionHandler to write watch_history rows

    val videoUrl: String,
    // the public Supabase storage URL of the video file
    // ExoPlayer uses this to stream the video directly
    // without downloading the whole file first

    val caption: String,
    // the dish name used as the caption on the reel
    // displayed as overlay text on the video

    val category: String,
    // food category — displayed as a small label on the reel

    val dishName: String,
    // same as caption for now but kept separate because
    // later the caption and dish name might differ

    val price: String,
    // stored as a plain number string e.g. "150"
    // we format it with the peso sign in the UI layer
    // keeping it raw here means we can do math with it later

    val description: String,
    // dish description shown when the user expands the reel info

    val tags: List<String>,
    // list of tag names e.g. ["Chicken", "Spicy"]
    // fetched by joining video_tags and tags tables
    // displayed as small chips on the reel

    val videoDuration: Int,
    // duration in seconds
    // used by InteractionHandler to calculate watch_percentage
    // 0 for now until we calculate it from the actual video

    val avgWatchPercentage: Double
    // running average of how long people watch this video
    // your partner's algorithm uses this to rank videos
    // starts at 0.0 when first uploaded
)