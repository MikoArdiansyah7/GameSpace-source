package com.alya.gamespace

import java.util.Locale

/** Logika murni v3.1: katalog Bar Cepat dan Manajer Proses. Tanpa API Android supaya bisa dites di JVM. */

object QuickLogic {
    class Item(val id: String, val label: String, val action: Boolean)

    /** Tombol yang boleh dipasang di Bar Cepat. Semua id dikenali service (onToggle / onAction). */
    val ALL = listOf(
        Item("hud", "Overlay", false), Item("hudpc", "HUD PC", false), Item("cross", "Crosshair", false),
        Item("dnd", "Jangan Ganggu", false), Item("guard", "Abaikan Sentuh", false), Item("touch", "Respon Sentuh", false),
        Item("srec", "Rekam Layar", false), Item("esport", "E-Sport", false), Item("bright", "Kunci Cerah", false), Item("rot", "Kunci Rotasi", false),
        Item("shot", "Screenshot", true), Item("boost", "Boost RAM", true), Item("clean", "Bersih Cache", true), Item("idlenow", "Redup Sekarang", true))
    val DEFAULT = listOf("hud", "dnd", "shot", "srec", "boost", "idlenow")
    const val MAX = 6

    fun item(id: String): Item? = ALL.firstOrNull { it.id == id }

    /** Daftar id tersimpan ("a,b,c") menjadi daftar sah: id tak dikenal dibuang, duplikat dibuang, maksimal [MAX]; kosong = bawaan. */
    fun parse(s: String): List<String> {
        val ids = s.split(',').map { it.trim() }.filter { item(it) != null }.distinct().take(MAX)
        return if (ids.isEmpty()) DEFAULT else ids
    }

    fun encode(l: List<String>): String = l.joinToString(",")

    /** Pasang bila belum ada (dan belum penuh), lepas bila sudah ada (minimal satu tombol tersisa). Id tak dikenal diabaikan. */
    fun toggle(cur: List<String>, id: String): List<String> {
        if (item(id) == null) return cur
        return if (id in cur) { if (cur.size <= 1) cur else cur - id } else if (cur.size >= MAX) cur else cur + id
    }
}

object ProcLogic {
    class Row(val pid: Int, val rssKb: Long, val name: String)

    /** Baca keluaran `ps -A -o PID,RSS,NAME`: baris judul atau rusak dilewati. */
    fun parsePs(out: String): List<Row> {
        val rows = ArrayList<Row>()
        for (raw in out.lineSequence()) {
            val t = raw.trim().split(Regex("\\s+"), 3)
            if (t.size < 3) continue
            val pid = t[0].toIntOrNull() ?: continue
            val rss = t[1].toLongOrNull() ?: continue
            val name = t[2].trim()
            if (name.isEmpty()) continue
            rows.add(Row(pid, rss, name))
        }
        return rows
    }

    /** "com.app:remote" menjadi "com.app". */
    fun basePkg(name: String): String = name.substringBefore(':')

    /** Total RSS (KB) per paket, hanya untuk paket di [pkgs]; proses tanpa memori diabaikan. */
    fun aggregate(rows: List<Row>, pkgs: Set<String>): Map<String, Long> {
        val m = HashMap<String, Long>()
        for (r in rows) {
            val p = basePkg(r.name)
            if (p in pkgs && r.rssKb > 0L) m[p] = (m[p] ?: 0L) + r.rssKb
        }
        return m
    }

    /** "<1 MB", "123 MB", "1,5 GB". */
    fun fmtMem(kb: Long): String = when {
        kb < 1024L -> "<1 MB"
        kb < 1024L * 1024L -> ((kb + 512L) / 1024L).toString() + " MB"
        else -> String.format(Locale.US, "%.1f", kb / 1048576.0).replace('.', ',') + " GB"
    }

    /** Urut memori terbesar, tanpa yang dilindungi, maksimal [limit]; memori sama diurutkan menurut nama paket. */
    fun rank(mem: Map<String, Long>, protect: Set<String>, limit: Int): List<Pair<String, Long>> =
        mem.entries.filter { it.key !in protect }
            .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .take(limit).map { Pair(it.key, it.value) }

    private fun ok(p: String, safe: Set<String>, protect: Set<String>, game: String) =
        p !in safe && p !in protect && p != game && Dex2oatLogic.validPkg(p)

    /** Yang ditutup otomatis saat game mulai: ada di daftar otomatis DAN sedang berjalan, bukan daftar aman / dilindungi / game itu sendiri. */
    fun closeList(auto: Set<String>, running: Map<String, Long>, safe: Set<String>, protect: Set<String>, game: String): List<String> =
        auto.filter { it in running && ok(it, safe, protect, game) }.sorted()

    /** Untuk "Tutup semua": semua yang berjalan kecuali aman / dilindungi / game; memori terbesar dulu. */
    fun closeAll(running: Map<String, Long>, safe: Set<String>, protect: Set<String>, game: String): List<String> =
        running.keys.filter { ok(it, safe, protect, game) }.sortedWith(compareByDescending<String> { running[it] ?: 0L }.thenBy { it })
}
