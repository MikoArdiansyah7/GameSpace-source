package com.alya.gamespace

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Manajer proses: aplikasi pihak ketiga yang sedang berjalan beserta memorinya (lewat shell), dan penutupan paksa. */
object Procs {
    @Volatile private var tp: Set<String> = emptySet()
    @Volatile private var tpAt = 0L

    /** Paket aplikasi pihak ketiga (cache 2 menit). */
    fun userPackages(): Set<String> {
        val now = System.currentTimeMillis()
        if (tp.isNotEmpty() && now - tpAt < 120_000L) return tp
        val out = Sh.exec("pm list packages -3", 8000)
        val s = out.lineSequence().map { it.trim() }.filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }.filter { it.isNotEmpty() }.toSet()
        if (s.isNotEmpty()) { tp = s; tpAt = now }
        return tp
    }

    /** Memori (KB) tiap aplikasi pihak ketiga yang berjalan; null bila shell tidak tersedia atau keluaran tidak terbaca. */
    fun snapshot(): Map<String, Long>? {
        if (!Sh.granted()) return null
        val pk = userPackages()
        if (pk.isEmpty()) return null
        val rows = ProcLogic.parsePs(Sh.exec("ps -A -o PID,RSS,NAME", 8000))
        if (rows.isEmpty()) return null
        return ProcLogic.aggregate(rows, pk)
    }

    /** Paket yang tidak boleh ditutup: aplikasi ini, Shizuku, keyboard aktif, launcher, dan game yang sedang dimainkan. */
    fun protect(ctx: Context, game: String): Set<String> {
        val s = HashSet<String>()
        s.add(ctx.packageName); s.add("moe.shizuku.privileged.api")
        if (game.isNotEmpty()) s.add(game)
        try {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')?.let { if (it.isNotEmpty()) s.add(it) }
        } catch (_: Throwable) {}
        try {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            for (r in ctx.packageManager.queryIntentActivities(i, 0)) s.add(r.activityInfo.packageName)
        } catch (_: Throwable) {}
        return s
    }

    /** Tutup paksa (am force-stop) satu per satu; nama paket tak sah dilewati. Mengembalikan jumlah yang dikirim. Panggil dari thread latar. */
    fun forceStop(pkgs: List<String>): Int {
        var n = 0
        for (p in pkgs) { if (!Dex2oatLogic.validPkg(p)) continue; Sh.exec("am force-stop $p", 5000); n++ }
        return n
    }
}

/** Ikon tiap tombol Bar Cepat (id service -> ikon). */
object QuickIcons {
    fun of(id: String): Int = when (id) {
        "hud" -> Ic.SPEED; "hudpc" -> Ic.MONITOR; "cross" -> Ic.CROSSHAIR; "dnd" -> Ic.BELL_OFF; "guard" -> Ic.SHIELD; "touch" -> Ic.POINTER
        "srec" -> Ic.VIDEO; "esport" -> Ic.TROPHY; "bright" -> Ic.SUN; "rot" -> Ic.LOCK
        "shot" -> Ic.SHOT; "boost" -> Ic.ROCKET; "clean" -> Ic.TRASH; "idlenow" -> Ic.CLOCK
        else -> Ic.GEAR
    }
}
