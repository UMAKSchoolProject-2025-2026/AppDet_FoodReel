package com.example.foodreel.upload

import kotlinx.serialization.Serializable

@Serializable
data class VideoTagInsert(
    val video_id: String,
    val tag_id: Int
)