package dev.fpsmon

class FpsSampler(private val sh: Shell) {
    private var pkg = ""
    private var layer: String? = null
    private val focusRe = Regex("""mCurrentFocus=Window\{\S+ \S+ ([\w.]+)/""")

    fun sample(): Double {
        val top = focusRe.find(sh.exec("dumpsys window"))?.groupValues?.get(1) ?: return 0.0
        if (top != pkg || layer == null) {
            pkg = top
            val layers = sh.exec("dumpsys SurfaceFlinger --list").lines().filter { pkg in it }
            layer = layers.firstOrNull { "SurfaceView" in it } ?: layers.firstOrNull()
        }
        val l = layer ?: return 0.0
        val ts = sh.exec("dumpsys SurfaceFlinger --latency '$l'").lineSequence().drop(1)
            .mapNotNull { it.split('\t').getOrNull(1)?.trim()?.toLongOrNull() }
            .filter { it in 1 until Long.MAX_VALUE }
            .toList()
        val last = ts.lastOrNull() ?: return 0.0
        return Native.calcFps(ts.filter { it >= last - 1_000_000_000L }.toLongArray())
    }
}
