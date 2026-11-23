package com.alya.gamespace

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Lapisan video layar penuh: dipakai untuk intro, pratinjau di dashboard, dan layar redup (overlay).
 * Penempatan mengikuti [fit] (crop = isi layar tanpa melar, sesuai video = utuh dengan kemungkinan bagian kosong hitam) dan [align].
 */
class VideoLayer(ctx: Context) : FrameLayout(ctx), TextureView.SurfaceTextureListener {
    private val tex = TextureView(ctx)
    private var mp: MediaPlayer? = null
    private var surf: Surface? = null
    private var vw = 0
    private var vh = 0
    private var prepared = false
    private var wantPlay = true
    private var released = false
    private var focus: AudioFocusRequest? = null
    private var rawId = 0
    private var uri: Uri? = null
    private var caption: LinearLayout? = null
    private var dx0 = 0f
    private var dy0 = 0f
    private var t0 = 0L
    private var tracking = false

    var fit = VideoFit.CROP
    var align = VideoFit.CENTER
    var loop = false
    /** 0 = senyap, 1 = penuh. */
    var volume = 1f
    var onCompleted: (() -> Unit)? = null
    var onFail: ((String) -> Unit)? = null
    /** Bila diisi, lapisan menangani gestur geser ke atas (layar ikut terangkat mengikuti jari). */
    var onSwipeUp: (() -> Unit)? = null
    /** Bila diisi, ketukan biasa memanggil ini (dipakai intro untuk melewati). */
    var onTap: (() -> Unit)? = null
    var failed = false
        private set
    val videoW: Int get() = vw
    val videoH: Int get() = vh

    init {
        setBackgroundColor(Color.BLACK)
        tex.surfaceTextureListener = this
        addView(tex, LayoutParams(-1, -1))
    }

    fun setRaw(id: Int) { rawId = id; uri = null }
    fun setUri(u: Uri) { uri = u; rawId = 0 }

    /** Keterangan di bagian bawah. [withArrow] menampilkan panah naik yang berdenyut. */
    fun setCaption(text: String, withArrow: Boolean) {
        caption?.let { removeView(it) }
        val box = LinearLayout(context)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        if (withArrow) box.addView(ChevronView(context), LinearLayout.LayoutParams(dp(28), dp(16)))
        val t = TextView(context)
        t.text = text
        t.setTextColor(Color.WHITE)
        t.textSize = 13f
        t.typeface = Typeface.DEFAULT_BOLD
        t.gravity = Gravity.CENTER
        t.setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), 0xCC000000.toInt())
        t.alpha = 0.92f
        box.addView(t, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) })
        addView(box, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(26) })
        caption = box
    }

    /** Putar atau jeda (mis. jeda saat layar mati). */
    fun setActive(on: Boolean) {
        wantPlay = on
        val p = mp ?: return
        if (!prepared) return
        try {
            if (on) { if (!p.isPlaying) { takeAudioFocus(); p.start() } }
            else if (p.isPlaying) p.pause()
        } catch (_: Throwable) {}
    }

    /** Geser keluar ke atas lalu panggil [then] (animasi singkat seperti membuka kunci). */
    fun dismissUp(then: () -> Unit) {
        animate().cancel()
        animate().translationY(-height.toFloat()).alpha(0.3f).setDuration(220).withEndAction { then() }.start()
    }

    // ───────── pemutar ─────────
    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) { surf = Surface(st); startPlayer() }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { applyTransform() }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        try { mp?.release() } catch (_: Throwable) {}
        mp = null; prepared = false
        try { surf?.release() } catch (_: Throwable) {}
        surf = null
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); applyTransform() }

    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); release() }

    private fun startPlayer() {
        if (released || mp != null || failed) return
        val p = MediaPlayer()
        mp = p
        try {
            p.setSurface(surf)
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
            val u = uri
            if (rawId != 0) {
                val afd = resources.openRawResourceFd(rawId)
                p.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
            } else if (u != null) p.setDataSource(context, u)
            else { fail("sumber video kosong"); return }
            p.isLooping = loop
            p.setVolume(volume, volume)
            p.setOnVideoSizeChangedListener { _, w, h -> vw = w; vh = h; applyTransform() }
            p.setOnPreparedListener { pl ->
                prepared = true
                if (wantPlay) { takeAudioFocus(); try { pl.start() } catch (_: Throwable) {} }
            }
            p.setOnCompletionListener { if (!loop) onCompleted?.invoke() }
            p.setOnErrorListener { _, what, extra -> fail("kode $what/$extra"); true }
            p.prepareAsync()
        } catch (t: Throwable) {
            fail(t.javaClass.simpleName + (t.message?.let { ": " + it.take(60) } ?: ""))
        }
    }

    private fun fail(why: String) {
        if (failed) return
        failed = true
        try { mp?.release() } catch (_: Throwable) {}
        mp = null; prepared = false
        onFail?.invoke(why)
    }

    private fun applyTransform() {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f || vw <= 0 || vh <= 0) return
        val r = VideoFit.rect(w, h, vw.toFloat(), vh.toFloat(), fit, align)
        val m = Matrix()
        m.setScale(r[2] / w, r[3] / h)      // TextureView meregangkan video ke seluruh tampilan; kembalikan ke rasio asli
        m.postTranslate(r[0], r[1])
        tex.setTransform(m)
    }

    private fun takeAudioFocus() {
        if (volume <= 0f || focus != null) return
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                .setOnAudioFocusChangeListener { }
                .build()
            am.requestAudioFocus(req)
            focus = req
        } catch (_: Throwable) {}
    }

    private fun abandonFocus() {
        try { focus?.let { (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(it) } } catch (_: Throwable) {}
        focus = null
    }

    fun release() {
        if (released) return
        released = true
        try { mp?.setOnCompletionListener(null); mp?.setOnErrorListener(null); mp?.release() } catch (_: Throwable) {}
        mp = null; prepared = false
        try { surf?.release() } catch (_: Throwable) {}
        surf = null
        abandonFocus()
        animate().cancel()
    }

    // ───────── sentuhan ─────────
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (onSwipeUp == null && onTap == null) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { dx0 = e.rawX; dy0 = e.rawY; t0 = e.eventTime; tracking = true; animate().cancel(); return true }
            MotionEvent.ACTION_MOVE -> {
                if (tracking && onSwipeUp != null) translationY = -SwipeLogic.follow(dy0 - e.rawY, height * 0.6f) * 0.95f
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = e.rawX - dx0
                val dy = dy0 - e.rawY
                val was = tracking
                tracking = false
                if (!was) return true
                val su = onSwipeUp
                if (su != null && SwipeLogic.isSwipeUp(dx, dy, e.eventTime - t0, dp(110).toFloat())) { su(); return true }
                if (su != null) animate().translationY(0f).setDuration(180).start()
                val tp = onTap
                if (tp != null && Math.abs(dx) < dp(12) && Math.abs(dy) < dp(12)) tp()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                tracking = false
                if (onSwipeUp != null) animate().translationY(0f).setDuration(180).start()
                return true
            }
        }
        return true
    }
}

/** Panah naik kecil yang berdenyut di atas keterangan "geser ke atas". */
private class ChevronView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init {
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.color = Color.WHITE
    }

    override fun onDraw(c: Canvas) {
        val t = (SystemClock.uptimeMillis() % 1200L) / 1200f
        p.alpha = ((0.35f + 0.65f * Math.abs(Math.sin(t * Math.PI))) * 255f).toInt()
        p.strokeWidth = dp(3).toFloat()
        val w = width.toFloat(); val h = height.toFloat()
        val off = (1f - t) * dp(4)
        path.reset()
        path.moveTo(w * 0.12f, h * 0.85f - off); path.lineTo(w * 0.5f, h * 0.2f - off); path.lineTo(w * 0.88f, h * 0.85f - off)
        c.drawPath(path, p)
        postInvalidateDelayed(40)
    }
}

/** Terapkan pengaturan layar redup (crop/sesuai video, posisi, suara, keterangan) dari Prefs ke lapisan video. */
fun VideoLayer.applyIdleSettings(ctx: Context, u: Uri) {
    fit = Prefs.int(ctx, "idle_fit", VideoFit.CROP).coerceIn(0, 1)
    align = Prefs.int(ctx, "idle_align", VideoFit.LEFT).coerceIn(0, 2)
    loop = true
    volume = IdleLogic.volume(Prefs.int(ctx, "idle_vol", 75), Prefs.bool(ctx, "idle_sound", true))
    setUri(u)
    setCaption("Geser ke atas untuk membuka / melanjutkan game", true)
}
