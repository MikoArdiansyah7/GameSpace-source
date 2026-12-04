package com.alya.gamespace

/** Logika murni dashboard game (v3.0): potong gambar, warna aksen dari foto, urutan carousel, teks. Tanpa API Android supaya bisa dites di JVM. */
object ArtLogic {
    val PRESETS = intArrayOf(0xFF22D3EE.toInt(), 0xFF8B5CF6.toInt(), 0xFFEC4899.toInt(), 0xFFEF4444.toInt(),
        0xFFF59E0B.toInt(), 0xFF10B981.toInt(), 0xFF3B82F6.toInt(), 0xFFEAB308.toInt())
    val PRESET_NAMES = listOf("Cyan", "Ungu", "Pink", "Merah", "Oranye", "Hijau", "Biru", "Emas")

    /** Titik fokus potongan: 0 = kiri/atas, 1 = tengah, 2 = kanan/bawah. */
    fun focusFrac(i: Int): Float = when (i) { 0 -> 0f; 2 -> 1f; else -> 0.5f }

    /** Persegi sumber [kiri, atas, kanan, bawah] dari gambar agar mengisi tampilan (cover) dengan titik fokus [fx], [fy] (0..1). */
    fun coverSrc(imgW: Int, imgH: Int, viewW: Int, viewH: Int, fx: Float, fy: Float): IntArray {
        if (imgW <= 0 || imgH <= 0 || viewW <= 0 || viewH <= 0) return intArrayOf(0, 0, Math.max(imgW, 0), Math.max(imgH, 0))
        val sv = viewW.toFloat() / viewH.toFloat()
        val si = imgW.toFloat() / imgH.toFloat()
        val w: Float
        val h: Float
        if (si > sv) { h = imgH.toFloat(); w = h * sv } else { w = imgW.toFloat(); h = w / sv }
        val l = Math.round((imgW - w) * fx.coerceIn(0f, 1f))
        val t = Math.round((imgH - h) * fy.coerceIn(0f, 1f))
        return intArrayOf(l, t, Math.min(imgW, l + Math.round(w)), Math.min(imgH, t + Math.round(h)))
    }

    /** [rona 0..360, jenuh 0..1, terang 0..1]. */
    fun rgbToHsv(r: Int, g: Int, b: Int): FloatArray {
        val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
        val mx = Math.max(rf, Math.max(gf, bf)); val mn = Math.min(rf, Math.min(gf, bf))
        val d = mx - mn
        var h = when {
            d == 0f -> 0f
            mx == rf -> ((gf - bf) / d) % 6f
            mx == gf -> (bf - rf) / d + 2f
            else -> (rf - gf) / d + 4f
        } * 60f
        if (h < 0f) h += 360f
        return floatArrayOf(h, if (mx == 0f) 0f else d / mx, mx)
    }

    /** ARGB opak. */
    fun hsvToRgb(h: Float, s: Float, v: Float): Int {
        val hh = (((h % 360f) + 360f) % 360f) / 60f
        val c = v * s
        val x = c * (1f - Math.abs(hh % 2f - 1f))
        val m = v - c
        val r1: Float; val g1: Float; val b1: Float
        when (hh.toInt()) {
            0 -> { r1 = c; g1 = x; b1 = 0f }
            1 -> { r1 = x; g1 = c; b1 = 0f }
            2 -> { r1 = 0f; g1 = c; b1 = x }
            3 -> { r1 = 0f; g1 = x; b1 = c }
            4 -> { r1 = x; g1 = 0f; b1 = c }
            else -> { r1 = c; g1 = 0f; b1 = x }
        }
        val r = Math.round((r1 + m) * 255f).coerceIn(0, 255)
        val g = Math.round((g1 + m) * 255f).coerceIn(0, 255)
        val b = Math.round((b1 + m) * 255f).coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Warna aksen yang cerah dari piksel ARGB: kelompokkan per rona, beratkan kejenuhan x kecerahan, abaikan piksel gelap/pucat/transparan.
     * null bila gambar nyaris monokrom (tidak ada warna yang layak).
     */
    fun dominant(pixels: IntArray): Int? {
        val bins = 12
        val wsum = FloatArray(bins); val rs = FloatArray(bins); val gs = FloatArray(bins); val bs = FloatArray(bins)
        var qualified = 0
        for (p in pixels) {
            if ((p ushr 24) < 200) continue
            val r = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
            val hsv = rgbToHsv(r, g, b)
            if (hsv[2] < 0.20f || hsv[1] < 0.25f) continue
            qualified++
            val w = hsv[1] * hsv[2] * hsv[2]
            val bin = ((hsv[0] / 360f) * bins).toInt().coerceIn(0, bins - 1)
            wsum[bin] += w; rs[bin] += r * w; gs[bin] += g * w; bs[bin] += b * w
        }
        if (qualified < Math.max(8, pixels.size / 40)) return null
        var best = -1; var bw = 0f
        for (i in 0 until bins) if (wsum[i] > bw) { bw = wsum[i]; best = i }
        if (best < 0) return null
        val hsv = rgbToHsv(Math.round(rs[best] / bw), Math.round(gs[best] / bw), Math.round(bs[best] / bw))
        return hsvToRgb(hsv[0], Math.max(hsv[1], 0.6f), Math.max(0.85f, Math.min(1f, hsv[2] + 0.15f)))
    }

    /** [warna dasar, warna gradasi]: yang kedua lebih gelap dan rona sedikit bergeser. */
    fun accentPair(c: Int): IntArray {
        val hsv = rgbToHsv((c shr 16) and 255, (c shr 8) and 255, c and 255)
        return intArrayOf(c or (0xFF shl 24), hsvToRgb(hsv[0] + 18f, Math.min(1f, hsv[1] + 0.05f), hsv[2] * 0.68f))
    }
}

object HubLogic {
    /** Urutan game di carousel: terakhir dimainkan dulu, lalu yang paling lama dimainkan, lalu menurut nama. */
    fun order(pkgs: List<String>, label: (String) -> String, lastUsed: Map<String, Long>, playMs: Map<String, Long>): List<String> =
        pkgs.distinct().sortedWith(
            compareByDescending<String> { lastUsed[it] ?: 0L }
                .thenByDescending { playMs[it] ?: 0L }
                .thenBy { label(it).lowercase() }
                .thenBy { it })

    /** Game yang difokuskan: yang tersimpan bila masih ada di daftar, jika tidak yang pertama ("" bila daftar kosong). */
    fun pickFocus(order: List<String>, saved: String): String = if (saved in order) saved else (order.firstOrNull() ?: "")

    fun agoText(nowMs: Long, thenMs: Long): String {
        if (thenMs <= 0L) return "Belum pernah dimainkan"
        val d = nowMs - thenMs
        val min = d / 60_000L
        return when {
            d < 120_000L -> "Baru saja"
            min < 60L -> "$min menit lalu"
            min < 24L * 60L -> (min / 60L).toString() + " jam lalu"
            min < 48L * 60L -> "Kemarin"
            else -> (min / (24L * 60L)).toString() + " hari lalu"
        }
    }

    fun playLine(todayMs: Long, weekMs: Long): String =
        if (weekMs <= 0L) "Belum ada waktu main 7 hari terakhir"
        else "Hari ini " + PlayLogic.fmt(todayMs) + "  •  7 hari " + PlayLogic.fmt(weekMs)
}
