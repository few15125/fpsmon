package dev.fpsmon

import android.content.Context
import java.io.File

class Recorder(c: Context) {
    private val f = File(c.getExternalFilesDir(null), "rec_${System.currentTimeMillis()}.csv")
        .apply { writeText("t_ms,fps\n") }
    private val t0 = System.nanoTime()
    fun add(fps: Double) = f.appendText("${(System.nanoTime() - t0) / 1_000_000},%.2f\n".format(fps))
}