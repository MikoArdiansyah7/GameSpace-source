package com.alya.gamespace

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.view.View

/** Latar seluruh dashboard: foto game yang difokuskan (potong penuh, transisi halus) dengan gradasi gelap supaya teks tetap terbaca. */
class GameBackdrop(ctx: Context) : View(ctx) {
    private var cur: Bitmap? = null
    private var prev: Bitmap? = null
    private var curF = floatArrayOf(0.5f, 0.5f)
    private var prevF = floatArrayOf(0.5f, 0.5f)
    private var t = 1f
    private var anim: ValueAnimator? = null
    private var accent = Skin.a
    private var dim = 0.45f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()
    private val dst = Rect()
    private var gLeft: Shader? = null
    private var gBottom: Shader? = null
    private var gGlow: Shader? = null

    /** 0 = foto apa adanya, 1 = gelap penuh. */
    fun setDim(d: Float) { if (d != dim) { dim = d; invalidate() } }

    fun setArt(b: Bitmap?, fx: Float, fy: Float, accentColor: Int) {
        if (b === cur && fx == curF[0] && fy == curF[1]) {
            if (accent != accentColor) { accent = accentColor; buildShaders(); invalidate() }
            return
        }
        prev = cur; prevF = curF
        cur = b; curF = floatArrayOf(fx, fy)
        accent = accentColor
        buildShaders()
        anim?.cancel()
        if (prev == null && cur == null) { t = 1f; invalidate(); return }
        t = 0f
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); buildShaders() }

    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); anim?.cancel() }

    private fun buildShaders() {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val ink = Color.argb(200, 6, 5, 16)
        gLeft = LinearGradient(0f, 0f, w * 0.72f, 0f, ink, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        gBottom = LinearGradient(0f, h * 0.38f, 0f, h, Color.TRANSPARENT, Color.argb(235, 6, 5, 16), Shader.TileMode.CLAMP)
        gGlow = RadialGradient(w * 0.86f, h * 0.08f, Math.max(w, h) * 0.55f, Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }

    private fun drawBmp(c: Canvas, b: Bitmap?, f: FloatArray, alpha: Int) {
        if (b == null || alpha <= 0) return
        val r = ArtLogic.coverSrc(b.width, b.height, width, height, f[0], f[1])
        src.set(r[0], r[1], r[2], r[3]); dst.set(0, 0, width, height)
        p.alpha = alpha
        c.drawBitmap(b, src, dst, p)
        p.alpha = 255
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        c.drawColor(Pal.BG0)
        if (cur == null) drawBmp(c, prev, prevF, ((1f - t) * 255f).toInt())
        else {
            drawBmp(c, prev, prevF, 255)
            drawBmp(c, cur, curF, (t * 255f).toInt())
        }
        p.shader = null
        p.color = Color.argb((dim.coerceIn(0f, 1f) * 255f).toInt(), 6, 5, 16)
        c.drawRect(0f, 0f, w, h, p)
        p.color = Color.BLACK
        for (s in arrayOf(gLeft, gBottom, gGlow)) { if (s != null) { p.shader = s; c.drawRect(0f, 0f, w, h, p) } }
        p.shader = null
    }
}

/** Kartu game bergaya launcher: foto sebagai latar, ikon + nama di bawah, cincin aksen saat difokuskan. */
class GameCardView(ctx: Context) : View(ctx) {
    var title = ""
    var subtitle = ""
    var icon: Drawable? = null
    var art: Bitmap? = null
    var artF = floatArrayOf(0.5f, 0.5f)
    var accent = Skin.a
    var focused = false
    var plus = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val clip = Path()
    private val src = Rect()
    private val dst = Rect()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val m = dp(5).toFloat()
        val r = dp(16).toFloat()
        rect.set(m, m, w - m, h - m)
        c.save()
        clip.reset(); clip.addRoundRect(rect, r, r, Path.Direction.CW)
        c.clipPath(clip)
        val b = art
        if (b != null && !plus) {
            val s = ArtLogic.coverSrc(b.width, b.height, (rect.width()).toInt(), (rect.height()).toInt(), artF[0], artF[1])
            src.set(s[0], s[1], s[2], s[3]); dst.set(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
            c.drawBitmap(b, src, dst, p)
        } else {
            val dark = Color.argb(255, (Color.red(accent) * 0.30f).toInt(), (Color.green(accent) * 0.30f).toInt(), (Color.blue(accent) * 0.30f).toInt())
            p.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, dark, Pal.BG1, Shader.TileMode.CLAMP)
            c.drawRect(rect, p); p.shader = null
        }
        p.shader = LinearGradient(0f, rect.top + rect.height() * 0.30f, 0f, rect.bottom, Color.TRANSPARENT, Color.argb(235, 6, 5, 16), Shader.TileMode.CLAMP)
        c.drawRect(rect, p); p.shader = null
        if (plus) {
            p.style = Paint.Style.STROKE; p.strokeWidth = dp(3).toFloat(); p.strokeCap = Paint.Cap.ROUND; p.color = Color.argb(230, 255, 255, 255)
            val cx = w / 2f; val cy = h * 0.42f; val a = dp(14).toFloat()
            c.drawLine(cx - a, cy, cx + a, cy, p); c.drawLine(cx, cy - a, cx, cy + a, p)
            p.style = Paint.Style.FILL
            tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = spf(12f); tp.color = Color.WHITE; tp.textAlign = Paint.Align.CENTER
            c.drawText(title, cx, rect.bottom - dp(12), tp)
        } else {
            val pad = dp(10).toFloat()
            val isz = dp(30)
            val ic = icon
            if (ic != null) {
                c.save()
                val ir = RectF(rect.left + pad, rect.bottom - pad - isz, rect.left + pad + isz, rect.bottom - pad)
                val ip = Path(); ip.addRoundRect(ir, dp(8).toFloat(), dp(8).toFloat(), Path.Direction.CW)
                c.clipPath(ip)
                val ob = Rect(ic.bounds)    // ikon dipakai bersama tampilan lain: kembalikan batasnya setelah menggambar
                ic.setBounds(ir.left.toInt(), ir.top.toInt(), ir.right.toInt(), ir.bottom.toInt()); ic.draw(c)
                ic.setBounds(ob)
                c.restore()
            }
            val tx = rect.left + pad + (if (ic != null) isz + dp(8) else 0)
            val maxW = rect.right - pad - tx
            tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = spf(12.5f); tp.color = Color.WHITE; tp.textAlign = Paint.Align.LEFT
            val t1 = TextUtils.ellipsize(title, tp, maxW, TextUtils.TruncateAt.END).toString()
            c.drawText(t1, tx, rect.bottom - pad - isz * 0.52f, tp)
            tp.typeface = Typeface.DEFAULT; tp.textSize = spf(10f); tp.color = Color.argb(205, 255, 255, 255)
            val t2 = TextUtils.ellipsize(subtitle, tp, maxW, TextUtils.TruncateAt.END).toString()
            c.drawText(t2, tx, rect.bottom - pad - isz * 0.08f, tp)
        }
        c.restore()
        p.style = Paint.Style.STROKE
        if (focused) {
            p.strokeWidth = dp(2.5f.toInt() + 0).toFloat() + 0.5f; p.color = accent
            c.drawRoundRect(rect, r, r, p)
            p.strokeWidth = dp(4).toFloat(); p.color = Color.argb(70, Color.red(accent), Color.green(accent), Color.blue(accent))
            val o = RectF(rect); o.inset(-dp(2).toFloat(), -dp(2).toFloat())
            c.drawRoundRect(o, r + dp(2), r + dp(2), p)
        } else {
            p.strokeWidth = dp(1).toFloat(); p.color = Color.argb(60, 255, 255, 255)
            c.drawRoundRect(rect, r, r, p)
        }
        p.style = Paint.Style.FILL
    }
}
