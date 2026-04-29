package com.example.foodreel.upload

import kotlinx.serialization.Serializable

@Serializable
data class VideoInsert(
    val id: String,
    val user_id: String,
    val video_url: String,
    val caption: String,
    val category: String,
    val avg_watch_percentage: Double,
    val video_duration: Int
)