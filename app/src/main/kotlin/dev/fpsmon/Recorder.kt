package dev.fpsmon

import android.content.Context
import java.io.File
import java.util.Locale

class Recorder(c: Context, val pkg: String) {
    private val file = File(c.getExternalFilesDir(null), "rec_${pkg}_${System.currentTimeMillis()}.csv")
        .apply { writeText("t_ms,fps,ft\n") }
    private val t0 = System.nanoTime()

    fun add(s: Sample) {
        val f = s.tfps ?: return
        val ft = s.ft.joinToString(";") { "%.1f".format(Locale.US, it) }
        file.appendText("${(System.nanoTime() - t0) / 1_000_000},${"%.2f".format(Locale.US, f)},$ft\n")
    }
}