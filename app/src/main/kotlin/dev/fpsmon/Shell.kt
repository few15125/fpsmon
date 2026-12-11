package dev.fpsmon

interface Shell { fun exec(cmd: String): String }

class RootShell : Shell {
    override fun exec(cmd: String): String {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        Log.d("exec[${p.waitFor()}] $cmd -> ${out.length}B: ${out.take(300).replace('\n', '|')}")
	return out
    }
}
