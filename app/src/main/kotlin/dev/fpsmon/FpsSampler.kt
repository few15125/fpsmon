package dev.fpsmon

class FpsSampler(private val sh: Shell) {
    private val pkgRe = Regex("""^[\w.]+$""")
    private val resumedRe = Regex("""u\d+ ([\w.]+)/""")
    private var enabled = false
    private var pkg = ""
    private var prev = emptyMap<String, Long>()
    private var prevNs = 0L
    private var tick = 0
    private var top: String? = null

    private fun topApp(): String? {
        sh.exec("""cmd activity stack info 1 0 | awk -F'[ /]' '/,0.*=t/{print$4}'""")
            .lineSequence().map { it.trim() }.firstOrNull { pkgRe.matches(it) }
            ?.let { return it }
        return resumedRe.find(
            sh.exec("dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | head -n 1")
        )?.groupValues?.get(1)
    }

    fun sample(): Double {
        if (!enabled) {
            sh.exec("dumpsys SurfaceFlinger --timestats -enable")
            sh.exec("dumpsys SurfaceFlinger --timestats -clear")
            enabled = true
        }
        if (tick++ % 3 == 0 || top == null) top = topApp().also { Log.d("focus=$it") }
        val top = top ?: return 0.0
        val t0 = System.nanoTime()
        val out = sh.exec("dumpsys SurfaceFlinger --timestats -dump -maxlayers 100")
        val now = (t0 + System.nanoTime()) / 2

        val cur = HashMap<String, Long>()
        var name: String? = null
        for (raw in out.lineSequence()) {
            val s = raw.trim()
            val n = name
            when {
                s.startsWith("layerName = ") -> name = s.removePrefix("layerName = ")
                n != null && s.startsWith("totalFrames = ") -> {
                    s.removePrefix("totalFrames = ").toLongOrNull()?.let { cur[n] = it }
                    name = null
                }
            }
        }

        val d = if (top != pkg || prevNs == 0L) 0L
        else cur.filter { top in it.key }.maxOfOrNull { (k, v) -> v - (prev[k] ?: v) } ?: 0L
        val fps = d * 1e9 / (now - prevNs).coerceAtLeast(1L)
        Log.d("layers=${cur.size} d=$d fps=$fps")
        pkg = top; prev = cur; prevNs = now
        return fps
    }
}