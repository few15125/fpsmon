package dev.fpsmon

class FpsSampler(private val sh: Shell) {
    private var pkg = ""
    private var layer: String? = null
    private val focusRe = Regex("""mCurrentFocus=Window\{\S+ \S+ ([\w.]+)/""")

    fun sample(): Double {
        val top = focusRe.find(sh.exec("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"))?.groupValues?.get(1) ?
        Log.d("focus=$top")
        if (top == null) return 0.0
        if (top != pkg || layer == null) {
            pkg = top
            val layers = sh.exec("dumpsys SurfaceFlinger --list").lines().filter { pkg in it }
            layer = layers.firstOrNull { "SurfaceView" in it } ?: layers.firstOrNull()
            Log.d("layers=${layers.size} chosen=$layer")
        }
        val l = layer ?: return 0.0
        val ts = sh.exec("dumpsys SurfaceFlinger --latency '$l'").lineSequence().drop(1)
            .mapNotNull { it.split('\t').getOrNull(1)?.trim()?.toLongOrNull() }
            .filter { it in 1 until Long.MAX_VALUE }
            .toList()
        val last = ts.lastOrNull() ?: return 0.0
        val win = ts.filter { it >= last - 1_000_000_000L }
        return Native.calcFps(win.toLongArray()).also { Log.d("ts=${ts.size} win=${win.size} fps=$it") }
    }
}
