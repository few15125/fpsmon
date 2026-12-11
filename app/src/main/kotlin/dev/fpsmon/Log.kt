package dev.fpsmon

import android.content.Context
import java.io.File

object Log {
    private lateinit var f: File

    fun init(c: Context) {
        f = File(c.getExternalFilesDir(null), "fps.log")
        if (f.length() > 512_000) f.writeText("")
    }

    @Synchronized
    fun d(m: String) {
        android.util.Log.d("fpsmon", m)
        if (::f.isInitialized) f.appendText("${System.currentTimeMillis()} $m\n")
    }
}
