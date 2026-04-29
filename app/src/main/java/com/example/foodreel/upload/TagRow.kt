package com.example.foodreel.upload

import kotlinx.serialization.Serializable

@Serializable
data class TagRow(
    val id: Int,
    val name: String
)