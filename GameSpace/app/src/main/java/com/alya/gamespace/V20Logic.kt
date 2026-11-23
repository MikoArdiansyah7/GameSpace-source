package com.alya.gamespace

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Logika murni v2.0 (intro & layar redup video, cadangan pengaturan). Tanpa tampilan Android supaya bisa dites di JVM. */

object VideoFit {
    const val CROP = 0     // isi layar penuh, tepi video terpotong, tidak melar
    const val FIT = 1      // seluruh video terlihat, bisa ada bagian kosong hitam
    const val LEFT = 0
    const val CENTER = 1
    const val RIGHT = 2

    /** Persegi tujuan video di dalam tampilan: [kiri, atas, lebar, tinggi] dalam piksel. Vertikal selalu di tengah. */
    fun rect(viewW: Float, viewH: Float, vidW: Float, vidH: Float, mode: Int, align: Int): FloatArray {
        if (viewW <= 0f || viewH <= 0f || vidW <= 0f || vidH <= 0f) return floatArrayOf(0f, 0f, Math.max(viewW, 0f), Math.max(viewH, 0f))
        val sw = viewW / vidW
        val sh = viewH / vidH
        val s = if (mode == CROP) Math.max(sw, sh) else Math.min(sw, sh)
        val w = vidW * s
        val h = vidH * s
        val left = when (align) { LEFT -> 0f; RIGHT -> viewW - w; else -> (viewW - w) / 2f }
        return floatArrayOf(left, (viewH - h) / 2f, w, h)
    }

    /** Persen luas video yang terpotong (mode CROP) atau persen luas layar yang kosong hitam (mode FIT). */
    fun lossPercent(viewW: Float, viewH: Float, vidW: Float, vidH: Float, mode: Int): Int {
        if (viewW <= 0f || viewH <= 0f || vidW <= 0f || vidH <= 0f) return 0
        val r = rect(viewW, viewH, vidW, vidH, mode, CENTER)
        val total = r[2] * r[3]
        val frac = if (mode == CROP) 1f - (viewW * viewH) / total else 1f - total / (viewW * viewH)
        return Math.round(Math.max(0f, frac) * 100f)
    }

    /** Keterangan untuk pengguna tentang apa yang terjadi pada video dengan pilihan sekarang. */
    fun note(mode: Int, vidW: Int, vidH: Int, scrW: Int, scrH: Int): String {
        if (vidW <= 0 || vidH <= 0 || scrW <= 0 || scrH <= 0) {
            return if (mode == CROP) "Crop: video memenuhi layar, bagian tepi yang melebihi layar terpotong. Video tidak melar."
            else "Sesuai video: seluruh video terlihat tanpa dipotong. Bisa ada bagian kosong hitam di sisi atau atas-bawah, tergantung rasio video."
        }
        val loss = lossPercent(scrW.toFloat(), scrH.toFloat(), vidW.toFloat(), vidH.toFloat(), mode)
        return if (mode == CROP) "Crop: video memenuhi layar, sekitar $loss% tepi video terpotong (video ${vidW}×${vidH}, layar ${scrW}×${scrH}). Video tidak melar."
        else if (loss <= 1) "Sesuai video: rasio video hampir sama dengan layar, praktis tidak ada bagian kosong hitam."
        else "Sesuai video: seluruh video terlihat tanpa dipotong, tetapi sekitar $loss% layar akan kosong hitam (video ${vidW}×${vidH}, layar ${scrW}×${scrH})."
    }
}

object SwipeLogic {
    /** [dy] = awalY - akhirY (positif = ke atas). Sah bila naik cukup jauh, dominan vertikal, dan tidak terlalu lama atau terlalu singkat. */
    fun isSwipeUp(dx: Float, dy: Float, durationMs: Long, minDistPx: Float): Boolean =
        dy >= minDistPx && Math.abs(dx) <= dy * 0.9f && durationMs in 30L..2500L

    /** Seberapa jauh layar ikut terangkat saat jari menyeret ke atas: tidak pernah turun, maksimal [maxPx]. */
    fun follow(dy: Float, maxPx: Float): Float = Math.max(0f, Math.min(dy, maxPx))
}

object IdleLogic {
    const val MODE_PLAIN = 0
    const val MODE_VIDEO = 1
    val BRIGHT_PCT = intArrayOf(10, 25, 40, 60)
    val VOL_PCT = intArrayOf(25, 50, 75, 100)

    /** Mode video jatuh ke mode biasa bila video belum dipilih atau gagal dimuat. */
    fun effectiveMode(mode: Int, hasVideo: Boolean, loadFailed: Boolean): Int =
        if (mode == MODE_VIDEO && hasVideo && !loadFailed) MODE_VIDEO else MODE_PLAIN

    /** Persen kecerahan menjadi nilai sistem 1..255. */
    fun brightnessLevel(pct: Int): Int = Math.max(1, Math.min(255, Math.round(255f * pct.coerceIn(1, 100) / 100f)))

    fun volume(pct: Int, soundOn: Boolean): Float = if (!soundOn) 0f else pct.coerceIn(0, 100) / 100f
}

object VideoPick {
    /** Hanya berkas video yang diterima (satu video, bukan audio/gambar/lainnya). */
    fun isVideoMime(mime: String?): Boolean = mime != null && mime.trim().lowercase(Locale.US).startsWith("video/")

    /** "0:06  •  1280×720". */
    fun summary(durMs: Long, w: Int, h: Int): String {
        val s = Math.max(0L, durMs) / 1000L
        val t = if (s >= 3600L) String.format(Locale.US, "%d:%02d:%02d", s / 3600L, (s % 3600L) / 60L, s % 60L)
        else String.format(Locale.US, "%d:%02d", s / 60L, s % 60L)
        return if (w > 0 && h > 0) t + "  •  " + w + "×" + h else t
    }
}

/** Cadangan pengaturan aplikasi ke berkas JSON (dan pemulihannya). Tipe nilai dijaga supaya tidak tertukar saat dipulihkan. */
object PrefsBackup {
    const val FORMAT = 1
    const val MAX_ENTRIES = 5000
    private const val APP = "GameSpace"

    /** Dilewati: state perangkat asli (orig_*) dan alamat berkas/folder pilihan (izin aksesnya tidak ikut dipulihkan). */
    fun skip(key: String, value: Any?): Boolean {
        if (key.startsWith("orig_")) return true
        fun uri(s: String) = s.startsWith("content://") || s.startsWith("file://")
        return (value is String && uri(value)) || (value is Set<*> && value.any { it is String && uri(it) })
    }

    fun encode(entries: Map<String, Any?>, appVersion: String): String {
        val root = JSONObject()
        root.put("app", APP); root.put("format", FORMAT); root.put("version", appVersion)
        val p = JSONObject()
        for ((k, v) in entries.toSortedMap()) {
            if (skip(k, v)) continue
            val o = JSONObject()
            when (v) {
                is Boolean -> { o.put("t", "b"); o.put("v", v) }
                is Int -> { o.put("t", "i"); o.put("v", v) }
                is Long -> { o.put("t", "l"); o.put("v", v) }
                is Float -> { o.put("t", "f"); o.put("v", v.toDouble()) }
                is String -> { o.put("t", "s"); o.put("v", v) }
                is Set<*> -> { o.put("t", "ss"); o.put("v", JSONArray(v.map { it.toString() }.sorted())) }
                else -> continue
            }
            p.put(k, o)
        }
        root.put("prefs", p)
        return root.toString(2)
    }

    /** null bila bukan berkas cadangan Game Space (atau rusak). */
    fun decode(text: String): Map<String, Any>? {
        try {
            val r = JSONObject(text)
            if (r.optString("app") != APP || r.optInt("format", 0) != FORMAT) return null
            val p = r.getJSONObject("prefs")
            if (p.length() > MAX_ENTRIES) return null
            val out = LinkedHashMap<String, Any>()
            val it = p.keys()
            while (it.hasNext()) {
                val k = it.next()
                if (k.isEmpty() || k.length > 100) continue
                val o = p.optJSONObject(k) ?: continue
                when (o.optString("t")) {
                    "b" -> out[k] = o.getBoolean("v")
                    "i" -> out[k] = o.getInt("v")
                    "l" -> out[k] = o.getLong("v")
                    "f" -> out[k] = o.getDouble("v").toFloat()
                    "s" -> out[k] = o.getString("v")
                    "ss" -> { val a = o.getJSONArray("v"); val s = LinkedHashSet<String>(); for (i in 0 until a.length()) s.add(a.getString(i)); out[k] = s }
                }
            }
            return out
        } catch (_: Throwable) { return null }
    }
}
