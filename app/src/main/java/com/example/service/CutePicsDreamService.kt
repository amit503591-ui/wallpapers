package com.example.service

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.service.dreams.DreamService
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.R
import com.example.data.local.ScreensaverPreferences
import com.example.data.local.WallpaperDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Android System Screensaver (DreamService) that showcases offline-saved wallpapers with
 * smooth Glide crossfades, subtle Ken Burns motion, and an optional ambient clock.
 */
class CutePicsDreamService : DreamService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var slideshowJob: Job? = null
    private var clockJob: Job? = null

    private lateinit var primaryImageView: ImageView
    private lateinit var secondaryImageView: ImageView
    private lateinit var clockContainer: LinearLayout
    private lateinit var timeTextView: TextView
    private lateinit var dateTextView: TextView
    private lateinit var captionTextView: TextView

    private var showingPrimary = true

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = true

        setContentView(buildDreamContentView())
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        startSlideshow()
    }

    override fun onDreamingStopped() {
        slideshowJob?.cancel()
        clockJob?.cancel()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        slideshowJob?.cancel()
        clockJob?.cancel()
        serviceScope.cancel()
        super.onDetachedFromWindow()
    }

    private fun buildDreamContentView(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0E0E12"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        primaryImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        secondaryImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val bottomScrim = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(
                    Color.parseColor("#CC0E0E12"),
                    Color.parseColor("#330E0E12"),
                    Color.TRANSPARENT
                )
            )
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dpToPx(240),
                Gravity.BOTTOM
            )
        }

        val displayFont = runCatching {
            ResourcesCompat.getFont(this, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.SANS_SERIF

        val bodyFont = runCatching {
            ResourcesCompat.getFont(this, R.font.dm_sans)
        }.getOrNull() ?: Typeface.SANS_SERIF

        timeTextView = TextView(this).apply {
            setTextColor(Color.parseColor("#F7F5F2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 58f)
            typeface = Typeface.create(displayFont, Typeface.BOLD)
            setShadowLayer(12f, 0f, 4f, Color.parseColor("#99000000"))
        }

        dateTextView = TextView(this).apply {
            setTextColor(Color.parseColor("#D8D5E0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = bodyFont
            setShadowLayer(8f, 0f, 2f, Color.parseColor("#99000000"))
        }

        captionTextView = TextView(this).apply {
            setTextColor(Color.parseColor("#FFB870"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = bodyFont
            setPadding(0, dpToPx(8), 0, 0)
        }

        clockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(28), dpToPx(20), dpToPx(28), dpToPx(44))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START
            )
            addView(timeTextView)
            addView(dateTextView)
            addView(captionTextView)
        }

        root.addView(primaryImageView)
        root.addView(secondaryImageView)
        root.addView(bottomScrim)
        root.addView(clockContainer)
        return root
    }

    private fun startSlideshow() {
        slideshowJob?.cancel()
        clockJob?.cancel()

        slideshowJob = serviceScope.launch {
            val prefs = ScreensaverPreferences(applicationContext)
            val dao = WallpaperDatabase.getInstance(applicationContext).savedWallpaperDao()

            val config = withContext(Dispatchers.IO) { prefs.getConfigOnce() }
            clockContainer.visibility = if (config.showClock) View.VISIBLE else View.GONE
            if (config.showClock) {
                startClockUpdater()
            }

            val savedList = withContext(Dispatchers.IO) {
                val selected = dao.getScreensaverWallpapersOnce()
                val source = selected.ifEmpty { dao.getAllSavedOnce() }
                source.filter { File(it.localFilePath).exists() }
            }

            if (savedList.isEmpty()) {
                Glide.with(applicationContext)
                    .load(R.drawable.img_empty_gallery_1796479324383)
                    .centerCrop()
                    .into(primaryImageView)
                captionTextView.text = getString(R.string.app_name)
                return@launch
            }

            val playlist = if (config.shuffle) savedList.shuffled() else savedList
            var index = 0
            val intervalMs = config.intervalSeconds.coerceAtLeast(5) * 1000L

            while (isActive) {
                val entry = playlist[index % playlist.size]
                val targetView = if (showingPrimary) primaryImageView else secondaryImageView
                val previousView = if (showingPrimary) secondaryImageView else primaryImageView

                Glide.with(applicationContext)
                    .load(File(entry.localFilePath))
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .centerCrop()
                    .into(targetView)

                captionTextView.text = entry.title

                targetView.alpha = 0f
                targetView.scaleX = 1.0f
                targetView.scaleY = 1.0f
                targetView.bringToFront()
                clockContainer.bringToFront()

                targetView.animate()
                    .alpha(1f)
                    .setDuration(1100L)
                    .start()
                previousView.animate()
                    .alpha(0f)
                    .setDuration(1100L)
                    .start()

                // Subtle Ken Burns zoom across slide duration
                AnimatorSet().apply {
                    playTogether(
                        ObjectAnimator.ofFloat(targetView, View.SCALE_X, 1.0f, 1.08f),
                        ObjectAnimator.ofFloat(targetView, View.SCALE_Y, 1.0f, 1.08f)
                    )
                    duration = intervalMs
                    interpolator = LinearInterpolator()
                    start()
                }

                showingPrimary = !showingPrimary
                index++

                if (playlist.size == 1) {
                    delay(intervalMs)
                } else {
                    delay(intervalMs)
                }
            }
        }
    }

    private fun startClockUpdater() {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        clockJob = serviceScope.launch {
            while (isActive) {
                val now = Date()
                timeTextView.text = timeFmt.format(now)
                dateTextView.text = dateFmt.format(now)
                delay(15_000L)
            }
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
