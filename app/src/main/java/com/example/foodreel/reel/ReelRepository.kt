package com.example.foodreel.data

import android.util.Log
import com.example.foodreel.App
import com.example.foodreel.reel.ReelItem
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

class ReelRepository {

    private val supabase = App.supabase
    private val scope = CoroutineScope(Dispatchers.IO)

    @Serializable
    private data class VideoRow(
        val id: String,
        val video_url: String,
        val caption: String,
        val category: String,
        val avg_watch_percentage: Double,
        val video_duration: Int,
        val video_dish_details: List<DishRow>,
        val video_tags: List<VideoTagRow>
    )
    // this mirrors the shape of the joined query response
    // Supabase returns nested objects when you join tables
    // so dish details and tags come back as nested lists

    @Serializable
    private data class DishRow(
        val dish_name: String,
        val price: String,
        val description: String
    )

    @Serializable
    private data class VideoTagRow(
        val tags: TagNameRow
    )
    // video_tags joins to tags so each VideoTagRow
    // contains a nested TagNameRow with just the name

    @Serializable
    private data class TagNameRow(
        val name: String
    )

    fun fetchBatch(
        batchSize: Int = 10,
        onResult: (List<ReelItem>, String?) -> Unit
    ) {
        // fetches a batch of videos with all their related data
        // in a single query using Supabase's nested select syntax
        // batchSize defaults to 10 which feeds the VideoPool

        scope.launch {
            try {
                val rows = supabase.postgrest["videos"]
                    .select(
                        Columns.raw("""
                            id,
                            video_url,
                            caption,
                            category,
                            avg_watch_percentage,
                            video_duration,
                            video_dish_details (
                                dish_name,
                                price,
                                description
                            ),
                            video_tags (
                                tags (
                                    name
                                )
                            )
                        """.trimIndent())
                    ) {
                        limit(batchSize.toLong())
                        // limit() caps how many rows come back
                        // so we don't fetch the entire database
                        // at once which would be slow and wasteful
                    }
                    .decodeList<VideoRow>()

                // convert VideoRow objects into ReelItem objects
                // ReelItem is what the UI layer works with
                // VideoRow is just the raw database shape
                val reelItems = rows.map { row ->
                    val dish = row.video_dish_details.firstOrNull()
                    // firstOrNull() safely gets the first dish detail
                    // or null if none exists — handles missing data gracefully

                    val tagNames = row.video_tags.map { it.tags.name }
                    // flatten the nested tag structure into
                    // a simple list of tag name strings

                    ReelItem(
                        videoId = row.id,
                        videoUrl = row.video_url,
                        caption = row.caption,
                        category = row.category,
                        dishName = dish?.dish_name ?: "",
                        price = dish?.price ?: "",
                        description = dish?.description ?: "",
                        tags = tagNames,
                        videoDuration = row.video_duration,
                        avgWatchPercentage = row.avg_watch_percentage
                    )
                }

                Log.d("ReelRepository", "Fetched ${reelItems.size} reels")

                withContext(Dispatchers.Main) {
                    onResult(reelItems, null)
                }

            } catch (e: Exception) {
                Log.e("ReelRepository", "Failed to fetch reels: ${e.message}")
                withContext(Dispatchers.Main) {
                    onResult(emptyList(), e.message)
                }
            }
        }
    }
}