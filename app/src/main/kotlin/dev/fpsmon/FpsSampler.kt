package dev.fpsmon

class Sample(
    val pkg: String,
    val fps: Double,
    val tfps: Double? = null,
    val ft: List<float> = emptyList(),
)

class FpsSampler(private val sh: Shell) {
    private val pkgRe = Regex("""^[\w.]+$""")
    private val resumedRe = Regex("""u\d+ ([\w.]+)/""")
    private var enabled = false
    private var prev = emptyMap<String, Long>()
    private var prevNs = 0L
    private var tick = 0
    private var top: String? = null
    private var latLayer: String? = null
    private var latName: String? = null
    private var latMiss = 0
    private var lastTs = 0L

    private fun topApp(): String? {
        sh.exec("""cmd activity stack info 1 0 | awk -F'[ /]' '/,0.*=t/{print$4}'""")
            .lineSequence().map { it.trim() }.firstOrNull { pkgRe.matches(it) }
            ?.let { return it }
        return resumedRe.find(
            sh.exec("dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | head -n 1")
        )?.groupValues?.get(1)
    }

    private fun frameTimes(layer: String): List<Float> {
        if (layer != latLayer) { latLayer = layer; latName = null; latMiss = 0; lastTs = 0L }
        if (latName == null && latMiss >= 5) return emptyList()
        for (n in latName?.let { listOf(it) } ?: listOf(layer, layer.replace(Regex("#\\d+$"), ""))) {
            val ts = sh.exec("dumpsys SurfaceFlinger --latency '$n'").lineSequence().drop(1)
                .mapNotNull { it.split('\t').getOrNull(1)?.trim()?.toLongOrNull() }
                .filter { it in 1 until Long.MAX_VALUE }
                .toList().sorted()
            if (ts.size < 2) continue
            latName = n
            val seq = if (lastTs > 0) listOf(lastTs) + ts.filter { it > lastTs } else ts
            lastTs = maxOf(lastTs, ts.last())
            return seq.zipWithNext { a, b -> (b - a) / 1e6f }
        }
        latMiss++
        return emptyList()
    }

    fun sample(target: String?): Sample {
        if (!enabled) {
            sh.exec("dumpsys SurfaceFlinger --timestats -enable")
            sh.exec("dumpsys SurfaceFlinger --timestats -clear")
            enabled = true
        }
        if (tick++ % 3 == 0 || top == null) top = topApp()
        val top = top ?: return Sample("", 0.0)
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

        val dt = (now - prevNs).coerceAtLeast(1L)
        fun best(p: String) = if (prevNs == 0L) null
            else cur.entries.filter { p in it.key }.maxByOrNull { it.value - (prev[it.key] ?: it.value) }
        fun fps(e: Map.Entry<String, Long>?) =
            if (e == null) 0.0 else (e.value - (prev[e.key] ?: e.value)) * 1e9 / dt
        val te = target?.let(::best)
        val tf = fps(te)
        val rec = te != null && (tf > 0 || target == top)
        val s = Sample(top, fps(best(top)), if (rec) tf else null,
            if (rec && te != null) frameTimes(te.key) else emptyList())
        prev = cur; prevNs = now
        return s
    }
}