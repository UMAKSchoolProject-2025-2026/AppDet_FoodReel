package com.example.foodreel.upload

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.foodreel.App
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import java.util.UUID

class ConversionWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "ConversionWorker"
        private const val CHANNEL_ID = "upload_channel"
        private const val NOTIFY_ID_PROGRESS = 1
        private const val NOTIFY_ID_DONE = 2
    }

    override suspend fun doWork(): Result {
        val videoUriString = inputData.getString("video_uri")
            ?: return Result.failure()
        val dishName = inputData.getString("dish_name") ?: ""
        val price = inputData.getString("price") ?: ""
        val description = inputData.getString("description") ?: ""
        val tagIds = inputData.getIntArray("tag_ids")?.toList() ?: emptyList()
        val userId = inputData.getString("user_id")
            ?: return Result.failure()

        val videoUri = Uri.parse(videoUriString)
        showProgressNotification()

        return try {
            // read video bytes directly — no conversion
            // player uses fit mode so all orientations display correctly
            val videoBytes = context.contentResolver
                .openInputStream(videoUri)
                ?.use { it.readBytes() }
                ?: return Result.failure()

            Log.d(TAG, "Uploading video in background...")
            val fileName = "videos/$userId/${UUID.randomUUID()}.mp4"
            App.supabase.storage["videos"].upload(
                path = fileName,
                data = videoBytes
            )

            val videoUrl = App.supabase.storage["videos"].publicUrl(fileName)
            val videoId = UUID.randomUUID().toString()

            App.supabase.postgrest["videos"].insert(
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

            App.supabase.postgrest["video_dish_details"].insert(
                VideoDishDetailInsert(
                    video_id = videoId,
                    dish_name = dishName,
                    price = price,
                    description = description
                )
            )

            if (tagIds.isNotEmpty()) {
                val tagRows = tagIds.map { tagId ->
                    VideoTagInsert(video_id = videoId, tag_id = tagId)
                }
                App.supabase.postgrest["video_tags"].insert(tagRows)
            }

            Log.d(TAG, "Background upload complete: $videoId")
            showDoneNotification(success = true)

            // notify feed to refresh via broadcast
            val intent = android.content.Intent("UPLOAD_COMPLETE")
            androidx.localbroadcastmanager.content.LocalBroadcastManager
                .getInstance(context)
                .sendBroadcast(intent)


            Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Background upload failed: ${e.message}")
            showDoneNotification(success = false)
            Result.failure()
        }
    }

    private fun showProgressNotification() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Video Upload",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("Uploading video")
            .setContentText("Your video is being uploaded in the background...")
            .setSmallIcon(android.R.drawable.ic_menu_upload)
            .setProgress(0, 0, true)
            .setOngoing(true)
            .build()

        manager.notify(NOTIFY_ID_PROGRESS, notification)
    }

    private fun showDoneNotification(success: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager

        manager.cancel(NOTIFY_ID_PROGRESS)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(if (success) "Video posted!" else "Upload failed")
            .setContentText(
                if (success) "Your video is now live on the feed"
                else "Something went wrong, please try again"
            )
            .setSmallIcon(
                if (success) android.R.drawable.ic_menu_upload
                else android.R.drawable.ic_dialog_alert
            )
            .setAutoCancel(true)
            .build()

        manager.notify(NOTIFY_ID_DONE, notification)
    }
}