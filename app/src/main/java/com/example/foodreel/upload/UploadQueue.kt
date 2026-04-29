package com.example.foodreel.upload

import android.content.Context
import android.net.Uri
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf

object UploadQueue {
    // singleton — any class calls UploadQueue.enqueue()
    // to submit a landscape video for background processing

    fun enqueue(
        context: Context,
        videoUri: Uri,
        dishName: String,
        price: String,
        description: String,
        tagIds: List<Int>,
        userId: String
    ) {
        val inputData = workDataOf(
            // WorkManager passes data to the worker as key-value pairs
            // everything must be a primitive type — no objects
            "video_uri" to videoUri.toString(),
            // Uri isn't a primitive so we convert to String
            // the worker converts it back with Uri.parse()
            "dish_name" to dishName,
            "price" to price,
            "description" to description,
            "tag_ids" to tagIds.toIntArray(),
            // IntArray is supported by WorkManager data
            "user_id" to userId
        )

        val request = OneTimeWorkRequestBuilder<ConversionWorker>()
            .setInputData(inputData)
            .build()
        // OneTimeWorkRequest means run this job once
        // WorkManager handles scheduling, retries, and
        // surviving app restarts automatically

        WorkManager.getInstance(context).enqueue(request)
        // enqueue submits the job to WorkManager's queue
        // it runs as soon as a worker thread is available
        // even if the user closes the app
    }
}