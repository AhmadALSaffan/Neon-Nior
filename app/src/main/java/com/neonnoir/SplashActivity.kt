package com.neonnoir

import android.content.Intent
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.TextureView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.max

/**
 * Launcher screen that plays a short brand video full-screen (center-cropped to
 * fill, no letterboxing), then hands off to [MainActivity]. Skippable by tapping,
 * with an error/timeout fallback so it never traps the user.
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var proceeded = false

    private var player: MediaPlayer? = null
    private var vidW = 0
    private var vidH = 0

    // Hard cap so a stalled/failed video never traps the user on the splash
    private val safetyTimeoutMs = 9_000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Immersive, edge-to-edge full-screen playback
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContentView(R.layout.activity_splash)

        val textureView = findViewById<TextureView>(R.id.video_splash)
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                startPlayback(Surface(surface), textureView)
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                applyCenterCrop(textureView)
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }

        findViewById<android.view.View>(R.id.video_splash_root).setOnClickListener { proceed() }
        handler.postDelayed({ proceed() }, safetyTimeoutMs)
    }

    private fun startPlayback(surface: Surface, textureView: TextureView) {
        try {
            val afd = resources.openRawResourceFd(R.raw.splash_video) ?: run { proceed(); return }
            player = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setSurface(surface)
                isLooping = false
                setOnVideoSizeChangedListener { _, w, h ->
                    vidW = w
                    vidH = h
                    applyCenterCrop(textureView)
                }
                setOnPreparedListener { mp ->
                    vidW = mp.videoWidth
                    vidH = mp.videoHeight
                    applyCenterCrop(textureView)
                    mp.start()
                }
                setOnCompletionListener { proceed() }
                setOnErrorListener { _, _, _ -> proceed(); true }
                prepareAsync()
            }
        } catch (e: Exception) {
            proceed()
        }
    }

    // Scales the texture so the video fills the screen, cropping the overflow (center crop)
    private fun applyCenterCrop(textureView: TextureView) {
        val viewW = textureView.width.toFloat()
        val viewH = textureView.height.toFloat()
        if (vidW == 0 || vidH == 0 || viewW == 0f || viewH == 0f) return

        val scale = max(viewW / vidW, viewH / vidH)
        val scaledW = vidW * scale
        val scaledH = vidH * scale

        Matrix().apply {
            setScale(scaledW / viewW, scaledH / viewH, viewW / 2f, viewH / 2f)
            textureView.setTransform(this)
        }
    }

    // Advances to the main app exactly once, with a gentle cross-fade
    private fun proceed() {
        if (proceeded) return
        proceeded = true
        handler.removeCallbacksAndMessages(null)
        startActivity(Intent(this, MainActivity::class.java))
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        super.onDestroy()
    }
}
