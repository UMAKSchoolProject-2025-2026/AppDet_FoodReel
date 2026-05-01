package com.example.foodreel.upload

import android.app.Activity
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.example.foodreel.R
import com.example.foodreel.auth.SessionManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

class UploadBottomSheet : BottomSheetDialogFragment() {
    // BottomSheetDialogFragment is a special Fragment that slides
    // up from the bottom of the screen like a drawer
    // it handles all the slide up/down animation automatically

    private lateinit var flVideoPreview: FrameLayout
    private lateinit var tvPickVideo: TextView
    private lateinit var ivThumbnail: ImageView
    private lateinit var etDishName: EditText
    private lateinit var etPrice: EditText
    private lateinit var etDescription: EditText
    private lateinit var chipGroupTags: ChipGroup
    private lateinit var btnPost: Button

    private var selectedVideoUri: Uri? = null
    // stores the URI of the video the user picked from gallery
    // Uri is Android's way of referencing a file on the device
    // null means no video has been picked yet

    private val selectedTagIds = mutableListOf<Int>()
    // tracks which tag IDs the user has selected
    // we update this whenever a chip is toggled on or off

    private val uploadRepository by lazy {
        UploadRepository(requireContext())
        // lazy initialization same pattern as AuthRepository
        // requireContext() gets the Android context from the Fragment
    }

    // this is the modern Android way to handle "start an activity
    // and get a result back" — in this case opening the gallery
    // and getting back the video the user picked
    private val pickVideoLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data
            // result.data is the Intent returned by the gallery
            // .data is the URI of the selected video

            if (uri != null) {
                selectedVideoUri = uri
                showVideoPreview(uri)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_upload, container, false)
        // inflate connects this Fragment to the XML layout
        // same concept as setContentView() in an Activity
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // onViewCreated runs after the layout is inflated
        // this is where we find views and set up click listeners
        // same as onCreate() in an Activity but for Fragments

        flVideoPreview = view.findViewById(R.id.flVideoPreview)
        tvPickVideo = view.findViewById(R.id.tvPickVideo)
        ivThumbnail = view.findViewById(R.id.ivThumbnail)
        etDishName = view.findViewById(R.id.etDishName)
        etPrice = view.findViewById(R.id.etPrice)
        etDescription = view.findViewById(R.id.etDescription)
        chipGroupTags = view.findViewById(R.id.chipGroupTags)
        btnPost = view.findViewById(R.id.btnPost)

        flVideoPreview.setOnClickListener {
            openGallery()
        }

        btnPost.setOnClickListener {
            handlePost()
        }

        fetchAndDisplayTags()
        // load tags from Supabase as soon as the sheet opens
        // so chips are ready before the user finishes filling the form
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        // ACTION_PICK opens the gallery picker
        // EXTERNAL_CONTENT_URI filters it to show only videos
        // not photos
        pickVideoLauncher.launch(intent)
    }

    private fun showVideoPreview(uri: Uri) {
        // retrieve a thumbnail frame from the video to show as preview
        val thumbnail = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            requireContext().contentResolver.loadThumbnail(
                uri, android.util.Size(640, 360), null
            )
            // loadThumbnail is the modern API (Android 10+)
            // it extracts a frame from the video as a Bitmap
            // 640x360 is the size we want the thumbnail to be
        } else {
            MediaStore.Video.Thumbnails.getThumbnail(
                requireContext().contentResolver,
                getVideoId(uri),
                MediaStore.Video.Thumbnails.MINI_KIND,
                null
            )
            // fallback for older Android versions
        }

        if (thumbnail != null) {
            ivThumbnail.setImageBitmap(thumbnail)
            ivThumbnail.visibility = View.VISIBLE
            // make the ImageView visible so the thumbnail shows
            tvPickVideo.visibility = View.GONE
            // hide the "tap to pick" text since a video is selected
        }
    }

    private fun getVideoId(uri: Uri): Long {
        // helper to get the numeric MediaStore ID from a URI
        // only needed for the pre-Android 10 thumbnail fallback
        val projection = arrayOf(MediaStore.Video.Media._ID)
        requireContext().contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
            }
        }
        return 0L
    }

    private fun fetchAndDisplayTags() {
        uploadRepository.fetchTags { tags, error ->
            if (error != null) {
                Toast.makeText(requireContext(), "Failed to load tags", Toast.LENGTH_SHORT).show()

            } else {
                tags.forEach { tag ->
                    val chip = Chip(requireContext())
                    chip.text = tag.name
                    chip.isCheckable = true

                    chip.setOnCheckedChangeListener { _, isChecked ->
                        if (isChecked) {
                            selectedTagIds.add(tag.id)
                        } else {
                            selectedTagIds.remove(tag.id)
                        }
                    }

                    chipGroupTags.addView(chip)
                }
            }
        }
    }

    private fun handlePost() {
        val dishName = etDishName.text.toString().trim()
        val price = etPrice.text.toString().trim()
        val description = etDescription.text.toString().trim()

        if (selectedVideoUri == null) {
            Toast.makeText(requireContext(), "Please pick a video", Toast.LENGTH_SHORT).show()
            return
        }
        if (dishName.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter a dish name", Toast.LENGTH_SHORT).show()
            return
        }
        if (price.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter a price", Toast.LENGTH_SHORT).show()
            return
        }

        btnPost.isEnabled = false
        btnPost.text = "Uploading..."

        uploadRepository.uploadVideo(
            videoUri = selectedVideoUri!!,
            dishName = dishName,
            price = price,
            description = description,
            selectedTagIds = selectedTagIds
        ) { success, errorMessage ->
            if (success) {
                // notify FeedActivity to refresh
                androidx.localbroadcastmanager.content.LocalBroadcastManager
                    .getInstance(requireContext())
                    .sendBroadcast(
                        android.content.Intent("UPLOAD_COMPLETE")
                    )
                Toast.makeText(requireContext(), "Posted!", Toast.LENGTH_SHORT).show()
                dismiss()
            } else {
                Toast.makeText(
                    requireContext(),
                    errorMessage ?: "Upload failed",
                    Toast.LENGTH_LONG
                ).show()
                btnPost.isEnabled = true
                btnPost.text = "Post"
            }
        }
    }

    companion object {
        fun newInstance(): UploadBottomSheet {
            return UploadBottomSheet()
            // companion object is Kotlin's static
            // newInstance() is the standard Fragment pattern
            // FeedActivity calls UploadBottomSheet.newInstance()
            // to create and show the sheet
        }
    }
}