package com.alya.gamespace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream

/**
 * Foto latar per game: disimpan di folder aplikasi (tetap ada walau file asli dipindah), dikecilkan, dan diputar sesuai EXIF.
 * Warna aksen game otomatis dari foto (atau ikon bila belum ada foto), bisa ditimpa dengan pilihan warna.
 */
object GameArt {
    private val cache = object : LruCache<String, Bitmap>(28 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val iconAccent = HashMap<String, Int>()
    private val SAFE = Regex("[A-Za-z0-9._]+")

    private fun safe(pkg: String): String = if (SAFE.matches(pkg)) pkg else pkg.hashCode().toString()
    fun dir(ctx: Context): File = File(ctx.filesDir, "gameart")
    fun file(ctx: Context, pkg: String): File = File(dir(ctx), safe(pkg) + ".jpg")
    fun has(ctx: Context, pkg: String): Boolean = pkg.isNotEmpty() && file(ctx, pkg).isFile

    /** Titik fokus potongan [x, y] dari pilihan pengguna (kiri/tengah/kanan dan atas/tengah/bawah). */
    fun focus(ctx: Context, pkg: String): FloatArray =
        floatArrayOf(ArtLogic.focusFrac(Prefs.int(ctx, "gfx_$pkg", 1)), ArtLogic.focusFrac(Prefs.int(ctx, "gfy_$pkg", 1)))

    private fun evict(pkg: String) {
        for (k in cache.snapshot().keys.filter { it.startsWith("$pkg@") }) cache.remove(k)
    }

    fun clear(ctx: Context, pkg: String) {
        try { file(ctx, pkg).delete() } catch (_: Throwable) {}
        Prefs.setInt(ctx, "gac_$pkg", 0)
        evict(pkg)
    }

    /** Impor foto pilihan: kecilkan (sisi terpanjang <= ~2400 px), putar sesuai EXIF, simpan JPEG, hitung warna aksen otomatis. */
    fun importPhoto(ctx: Context, pkg: String, uri: Uri): Boolean {
        return try {
            val cr = ctx.contentResolver
            val bo = BitmapFactory.Options()
            bo.inJustDecodeBounds = true
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bo) }
            if (bo.outWidth <= 0 || bo.outHeight <= 0) return false
            var sample = 1
            while (Math.max(bo.outWidth, bo.outHeight) / (sample * 2) >= 2400) sample *= 2
            val o = BitmapFactory.Options()
            o.inSampleSize = sample
            var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return false
            val orient = try {
                cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) } ?: 1
            } catch (_: Throwable) { 1 }
            val deg = when (orient) { ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f; ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f }
            if (deg != 0f) {
                val m = Matrix(); m.postRotate(deg)
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
            val f = file(ctx, pkg)
            f.parentFile?.mkdirs()
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            val small = Bitmap.createScaledBitmap(bmp, 48, 27, true)
            val px = IntArray(48 * 27)
            small.getPixels(px, 0, 48, 0, 0, 48, 27)
            Prefs.setInt(ctx, "gac_$pkg", ArtLogic.dominant(px) ?: 0)
            evict(pkg)
            true
        } catch (_: Throwable) { false }
    }

    /** Bitmap foto (RGB_565 untuk hemat memori), sisi terpanjang >= [maxLong] bila memungkinkan. Panggil dari thread latar. */
    fun load(ctx: Context, pkg: String, maxLong: Int): Bitmap? {
        if (!has(ctx, pkg)) return null
        val key = "$pkg@$maxLong"
        cache.get(key)?.let { return it }
        return try {
            val f = file(ctx, pkg)
            val bo = BitmapFactory.Options()
            bo.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.path, bo)
            if (bo.outWidth <= 0) return null
            var sample = 1
            while (Math.max(bo.outWidth, bo.outHeight) / (sample * 2) >= maxLong) sample *= 2
            val o = BitmapFactory.Options()
            o.inSampleSize = sample
            o.inPreferredConfig = Bitmap.Config.RGB_565
            val b = BitmapFactory.decodeFile(f.path, o)
            if (b != null) cache.put(key, b)
            b
        } catch (_: Throwable) { null }
    }

    /** [warna dasar, warna gradasi]: pilihan pengguna, atau otomatis dari foto, atau dari ikon, atau aksen mode. */
    fun accent(ctx: Context, pkg: String): IntArray {
        val ov = Prefs.int(ctx, "ga_$pkg", 0)
        if (ov in 1..ArtLogic.PRESETS.size) return ArtLogic.accentPair(ArtLogic.PRESETS[ov - 1])
        val auto = Prefs.int(ctx, "gac_$pkg", 0)
        if (auto != 0 && has(ctx, pkg)) return ArtLogic.accentPair(auto)
        iconAccent[pkg]?.let { return ArtLogic.accentPair(it) }
        val c = try {
            val d = ctx.packageManager.getApplicationIcon(pkg)
            val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, 32, 32)
            d.draw(Canvas(bmp))
            val px = IntArray(32 * 32)
            bmp.getPixels(px, 0, 32, 0, 0, 32, 32)
            ArtLogic.dominant(px)
        } catch (_: Throwable) { null }
        val use = c ?: Skin.a
        iconAccent[pkg] = use
        return ArtLogic.accentPair(use)
    }
}
