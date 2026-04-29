package com.example.foodreel.upload

import kotlinx.serialization.Serializable

@Serializable
data class VideoDishDetailInsert(
    val video_id: String,
    val dish_name: String,
    val price: String,
    val description: String
)