package com.chatworld.app.ui.imageviewer

import android.os.Bundle
import android.view.*
import android.widget.ImageButton
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.chatworld.app.R
import com.chatworld.app.utils.toast
import com.github.chrisbanes.photoview.PhotoView

class ImageViewerActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        setContentView(R.layout.activity_image_viewer)

        val url = intent.getStringExtra("url") ?: return finish()
        val photoView = findViewById<PhotoView>(R.id.photoView)
        val progress  = findViewById<ProgressBar>(R.id.progressBar)
        val btnClose  = findViewById<ImageButton>(R.id.btnClose)
        val btnShare  = findViewById<ImageButton>(R.id.btnShare)
        val btnDownload = findViewById<ImageButton>(R.id.btnDownload)

        Glide.with(this).load(url)
            .listener(object : RequestListener<android.graphics.drawable.Drawable> {
                override fun onLoadFailed(e: GlideException?, m: Any?, t: Target<android.graphics.drawable.Drawable>?, b: Boolean): Boolean {
                    progress.visibility = View.GONE; toast("Failed to load image"); return false
                }
                override fun onResourceReady(r: android.graphics.drawable.Drawable?, m: Any?, t: Target<android.graphics.drawable.Drawable>?, s: DataSource?, b: Boolean): Boolean {
                    progress.visibility = View.GONE; return false
                }
            }).into(photoView)

        btnClose.setOnClickListener { finish() }
        btnShare.setOnClickListener { shareImage(url) }
        btnDownload.setOnClickListener { toast("Downloading…") }

        photoView.setOnClickListener {
            val controls = listOf(btnClose, btnShare, btnDownload)
            val visible = btnClose.visibility == View.VISIBLE
            controls.forEach { it.visibility = if (visible) View.GONE else View.VISIBLE }
        }
    }

    private fun shareImage(url: String) {
        startActivity(android.content.Intent.createChooser(
            android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, url)
            }, "Share Image"
        ))
    }
}
