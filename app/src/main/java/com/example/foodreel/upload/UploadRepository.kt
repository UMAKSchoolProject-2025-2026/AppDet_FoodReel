package com.example.foodreel.upload

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.foodreel.App
import com.example.foodreel.auth.SessionManager
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.util.UUID
import com.example.foodreel.upload.TagRow

class UploadRepository(private val context: Context) {
    // we need Context to read the video file from the phone's storage
    // Context is Android's way of accessing device resources like files

    private val supabase = App.supabase
    private val scope = CoroutineScope(Dispatchers.IO)
    fun fetchTags(onResult: (List<TagRow>, String?) -> Unit) {
        scope.launch {
            try {
                val tags = supabase.postgrest["tags"]
                    .select()
                    .decodeList<TagRow>()

                Log.d("UploadRepository", "Fetched ${tags.size} tags")

                withContext(Dispatchers.Main) {
                    onResult(tags, null)
                }
            } catch (e: Exception) {
                Log.e("UploadRepository", "Failed to fetch tags: ${e.message}")
                Log.e("UploadRepository", "Full error: ${e.toString()}")
                // log the full exception so we can see exactly what Supabase returned
                withContext(Dispatchers.Main) {
                    onResult(emptyList(), e.message)
                }
            }
        }
    }


    fun uploadVideo(
        videoUri: Uri,
        dishName: String,
        price: String,
        description: String,
        selectedTagIds: List<Int>,
        onResult: (Boolean, String?) -> Unit
    ) {
        val userId = SessionManager.getUserId()
        // get the current user's ID so we can attach
        // this video to them in the database

        if (userId == null) {
            onResult(false, "No user logged in")
            return
        }

        scope.launch {
            try {
                // Step 1 — read the video bytes directly, no conversion needed
                // landscape videos never reach here — they go through ConversionWorker
                // UploadBottomSheet already checked orientation before calling this
                val videoBytes = context.contentResolver
                    .openInputStream(videoUri)
                    ?.use { it.readBytes() }
                    ?: throw Exception("Could not read video file")

                // Step 2 — generate a unique filename for the bucket
                val fileName = "videos/${userId}/${UUID.randomUUID()}.mp4"
                // UUID.randomUUID() generates a unique ID so two uploads
                // never overwrite each other
                // we nest it under the user's ID folder to keep things organized
                // in the bucket: videos/userId/randomId.mp4

                // Step 3 — upload the video file to Supabase storage
                supabase.storage["videos"].upload(
                    path = fileName,
                    data = videoBytes,
                )
                // "videos" is your bucket name
                // path is where inside the bucket the file goes
                // data is the raw bytes of the video file

                // Step 4 — get the public URL of the uploaded video
                val videoUrl = supabase.storage["videos"].publicUrl(fileName)
                // publicUrl() builds the full URL we can use to
                // stream the video later in the feed
                // this only works because we set the bucket to public

                // Step 5 — insert the row into the videos table
                val videoId = UUID.randomUUID().toString()

                supabase.postgrest["videos"].insert(
                    VideoInsert(
                        id = videoId,
                        user_id = userId,
                        video_url = videoUrl,
                        caption = dishName,
                        category = "food",
                        avg_watch_percentage = 0.0,
                        video_duration = 0
                    )
                )

                // Step 6 — insert the dish details
                supabase.postgrest["video_dish_details"].insert(
                    VideoDishDetailInsert(
                        video_id = videoId,
                        dish_name = dishName,
                        price = price,
                        description = description
                    )
                )

                // Step 7 — insert one row per selected tag
                if (selectedTagIds.isNotEmpty()) {
                    val tagRows = selectedTagIds.map { tagId ->
                        VideoTagInsert(
                            video_id = videoId,
                            tag_id = tagId
                        )
                    }
                    supabase.postgrest["video_tags"].insert(tagRows)
                }

                Log.d("UploadRepository", "Upload success: $videoId")

                withContext(Dispatchers.Main) {
                    onResult(true, null)
                }

            } catch (e: Exception) {
                Log.e("UploadRepository", "Upload failed: ${e.message}")
                withContext(Dispatchers.Main) {
                    onResult(false, e.message)
                }
            }
        }
    }
}